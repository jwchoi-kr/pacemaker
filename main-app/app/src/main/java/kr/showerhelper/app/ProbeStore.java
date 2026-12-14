package kr.showerhelper.app;
import android.content.*;
final class ProbeStore {
 static SharedPreferences prefs(Context c){return LockState.prefs(c);}
 static void state(Context c,String s){LockState.status(c,s);}
 static void log(Context c,String s){prefs(c).edit().putString("event",s).apply();android.util.Log.i("ShowerHelper",s);}
 static void seen(Context c,int rssi,long count){prefs(c).edit().putInt("rssi",rssi).putLong("count",count).putLong("seen",System.currentTimeMillis()).apply();}
}
