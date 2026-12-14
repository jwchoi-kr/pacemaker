package kr.showerhelper.app;
import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import java.util.*;
final class LockState {
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("lock",0);}
 static int boot(Context c){return Settings.Global.getInt(c.getContentResolver(),"boot_count",-1);}
 static void reconcileBoot(Context c){
  SharedPreferences p=prefs(c);int boot=boot(c);
  if(!LockPolicy.sameBoot(p.getInt("boot",-2),boot)){
   String mission=p.getString("currentMission",null);
   SharedPreferences.Editor reset=p.edit().remove("currentMission").remove("missionStart");
   if(mission!=null)reset.putString("missionState/"+mission,"미완료");
   reset.remove("departureDeadline").remove("departureLocked").putInt("boot",boot).putBoolean("locked",false).remove("pending").putBoolean("test",false).commit();
   Watch.prefs(c).edit().clear().commit();
   if(mission!=null)HistoryBackup.schedule(c);
  }
 }
 static boolean locked(Context c){reconcileBoot(c);return prefs(c).getBoolean("locked",false);}
 static boolean departureLocked(Context c){return prefs(c).getBoolean("departureLocked",false);}
 static boolean ready(Context c){return ShowerAccessibilityService.ready();}
 static boolean test(Context c){return BuildConfig.VALIDATION && prefs(c).getBoolean("test",false);}
 static long required(Context c){return test(c)?30000:600000;}
 static void prepare(Context c,String window){
  if(!LockPolicy.mayLock(window,prefs(c).getStringSet("consumed",Collections.emptySet()),ready(c),locked(c)))return;
  prefs(c).edit().putString("pending",window).commit();
  ShowerAccessibilityService.requestCheck();
 }
 static void open(Context c){
  Intent i=new Intent(c,Face.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
  try{c.startActivity(i);}catch(RuntimeException e){status(c,"Open the timer to start the lock.");}
 }
 static boolean enter(Activity a){
  reconcileBoot(a);SharedPreferences p=prefs(a);
  if(!p.getBoolean("locked",false)&&!p.contains("pending"))return false;
  if(!ready(a)){status(a,"Enable accessibility to block apps.");return false;}
  if(a.getSystemService(KeyguardManager.class).isKeyguardLocked())return false;
  try{
   if(!p.getBoolean("locked",false)){
    Watch.prefs(a).edit().clear().commit();
    Set<String> used=new HashSet<>(p.getStringSet("consumed",Collections.emptySet()));used.add(p.getString("pending",""));
    String mission=p.getString("pending","");
    p.edit().putString("currentMission",mission).putLong("missionStart",SystemClock.elapsedRealtime())
     .putString("missionState/"+mission,"진행 중").putStringSet("consumed",used).remove("pending").putBoolean("locked",true).commit();
    HistoryBackup.schedule(a);
   }
   return true;
  }catch(RuntimeException e){status(a,"Could not start lock: "+e.getClass().getSimpleName());return false;}
 }
 static void complete(Context c){
  if(locked(c)&&TimerPolicy.complete(Watch.elapsed(c),required(c))){
   SharedPreferences p=prefs(c);
   String mission=p.getString("currentMission",null);
   SharedPreferences.Editor result=p.edit().putBoolean("locked",false);
   if(mission!=null){
    long duration=SystemClock.elapsedRealtime()-p.getLong("missionStart",0);
    result.putString("missionState/"+mission,"완료")
     .putLong("missionDuration/"+mission,duration)
     .putLong("missionEnd/"+mission,System.currentTimeMillis());
   }
   result.remove("currentMission").remove("missionStart").commit();
   HistoryBackup.schedule(c);
   c.sendBroadcast(new Intent("kr.showerhelper.app.UNLOCK").setPackage(c.getPackageName()));
  }
 }
 static void status(Context c,String message){prefs(c).edit().putString("status",message).apply();}
}
