package ru.cheerscroll.app;

import android.accessibilityservice.*;
import android.app.KeyguardManager;
import android.content.*;
import android.graphics.*;
import android.media.AudioManager;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import java.util.*;

public class ScrollService extends AccessibilityService {
    static final String PREFS="control_v2", INSTA="com.instagram.android";
    static volatile boolean connected,capturing;
    static volatile String status="Служба выключена", active="", learned="", learnedDevice="", lastEvent="Нет событий";
    static volatile long learnUntil;
    static volatile int eventCount, actionCount;
    static final ArrayDeque<String> log=new ArrayDeque<>();
    static void record(String s){lastEvent=s;eventCount++; synchronized(log){log.addFirst(s);while(log.size()>20)log.removeLast();}}
    static String logText(){synchronized(log){return String.join("\n",log);}}
    record UnassignedInput(String profile,String signal,String descriptor,String part) {}
    static UnassignedInput unassignedInput;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ScrollGate gate=new ScrollGate();
    private final Set<String> held=new HashSet<>();
    private SharedPreferences prefs;
    private int sources=-1, generation, previousButtons;
    private boolean busy, registered, classifyPrimary, scopedPrimary, releasingForNavigation;
    private static final long NAVIGATION_SETTLE_MS=1400;
    private long releaseAfter;
    private final MouseStroke runtimeStroke=new MouseStroke();
    private float pointerX=Float.NaN,pointerY=Float.NaN;
    private final Runnable refresh=this::refreshCapture;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{releaseAfter=0;gate.reset();refreshCapture();};
    private final BroadcastReceiver screen=new BroadcastReceiver(){public void onReceive(Context c,Intent i){if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){learnUntil=0;setSources(0);active="";}else handler.postDelayed(refresh,150);}};
    @Override public void onServiceConnected(){super.onServiceConnected();prefs=getSharedPreferences(PREFS,MODE_PRIVATE);prefs.registerOnSharedPreferenceChangeListener(listener);connected=true;sources=-1;
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_USER_PRESENT);registerReceiver(screen,f,Context.RECEIVER_NOT_EXPORTED);registered=true;refreshCapture();handler.post(poll);}
    private final Runnable poll=new Runnable(){public void run(){refreshCapture();handler.postDelayed(this,500);}};
    private boolean unlocked(){return getSystemService(PowerManager.class).isInteractive()&&!getSystemService(KeyguardManager.class).isKeyguardLocked();}
    private String rootPackage(Rect rect){AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null)return "";try{if(rect!=null)root.getBoundsInScreen(rect);CharSequence p=root.getPackageName();return p==null?"":p.toString();}finally{root.recycle();}}
    private boolean learning(){return learnUntil>SystemClock.uptimeMillis()&&getPackageName().equals(active);}
    private boolean selected(InputDevice d){if(d==null||d.isVirtual()||prefs==null)return false;return prefs.getBoolean("device|"+d.getDescriptor(),false);}
    private boolean anySelected(){for(int id:InputDevice.getDeviceIds())if(selected(InputDevice.getDevice(id)))return true;return false;}
    private boolean enabled(){return prefs!=null&&prefs.getBoolean("enabled",false)&&unlocked();}
    private boolean target(){return !active.isEmpty()&&!active.equals(getPackageName())&&!active.equals("com.android.systemui")&&!active.equals("com.android.settings");}
    private String action(String signal){return resolveAction(prefs,active,signal);}
    static String resolveAction(SharedPreferences prefs,String profile,String signal){
        String local=prefs.getString(Rules.key(profile,signal),null);
        String global=prefs.getString(Rules.key(Rules.GLOBAL,signal),null);
        if(signal.startsWith("R:") && (prefs.getBoolean("motion",false) && prefs.getInt("source",0)!=0)){
            String legacy="M:"+signal.substring(2);
            if(local==null)local=prefs.getString(Rules.key(profile,legacy),null);
            if(global==null)global=prefs.getString(Rules.key(Rules.GLOBAL,legacy),null);
        }
        return Rules.resolve(local,global);
    }
    private String dragAction(InputDevice device,String sig){
        String part=Rules.dragPart(sig);
        if(part==null || !prefs.getBoolean("wheelCapture|"+active,false)
                || prefs.contains(Rules.key(active,sig)) || prefs.contains(Rules.key(Rules.GLOBAL,sig)))return action(sig);
        String up=wheelInput(device,"wheel_up");
        String down=wheelInput(device,"wheel_down");
        String paired=Rules.pairedDragPart(sig,up,down);
        if(paired==null)return Rules.PASS;
        String bound=paired.equals("wheel_up")?up:down;
        return bound!=null && bound.startsWith("M:")?action(bound):Rules.PASS;
    }
    private String wheelInput(InputDevice device,String part){
        String descriptor=prefs.getString("partDevice|"+part,null);
        if(descriptor!=null && !descriptor.equals(device.getDescriptor()))return null;
        return prefs.getString("part|"+part,null);
    }
    private boolean hasMotion(String prefix){
        for(String k:prefs.getAll().keySet()){
            if(!k.startsWith("map|"))continue;
            String sig=Rules.signal(k);
            if(sig.startsWith(prefix)&&Rules.takes(action(sig)))return true;
        }
        return false;
    }
    static boolean scopedMouseSignal(SharedPreferences prefs,String sig){
        return Rules.mouseWheel(sig) || sig.startsWith("M:drag:") || (Rules.PRIMARY.equals(sig)
                && (sig.equals(prefs.getString("part|wheel_down",null)) || sig.equals(prefs.getString("part|wheel_up",null))));
    }
    private boolean profileWheel(){
        if(!prefs.getBoolean("wheelCapture|"+active,false))return false;
        for(String dir:Rules.MOUSE_WHEEL)if(Rules.takes(action(dir)))return true;
        return hasMotion("M:drag:") || (scopedMouseSignal(prefs,Rules.PRIMARY) && Rules.takes(action(Rules.PRIMARY)));
    }
    private boolean selectedMouseConnected(){
        for(int id:InputDevice.getDeviceIds()){
            InputDevice device=InputDevice.getDevice(id);
            if(selected(device) && device.supportsSource(InputDevice.SOURCE_MOUSE))return true;
        }
        return false;
    }
    private void setSources(int wanted){if(sources==wanted)return;AccessibilityServiceInfo i=getServiceInfo();if(i==null)return;i.setMotionEventSources(wanted);setServiceInfo(i);sources=wanted;capturing=wanted!=0;generation++;busy=false;previousButtons=0;runtimeStroke.reset();pointerX=pointerY=Float.NaN;gate.reset();}
    private boolean navigationWindow(String pkg){
        if(pkg.isEmpty() || pkg.equals("com.android.systemui"))return true;
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(pkg);
        return getPackageManager().resolveActivity(home,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)!=null;
    }
    private void refreshCapture(){
        if(prefs==null)return;
        if(!unlocked()){releaseAfter=0;releasingForNavigation=false;setSources(0);status="Экран заблокирован";return;}
        String pkg=rootPackage(null);
        if(!pkg.equals(active)){
            // Android 17 focuses the launcher before finger-up. Rebuilding the filter here cancels Home.
            releaseAfter=Build.VERSION.SDK_INT>=37 && sources>0 && navigationWindow(pkg)?SystemClock.uptimeMillis()+NAVIGATION_SETTLE_MS:0;
            active=pkg;gate.reset();runtimeStroke.reset();previousButtons=0;
        }
        int mask=0;
        boolean track=false;
        scopedPrimary=false;
        if(enabled() && target() && anySelected()){
            if(profileWheel() && selectedMouseConnected())mask|=InputDevice.SOURCE_MOUSE;
            if(hasMotion("R:"))mask|=InputDevice.SOURCE_ROTARY_ENCODER;
            if(prefs.getBoolean("motion",false) && hasMotion("M:")){
                int mode=prefs.getInt("source",0);
                if(mode!=1)mask|=InputDevice.SOURCE_MOUSE;
                if(mode!=0)mask|=InputDevice.SOURCE_ROTARY_ENCODER;
            }
            if((mask&InputDevice.SOURCE_MOUSE)==InputDevice.SOURCE_MOUSE){
                scopedPrimary=prefs.getBoolean("wheelCapture|"+active,false) && scopedMouseSignal(prefs,Rules.PRIMARY);
                track=scopedPrimary || hasMotion("M:drag:");
            }
        }
        if(track!=classifyPrimary){classifyPrimary=track;runtimeStroke.reset();}
        if(mask!=0 || !enabled())releaseAfter=0;
        releasingForNavigation=mask==0 && sources>0 && SystemClock.uptimeMillis()<releaseAfter;
        if(!releasingForNavigation)setSources(mask);
        status=learning()?"Обучение: нажми кнопку пульта":enabled()?"Активный профиль: "+active:"Переназначение выключено";
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e){refreshCapture();handler.removeCallbacks(refresh);handler.postDelayed(refresh,100);}
    static void learn(InputDevice d,String sig){if(learnUntil<=SystemClock.uptimeMillis()||d==null||d.isVirtual()||!d.isExternal())return;learned=sig;learnedDevice=d.getDescriptor();learnUntil=0;record("Обучение: "+d.getName()+" → "+sig);}
    @Override protected boolean onKeyEvent(KeyEvent e){
        if(prefs==null)return false;
        String id=e.getDeviceId()+":"+e.getKeyCode()+":"+e.getScanCode();
        if(e.getAction()==KeyEvent.ACTION_UP)return held.remove(id);
        if(e.getAction()!=KeyEvent.ACTION_DOWN)return false;
        if(held.contains(id))return true;
        if(e.getRepeatCount()!=0)return false;
        refreshCapture();
        InputDevice device=e.getDevice();
        String signal=Rules.keySignal(e.getKeyCode(),e.getScanCode());
        if(learning()&&device!=null&&!device.isVirtual()&&device.isExternal()){
            held.add(id);learn(device,signal);return true;
        }
        if(!enabled()||!target()||!selected(device))return false;
        String mapped=action(signal);
        record(device.getName()+" · "+KeyEvent.keyCodeToString(e.getKeyCode())+" · "+signal+" → "+mapped);
        if(!Rules.takes(mapped)){
            String part=switch(e.getKeyCode()){
                case KeyEvent.KEYCODE_VOLUME_DOWN -> "minus";
                case KeyEvent.KEYCODE_VOLUME_UP -> "plus";
                default -> null;
            };
            if(part!=null)unassignedInput=new UnassignedInput(active,signal,device.getDescriptor(),part);
            return false;
        }
        held.add(id);execute(mapped);return true;
    }
    private void motionSignal(InputDevice device,String signal,float delta){
        if(!selected(device)||!enabled()||!target())return;
        String action=dragAction(device,signal);
        record(device.getName()+" · "+signal+" → "+action);
        if(!Rules.takes(action)){
            if(Rules.dragPart(signal)!=null)unassignedInput=new UnassignedInput(active,signal,device.getDescriptor(),Rules.dragPart(signal));
            return;
        }
        if(unassignedInput!=null && unassignedInput.profile().equals(active) && unassignedInput.signal().equals(signal)
                && unassignedInput.descriptor().equals(device.getDescriptor()))unassignedInput=null;
        if(delta!=0 && gate.accept(delta,SystemClock.uptimeMillis(),prefs.getInt("threshold",100)/100f,
                prefs.getInt("cooldown",650),busy)==0)return;
        execute(action);
    }
    @Override public void onMotionEvent(MotionEvent e){
        if(!capturing || releasingForNavigation || prefs==null || !unlocked())return;
        InputDevice d=e.getDevice();
        int type=e.getActionMasked();
        if(!selected(d)){
            if(type==MotionEvent.ACTION_DOWN && d!=null && !d.isExternal() && !d.isVirtual()
                    && e.getToolType(0)==MotionEvent.TOOL_TYPE_FINGER && prefs.getBoolean("wheelCapture|"+active,false)){
                prefs.edit().remove("wheelCapture|"+active).apply();
                record("Перехват колеса выключен: Android передал касание пальцем.");
            }
            return;
        }
        boolean mouse=e.isFromSource(InputDevice.SOURCE_MOUSE);
        if(mouse){pointerX=e.getX();pointerY=e.getY();}
        boolean manual=prefs.getBoolean("motion",false) && prefs.getInt("source",0)!=1;
        if(type!=MotionEvent.ACTION_SCROLL){
            if(!mouse || (!classifyPrimary && !manual))return;
            if(type==MotionEvent.ACTION_MOVE && classifyPrimary){
                runtimeStroke.read(e,ViewConfiguration.get(this).getScaledTouchSlop());
                return;
            }
            if(type!=MotionEvent.ACTION_DOWN && type!=MotionEvent.ACTION_UP && type!=MotionEvent.ACTION_CANCEL &&
                    type!=MotionEvent.ACTION_BUTTON_PRESS && type!=MotionEvent.ACTION_BUTTON_RELEASE)return;
        }
        if(!rootPackage(null).equals(active)){refreshCapture();return;}
        if(mouse && classifyPrimary && type!=MotionEvent.ACTION_SCROLL){
            boolean clickMapped=(manual || scopedPrimary) && Rules.takes(action(Rules.PRIMARY));
            MouseStroke.Result stroke=runtimeStroke.read(e,ViewConfiguration.get(this).getScaledTouchSlop(),!clickMapped);
            if(stroke!=null && (!Rules.PRIMARY.equals(stroke.signal()) || manual || scopedPrimary))motionSignal(d,stroke.signal(),0);
            if(!manual)return;
        }
        if(type==MotionEvent.ACTION_SCROLL){float v=e.getAxisValue(MotionEvent.AXIS_VSCROLL),r=e.getAxisValue(MotionEvent.AXIS_SCROLL),h=e.getAxisValue(MotionEvent.AXIS_HSCROLL);String sig=Rules.wheel(v,r,h,e.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER));if(!sig.isEmpty()){runtimeStroke.cancel(e.getDeviceId());motionSignal(d,sig,v!=0?v:r!=0?r:h);}return;}
        if(type==MotionEvent.ACTION_BUTTON_PRESS||type==MotionEvent.ACTION_DOWN||type==MotionEvent.ACTION_BUTTON_RELEASE||type==MotionEvent.ACTION_UP){int state=e.getButtonState();int pressed=state&~previousButtons;if(type==MotionEvent.ACTION_BUTTON_PRESS)pressed|=e.getActionButton()&~previousButtons;if(type==MotionEvent.ACTION_DOWN&&state==0&&previousButtons==0)pressed=MotionEvent.BUTTON_PRIMARY;previousButtons=state|(type==MotionEvent.ACTION_DOWN?pressed:0);if(type==MotionEvent.ACTION_UP)previousButtons=0;if(classifyPrimary)pressed&=~MotionEvent.BUTTON_PRIMARY;for(int bit=1;bit<=MotionEvent.BUTTON_STYLUS_SECONDARY;bit<<=1)if((pressed&bit)!=0)motionSignal(d,"M:button:"+bit,0);}}
    private void execute(String a){try{perform(a);}catch(RuntimeException ex){record("Действие недоступно: "+a+" · "+ex.getClass().getSimpleName());}}
    private void perform(String a){if(!enabled()||!target()||Rules.NONE.equals(a))return;boolean ok=true;switch(a){case "back":ok=performGlobalAction(GLOBAL_ACTION_BACK);break;case "home":ok=performGlobalAction(GLOBAL_ACTION_HOME);break;case "recents":ok=performGlobalAction(GLOBAL_ACTION_RECENTS);break;case "notifications":ok=performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);break;case "quicksettings":ok=performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS);break;case "screenshot":ok=performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT);break;case "lock":ok=performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);break;
        case "volumeup":case "volumedown":case "mute":getSystemService(AudioManager.class).adjustStreamVolume(AudioManager.STREAM_MUSIC,a.equals("volumeup")?AudioManager.ADJUST_RAISE:a.equals("volumedown")?AudioManager.ADJUST_LOWER:AudioManager.ADJUST_TOGGLE_MUTE,AudioManager.FLAG_SHOW_UI);break;
        case "playpause":case "next":case "previous":int code=a.equals("next")?KeyEvent.KEYCODE_MEDIA_NEXT:a.equals("previous")?KeyEvent.KEYCODE_MEDIA_PREVIOUS:KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;AudioManager audio=getSystemService(AudioManager.class);audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));break;
        default:gesture(a);return;}if(ok)actionCount++;else record("Android отклонил: "+a);}
    private void gesture(String a){if(busy)return;Rect b=new Rect();if(!active.equals(rootPackage(b))||b.width()<100||b.height()<100){record("Жест пропущен: окно приложения недоступно");return;}float x=b.exactCenterX(),y=b.exactCenterY(),f=prefs.getInt("distance",55)/200f,dx=b.width()*f,dy=b.height()*f;long duration=prefs.getInt("duration",220);Path p=new Path();switch(a){case "up":p.moveTo(x,y+dy);p.lineTo(x,y-dy);break;case "down":p.moveTo(x,y-dy);p.lineTo(x,y+dy);break;case "left":p.moveTo(x+dx,y);p.lineTo(x-dx,y);break;case "right":p.moveTo(x-dx,y);p.lineTo(x+dx,y);break;case "cursorclick":if(!Float.isFinite(pointerX)||!b.contains((int)pointerX,(int)pointerY))return;p.moveTo(pointerX,pointerY);duration=50;break;case "tap":case "doubletap":p.moveTo(x,y);duration=50;break;case "hold":p.moveTo(x,y);duration=650;break;default:return;}GestureDescription.Builder builder=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,duration));if(a.equals("doubletap"))builder.addStroke(new GestureDescription.StrokeDescription(p,120,50));busy=true;int token=generation;boolean accepted=dispatchGesture(builder.build(),new GestureResultCallback(){public void onCompleted(GestureDescription g){if(token==generation){busy=false;actionCount++;record("Android выполнил: "+Rules.label(a));}}public void onCancelled(GestureDescription g){if(token==generation){busy=false;record("Android отменил: "+Rules.label(a));}}},handler);if(!accepted){busy=false;record("Жест отклонён");}}
    @Override public void onInterrupt(){learnUntil=0;setSources(0);}
    @Override public void onDestroy(){handler.removeCallbacksAndMessages(null);if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(listener);if(registered)unregisterReceiver(screen);connected=false;capturing=false;learnUntil=0;held.clear();super.onDestroy();}
}
