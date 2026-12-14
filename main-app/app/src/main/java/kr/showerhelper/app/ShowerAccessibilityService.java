package kr.showerhelper.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Intent;
import android.os.*;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/** Uses only foreground package identity, never text or entered values. */
public class ShowerAccessibilityService extends AccessibilityService {
 private static ShowerAccessibilityService connected;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private long lastRedirect=-1000;
 static boolean ready(){return connected!=null;}
 static void requestCheck(){
  ShowerAccessibilityService service=connected;
  if(service!=null)service.handler.post(service::enforce);
 }
 @Override protected void onServiceConnected(){
  connected=this;
  LockState.reconcileBoot(this);
  LockState.status(this,"Accessibility connected. Start arrival detection.");
  handler.removeCallbacks(tick);handler.post(tick);
 }
 @Override public void onAccessibilityEvent(AccessibilityEvent event){enforce();}
 @Override public void onInterrupt(){ /* Temporary feedback interruption is not permission removal. */ }
 private final Runnable tick=new Runnable(){public void run(){enforce();handler.postDelayed(this,500);}};
 private void enforce(){
  LockState.complete(this);
  boolean departure=LockState.departureLocked(this);
  boolean active=departure||LockState.locked(this)||LockState.prefs(this).contains("pending");
  if(!active)return;
  boolean interactive=getSystemService(PowerManager.class).isInteractive();
  boolean keyguard=getSystemService(KeyguardManager.class).isKeyguardLocked();
  if(!interactive||keyguard)return;
  String foreground=null;
  AccessibilityNodeInfo root=getRootInActiveWindow();
  if(root!=null){
   CharSequence pkg=root.getPackageName();
   if(pkg!=null)foreground=pkg.toString();
   root.recycle();
  }
  long now=SystemClock.elapsedRealtime();
  if(GuardPolicy.redirect(active,interactive,keyguard,(departure?DepartureActivity.visible:Face.visible)&&getPackageName().equals(foreground),foreground,now,lastRedirect)){
   lastRedirect=now;
   try{startActivity(new Intent(this,departure?DepartureActivity.class:Face.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP));}
   catch(RuntimeException e){LockState.status(this,"Could not open the timer. Open it from the notification.");}
  }
 }
 @Override public boolean onUnbind(Intent intent){disconnect();return super.onUnbind(intent);}
 @Override public void onDestroy(){disconnect();super.onDestroy();}
 private void disconnect(){
  if(connected==this)connected=null;
  handler.removeCallbacksAndMessages(null);
  LockState.status(this,"Accessibility disconnected. App blocking is off.");
 }
}
