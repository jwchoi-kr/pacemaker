package kr.showerhelper.app;
import java.time.*;
import static kr.showerhelper.app.DeparturePolicy.Action.*;

public class DeparturePolicyTest {
    static final Instant SAT = Instant.parse("2026-12-04T23:00:00Z");
    static final String DAY = "2026-12-05";
    static DeparturePolicy p = new DeparturePolicy();
    static int checks;
    static void check(DeparturePolicy.Action expected, long t, boolean active, boolean scanning,
                      long started,long last,boolean packet,String used,long due,boolean locked) {
        DeparturePolicy.Action actual = p.evaluate(SAT.plusMillis(t).atZone(ZoneOffset.UTC),t,
                active,scanning,started,last,packet,used,due,locked);
        if (expected!=actual) throw new AssertionError(t+" expected "+expected+" got "+actual);
        checks++;
    }
    static void wake(DeparturePolicy.Action expected,long t,boolean active,String day) {
        check(expected,t,active,true,0,t,true,day,-1,false);
    }
    public static void main(String[] args) {
        wake(NONE,0,true,""); wake(NONE,59_999,true,""); wake(START,60_000,true,"");
        wake(NONE,60_001,true,DAY); wake(NONE,125_000,true,DAY);
        wake(NONE,0,true,""); wake(NONE,59_000,false,"");
        wake(NONE,60_000,true,""); wake(NONE,119_999,true,""); wake(START,120_000,true,"");
        long due=1_260_000;
        check(NONE,due-1,false,true,0,due-1,true,DAY,due,false);
        check(LOCK,due,false,true,0,due,true,DAY,due,false);
        check(NONE,due,false,true,0,due-60_000,false,DAY,due,false);
        check(FINISH,due+120_000,false,true,0,due-60_000,false,DAY,due,false);
        check(LOCK,due+10_000,false,true,0,due+10_000,true,DAY,due,false);
        check(FINISH,due-1,false,true,0,due-180_001,false,DAY,due,false);
        check(NONE,due+180_000,false,false,0,due,false,DAY,-1,true);
        check(LOCK,due,false,false,0,-1,false,DAY,due,false);
        check(NONE,due+180_000,false,true,due+170_000,-1,false,DAY,-1,true);
        check(FINISH,due+350_000,false,true,due+170_000,-1,false,DAY,-1,true);
        wake(NONE,10_760_000,true,""); wake(NONE,10_820_000,true,""); // crosses 11:00
        wake(NONE,86_400_000,true,DAY); wake(START,86_460_000,true,DAY);
        wake(NONE,172_800_000,true,""); wake(NONE,172_860_000,true,""); // Monday
        System.out.println("PASS "+checks+" departure assertions");
    }
}
