package kr.showerhelper.app;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.LocationManager;
import android.os.*;
import java.util.Collections;
import java.util.List;

public class BeaconService extends Service {
    private static boolean alive;
    private static BeaconService current;
    static String receptionStatus() {
        BeaconService service=current;
        if(service==null || !service.scanning || service.unavailable()!=null)return "Detection paused";
        return service.lastSeen>=0 && SystemClock.elapsedRealtime()-service.lastSeen<10000 ? "Receiving (" + service.lastRssi + " dBm)" : "No signal";
    }
    private static long lastStartAttempt=-5000;
    // Called only by visible app screens. Starting an existing service is avoided
    // so changing tabs cannot reset an in-progress absence observation.
    static void ensureStarted(Activity activity) {
        if(alive || SystemClock.elapsedRealtime()-lastStartAttempt<5000)return;
        if(activity.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)!=PackageManager.PERMISSION_GRANTED
            || activity.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED
            || activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)return;
        lastStartAttempt=SystemClock.elapsedRealtime();
        try { activity.startForegroundService(new Intent(activity,BeaconService.class)); }
        catch(RuntimeException e){LockState.status(activity,"Could not start detection. Check app permissions.");}
    }
    static final String STOP = "kr.showerhelper.app.STOP";
    private static final int NOTICE = 10;
    private static final String CHANNEL = "beacon_probe";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private boolean scanning, missing, failed;
    private long started, lastSeen = -1, count, lastSaved, lastSample, retryAfter;
    private String status = "Starting";
    private int lastRssi;
    private ArrivalPolicy policy;
    private final DeparturePolicy departure = new DeparturePolicy();
    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) { departure.resetWake(); }
    };

    private void checkDeparture(long now, boolean packet) {
        SharedPreferences prefs = LockState.prefs(this);
        java.time.ZonedDateTime time = java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Seoul"));
        boolean active = getSystemService(PowerManager.class).isInteractive()
                && !getSystemService(KeyguardManager.class).isKeyguardLocked();
        DeparturePolicy.Action action = departure.evaluate(time, now, active, scanning, started,
                lastSeen, packet, prefs.getString("departureDay",""),
                prefs.getLong("departureDeadline",-1), LockState.departureLocked(this));
        switch (action) {
            case START:
                prefs.edit().putString("departureDay",time.toLocalDate().toString())
                        .putLong("departureDeadline",now+DeparturePolicy.GRACE).commit();
                break;
            case LOCK:
                prefs.edit().remove("departureDeadline").putBoolean("departureLocked",true).commit();
                ShowerAccessibilityService.requestCheck();
                break;
            case FINISH:
                prefs.edit().remove("departureDeadline").remove("departureLocked").commit();
                ShowerAccessibilityService.requestCheck();
                break;
            default: break;
        }
    }

    private final ScanCallback callback = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult result) { accept(result); }
        @Override public void onBatchScanResults(List<ScanResult> results) {
            for (ScanResult result : results) accept(result);
        }
        @Override public void onScanFailed(int error) {
            handler.post(() -> {
                departure.resetWake(); policy.invalidate(); scanning = false; failed = true; retryAfter=SystemClock.elapsedRealtime()+60000;
                ProbeStore.prefs(BeaconService.this).edit().putBoolean("scan_failed",true).apply();
                update("Scan error " + error + ", reconnecting");
                ProbeStore.log(BeaconService.this, status);
            });
        }
    };
    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) {
            ProbeStore.log(c, "Bluetooth or location changed. Signal tracking reset.");
            departure.resetWake(); policy.invalidate(); stopScan(); failed = false; lastSeen = -1; missing = false;
            reconcile();
        }
    };
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            reconcile();
            long now = SystemClock.elapsedRealtime();
            checkDeparture(now,false);
            if (scanning && now - (lastSeen < 0 ? started : lastSeen) >= 30_000 && !missing) {
                missing = true;
                update("No signal for 30 seconds. Away status unknown.");
                ProbeStore.log(BeaconService.this, status);
            }
            ProbeStore.prefs(BeaconService.this).edit()
                .putLong("heartbeat", System.currentTimeMillis()).apply();
            handler.postDelayed(this, 5000);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        alive=true;
        current=this;
        ProbeStore.prefs(this).edit().putBoolean("scan_failed",false).apply();
        registerReceiver(screenOff,new IntentFilter(Intent.ACTION_SCREEN_OFF));
        policy=new ArrivalPolicy(LockState.test(this)?60000:14400000);
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(CHANNEL, "Pacemaker arrival detection", NotificationManager.IMPORTANCE_LOW));
        IntentFilter filter = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        filter.addAction(LocationManager.MODE_CHANGED_ACTION);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(changes, filter, Context.RECEIVER_EXPORTED);
        else registerReceiver(changes, filter);
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent != null && STOP.equals(intent.getAction())) {
            ProbeStore.log(this, "Detection stopped by user");
            stopSelf(); return START_NOT_STICKY;
        }
        try {
            startForeground(NOTICE, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                | ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        } catch (RuntimeException e) {
            ProbeStore.log(this, "Service failed to start: " + e.getClass().getSimpleName());
            ProbeStore.state(this, "Open the app to check permissions and location.");
            stopSelf(); return START_NOT_STICKY;
        }
        ProbeStore.log(this, intent == null ? "Service restarted. Monitoring gap excluded from time away." : "Detection requested");
        ProbeStore.prefs(this).edit().putBoolean("active", true).apply();
        if(LockState.locked(this)){LockState.open(this);if(Watch.running(this))startForegroundService(new Intent(this,Watch.class).setAction("restore"));}
        handler.removeCallbacks(tick);
        handler.post(tick);
        return START_STICKY;
    }

    private void reconcile() {
        String unavailable = unavailable();
        if (unavailable != null) {
            departure.resetWake(); policy.invalidate(); stopScan(); lastSeen = -1; missing = false;
            if (!unavailable.equals(status)) {
                update(unavailable); ProbeStore.log(this, unavailable);
            }
            return;
        }
        if (failed && SystemClock.elapsedRealtime()>=retryAfter) failed=false;
        if (scanning || failed) return;
        try {
            scanner = getSystemService(BluetoothManager.class).getAdapter().getBluetoothLeScanner();
            if (scanner == null) { update("Scanner unavailable"); return; }
            ScanFilter filter = new ScanFilter.Builder()
                .setManufacturerData(BeaconProtocol.COMPANY, BeaconProtocol.filter()).build();
            ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).setReportDelay(0).build();
            started = SystemClock.elapsedRealtime();
            lastSeen = -1; missing = false; scanning = true;
            scanner.startScan(Collections.singletonList(filter), settings, callback);
            ProbeStore.prefs(this).edit().putBoolean("scan_failed",false).apply();
            update("Waiting for the first signal");
            ProbeStore.log(this, "Filtered scan started");
        } catch (SecurityException e) {
            departure.resetWake(); policy.invalidate(); scanning = false; failed = true; retryAfter=SystemClock.elapsedRealtime()+60000;
                ProbeStore.prefs(BeaconService.this).edit().putBoolean("scan_failed",true).apply();
            update("Scan permissions changed. Check app settings.");
            ProbeStore.log(this, status);
        } catch (RuntimeException e) {
            departure.resetWake(); policy.invalidate(); scanning = false; failed = true; retryAfter=SystemClock.elapsedRealtime()+60000;
                ProbeStore.prefs(BeaconService.this).edit().putBoolean("scan_failed",true).apply();
            update("Scan failed: " + e.getClass().getSimpleName());
            ProbeStore.log(this, status);
        }
    }

    private String unavailable() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
            || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            return "Open Pacemaker to grant permissions.";
        BluetoothAdapter adapter = getSystemService(BluetoothManager.class).getAdapter();
        if (adapter == null || !adapter.isEnabled()) return "Bluetooth off. Detection paused.";
        if (!getSystemService(LocationManager.class).isLocationEnabled()) return "Location off. Detection paused.";
        return null;
    }

    private void accept(ScanResult result) {
        if (!scanning || result.getScanRecord() == null) return;
        if (!BeaconProtocol.matches(result.getScanRecord().getManufacturerSpecificData(BeaconProtocol.COMPANY))) return;
        long now = SystemClock.elapsedRealtime();
        long sample = result.getTimestampNanos() / 1_000_000;
        // Late cached/batched results must not look like a fresh arrival.
        if (sample < started || sample > now || now - sample >= 10_000 || sample <= lastSeen) return;
        // Resolve a completed absence before consuming the first returning packet.
        if (sample - (lastSeen < 0 ? started : lastSeen) >= ArrivalPolicy.MAX_GAP) {
            checkDeparture(sample,false);
            departure.resetWake();
        }
        ArrivalPolicy.Event event=policy.packet(sample,System.currentTimeMillis()-(now-sample));
        if(event!=null){
            if(event.window==null)ProbeStore.log(this,"Arrival outside schedule. Event consumed.");
            else if(!LockState.ready(this))ProbeStore.log(this,"Accessibility disconnected. Skipping this arrival.");
            else LockState.prepare(this,event.window);
        }
        boolean gap = lastSeen >= 0 && sample - lastSeen >= 30_000;
        if (lastSeen < 0 || missing || gap) {
            ProbeStore.log(this, "Beacon " + (lastSeen < 0 ? "detected" : "detected again") + " " + result.getRssi() + " dBm"
                + (gap ? ", gap of " + ((sample - lastSeen) / 1000) + " seconds" : ""));
            update("Receiving home beacon");
        }
        lastRssi = result.getRssi();
        lastSeen = Math.max(lastSeen, sample); missing = false; count++;
        checkDeparture(now,true);
        if (now - lastSaved >= 1000) {
            ProbeStore.seen(this, result.getRssi(), count); lastSaved = now;
        }
        if (now - lastSample >= 30_000) {
            ProbeStore.log(this, "Signal received, " + result.getRssi() + " dBm, samples this session: " + count);
            lastSample = now;
        }
    }

    private void update(String next) {
        status = next; ProbeStore.state(this, next);
    }
    private Notification notification() {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, SetupActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.watch)
            .setContentTitle(getString(R.string.app_name))
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).build();
    }
    private void stopScan() {
        if (scanning && scanner != null) {
            try { scanner.stopScan(callback); }
            catch (SecurityException ignored) { /* Permission can be revoked during a scan. */ }
            catch (IllegalStateException ignored) { /* Bluetooth may have been turned off. */ }
        }
        scanning = false;
    }
    @Override public void onTaskRemoved(Intent root) {
        ProbeStore.log(this, "App dismissed. Keeping detection active.");
        super.onTaskRemoved(root);
    }
    @Override public void onDestroy() {
        alive=false;
        if(current==this)current=null;
        handler.removeCallbacksAndMessages(null); stopScan(); unregisterReceiver(changes); unregisterReceiver(screenOff);
        ProbeStore.prefs(this).edit().putBoolean("active", false).apply();
        ProbeStore.state(this, "Detection stopped"); ProbeStore.log(this, "Service stopped");
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
