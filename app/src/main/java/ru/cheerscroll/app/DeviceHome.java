package ru.cheerscroll.app;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

final class DeviceHome extends ScrollView {
    static final int PAPER=0xFFF5F5F7, INK=0xFF202124, MUTED=0xFF62636A, ORANGE=0xFFA84212;
    private static final String[] IDS={"wheel_up","wheel_down","shutter","return","pad","minus","plus"};
    static String name(String id){
        return switch(id){
            case "shutter"->"Верхняя кнопка";case "wheel_up"->"Колесо вверх";case "wheel_down"->"Колесо вниз";
            case "return"->"Return / Home";case "pad"->"Нажатие на тачпад";case "minus"->"Громкость −";
            case "plus"->"Громкость +";
            default->"Другая кнопка";
        };
    }
    private final MainActivity activity;
    private final LinearLayout column, devicePage, journal, entriesBox, list;
    private final TextView state,hint,profile,stopWheel,assignInput;
    private String lastEntries;
    private int deviceScroll;
    DeviceHome(MainActivity a){
        super(a);activity=a;
        setFillViewport(true);setVerticalScrollBarEnabled(false);setBackgroundColor(PAPER);
        LinearLayout outer=vertical();outer.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);addView(outer);
        column=vertical();column.setPadding(dp(16),dp(10),dp(16),dp(24));
        outer.addView(column,new LinearLayout.LayoutParams(-1,-2));

        boolean wrapControls=getResources().getConfiguration().screenWidthDp/getResources().getConfiguration().fontScale<300;
        devicePage=vertical();column.addView(devicePage);
        LinearLayout nav=line();devicePage.addView(nav);
        LinearLayout brand=vertical();grow(nav,brand);
        TextView maker=label("cheerdots",15,ORANGE,true);maker.setLetterSpacing(-.035f);brand.addView(maker);
        TextView title=label("CheerPlay",36,INK,true);title.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        title.setLetterSpacing(-.035f);if(!wrapControls)brand.addView(title);
        TextView journalButton=label("Журнал",15,INK,true);
        journalButton.setGravity(Gravity.CENTER);journalButton.setPadding(dp(12),0,dp(12),0);journalButton.setMinHeight(dp(48));
        journalButton.setBackground(tap(Color.TRANSPARENT,18));journalButton.setFocusable(true);
        journalButton.setOnClickListener(v->setJournalOpen(true));nav.addView(journalButton);
        ImageButton gear=new ImageButton(a);gear.setImageResource(R.drawable.settings_icon);
        gear.setScaleType(ImageView.ScaleType.CENTER);gear.setContentDescription("Настройки");gear.setBackground(tap(Color.WHITE,24));
        gear.setOnClickListener(v->a.openSettings());nav.addView(gear,dp(48),dp(48));
        if(wrapControls)devicePage.addView(title);

        hint=label("",15,MUTED,false);space(devicePage,hint,8);
        LinearLayout card=panel();space(devicePage,card,12);
        RemoteMap map=new RemoteMap(a,this::selectPart);
        int height=getResources().getConfiguration().screenHeightDp<690?204:242;
        card.addView(map,-1,dp(height));
        LinearLayout footer=line();if(wrapControls){footer.setOrientation(LinearLayout.VERTICAL);footer.setGravity(Gravity.START);}
        footer.setPadding(dp(12),0,dp(6),0);card.addView(footer);
        state=label("",14,MUTED,true);state.setGravity(Gravity.CENTER_VERTICAL);state.setMinHeight(dp(48));
        state.setContentDescription("Состояние службы");state.setFocusable(true);
        state.setOnClickListener(v->a.serviceDetails());if(wrapControls)footer.addView(state,-1,-2);else grow(footer,state);
        stopWheel=label("Выключить перехват",14,ORANGE,true);stopWheel.setContentDescription("Выключить перехват колеса");
        stopWheel.setPadding(wrapControls?0:dp(6),0,dp(6),0);stopWheel.setMinHeight(dp(48));stopWheel.setGravity(Gravity.CENTER);
        stopWheel.setBackground(tap(Color.TRANSPARENT,10));stopWheel.setOnClickListener(v->a.disableProfileWheel());footer.addView(stopWheel);

        LinearLayout section=line();space(devicePage,section,14);
        TextView sectionTitle=label("Назначения",23,INK,true);
        if(wrapControls){section.setOrientation(LinearLayout.VERTICAL);section.setGravity(Gravity.START);section.addView(sectionTitle);}
        else grow(section,sectionTitle);
        profile=label("",14,INK,true);profile.setGravity(Gravity.CENTER);
        profile.setSingleLine(true);profile.setEllipsize(android.text.TextUtils.TruncateAt.END);
        profile.setCompoundDrawablesRelativeWithIntrinsicBounds(0,0,R.drawable.group_down,0);profile.setCompoundDrawablePadding(dp(5));
        profile.setMinHeight(dp(48));profile.setPadding(dp(12),0,dp(10),0);profile.setMaxWidth(dp(156));
        profile.setBackground(tap(Color.WHITE,18));profile.setOnClickListener(v->a.pickProfile());if(wrapControls)space(section,profile,5);else section.addView(profile);
        list=panel();space(devicePage,list,6);
        TextView other=label("Другие назначения    ›",15,MUTED,true);other.setMinHeight(dp(48));other.setGravity(Gravity.CENTER);
        other.setBackground(tap(Color.TRANSPARENT,12));other.setOnClickListener(v->a.openSaved());devicePage.addView(other);

        journal=vertical();column.addView(journal);
        TextView back=label("‹   К пульту",16,ORANGE,true);back.setGravity(Gravity.CENTER_VERTICAL);back.setMinHeight(dp(48));
        back.setOnClickListener(v->setJournalOpen(false));journal.addView(back);
        TextView journalTitle=label("Журнал событий",30,INK,true);journalTitle.setLetterSpacing(-.035f);space(journal,journalTitle,5);
        assignInput=label("",15,ORANGE,true);assignInput.setMinHeight(dp(48));assignInput.setGravity(Gravity.CENTER);
        assignInput.setBackground(tap(Color.WHITE,14));assignInput.setFocusable(true);
        assignInput.setOnClickListener(v->activity.assignJournalInput());space(journal,assignInput,10);
        entriesBox=panel();space(journal,entriesBox,12);journal.setVisibility(GONE);
        refresh();
    }
    private LinearLayout panel(){
        LinearLayout v=vertical();v.setBackground(shape(Color.WHITE,18));v.setClipToOutline(true);return v;
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        column.getLayoutParams().width=Math.min(MeasureSpec.getSize(widthSpec),dp(600));
        super.onMeasure(widthSpec,heightSpec);
    }
    private void selectPart(RemoteMap.Part p){
        if(p==RemoteMap.Part.WHEEL){activity.choosePart("Колесо",new String[]{"wheel_up","wheel_down"});return;}
        activity.openPart(switch(p){
            case SHUTTER->"shutter";case BACK->"return";case PAD->"pad";case MINUS->"minus";case PLUS->"plus";
            default->throw new IllegalArgumentException();});
    }
    void updateState(String text,boolean ready){
        if(!text.contentEquals(state.getText())){
            state.setText(text);state.setContentDescription(text+". Открыть настройки");
            state.setTextColor(ready?0xFF28644A:ORANGE);
        }
    }
    boolean journalOpen(){return journal.getVisibility()==VISIBLE;}
    void setJournalOpen(boolean open){
        if(!open && !journalOpen())return;
        if(open && !journalOpen())deviceScroll=getScrollY();
        journal.setVisibility(open?VISIBLE:GONE);devicePage.setVisibility(open?GONE:VISIBLE);
        if(open)updateJournal(ScrollService.logText());
        post(()->scrollTo(0,open?0:deviceScroll));
    }
    void updateJournal(String entries){
        if(!journalOpen())return;
        ScrollService.UnassignedInput drag=activity.journalInput();
        assignInput.setVisibility(drag==null?GONE:VISIBLE);
        if(drag!=null){
            String button=switch(drag.part()){
                case "minus" -> "Назначить клавишу «Громкость −»";
                case "plus" -> "Назначить клавишу «Громкость +»";
                case "wheel_down" -> "Назначить движение вниз";
                default -> "Назначить движение вверх";
            };
            if(!button.contentEquals(assignInput.getText()))assignInput.setText(button);
        }
        if(entries.equals(lastEntries))return;
        lastEntries=entries;entriesBox.removeAllViews();
        if(entries.isEmpty()){
            TextView empty=label("Пока нет событий. Нажми кнопку пульта во время обучения.",15,MUTED,false);
            empty.setPadding(dp(16),dp(16),dp(16),dp(16));entriesBox.addView(empty);return;
        }
        for(JournalRows.Row entry:JournalRows.group(entries)){
            if(entriesBox.getChildCount()>0)divider(entriesBox,16);
            LinearLayout row=line();row.setPadding(dp(16),dp(12),dp(16),dp(12));entriesBox.addView(row);
            TextView message=label(entry.text(),15,INK,false);message.setTextIsSelectable(true);grow(row,message);
            if(entry.count()>1){
                TextView count=label("×"+entry.count(),14,MUTED,true);count.setPadding(dp(10),0,0,0);
                count.setPadding(dp(7),dp(3),dp(7),dp(3));count.setBackground(shape(PAPER,8));
                count.setContentDescription("Повторений: "+entry.count());LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-2,-2);cp.leftMargin=dp(8);row.addView(count,cp);
            }
        }
    }
    private void divider(LinearLayout parent,int inset){
        View line=new View(activity);line.setBackgroundColor(0xFFE6E6E9);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.leftMargin=dp(inset);parent.addView(line,lp);
    }
    void setHint(String text){hint.setText(text);}
    void refresh(){
        stopWheel.setVisibility(activity.wheelCaptureOn()?VISIBLE:GONE);
        profile.setText(activity.profileName());profile.setContentDescription("Профиль: "+activity.profileName()+". Изменить");
        list.removeAllViews();
        for(String id:IDS){
            if(list.getChildCount()!=0)divider(list,50);
            LinearLayout row=line();row.setPadding(dp(12),dp(8),dp(12),dp(8));
            row.setMinimumHeight(dp(52));row.setBackground(tap(Color.WHITE,0));
            int glyph=switch(id){
                case "wheel_up"->R.drawable.part_up;case "wheel_down"->R.drawable.part_down;
                case "minus"->R.drawable.part_minus;case "plus"->R.drawable.part_plus;
                case "return"->R.drawable.part_return;case "pad"->R.drawable.part_pad;default->R.drawable.part_shutter;
            };
            ImageView icon=new ImageView(activity);icon.setImageResource(glyph);icon.setScaleType(ImageView.ScaleType.CENTER);
            icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(icon,dp(26),dp(32));
            String value=activity.assignmentLabel(id);
            LinearLayout pair=new LinearLayout(activity);
            boolean stacked=getResources().getConfiguration().fontScale>1.15f || getResources().getConfiguration().screenWidthDp<350;
            pair.setOrientation(stacked?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);pair.setGravity(Gravity.CENTER_VERTICAL);
            pair.setPadding(dp(10),0,dp(6),0);grow(row,pair);
            TextView key=label(name(id),16,INK,true);
            if(stacked)pair.addView(key);else grow(pair,key);
            if(value!=null){
                TextView current=label(value,14,MUTED,false);
                if(!stacked){current.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);current.setMaxWidth(dp(144));}
                pair.addView(current);
            }
            row.addView(label(value==null?"+":"›",20,value==null?ORANGE:MUTED,false));
            row.setContentDescription(name(id)+". "+(value==null?"Назначить действие":value));row.setFocusable(true);
            row.setOnClickListener(v->activity.openPart(id));list.addView(row);
        }
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private LinearLayout vertical(){LinearLayout v=new LinearLayout(activity);v.setOrientation(1);return v;}
    private LinearLayout line(){LinearLayout v=new LinearLayout(activity);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private void grow(LinearLayout parent,View child){parent.addView(child,new LinearLayout.LayoutParams(0,-2,1));}
    private void space(LinearLayout parent,View child,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(margin);parent.addView(child,p);}
    private TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(activity);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));return t;
    }
    private GradientDrawable shape(int color,int radius){GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(dp(radius));return b;}
    private RippleDrawable tap(int color,int radius){return new RippleDrawable(ColorStateList.valueOf(0x1C86532F),shape(color,radius),shape(Color.WHITE,radius));}
}
