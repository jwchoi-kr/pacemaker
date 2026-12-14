package kr.showerhelper.probe;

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
    static final String STOP = "kr.showerhelper.probe.STOP";
    private static final int NOTICE = 10;
    private static final String CHANNEL = "beacon_probe";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private boolean scanning, missing, failed;
    private long started, lastSeen = -1, count, lastSaved, lastSample;
    private String status = "준비 중";

    private final ScanCallback callback = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult result) { accept(result); }
        @Override public void onBatchScanResults(List<ScanResult> results) {
            for (ScanResult result : results) accept(result);
        }
        @Override public void onScanFailed(int error) {
            handler.post(() -> {
                scanning = false; failed = true;
                update("스캔 오류 " + error + " · 중지 후 다시 시작하세요");
                ProbeStore.log(BeaconService.this, status);
            });
        }
    };
    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) {
            ProbeStore.log(c, "블루투스/위치 설정 변경 · 수신 연속성 초기화");
            stopScan(); failed = false; lastSeen = -1; missing = false;
            reconcile();
        }
    };
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            reconcile();
            long now = SystemClock.elapsedRealtime();
            if (scanning && now - (lastSeen < 0 ? started : lastSeen) >= 30_000 && !missing) {
                missing = true;
                update("30초 이상 미수신 · 외출 여부는 알 수 없음");
                ProbeStore.log(BeaconService.this, status);
            }
            ProbeStore.prefs(BeaconService.this).edit()
                .putLong("heartbeat", System.currentTimeMillis()).apply();
            handler.postDelayed(this, 5000);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(CHANNEL, "비콘 감지 테스트", NotificationManager.IMPORTANCE_LOW));
        IntentFilter filter = new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED);
        filter.addAction(LocationManager.MODE_CHANGED_ACTION);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(changes, filter, Context.RECEIVER_EXPORTED);
        else registerReceiver(changes, filter);
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent != null && STOP.equals(intent.getAction())) {
            ProbeStore.log(this, "사용자가 감지 중지");
            stopSelf(); return START_NOT_STICKY;
        }
        try {
            startForeground(NOTICE, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                | ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        } catch (RuntimeException e) {
            ProbeStore.log(this, "서비스 시작 불가: " + e.getClass().getSimpleName());
            ProbeStore.state(this, "시작 실패 · 앱을 열어 권한/위치를 확인하세요");
            stopSelf(); return START_NOT_STICKY;
        }
        ProbeStore.log(this, intent == null ? "서비스 재시작 · 감지 공백은 외출로 판단하지 않음" : "감지 시작 요청");
        ProbeStore.prefs(this).edit().putBoolean("active", true).apply();
        handler.removeCallbacks(tick);
        handler.post(tick);
        return START_STICKY;
    }

    private void reconcile() {
        String unavailable = unavailable();
        if (unavailable != null) {
            stopScan(); lastSeen = -1; missing = false;
            if (!unavailable.equals(status)) {
                update(unavailable); ProbeStore.log(this, unavailable);
            }
            return;
        }
        if (scanning || failed) return;
        try {
            scanner = getSystemService(BluetoothManager.class).getAdapter().getBluetoothLeScanner();
            if (scanner == null) { update("스캐너 준비 안 됨"); return; }
            ScanFilter filter = new ScanFilter.Builder()
                .setManufacturerData(BeaconProtocol.COMPANY, BeaconProtocol.filter()).build();
            ScanSettings settings = new ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).setReportDelay(0).build();
            started = SystemClock.elapsedRealtime();
            lastSeen = -1; missing = false; scanning = true;
            scanner.startScan(Collections.singletonList(filter), settings, callback);
            update("감지 중 · 첫 신호 대기");
            ProbeStore.log(this, "필터 스캔 시작 · 화면 꺼짐 테스트 가능");
        } catch (SecurityException e) {
            scanning = false; failed = true;
            update("스캔 권한이 변경됨 · 앱 설정에서 확인하세요");
            ProbeStore.log(this, status);
        } catch (RuntimeException e) {
            scanning = false; failed = true;
            update("스캔 시작 실패: " + e.getClass().getSimpleName());
            ProbeStore.log(this, status);
        }
    }

    private String unavailable() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
            || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            return "권한 없음 · 앱을 열어 권한을 허용하세요";
        BluetoothAdapter adapter = getSystemService(BluetoothManager.class).getAdapter();
        if (adapter == null || !adapter.isEnabled()) return "블루투스 꺼짐 · 관측 불가";
        if (!getSystemService(LocationManager.class).isLocationEnabled()) return "위치 기능 꺼짐 · 관측 불가";
        return null;
    }

    private void accept(ScanResult result) {
        if (!scanning || result.getScanRecord() == null) return;
        if (!BeaconProtocol.matches(result.getScanRecord().getManufacturerSpecificData(BeaconProtocol.COMPANY))) return;
        long now = SystemClock.elapsedRealtime();
        long sample = result.getTimestampNanos() / 1_000_000;
        // Late cached/batched results must not look like a fresh arrival.
        if (sample < started || sample > now || now - sample > 30_000) return;
        boolean gap = lastSeen >= 0 && sample - lastSeen >= 30_000;
        if (lastSeen < 0 || missing || gap) {
            ProbeStore.log(this, "비콘 " + (lastSeen < 0 ? "발견" : "재감지") + " · " + result.getRssi() + " dBm"
                + (gap ? " · 이전 수신 이후 " + ((sample - lastSeen) / 1000) + "초 공백" : ""));
            update("우리 비콘 수신 중");
        }
        lastSeen = Math.max(lastSeen, sample); missing = false; count++;
        if (now - lastSaved >= 1000) {
            ProbeStore.seen(this, result.getRssi(), count); lastSaved = now;
        }
        if (now - lastSample >= 30_000) {
            ProbeStore.log(this, "수신 확인 · " + result.getRssi() + " dBm · 이번 실행 " + count + "회");
            lastSample = now;
        }
    }

    private void update(String next) {
        status = next; ProbeStore.state(this, next);
        getSystemService(NotificationManager.class).notify(NOTICE, notification());
    }
    private Notification notification() {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, BeaconService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_beacon)
            .setContentTitle("Shower · 귀가 감지 테스트 중").setContentText(status)
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null, "감지 중지", stop).build()).build();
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
        ProbeStore.log(this, "최근 앱에서 화면 제거됨 · 감지 서비스 유지 요청");
        super.onTaskRemoved(root);
    }
    @Override public void onDestroy() {
        handler.removeCallbacksAndMessages(null); stopScan(); unregisterReceiver(changes);
        ProbeStore.prefs(this).edit().putBoolean("active", false).apply();
        ProbeStore.state(this, "감지 중지됨"); ProbeStore.log(this, "서비스 종료");
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
