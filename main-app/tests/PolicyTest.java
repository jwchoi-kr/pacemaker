package kr.showerhelper.app;
import java.time.*;
public class PolicyTest {
 static int checks;
 static void ok(boolean v,String s){checks++;if(!v)throw new AssertionError(s);}
 static long wall(String s){return ZonedDateTime.parse(s+"+09:00[Asia/Seoul]").toInstant().toEpochMilli();}
 static ArrivalPolicy observed(){ArrivalPolicy p=new ArrivalPolicy(14400000);p.packet(0,wall("2026-11-24T12:00:00"));return p;}
 static ArrivalPolicy.Event confirm(ArrivalPolicy p,long t,long w){ArrivalPolicy.Event e=null;for(int i=0;i<=6;i++)e=p.packet(t+i*5000,w+i*5000);return e;}
 public static void main(String[] a){
  ok(confirm(new ArrivalPolicy(14400000),14400000,wall("2026-11-24T18:00:00"))==null,"first home never arrival");
  ok(confirm(observed(),14399999,wall("2026-11-24T18:00:00"))==null,"4h minus 1 rejected");
  ArrivalPolicy.Event e=confirm(observed(),14400000,wall("2026-11-24T18:00:00"));ok(e!=null&&"2026-11-24".equals(e.window),"4h exact accepted");
  ok("2026-11-24".equals(confirm(observed(),14400000,wall("2026-11-24T17:59:59")).window),"confirmation after 18 allowed");
  ok(confirm(observed(),14400000,wall("2026-11-25T00:59:59")).window==null,"confirmation after 01 excluded");
  ok(confirm(observed(),14400000,wall("2026-11-25T01:00:00")).window==null,"01 excluded");
  ok("2026-11-24".equals(confirm(observed(),14400000,wall("2026-11-25T00:00:00")).window),"midnight same evening");
  ArrivalPolicy p=observed();p.packet(14400000,wall("2026-11-24T18:00:00"));p.packet(14410000,wall("2026-11-24T18:00:10"));ok(p.packet(14430000,wall("2026-11-24T18:00:30"))==null,"10 second gap breaks candidate");
  p=observed();p.invalidate();ok(confirm(p,14400000,wall("2026-11-24T18:00:00"))==null,"invalidated observation cannot trigger");
  p=observed();confirm(p,14400000,wall("2026-11-24T17:00:00"));ok(p.packet(18000000,wall("2026-11-24T18:00:00"))==null,"outside arrival consumed");
  p=observed();p.packet(14400000,wall("2026-11-24T18:00:00"));
  for(int i=1;i<=5;i++)p.packet(14400000+i*5000,wall("2026-11-24T18:00:00")+i*5000);
  ok(p.packet(14429999,wall("2026-11-24T18:00:29"))==null,"confirmation 29999ms insufficient");
  ok(p.packet(14430000,wall("2026-11-24T18:00:30"))!=null,"confirmation 30000ms accepted");
  p=observed();p.packet(14400000,wall("2026-11-24T18:00:00"));
  p.packet(14409999,wall("2026-11-24T18:00:10"));p.packet(14419998,wall("2026-11-24T18:00:20"));p.packet(14429997,wall("2026-11-24T18:00:30"));
  ok(p.packet(14430000,wall("2026-11-24T18:00:30"))!=null,"9999ms gap preserves confirmation");
  ok(TimerPolicy.elapsed(100,200,true,700)==600,"monotonic elapsed");ok(TimerPolicy.elapsed(100,200,false,700)==100,"pause excluded");ok(!TimerPolicy.complete(599999,600000),"before ten minutes");ok(TimerPolicy.complete(600000,600000),"exact ten minutes");
  ok(LockPolicy.mayLock("2026-11-24",java.util.Set.of(),true,false),"eligible fresh evening");
  ok(!LockPolicy.mayLock("2026-11-24",java.util.Set.of("2026-11-24"),true,false),"same evening cannot lock twice");
  ok(LockPolicy.mayLock("2026-11-25",java.util.Set.of("2026-11-24"),true,false),"next evening allowed");
  ok(!LockPolicy.mayLock("2026-11-24",java.util.Set.of(),false,false),"no connected service no lock");
  ok(LockPolicy.sameBoot(4,4),"same boot crash retains state");
  ok(!LockPolicy.sameBoot(4,5),"reboot resets state");
  ok(!LockPolicy.sameBoot(-1,-1),"unknown boot fails closed");
  String saturday=confirm(observed(),1200000,wall("2026-11-28T08:29:30")).window;
  ok("workout-2026-11-28".equals(saturday),"Saturday exact 08:30 and 20 minutes");
  ok(confirm(observed(),1199999,wall("2026-11-28T09:00:00"))==null,"under 20 minutes");
  ok(confirm(observed(),1200000,wall("2026-11-28T12:59:30"))==null,"13:00 excluded");
  ok("workout-2026-11-27".equals(confirm(observed(),1200000,wall("2026-11-27T08:29:30")).window),"weekday morning included");
  ok(confirm(observed(),1200000,wall("2026-11-27T08:29:29"))==null,"08:29:59 excluded");
  ok(confirm(observed(),1200000,wall("2026-11-28T18:00:00"))==null,"short evening outing excluded");
  String sunday=confirm(observed(),1200000,wall("2026-11-29T12:59:29")).window;
  String evening=confirm(observed(),14400000,wall("2026-11-28T18:00:00")).window;
  ok(!LockPolicy.mayLock(saturday,java.util.Set.of(saturday),true,false),"Saturday repeat excluded");
  ok(LockPolicy.mayLock(sunday,java.util.Set.of(saturday),true,false),"Sunday has own quota");
  ok(LockPolicy.mayLock(evening,java.util.Set.of(saturday),true,false),"evening has own quota");
  System.out.println("PASS "+checks+" policy assertions");
 }
}
