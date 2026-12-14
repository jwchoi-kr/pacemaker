package kr.showerhelper.probe;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView summary, events;
    private final Runnable refresh = new Runnable() {
        @Override public void run() { render(); handler.postDelayed(this, 1000); }
    };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView scroll = new ScrollView(this);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL); column.setPadding(dp(24), dp(40), dp(24), dp(36));
        column.setBackgroundColor(0xfff4f7f5);
        scroll.setFillViewport(true); scroll.addView(column); setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        label(column, "SHOWER HELPER", 13, 0xff177b70);
        label(column, "귀가 감지 테스트", 28, 0xff172c28);
        label(column, "잠금 없이 비콘 수신만 확인합니다.\n‘모두 닫기’ 후에도 수신 기록이 남는지 확인하세요.", 16, 0xff4f625e);
        summary = label(column, "", 17, 0xff172c28);
        button(column, "감지 시작", this::start);
        button(column, "감지 중지", () -> {
            stopService(new Intent(this, BeaconService.class));
            ProbeStore.prefs(this).edit().putBoolean("active", false).apply();
            ProbeStore.state(this, "사용자가 감지 중지");
            ProbeStore.log(this, "화면에서 감지 중지 요청"); render();
        });
        button(column, "앱 설정 · 배터리 / 권한", () -> startActivity(
            new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        button(column, "블루투스 설정", () -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        button(column, "위치 설정", () -> startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
        button(column, "기록 복사", () -> {
            String report = "Shower Probe 0.1\n" + Build.MANUFACTURER + " " + Build.MODEL
                + " / Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n"
                + summary.getText() + "\n\n" + ProbeStore.prefs(this).getString("events", "");
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("비콘 테스트 기록", report));
            Toast.makeText(this, "기록을 복사했어요", Toast.LENGTH_SHORT).show();
        });
        label(column, "확인할 비콘", 18, 0xff172c28);
        label(column, BeaconProtocol.UUID + "\nMajor 1 · Minor 1", 13, 0xff4f625e);
        label(column, "테스트 순서", 18, 0xff172c28);
        label(column, "① 감지 시작 → 정확한 위치·주변 기기·알림 허용\n"
            + "② 수신 확인 → 최근 앱에서 모두 닫기 → 화면 끄기\n"
            + "③ 비콘 전원 1분 끄기 → 다시 켜고 1분 대기\n"
            + "④ 앱 다시 열기 → 닫혀 있던 시간의 미수신·재감지 기록 확인\n\n"
            + "문제가 있으면 배터리 설정을 ‘제한 없음’으로 바꾸고 반복하세요. "
            + "이 앱은 검증을 위해 저지연 스캔을 사용하므로 테스트 후 감지 중지를 누르세요.", 15, 0xff4f625e);
        label(column, "최근 기록 · 최신순", 18, 0xff172c28);
        events = label(column, "", 13, 0xff243f38);
        events.setTextIsSelectable(true);
    }

    private void start() {
        ArrayList<String> missing = new ArrayList<>();
        String[] required = { Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION };
        for (String permission : required) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) missing.add(permission);
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            missing.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!missing.isEmpty()) { requestPermissions(missing.toArray(new String[0]), 1); return; }
        launchService();
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(requestCode, permissions, grants);
        if (requestCode != 1) return;
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
            || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "앱 설정에서 주변 기기와 정확한 위치를 허용하세요", Toast.LENGTH_LONG).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "상시 알림 확인을 위해 알림 권한도 허용해 주세요", Toast.LENGTH_LONG).show();
        }
        launchService();
    }
    private void launchService() {
        if (!getSystemService(android.location.LocationManager.class).isLocationEnabled()) {
            Toast.makeText(this, "먼저 위치 기능을 켜고 다시 시작하세요", Toast.LENGTH_LONG).show(); return;
        }
        try { startForegroundService(new Intent(this, BeaconService.class)); }
        catch (RuntimeException e) {
            ProbeStore.log(this, "시작 요청 실패: " + e.getClass().getSimpleName());
            Toast.makeText(this, "시작 실패 · 권한과 설정을 확인하세요", Toast.LENGTH_LONG).show();
        }
    }
    private void render() {
        if (summary == null) return;
        android.content.SharedPreferences p = ProbeStore.prefs(this);
        long last = p.getLong("lastSeen", 0), beat = p.getLong("heartbeat", 0);
        String seen = last == 0 ? "아직 없음" : time(last) + " · " + p.getInt("rssi", 0) + " dBm";
        summary.setText("마지막 상태: " + p.getString("status", "감지를 시작하세요")
            + "\n마지막 수신: " + seen + "\n서비스 기록 갱신: " + (beat == 0 ? "없음" : time(beat))
            + "\n수신 횟수(마지막 저장): " + p.getLong("count", 0)
            + "\n\n" + Build.MODEL + " · Android " + Build.VERSION.RELEASE
            + "\n※ 상태는 마지막 기록입니다. 기록 시각이 멈췄다면 감지 유지 여부를 확인하세요.");
        events.setText(p.getString("events", "감지 시작을 누르면 기록됩니다."));
    }
    private String time(long millis) { return new SimpleDateFormat("MM-dd HH:mm:ss", Locale.KOREA).format(new Date(millis)); }
    private TextView label(LinearLayout parent, String text, int size, int color) {
        TextView view = new TextView(this); view.setText(text); view.setTextSize(size); view.setTextColor(color);
        view.setPadding(0, dp(8), 0, dp(12)); parent.addView(view); return view;
    }
    private void button(LinearLayout parent, String text, Runnable action) {
        Button button = new Button(this); button.setText(text); button.setAllCaps(false);
        parent.addView(button, new LinearLayout.LayoutParams(-1, dp(54)));
        button.setOnClickListener(v -> action.run());
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override public void onResume() { super.onResume(); handler.post(refresh); }
    @Override public void onPause() { handler.removeCallbacks(refresh); super.onPause(); }
}
