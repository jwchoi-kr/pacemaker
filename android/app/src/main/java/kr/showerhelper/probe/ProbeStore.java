package kr.showerhelper.probe;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class ProbeStore {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("probe", Context.MODE_PRIVATE); }
    static synchronized void log(Context c, String message) {
        SharedPreferences p = prefs(c);
        String line = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.KOREA).format(new Date()) + "  " + message;
        String[] old = p.getString("events", "").split("\n");
        StringBuilder lines = new StringBuilder(line);
        for (int i = 0; i < Math.min(old.length, 149); i++) {
            if (!old[i].isEmpty()) lines.append('\n').append(old[i]);
        }
        // Commit infrequent lifecycle events so task removal does not lose them.
        p.edit().putString("events", lines.toString()).commit();
    }
    static void state(Context c, String text) {
        prefs(c).edit().putString("status", text).putLong("heartbeat", System.currentTimeMillis()).apply();
    }
    static void seen(Context c, int rssi, long count) {
        prefs(c).edit().putLong("lastSeen", System.currentTimeMillis())
            .putLong("lastSeenElapsed", SystemClock.elapsedRealtime()).putInt("rssi", rssi)
            .putLong("count", count).apply();
    }
}
