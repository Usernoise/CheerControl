import ru.cheerscroll.app.ScrollGate;
public class ScrollGateTest {
    static void eq(int actual,int expected) { if(actual!=expected) throw new AssertionError(actual+" != "+expected); }
    public static void main(String[] args) {
        ScrollGate g=new ScrollGate();
        eq(g.accept(-1,1000,1,650,false),-1);
        eq(g.accept(-1,1200,1,650,false),0);
        eq(g.accept(1,1700,1,650,false),1);
        eq(g.accept(1,2400,1,650,true),0);
        g.reset();
        eq(g.accept(.4f,3000,1,650,false),0);
        eq(g.accept(.7f,3050,1,650,false),1);
        g.reset();
        eq(g.accept(.7f,4000,1,650,false),0);
        eq(g.accept(-.7f,4050,1,650,false),0);
        eq(g.accept(-.4f,4100,1,650,false),-1);
        g.reset();
        eq(g.accept(.7f,5000,1,650,false),0);
        eq(g.accept(.7f,5400,1,650,false),0);
        eq(g.accept(Float.NaN,5500,1,650,false),0);
        System.out.println("ScrollGate: all tests passed");
    }
}
