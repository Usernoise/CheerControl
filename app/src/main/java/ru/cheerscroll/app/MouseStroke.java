package ru.cheerscroll.app;

import android.util.SparseArray;
import android.view.MotionEvent;

/** A primary click and a drag share the same press; classify them once, on release. */
final class MouseStroke {
    record Result(String signal,float x,float y,float dx,float dy) {}
    private static final class Press {
        final float x,y;
        float dx,dy,relativeX,relativeY,maxRelativeX,maxRelativeY;
        void relative(float x,float y){
            relativeX+=x;relativeY+=y;
            if(relativeX*relativeX+relativeY*relativeY>maxRelativeX*maxRelativeX+maxRelativeY*maxRelativeY){
                maxRelativeX=relativeX;maxRelativeY=relativeY;
            }
        }
        Press(float x,float y){this.x=x;this.y=y;}
        void observe(float nextX,float nextY){
            float deltaX=nextX-x,deltaY=nextY-y;
            if(deltaX*deltaX+deltaY*deltaY>dx*dx+dy*dy){dx=deltaX;dy=deltaY;}
        }
    }
    private final SparseArray<Press> presses=new SparseArray<>();
    void reset(){presses.clear();}
    boolean tracking(int id){return presses.get(id)!=null;}
    void cancel(int id){presses.remove(id);}
    Result read(MotionEvent event,int slop){return read(event,slop,true);}
    Result read(MotionEvent event,int slop,boolean recoverAtEdge){
        int id=event.getDeviceId(),type=event.getActionMasked();
        if(type==MotionEvent.ACTION_CANCEL){presses.remove(id);return null;}
        Press press=presses.get(id);
        if(press==null){
            boolean down=type==MotionEvent.ACTION_DOWN &&
                    (event.getButtonState()==0 || (event.getButtonState()&MotionEvent.BUTTON_PRIMARY)!=0);
            boolean primaryPress=type==MotionEvent.ACTION_BUTTON_PRESS && event.getActionButton()==MotionEvent.BUTTON_PRIMARY;
            if(down||primaryPress)presses.put(id,new Press(event.getX(),event.getY()));
            return null;
        }
        for(int i=0;i<event.getHistorySize();i++){
            press.observe(event.getHistoricalX(i),event.getHistoricalY(i));
            if(type==MotionEvent.ACTION_MOVE)press.relative(event.getHistoricalAxisValue(MotionEvent.AXIS_RELATIVE_X,i),
                    event.getHistoricalAxisValue(MotionEvent.AXIS_RELATIVE_Y,i));
        }
        if(type==MotionEvent.ACTION_MOVE)press.relative(event.getAxisValue(MotionEvent.AXIS_RELATIVE_X),event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y));
        press.observe(event.getX(),event.getY());
        if(type!=MotionEvent.ACTION_UP && !(type==MotionEvent.ACTION_BUTTON_RELEASE && event.getActionButton()==MotionEvent.BUTTON_PRIMARY))return null;
        presses.remove(id);
        String absolute=Rules.strokeSignal(press.dx,press.dy,slop);
        if(!recoverAtEdge || !Rules.PRIMARY.equals(absolute))return new Result(absolute,press.x,press.y,press.dx,press.dy);
        // Screen coordinates stop at the edge; a relative mouse can still report travel there.
        String relative=Rules.strokeSignal(press.maxRelativeX,press.maxRelativeY,slop);
        if(!Rules.PRIMARY.equals(relative))return new Result(relative,press.x,press.y,press.maxRelativeX,press.maxRelativeY);
        return new Result(absolute,press.x,press.y,press.dx,press.dy);
    }
}
