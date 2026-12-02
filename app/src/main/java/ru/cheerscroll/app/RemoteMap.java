package ru.cheerscroll.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** The photo, labels and hit areas share the coordinates of the supplied product image. */
final class RemoteMap extends FrameLayout {
    enum Part {
        SHUTTER("Верхняя кнопка"), WHEEL("Колесо"), BACK("Return / Home"),
        PAD("Тачпад"), MINUS("Громкость −"), PLUS("Громкость +");
        final String label;
        Part(String label){this.label=label;}
    }
    interface Listener { void select(Part part); }
    private record Point(Part part, int x, int y, String caption, boolean left, float labelY) {}
    private static final Point[] POINTS={
        new Point(Part.WHEEL,1123,280,"Колесо",true,.15f),new Point(Part.SHUTTER,1317,250,"Кнопка",false,.12f),
        new Point(Part.BACK,1135,426,"Return",true,.37f),new Point(Part.PAD,1250,560,"Тачпад",false,.52f),
        new Point(Part.MINUS,1123,721,"Минус",true,.82f),new Point(Part.PLUS,1298,721,"Плюс",false,.82f)
    };
    private final Bitmap photo;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    RemoteMap(Context c, Listener listener){
        super(c);
        photo=BitmapFactory.decodeResource(getResources(),R.drawable.cheerplay);
        setWillNotDraw(false);
        for(Point p:POINTS){
            View button=new View(getContext());
            button.setFocusable(true);button.setContentDescription(p.part.label);
            button.setOnClickListener(v->listener.select(p.part));
            button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33F6762A),null,null));
            addView(button);
        }
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private float scale(){return Math.min((getHeight()-dp(18))/570f,getWidth()/725f);}
    private float x(int sourceX){return getWidth()*.5f+(sourceX-1205)*scale();}
    private float y(int sourceY){return getHeight()*.5f+(sourceY-516)*scale();}
    private float labelX(Point p){return p.left?dp(12):getWidth()-dp(12);}
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int i=0;
        for(Point p:POINTS){
            float cx=x(p.x),cy=y(p.y);
            // The label extends each touch target outwards from the physical control.
            int left=Math.max(0,(int)Math.min(cx-dp(23),labelX(p)-dp(2)));
            int right=Math.min(getWidth(),(int)Math.max(cx+dp(23),labelX(p)+dp(2)));
            float ly=getHeight()*p.labelY;
            int top=Math.max(0,(int)Math.min(cy-dp(23),ly-dp(18)));
            int bottom=Math.min(getHeight(),(int)Math.max(cy+dp(23),ly+dp(18)));
            getChildAt(i++).layout(left,top,right,bottom);
        }
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float sc=scale();
        if(sc<=0)return;
        int center=1205,half=164;
        int top=Math.max(0,Math.round(516-getHeight()/(2*sc)));
        int bottom=Math.min(photo.getHeight(),Math.round(516+getHeight()/(2*sc)));
        paint.setColor(Color.WHITE);
        c.drawBitmap(photo,new Rect(60,top,64,bottom),new RectF(0,0,getWidth(),getHeight()),paint);
        c.drawBitmap(photo,new Rect(center-half,225,center+half,806),
                new RectF(x(center-half),y(225),x(center+half),y(806)),paint);
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        paint.setTextSize(dp(12));
        for(Point p:POINTS){
            float cx=x(p.x),cy=y(p.y),lx=labelX(p),ly=getHeight()*p.labelY;
            paint.setTextAlign(p.left?Paint.Align.LEFT:Paint.Align.RIGHT);
            paint.setColor(0xFF554F49);c.drawText(p.caption,lx,ly,paint);
            float start=lx+(p.left?1:-1)*(paint.measureText(p.caption)+dp(5));
            paint.setStrokeWidth(dp(1));paint.setColor(0xFFAAA49C);
            float elbow=start+(cx-start)*.40f;
            c.drawLine(start,ly-dp(4),elbow,ly-dp(4),paint);c.drawLine(elbow,ly-dp(4),cx,cy,paint);
            paint.setColor(0xFFFDFBF9);c.drawCircle(cx,cy,dp(6),paint);
            paint.setColor(0xFFDC5918);c.drawCircle(cx,cy,dp(3.5f),paint);
        }
    }
}
