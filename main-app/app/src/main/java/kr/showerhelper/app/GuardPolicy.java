package kr.showerhelper.app;

/** Foreground-only redirects; system controls and calls always remain usable. */
final class GuardPolicy {
 static boolean redirect(boolean locked,boolean interactive,boolean keyguard,boolean timerVisible,
                         String foreground,long now,long lastRedirect){
  if(!locked || !interactive || keyguard || timerVisible || foreground==null || now-lastRedirect<1000)return false;
  return !foreground.equals("com.android.systemui")
   && !foreground.equals("com.android.phone")
   && !foreground.equals("com.android.server.telecom")
   && !foreground.equals("com.android.dialer")
   && !foreground.equals("com.google.android.dialer")
   && !foreground.equals("com.samsung.android.dialer")
   && !foreground.equals("com.samsung.android.incallui")
   && !foreground.equals("com.android.incallui")
   && !foreground.equals("com.android.emergency")
   && !foreground.equals("com.sec.android.app.safetyassurance");
 }
}
