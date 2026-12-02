package ru.cheerscroll.app;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private SharedPreferences prefs; private LinearLayout layout, bindings; private TextView status, log, learnStatus; private String profile="com.instagram.android"; private boolean waiting; private final Handler h=new Handler(Looper.getMainLooper());
    private static final String DEFAULT_HINT="Коснись кнопки на изображении.";
    private static final String[] PROFILE_LABELS={"Instagram","TikTok","YouTube","Telegram","Chrome","Все приложения","Своё приложение…"};
    private static final String[] PACKAGES={ScrollService.INSTA,"com.zhiliaoapp.musically","com.google.android.youtube","org.telegram.messenger","com.android.chrome",Rules.GLOBAL};
    private DeviceHome home;
    private ScrollView settings;
    private TextView savedHeader;
    private LinearLayout settingsRoot,savedGroup;
    private FrameLayout pages;
    private final MouseStroke learningStroke=new MouseStroke();
    private String pendingPart;
    private String wheelObservation="";
    private String proposedAction;
    private Switch enableSwitch;
    private Button serviceButton,profileButton,cancelButton;
    private final Runnable tick=new Runnable(){public void run(){String summary=(ScrollService.connected?"● Служба подключена":"○ Служба не подключена")+"\n"+ScrollService.status+"\nСобытий: "+ScrollService.eventCount+" · Действий: "+ScrollService.actionCount;
        if(enableSwitch.isChecked()!=prefs.getBoolean("enabled",false))enableSwitch.setChecked(prefs.getBoolean("enabled",false));
        String serviceLabel=ScrollService.connected?"Служба CheerControl включена   ›":"Включить службу CheerControl   ›";
        if(!serviceLabel.contentEquals(serviceButton.getText()))serviceButton.setText(serviceLabel);
        cancelButton.setVisibility(waiting?View.VISIBLE:View.GONE);
        if(!summary.contentEquals(status.getText()))status.setText(summary);
        String entries=ScrollService.logText();
        if(!entries.contentEquals(log.getText()))log.setText(entries);
        if(home!=null){
            home.updateJournal(entries);
            boolean ready=ScrollService.connected && prefs.getBoolean("enabled",false);
            home.updateState(ready?"●  Включено":ScrollService.connected?"На паузе  ›":"Включить службу  ›",ready);
        }
        if(waiting){if(!ScrollService.learned.isEmpty()){waiting=false;String sig=ScrollService.learned,dev=ScrollService.learnedDevice;ScrollService.learned="";if(pendingPart!=null){String part=pendingPart;pendingPart=null;learnStatus.setText("Распознано: "+DeviceHome.name(part)+" · "+sig);home.setHint(DEFAULT_HINT);partActions(part,sig,dev,"Получен сигнал от пульта.");}else showAssignment(sig,dev,proposedAction);}else if(ScrollService.learnUntil<=SystemClock.uptimeMillis()){waiting=false;
            if(wheelPart(pendingPart)){
                ScrollService.record("Проверка колеса: "+wheelObservation+" · "+externalInputs());
                feedback("Щелчок не распознан.");home.setJournalOpen(true);
            }else feedback("Сигнал не получен. Нажми на элемент и попробуй ещё раз.");
            pendingPart=null;}}h.postDelayed(this,250);}};
    @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences(ScrollService.PREFS,MODE_PRIVATE);profile=prefs.getString("ui.profile",ScrollService.INSTA);
        pages=new FrameLayout(this);setContentView(pages);
        pages.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);return i;});
        settings=new ScrollView(this);layout=new LinearLayout(this);layout.setOrientation(1);layout.setPadding(dp(20),dp(10),dp(20),dp(30));settings.addView(layout);
        pages.addView(settings);settings.setVisibility(View.GONE);
        settingsRoot=layout;
        button("‹   К пульту",this::showHome);
        TextView heading=text("Настройки",32);heading.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));
        LinearLayout common=new LinearLayout(this);common.setOrientation(1);common.setPadding(dp(12),0,dp(12),0);
        android.graphics.drawable.GradientDrawable surface=new android.graphics.drawable.GradientDrawable();
        surface.setCornerRadius(dp(16));surface.setColor(Color.WHITE);common.setBackground(surface);
        settingsRoot.addView(common);layout=common;
        serviceButton=button("Служба CheerControl",()->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        enableSwitch=toggle("Переназначение кнопок","enabled",false);
        button("Добавить выключатель в шторку",()->getSystemService(StatusBarManager.class).requestAddTileService(
                new ComponentName(this,RemoteTile.class),"Пульт CheerPlay",android.graphics.drawable.Icon.createWithResource(this,R.drawable.remote_tile),
                getMainExecutor(),result->{
                    if(result==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED || result==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED)
                        toast("Выключатель «Пульт CheerPlay» доступен в шторке");
                    else if(result!=StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED)
                        toast("Добавь «Пульт CheerPlay» через редактирование шторки");
                }));
        group("Подключение и перехват");
        button("Выбрать устройства пульта",this::chooseDevices);
        text("Обучение кнопки добавляет её устройство автоматически.",14);
        toggle("Перехват колеса и кнопок мыши","motion",false);
        text("Если в Instagram пропадают касания пальцем, оставь перехват выключенным.",14);
        text("Какие события перехватывать вручную",15);Spinner src=spinner(new String[]{"Прокрутка мыши","Вращение регулятора (rotary)","Оба источника"});src.setSelection(prefs.getInt("source",0));src.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){prefs.edit().putInt("source",pos).apply();}public void onNothingSelected(AdapterView<?> p){}});
        
        savedHeader=group("Сохранённые команды");savedGroup=layout;profileButton=button("Приложение · "+profileName()+"   ›",this::pickProfile);
        button("Назначить свайп вниз",()->startLearning("down"));
        button("Назначить свайп вверх",()->startLearning("up"));
        button("Обучить другую команду",()->startLearning(null));
        learnStatus=text("Выбери действие, затем нажми кнопку пульта или поверни колесо на один щелчок.",14);
        cancelButton=button("Отменить обучение",()->{waiting=false;ScrollService.learnUntil=0;ScrollService.learned="";learnStatus.setText("Обучение отменено");});
        bindings=new LinearLayout(this);bindings.setOrientation(1);layout.addView(bindings);renderBindings();
        group("Параметры жестов");slider("Порог колеса ×100","threshold",25,300,100);slider("Пауза колеса, мс","cooldown",200,1500,650);slider("Длительность свайпа, мс","duration",100,450,220);slider("Длина свайпа, %","distance",30,80,55);
        group("Журнал событий");status=text("",14);text("Последние 20 событий выбранных интерфейсов или обучения. События хранятся только в оперативной памяти.",13);button("Копировать журнал",()->{getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("CheerControl",ScrollService.logText()));toast("Журнал скопирован");});button("Очистить журнал",()->{synchronized(ScrollService.log){ScrollService.log.clear();}ScrollService.eventCount=0;ScrollService.actionCount=0;ScrollService.unassignedInput=null;});log=text("",12);log.setTextIsSelectable(true);
        home=new DeviceHome(this);pages.addView(home);home.setHint(DEFAULT_HINT);home.setJournalOpen(b!=null && b.getBoolean("journal"));
        if(b!=null && b.getBoolean("settings"))openSettings();
    }
    private TextView group(String title){
        layout=settingsRoot;
        TextView heading=text(title,17);heading.setCompoundDrawablesRelativeWithIntrinsicBounds(0,0,R.drawable.group_down,0);
        heading.setGravity(Gravity.CENTER_VERTICAL);heading.setMinHeight(dp(55));
        heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        LinearLayout content=new LinearLayout(this);content.setOrientation(1);content.setPadding(dp(12),0,dp(12),dp(10));
        android.graphics.drawable.GradientDrawable surface=new android.graphics.drawable.GradientDrawable();
        surface.setCornerRadius(dp(15));surface.setColor(Color.WHITE);content.setBackground(surface);
        settingsRoot.addView(content);content.setVisibility(View.GONE);
        heading.setFocusable(true);heading.setOnClickListener(v->{boolean open=content.getVisibility()==View.VISIBLE;
            content.setVisibility(open?View.GONE:View.VISIBLE);heading.setCompoundDrawablesRelativeWithIntrinsicBounds(0,0,open?R.drawable.group_down:R.drawable.group_up,0);heading.setStateDescription(open?"Свёрнуто":"Раскрыто");
        });
        layout=content;return heading;
    }
    private void feedback(String msg){
        learnStatus.setText(msg);
        if(home!=null && home.getVisibility()==View.VISIBLE)home.setHint(msg);
    }
    private void cancelLearning(){
        if(waiting)learnStatus.setText("Обучение остановлено.");
        learningStroke.reset();waiting=false;pendingPart=null;ScrollService.learnUntil=0;ScrollService.learned="";
        if(home!=null)home.setHint(DEFAULT_HINT);
    }
    void openSettings(){cancelLearning();home.setVisibility(View.GONE);settings.setVisibility(View.VISIBLE);renderBindings();}
    void openSaved(){openSettings();if(savedGroup.getVisibility()!=View.VISIBLE)savedHeader.performClick();settings.post(()->settings.scrollTo(0,savedHeader.getTop()));}
    private void showHome(){cancelLearning();settings.setVisibility(View.GONE);home.setVisibility(View.VISIBLE);home.refresh();}
    @Override public void onBackPressed(){
        if(waiting){cancelLearning();return;}
        if(settings.getVisibility()==View.VISIBLE){showHome();return;}
        if(home.journalOpen()){home.setJournalOpen(false);return;}
        super.onBackPressed();
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putBoolean("journal",home.journalOpen());out.putBoolean("settings",settings.getVisibility()==View.VISIBLE);
    }
    void serviceDetails(){
        if(ScrollService.connected){openSettings();return;}
        new AlertDialog.Builder(this).setTitle("Включи службу CheerControl")
            .setMessage("Открой специальные возможности Android и включи CheerControl. Затем вернись и выбери кнопку на изображении пульта.")
            .setPositiveButton("Открыть настройки",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
            .setNegativeButton("Позже",null).show();
    }
    String profileName(){
        for(int i=0;i<PACKAGES.length;i++)if(PACKAGES[i].equals(profile))return PROFILE_LABELS[i];
        return profile;
    }
    void pickProfile(){
        cancelLearning();
        new AlertDialog.Builder(this).setTitle("Для какого приложения?").setItems(PROFILE_LABELS,(d,i)->{
            if(i<PACKAGES.length){setProfile(PACKAGES[i]);return;}
            EditText field=new EditText(this);field.setSingleLine();field.setHint("com.example.app");
            if(!Arrays.asList(PACKAGES).contains(profile))field.setText(profile);
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Пакет приложения").setView(field)
                    .setPositiveButton("Выбрать",null).setNegativeButton("Отмена",null).show();
            dialog.getButton(-1).setOnClickListener(v->{String pkg=field.getText().toString().trim();
                if(!pkg.matches("[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)+")){field.setError("Например, com.example.app");return;}
                setProfile(pkg);dialog.dismiss();});
        }).show();
    }
    private void setProfile(String pkg){
        profile=pkg;prefs.edit().putString("ui.profile",pkg).apply();profileButton.setText("Приложение · "+profileName()+"   ›");renderBindings();home.refresh();
    }
    void choosePart(String title,String[] ids){
        cancelLearning();
        String[] names=new String[ids.length];for(int i=0;i<ids.length;i++)names[i]=DeviceHome.name(ids[i]);
        new AlertDialog.Builder(this).setTitle(title).setItems(names,(d,i)->openPart(ids[i])).show();
    }
    private boolean mouseInactive(String sig){
        return Rules.inactiveMouse(sig,prefs.getBoolean("motion",false),prefs.getInt("source",0))
                && !(ScrollService.scopedMouseSignal(prefs,sig) && wheelCaptureOn());
    }
    boolean wheelCaptureOn(){return prefs.getBoolean("wheelCapture|"+profile,false);}
    void disableProfileWheel(){
        prefs.edit().remove("wheelCapture|"+profile).apply();home.refresh();
        home.setHint(Rules.inactiveMouse("M:up",prefs.getBoolean("motion",false),prefs.getInt("source",0))
                ?"Перехват колеса для "+profileName()+" выключен."
                :"Перехват для профиля выключен. Общий перехват мыши ещё включён в настройках.");
    }
    private String partAction(String sig){
        return ScrollService.resolveAction(prefs,profile,sig);
    }
    String assignmentLabel(String part){
        String sig=prefs.getString("part|"+part,null);
        if(sig==null)return null;
        String action=partAction(sig);
        if(Rules.PASS.equals(action))return "По умолчанию";
        return Rules.shortLabel(action)+(mouseInactive(sig)?" · неактивно":"");
    }
    ScrollService.UnassignedInput journalInput(){
        ScrollService.UnassignedInput drag=ScrollService.unassignedInput;
        return drag!=null && profile.equals(drag.profile()) && Rules.PASS.equals(partAction(drag.signal()))?drag:null;
    }
    void assignJournalInput(){
        ScrollService.UnassignedInput drag=journalInput();
        if(drag==null)return;
        cancelLearning();
        partActions(drag.part(),drag.signal(),drag.descriptor(),"Сигнал из журнала: "+drag.signal());
    }
    void openPart(String part){
        cancelLearning();String sig=prefs.getString("part|"+part,null);
        if(wheelPart(part) && Rules.PRIMARY.equals(sig) && !prefs.getBoolean("wheelRelease|"+part,false)){
            learnPart(part);return;
        }
        if(sig!=null){partActions(part,sig,"","");return;}
        if(wheelPart(part) && offerDeviceWheel(part))return;
        learnPart(part);
    }
    private static boolean wheelPart(String part){
        return "wheel_up".equals(part) || "wheel_down".equals(part);
    }
    private record WheelChoice(InputDevice device,boolean rotary,String signal) {
        String label(){return device.getName()+(rotary?" · регулятор":" · колесо мыши");}
    }
    private boolean offerDeviceWheel(String part){
        String other=part.equals("wheel_down")?"wheel_up":"wheel_down";
        String paired=prefs.getString("part|"+other,null);
        if(paired!=null && (paired.startsWith("M:drag:") || Rules.PRIMARY.equals(paired)))return false;
        String pairedDevice=prefs.getString("partDevice|"+other,null);
        ArrayList<WheelChoice> choices=new ArrayList<>();
        for(int id:InputDevice.getDeviceIds()){
            InputDevice device=InputDevice.getDevice(id);
            if(device==null || device.isVirtual() || !device.isExternal())continue;
            String descriptor=device.getDescriptor();
            String sibling=descriptor.equals(pairedDevice)?paired:null;
            for(boolean rotary:new boolean[]{false,true}){
                int source=rotary?InputDevice.SOURCE_ROTARY_ENCODER:InputDevice.SOURCE_MOUSE;
                String prefix=rotary?"R:":"M:";
                boolean knownPair=(prefix+"up").equals(sibling)||(prefix+"down").equals(sibling);
                int axis=rotary?MotionEvent.AXIS_SCROLL:MotionEvent.AXIS_VSCROLL;
                if(device.getMotionRange(axis,source)==null && !(knownPair && device.supportsSource(source)))continue;
                choices.add(new WheelChoice(device,rotary,Rules.verticalWheel(part,rotary,sibling)));
            }
        }
        if(choices.isEmpty())return false;
        if(choices.size()==1){configureWheel(part,choices.get(0));return true;}
        String[] names=new String[choices.size()+1];
        for(int i=0;i<choices.size();i++)names[i]=choices.get(i).label();
        names[choices.size()]="Распознать по щелчку";
        new AlertDialog.Builder(this).setTitle("Колесо какого устройства?").setItems(names,(d,i)->{
            if(i==choices.size())learnPart(part);else configureWheel(part,choices.get(i));
        }).setNegativeButton("Отмена",null).show();
        return true;
    }
    private void configureWheel(String part,WheelChoice choice){
        partActions(part,choice.signal,choice.device.getDescriptor(),"Android видит колесо: "+choice.label()+". Выбери действие.");
    }
    private String externalInputs(){
        ArrayList<String> devices=new ArrayList<>();
        for(int id:InputDevice.getDeviceIds()){
            InputDevice d=InputDevice.getDevice(id);
            if(d!=null && !d.isVirtual() && d.isExternal())devices.add(d.getName()+" 0x"+Integer.toHexString(d.getSources()));
        }
        return devices.isEmpty()?"внешних устройств нет":"устройства: "+String.join(", ",devices);
    }
    private void learnPart(String part){
        pendingPart=part;home.setJournalOpen(false);home.post(()->home.smoothScrollTo(0,0));startLearning(null);
    }
    private void partActions(String part,String sig,String device,String evidence){
        String title=DeviceHome.name(part);
        String other=null;
        for(Map.Entry<String,?> entry:prefs.getAll().entrySet()){
            if(entry.getKey().startsWith("part|") && sig.equals(entry.getValue()) && !entry.getKey().equals("part|"+part)){
                other=DeviceHome.name(entry.getKey().substring(5));break;
            }
        }
        boolean wheelMouse=wheelPart(part) && (Rules.PRIMARY.equals(sig)||sig.startsWith("M:drag:")||Rules.mouseWheel(sig));
        boolean offerWheel=mouseInactive(sig) && wheelMouse;
        String captureProfile=Rules.GLOBAL.equals(profile)?"Instagram":profileName();
        String info=profileName();
        if(wheelMouse && Rules.PRIMARY.equals(sig))info+=" · Обычный клик без заметного движения. По такому клику нельзя различить вверх и вниз.";
        if(wheelMouse && sig.startsWith("M:drag:"))info+=" · Движение мыши";
        if(offerWheel)info+="\nДля этого действия нужен перехват мыши в "+captureProfile+".";
        else if(mouseInactive(sig))info+=" · Перехват мыши выключен. Назначение будет неактивно.";
        if(other!=null)info+="\nОдин сигнал с элементом «"+other+"». Действие будет общим.";
        if(!evidence.isEmpty())info+="\n"+evidence;
        if(!ScrollService.connected)info+="\nЧтобы назначение работало, включи службу CheerControl.";
        boolean enable=!prefs.getBoolean("enabled",false)&&!mouseInactive(sig);
        String saveLabel=offerWheel?"Включить колесо":mouseInactive(sig)?"Сохранить неактивным":enable?"Сохранить и включить":"Сохранить";
        String initial=partAction(sig);
        if(Rules.PASS.equals(initial) && !prefs.contains(Rules.key(profile,sig)) && !prefs.contains(Rules.key(Rules.GLOBAL,sig))){
            if(part.equals("wheel_up"))initial="up";
            if(part.equals("wheel_down"))initial="down";
            String old=prefs.getString("part|"+part,null);
            if(wheelPart(part) && Rules.PRIMARY.equals(old) && !old.equals(sig) &&
                    (prefs.contains(Rules.key(profile,old))||prefs.contains(Rules.key(Rules.GLOBAL,old))))initial=partAction(old);
        }
        new ActionSheet(this,title,info,initial,saveLabel,chosen->{
            if(offerWheel && Rules.takes(chosen)){
                new AlertDialog.Builder(this).setTitle("Включить колесо для "+captureProfile+"?")
                    .setMessage("Android будет перехватывать события мыши в этом приложении. Если касания пальцем пропадут, вернись в CheerControl и нажми «Выключить перехват колеса».")
                    .setPositiveButton("Включить для "+captureProfile,(d,w)->{
                        if(Rules.GLOBAL.equals(profile))setProfile(ScrollService.INSTA);
                        savePart(part,sig,device,chosen,true);
                    })
                    .setNeutralButton("Сохранить неактивным",(d,w)->savePart(part,sig,device,chosen,false))
                    .setNegativeButton("Отмена",null).show();
            }else savePart(part,sig,device,chosen,false);
        },device.isEmpty()||wheelPart(part)?()->learnPart(part):null).show();
    }
    private void savePart(String part,String sig,String device,String chosen,boolean enableWheel){
        String key=Rules.key(profile,sig);
        SharedPreferences.Editor ed=prefs.edit().putString("part|"+part,sig).putString(key,chosen);
        if(!prefs.contains("name|"+key))ed.putString("name|"+key,DeviceHome.name(part));
        if(!device.isEmpty())ed.putBoolean("device|"+device,true).putString("partDevice|"+part,device);
        if(wheelPart(part) && !device.isEmpty())ed.putBoolean("wheelRelease|"+part,Rules.PRIMARY.equals(sig));
        if(enableWheel)ed.putBoolean("wheelCapture|"+profile,true);
        ScrollService.UnassignedInput missed=ScrollService.unassignedInput;
        if(missed!=null && missed.profile().equals(profile) && missed.signal().equals(sig))ScrollService.unassignedInput=null;
        if(Rules.takes(chosen) && (enableWheel || !mouseInactive(sig)))ed.putBoolean("enabled",true);
        ed.apply();enableSwitch.setChecked(prefs.getBoolean("enabled",false));
        learnStatus.setText(DeviceHome.name(part)+" → "+Rules.label(chosen));
        home.refresh();home.setHint(DEFAULT_HINT);renderBindings();
    }
    private void startLearning(String action){
        if(!ScrollService.connected){pendingPart=null;serviceDetails();return;}
        learningStroke.reset();proposedAction=action;wheelObservation="окно обучения не получило события прокрутки";
        ScrollService.learned="";
        ScrollService.learnedDevice="";
        ScrollService.learnUntil=SystemClock.uptimeMillis()+12000;
        waiting=true;
        feedback(pendingPart==null?"Нажми кнопку на пульте или поверни колесо (12 секунд).":
            "Сейчас на самом CheerPlay: "+DeviceHome.name(pendingPart)+". Жду сигнал 12 секунд…");
    }

    private boolean learnLocalMotion(MotionEvent event){
        if(!waiting || ScrollService.learnUntil<=SystemClock.uptimeMillis())return false;
        InputDevice device=event.getDevice();
        int type=event.getActionMasked();
        if(wheelPart(pendingPart) && (type==MotionEvent.ACTION_SCROLL ||
                (device!=null && device.isExternal() && (type==MotionEvent.ACTION_DOWN || type==MotionEvent.ACTION_UP)))){
            wheelObservation=MotionEvent.actionToString(type)+" · "+(device==null?"без устройства":device.getName())
                    +" · source=0x"+Integer.toHexString(event.getSource())+" · V="+event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                    +" · R="+event.getAxisValue(MotionEvent.AXIS_SCROLL)+" · H="+event.getAxisValue(MotionEvent.AXIS_HSCROLL);
        }
        if(device==null || device.isVirtual() || !device.isExternal())return false;
        boolean rotary=event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER);
        boolean mouse=event.isFromSource(InputDevice.SOURCE_MOUSE);
        int action=event.getActionMasked();
        String signal="";
        if((rotary || mouse) && action==MotionEvent.ACTION_SCROLL){
            signal=Rules.wheel(event.getAxisValue(MotionEvent.AXIS_VSCROLL),
                    event.getAxisValue(MotionEvent.AXIS_SCROLL),event.getAxisValue(MotionEvent.AXIS_HSCROLL),rotary);
        }else if(mouse && wheelPart(pendingPart)){
            boolean tracking=learningStroke.tracking(event.getDeviceId());
            MouseStroke.Result result=learningStroke.read(event,ViewConfiguration.get(this).getScaledTouchSlop());
            if(result!=null){
                signal=result.signal();
                ScrollService.record(DeviceHome.name(pendingPart)+" · начало ("+Math.round(result.x())+", "+Math.round(result.y())+") px · до отпускания Δx="+Math.round(result.dx())+" px, Δy="+Math.round(result.dy())+" px");
            }
            else if(tracking || learningStroke.tracking(event.getDeviceId())){
                wheelObservation="основная кнопка мыши · "+device.getName()+" · "+MotionEvent.actionToString(action);
                return true;
            }else if(action==MotionEvent.ACTION_BUTTON_PRESS && event.getActionButton()!=0){
                signal="M:button:"+event.getActionButton();
            }
        }else if(mouse && (action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_BUTTON_PRESS)){
            int button=action==MotionEvent.ACTION_BUTTON_PRESS?event.getActionButton():Integer.lowestOneBit(event.getButtonState());
            signal="M:button:"+(button==0?MotionEvent.BUTTON_PRIMARY:button);
        }else if(action==MotionEvent.ACTION_DOWN && event.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)){
            waiting=false;
            ScrollService.learnUntil=0;
            pendingPart=null;feedback("Пульт передал готовое касание экрана. Эту команду CheerControl не переназначает. Попробуй кнопку громкости на пульте.");
            ScrollService.record("Обучение: "+device.getName()+" → касание экрана · source=0x"+Integer.toHexString(event.getSource()));
            if(home.getVisibility()==View.VISIBLE)home.setJournalOpen(true);
            return true;
        }
        if(signal.isEmpty())return false;
        ScrollService.learn(device,signal);
        return true;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(waiting && wheelPart(pendingPart) && event.getAction()==KeyEvent.ACTION_DOWN && event.getRepeatCount()==0){
            InputDevice device=event.getDevice();
            if(device!=null && device.isExternal() && !device.isVirtual()){
                wheelObservation="окно получило клавишу от "+device.getName()+" · "+Rules.keySignal(event.getKeyCode(),event.getScanCode());
            }
        }
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event){
        return learnLocalMotion(event) || super.dispatchGenericMotionEvent(event);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        return learnLocalMotion(event) || super.dispatchTouchEvent(event);
    }
    private void chooseDevices(){ArrayList<InputDevice> ds=new ArrayList<>();for(int id:InputDevice.getDeviceIds()){InputDevice d=InputDevice.getDevice(id);if(d!=null&&!d.isVirtual()&&d.isExternal())ds.add(d);}if(ds.isEmpty()){toast("Внешних устройств нет. Подключи CheerPlay по Bluetooth.");return;}String[] labels=new String[ds.size()];boolean[] checked=new boolean[ds.size()];for(int i=0;i<ds.size();i++){InputDevice d=ds.get(i);labels[i]=d.getName()+" · "+Integer.toHexString(d.getSources())+" · "+d.getDescriptor().substring(0,Math.min(8,d.getDescriptor().length()));checked[i]=prefs.getBoolean("device|"+d.getDescriptor(),false);}new AlertDialog.Builder(this).setTitle("HID-интерфейсы").setMultiChoiceItems(labels,checked,(d,w,c)->checked[w]=c).setPositiveButton("Сохранить",(d,w)->{SharedPreferences.Editor ed=prefs.edit();for(int i=0;i<ds.size();i++)ed.putBoolean("device|"+ds.get(i).getDescriptor(),checked[i]);ed.apply();}).setNegativeButton("Отмена",null).show();}
    private void showAssignment(String sig,String dev,String proposed){learnStatus.setText("Обнаружено: "+sig);String p=profile;LinearLayout form=new LinearLayout(this);form.setOrientation(1);form.setPadding(dp(20),0,dp(20),0);EditText label=new EditText(this);label.setSingleLine();label.setHint("Название: например, кнопка камеры");label.setText(prefs.getString("name|"+Rules.key(p,sig),sig));form.addView(label);Spinner a=new Spinner(this);ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,Rules.LABELS);a.setAdapter(ad);String prev=proposed==null?prefs.getString(Rules.key(p,sig),Rules.PASS):proposed;for(int i=0;i<Rules.ACTIONS.length;i++)if(prev.equals(Rules.ACTIONS[i]))a.setSelection(i);form.addView(a);boolean inactiveMouse=mouseInactive(sig) && !dev.isEmpty();
        if(inactiveMouse){
            TextView note=new TextView(this);
            note.setText("Пульт передал событие мыши. При текущих настройках этот сигнал не вызовет свайп. Оставь перехват выключенным и попробуй другую кнопку пульта.");
            form.addView(note);
        }
        new AlertDialog.Builder(this).setTitle("Назначить действие · "+sig).setView(form).setPositiveButton(inactiveMouse?"Сохранить неактивным":dev.isEmpty()?"Сохранить":"Сохранить и включить",(d,w)->{SharedPreferences.Editor ed=prefs.edit().putString(Rules.key(p,sig),Rules.ACTIONS[a.getSelectedItemPosition()]).putString("name|"+Rules.key(p,sig),label.getText().toString());if(!dev.isEmpty())ed.putBoolean("device|"+dev,true);
            boolean activate=!dev.isEmpty()&&!inactiveMouse&&Rules.takes(Rules.ACTIONS[a.getSelectedItemPosition()]);
            if(activate)ed.putBoolean("enabled",true);
            ed.apply();
            if(activate)enableSwitch.setChecked(true);
            learnStatus.setText(inactiveMouse?"Назначение сохранено. Перехват мыши выключен для этой команды.":"Сохранено для "+p+" · "+Rules.label(Rules.ACTIONS[a.getSelectedItemPosition()]));
            renderBindings();if(home!=null)home.refresh();}).setNegativeButton("Отмена",null).show();}
    private void renderBindings(){if(bindings==null)return;bindings.removeAllViews();TreeSet<String> keys=new TreeSet<>();for(String k:prefs.getAll().keySet())if(k.startsWith("map|"+profile+"|"))keys.add(k);if(keys.isEmpty()){TextView empty=new TextView(this);empty.setText("Нет назначений. Глобальные правила действуют, если не переопределены.");bindings.addView(empty);}for(String k:keys){String sig=Rules.signal(k);Button b=new Button(this);b.setAllCaps(false);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setPadding(dp(10),dp(8),dp(10),dp(8));
        b.setMinHeight(dp(52));b.setStateListAnimator(null);
        android.util.TypedValue ripple=new android.util.TypedValue();getTheme().resolveAttribute(android.R.attr.selectableItemBackground,ripple,true);b.setBackgroundResource(ripple.resourceId);
        b.setText(prefs.getString("name|"+k,sig)+"\n"+Rules.shortLabel(prefs.getString(k,Rules.PASS)));bindings.addView(b);b.setOnClickListener(v->showAssignment(sig,"",null));b.setOnLongClickListener(v->{new AlertDialog.Builder(this).setMessage("Удалить это назначение?").setPositiveButton("Удалить",(d,w)->{prefs.edit().remove(k).remove("name|"+k).apply();renderBindings();}).setNegativeButton("Отмена",null).show();return true;});}}
    @Override protected void onResume(){super.onResume();enableSwitch.setChecked(prefs.getBoolean("enabled",false));home.refresh();h.removeCallbacks(tick);h.post(tick);}@Override protected void onPause(){h.removeCallbacks(tick);
        if(waiting && wheelPart(pendingPart)){
            ScrollService.record("Обучение прервано: окно CheerControl закрылось · "+wheelObservation+" · "+externalInputs());
            home.setJournalOpen(true);
        }
        cancelLearning();super.onPause();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}private TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(DeviceHome.INK);t.setPadding(0,dp(7),0,dp(7));layout.addView(t);return t;}private Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setMinHeight(dp(48));b.setTextColor(DeviceHome.ORANGE);b.setBackgroundColor(Color.TRANSPARENT);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setOnClickListener(v->r.run());layout.addView(b);return b;}private Spinner spinner(String[] a){Spinner s=new Spinner(this);s.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,a));layout.addView(s);return s;}private Switch toggle(String s,String k,boolean def){Switch sw=new Switch(this);sw.setText(s);sw.setChecked(prefs.getBoolean(k,def));sw.setPadding(0,dp(10),0,dp(10));sw.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean(k,b).apply());layout.addView(sw);return sw;}private void slider(String label,String k,int min,int max,int def){int val=prefs.getInt(k,def);TextView t=text(label+": "+val,15);SeekBar s=new SeekBar(this);s.setMax(max-min);s.setProgress(val-min);layout.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){t.setText(label+": "+(p+min));if(u)prefs.edit().putInt(k,p+min).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});}
}
