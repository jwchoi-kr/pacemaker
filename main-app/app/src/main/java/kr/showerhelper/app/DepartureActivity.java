package kr.showerhelper.app;

import android.app.Activity;
import android.os.*;
import android.view.View;
import android.widget.TextView;

public class DepartureActivity extends Activity {
    static boolean visible;
    private TextView beaconStatus;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable check = new Runnable() {
        public void run() {
            if (!LockState.departureLocked(DepartureActivity.this)) finish();
            else {
                String status = getString(R.string.departure_beacon_status, BeaconService.receptionStatus());
                if (!status.contentEquals(beaconStatus.getText())) beaconStatus.setText(status);
                handler.postDelayed(this, 500);
            }
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Face.PAPER);
        getWindow().setNavigationBarColor(Face.PAPER);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(R.layout.departure_lock_screen);
        beaconStatus = findViewById(R.id.departure_beacon);
    }
    @Override protected void onResume() { super.onResume(); visible=true; check.run(); }
    @Override protected void onPause() { visible=false; handler.removeCallbacks(check); super.onPause(); ShowerAccessibilityService.requestCheck(); }
    @Override public void onBackPressed() { if (!LockState.departureLocked(this)) super.onBackPressed(); }
}
