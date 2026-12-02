package ru.cheerscroll.app;
public class RulesTest {
 public static void main(String[] args){
  check(Rules.verticalWheel("wheel_down",false,null).equals("M:down"));
  check(Rules.verticalWheel("wheel_up",true,null).equals("R:up"));
  check(Rules.verticalWheel("wheel_down",false,"M:down").equals("M:up"));
  check(Rules.verticalWheel("wheel_down",true,"M:down").equals("R:down"));
  check("wheel_down".equals(Rules.dragPart("M:drag:down")));
  check("wheel_up".equals(Rules.dragPart("M:drag:up")));
  check(Rules.dragPart(Rules.PRIMARY)==null);
  check("wheel_up".equals(Rules.pairedDragPart("M:drag:down",Rules.PRIMARY,"M:drag:up")));
  check("wheel_down".equals(Rules.pairedDragPart("M:drag:up","M:drag:down",Rules.PRIMARY)));
  check("wheel_down".equals(Rules.pairedDragPart("M:drag:down","M:drag:up",null)));
  check(Rules.pairedDragPart("M:drag:down","M:drag:up","M:drag:up")==null);
  check(Rules.pairedDragPart(Rules.PRIMARY,null,null)==null);
  check(Rules.strokeSignal(1,8,8).equals(Rules.PRIMARY));
  check(Rules.strokeSignal(1,9,8).equals("M:drag:down"));
  check(Rules.strokeSignal(0,-25,8).equals("M:drag:up"));
  check(Rules.strokeSignal(-15,1,8).equals("M:drag:left"));
  check(Rules.mouseWheel("M:up"));check(Rules.mouseWheel("M:down"));
  check(!Rules.mouseWheel("M:button:1"));check(!Rules.mouseWheel("R:up"));
  check(Rules.inactiveMouse("M:up",false,0));
  check(Rules.inactiveMouse("M:button:1",true,1));
  check(!Rules.inactiveMouse("M:down",true,2));
  check(!Rules.inactiveMouse("R:down",false,0));
  check(!Rules.inactiveMouse("K:25:114",false,0));
  check(Rules.resolve(null,"up").equals("up"));check(Rules.resolve("pass","up").equals("pass"));check(Rules.resolve(null,null).equals("pass"));check(Rules.takes("none"));check(!Rules.takes("pass"));check(Rules.wheel(-1,0,0,false).equals("M:down"));check(Rules.wheel(0,1,0,true).equals("R:up"));check(Rules.wheel(0,0,-1,false).equals("M:left"));check(Rules.wheel(0,0,0,true).isEmpty());check(Rules.signal(Rules.key("com.instagram.android","K:24:115")).equals("K:24:115"));check(Rules.ACTIONS.length==Rules.LABELS.length);System.out.println("Rules tests passed");
 }static void check(boolean b){if(!b)throw new AssertionError();}
}
