package kr.showerhelper.app;
import java.util.Set;
final class LockPolicy {
 static boolean mayLock(String window,Set<String> consumed,boolean ready,boolean locked){return ready&&!locked&&window!=null&&!consumed.contains(window);}
 static boolean sameBoot(int saved,int current){return current>=0&&saved==current;}
}
