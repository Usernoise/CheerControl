package ru.cheerscroll.app;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;

final class ActionSheet {
    private final Activity host;
    private final Dialog dialog;
    private String selected;
    private CheckedTextView checkedRow;
    private static final String[] ORDER={"up","down","left","right","tap","doubletap","hold","cursorclick",
        "back","home","recents","notifications","quicksettings","volumeup","volumedown","mute","playpause","next","previous","screenshot","lock",Rules.PASS,Rules.NONE};

    ActionSheet(Activity host,String title,String detail,String current,String saveLabel,Consumer<String> save,Runnable relearn){
        this.host=host;selected=current;dialog=new Dialog(host);
        WindowMetrics metrics=host.getWindowManager().getCurrentWindowMetrics();android.graphics.Insets insets=metrics.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
        int usable=metrics.getBounds().height()-insets.top-insets.bottom;
        boolean shortWindow=usable<dp(480)*host.getResources().getConfiguration().fontScale;
        LinearLayout body=new LinearLayout(host);body.setOrientation(1);body.setPadding(dp(16),dp(12),dp(16),dp(16));
        GradientDrawable surface=fill(DeviceHome.PAPER,0);float r=dp(24);
        surface.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});body.setBackground(surface);
        LinearLayout heading=new LinearLayout(host);heading.setGravity(Gravity.CENTER_VERTICAL);body.addView(heading);
        heading.addView(text(title,25,DeviceHome.INK,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView close=text("×",26,DeviceHome.MUTED,false);close.setGravity(Gravity.CENTER);close.setContentDescription("Закрыть");close.setOnClickListener(v->dialog.dismiss());heading.addView(close,dp(48),dp(48));
        TextView note=text(detail,14,DeviceHome.MUTED,false);note.setPadding(0,0,0,dp(12));if(!shortWindow)body.addView(note);
        ScrollView scroll=new ScrollView(host);scroll.setVerticalScrollBarEnabled(true);
        LinearLayout groups=new LinearLayout(host);groups.setOrientation(1);scroll.addView(groups);if(shortWindow)groups.addView(note);
        LinearLayout group=null;
        for(String action:ORDER){
            String section=switch(action){
                case "up"->"Жесты";case "back"->"Навигация";case "volumeup"->"Звук и медиа";
                case "screenshot"->"Система";case Rules.PASS->"Обработка сигнала";default->null;
            };
            if(section!=null){
                TextView caption=text(section,14,DeviceHome.MUTED,true);caption.setPadding(dp(6),dp(10),0,dp(6));
                caption.setAccessibilityHeading(true);groups.addView(caption);
                group=new LinearLayout(host);group.setOrientation(1);group.setBackground(fill(Color.WHITE,14));
                group.setClipToOutline(true);groups.addView(group);
            }
            if(group.getChildCount()>0){
                View rule=new View(host);rule.setBackgroundColor(0xFFE6E6E9);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,1);lp.leftMargin=dp(15);group.addView(rule,lp);
            }
            CheckedTextView row=new CheckedTextView(host);row.setText(Rules.shortLabel(action));row.setTextSize(16);
            row.setMinHeight(dp(48));row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(15),dp(6),dp(15),dp(6));
            row.setFocusable(true);row.setOnClickListener(v->{
                if(checkedRow!=null)mark(checkedRow,false);
                selected=action;checkedRow=row;mark(row,true);
            });
            boolean currentRow=action.equals(selected);mark(row,currentRow);if(currentRow)checkedRow=row;
            group.addView(row,-1,-2);
        }
        body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(checkedRow!=null && !Rules.PASS.equals(current))scroll.post(()->{
            android.graphics.Rect bounds=new android.graphics.Rect();checkedRow.getDrawingRect(bounds);
            scroll.offsetDescendantRectToMyCoords(checkedRow,bounds);
            View selectedGroup=(View)checkedRow.getParent();
            View caption=groups.getChildAt(groups.indexOfChild(selectedGroup)-1);
            int top=caption.getMeasuredHeight()+selectedGroup.getMeasuredHeight()<=scroll.getHeight()?caption.getTop():bounds.top-scroll.getHeight()/3;
            scroll.scrollTo(0,Math.max(0,top));
        });
        if(relearn!=null){
            TextView train=text("Распознать кнопку заново",14,DeviceHome.ORANGE,true);train.setGravity(Gravity.CENTER);train.setMinHeight(dp(48));
            train.setOnClickListener(v->{dialog.dismiss();relearn.run();});if(shortWindow)groups.addView(train,1);else body.addView(train);
        }
        TextView done=text(saveLabel,16,Color.WHITE,true);done.setGravity(Gravity.CENTER);done.setMinHeight(dp(50));
        done.setBackground(new RippleDrawable(ColorStateList.valueOf(0x447F7B75),fill(DeviceHome.INK,15),null));
        done.setOnClickListener(v->{dialog.dismiss();save.accept(selected);});
        LinearLayout.LayoutParams buttonBox=new LinearLayout.LayoutParams(-1,-2);buttonBox.topMargin=dp(8);body.addView(done,buttonBox);
        dialog.setContentView(body);Window w=dialog.getWindow();w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setGravity(Gravity.BOTTOM);
        w.setNavigationBarColor(DeviceHome.PAPER);w.getDecorView().getWindowInsetsController().setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        w.setLayout(Math.min(metrics.getBounds().width()-insets.left-insets.right,dp(560)),Math.min(dp(610),(int)(usable*.93)));
    }
    private void mark(CheckedTextView row,boolean checked){
        row.setChecked(checked);row.setCheckMarkDrawable(checked?R.drawable.selected_check:0);
        row.setTextColor(checked?DeviceHome.ORANGE:DeviceHome.INK);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x1C86532F),
                new ColorDrawable(checked?0xFFFBF1EA:Color.WHITE),null));
    }
    void show(){dialog.show();}
    private int dp(float v){return Math.round(v*host.getResources().getDisplayMetrics().density);}
    private GradientDrawable fill(int color,int radius){GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;}
    private TextView text(String s,int size,int color,boolean bold){
        TextView t=new TextView(host);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));return t;
    }
}
