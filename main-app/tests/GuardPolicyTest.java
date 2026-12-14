package kr.showerhelper.app;
public class GuardPolicyTest {
 static int checks;
 static void check(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
 public static void main(String[] args){
  check(GuardPolicy.redirect(true,true,false,false,"com.example.video",2000,0),"blocked app returns to timer");
  check(GuardPolicy.redirect(true,true,false,false,"com.sec.android.app.launcher",2000,0),"home returns to timer");
  check(!GuardPolicy.redirect(false,true,false,false,"com.example.video",2000,0),"unlocked user is free");
  check(!GuardPolicy.redirect(true,false,false,false,"com.example.video",2000,0),"screen off stays off");
  check(!GuardPolicy.redirect(true,true,true,false,"com.example.video",2000,0),"keyguard not bypassed");
  check(!GuardPolicy.redirect(true,true,false,true,"kr.showerhelper.app",2000,0),"visible timer not restarted");
  check(!GuardPolicy.redirect(true,true,false,false,"com.android.systemui",2000,0),"power and notification UI usable");
  check(!GuardPolicy.redirect(true,true,false,false,"com.samsung.android.incallui",2000,0),"Samsung call usable");
  check(!GuardPolicy.redirect(true,true,false,false,"com.samsung.android.dialer",2000,0),"Samsung dialer usable");
  check(!GuardPolicy.redirect(true,true,false,false,"com.android.emergency",2000,0),"emergency usable");
  check(!GuardPolicy.redirect(true,true,false,false,"com.example.video",999,0),"redirect throttled");
  check(GuardPolicy.redirect(true,true,false,false,"com.example.video",1000,0),"retry at one second");
  check(!GuardPolicy.redirect(true,true,false,false,null,2000,0),"unknown window not interrupted");
  check(GuardPolicy.redirect(true,true,false,false,"com.android.settings",2000,0),"ordinary settings redirects while active");
  System.out.println("PASS "+checks+" guard assertions");
 }
}
