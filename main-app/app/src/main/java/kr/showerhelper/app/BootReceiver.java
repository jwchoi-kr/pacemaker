package kr.showerhelper.app;
import android.content.*;
public class BootReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){if(!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()))return;LockState.reconcileBoot(c);LockState.status(c,"Device restarted. Open Pacemaker to resume detection.");}
}
