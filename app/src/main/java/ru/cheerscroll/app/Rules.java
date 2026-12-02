package ru.cheerscroll.app;

public final class Rules {
    static final String GLOBAL="*", PASS="pass", NONE="none";
    static final String[] ACTIONS={PASS,NONE,"up","down","left","right","tap","doubletap","hold","back","home","recents","notifications","quicksettings","volumeup","volumedown","mute","playpause","next","previous","screenshot","lock","cursorclick"};
    static final String[] LABELS={"По умолчанию / не перехватывать клавишу","Отключить команду","Свайп вверх (следующий ролик)","Свайп вниз (предыдущий ролик)","Свайп влево","Свайп вправо","Тап по центру","Двойной тап по центру","Долгое нажатие по центру","Назад","Домой","Недавние приложения","Уведомления","Быстрые настройки","Громкость +","Громкость −","Отключить / включить звук","Пауза / воспроизведение","Следующий трек","Предыдущий трек","Скриншот","Заблокировать экран","Тап в позиции указателя"};
    static String key(String profile,String signal){return "map|"+profile+"|"+signal;}
    static String signal(String key){return key.substring(key.lastIndexOf('|')+1);}
    static String resolve(String local,String global){return local!=null?local:global!=null?global:PASS;}
    static boolean takes(String action){return !PASS.equals(action);}
    static String keySignal(int code,int scan){return "K:"+code+":"+scan;}
    static final String PRIMARY="M:button:1";
    static String dragPart(String sig){
        return switch(sig){case "M:drag:down"->"wheel_down"; case "M:drag:up"->"wheel_up"; default->null;};
    }
    static String pairedDragPart(String signal,String upInput,String downInput){
        String part=dragPart(signal);
        if(part==null)return null;
        String opposite=part.equals("wheel_down")?"M:drag:up":"M:drag:down";
        boolean up=opposite.equals(upInput),down=opposite.equals(downInput);
        if(up && down)return null;
        if(up)return "wheel_down";
        if(down)return "wheel_up";
        return part;
    }
    static String strokeSignal(float dx,float dy,int slop){
        if(Math.max(Math.abs(dx),Math.abs(dy))<=slop)return PRIMARY;
        if(Math.abs(dy)>=Math.abs(dx))return dy>0?"M:drag:down":"M:drag:up";
        return dx>0?"M:drag:right":"M:drag:left";
    }
    static final String[] MOUSE_WHEEL={"M:up","M:down","M:left","M:right"};
    static boolean mouseWheel(String signal){
        for(String direction:MOUSE_WHEEL)if(direction.equals(signal))return true;
        return false;
    }
    static boolean inactiveMouse(String signal,boolean capture,int sourceMode){
        return signal.startsWith("M:") && (!capture || sourceMode==1);
    }
    static String wheel(float v,float r,float h,boolean rotary){
        float vertical=v!=0?v:r;
        String direction=vertical>0?"up":vertical<0?"down":h>0?"right":h<0?"left":"";
        return direction.isEmpty()?"":(rotary?"R:":"M:")+direction;
    }
    static String verticalWheel(String part,boolean rotary,String pairedSignal){
        String prefix=rotary?"R:":"M:";
        if((prefix+"up").equals(pairedSignal))return prefix+"down";
        if((prefix+"down").equals(pairedSignal))return prefix+"up";
        return prefix+(part.equals("wheel_down")?"down":"up");
    }
    static String shortLabel(String action){
        return switch(action){
            case "up"->"Свайп вверх";case "down"->"Свайп вниз";case PASS->"По умолчанию";
            default->label(action);
        };
    }
    static String label(String action){for(int i=0;i<ACTIONS.length;i++)if(ACTIONS[i].equals(action))return LABELS[i];return action;}
}
