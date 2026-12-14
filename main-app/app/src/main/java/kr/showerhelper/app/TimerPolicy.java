package kr.showerhelper.app;
final class TimerPolicy {
 static long elapsed(long saved,long start,boolean running,long now){return saved+(running?Math.max(0,now-start):0);}
 static boolean complete(long elapsed,long required){return elapsed>=required;}
}
