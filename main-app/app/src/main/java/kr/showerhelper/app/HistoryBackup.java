package kr.showerhelper.app;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.Toast;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

final class HistoryBackup {
    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final String UNKNOWN = "완료 여부 미상";
    private static final String FOLDER = Environment.DIRECTORY_DOWNLOADS + "/ShowerHelper/";
    private static final String FORMAT = "shower-helper/history/1";

    private static SharedPreferences meta(Context c) {
        return c.getSharedPreferences("history-backup", Context.MODE_PRIVATE);
    }

    static void schedule(Context context) {
        Context c = context.getApplicationContext();
        worker.execute(() -> {
            try {
                save(c);
                meta(c).edit().remove("error").apply();
            } catch (Exception e) {
                Log.w("HistoryBackup", "Could not save history", e);
                meta(c).edit().putBoolean("error", true).apply();
            }
        });
    }

    static String status(Context c) {
        SharedPreferences m = meta(c);
        if (m.getBoolean("error", false)) return "Backup failed";
        return m.contains("uri") ? "Backed up" : "";
    }

    private static void save(Context c) throws Exception {
        SharedPreferences p = LockState.prefs(c);
        JSONArray rows = new JSONArray();
        for (String key : new TreeSet<>(p.getStringSet("consumed", Collections.emptySet()))) {
            String state = p.getString("missionState/" + key, UNKNOWN);
            JSONObject row = new JSONObject().put("id", key).put("state", state);
            if ("완료".equals(state)) {
                row.put("duration", p.getLong("missionDuration/" + key, 0));
                row.put("end", p.getLong("missionEnd/" + key, 0));
            }
            rows.put(row);
        }
        if (rows.length() == 0) return;
        String data = new JSONObject().put("format", FORMAT).put("missions", rows).toString();
        ContentResolver resolver = c.getContentResolver();
        SharedPreferences m = meta(c);
        String old = m.getString("uri", null);
        if (old != null && data.equals(m.getString("snapshot", null))) {
            try (android.os.ParcelFileDescriptor fd = resolver.openFileDescriptor(Uri.parse(old), "r")) {
                if (fd != null && fd.getStatSize() == data.getBytes(StandardCharsets.UTF_8).length) return;
            } catch (FileNotFoundException ignored) { /* Recreate a removed file. */ }
        }
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, "ShowerHelper-" + System.currentTimeMillis() + ".json");
        values.put(MediaStore.Downloads.RELATIVE_PATH, FOLDER);
        values.put(MediaStore.Downloads.MIME_TYPE, "application/json");
        values.put(MediaStore.Downloads.IS_PENDING, 1);
        Uri file = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (file == null) throw new IOException("Cannot create backup");
        try {
            try (OutputStream out = resolver.openOutputStream(file, "w")) {
                if (out == null) throw new IOException("Cannot open backup");
                out.write(data.getBytes(StandardCharsets.UTF_8));
            }
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            if (resolver.update(file, values, null, null) != 1) throw new IOException("Cannot publish backup");
        } catch (Exception e) {
            resolver.delete(file, null, null);
            throw e;
        }
        if (m.edit().putString("snapshot", data).putString("uri", file.toString()).commit() && old != null)
            resolver.delete(Uri.parse(old), null, null);
    }

    static void restore(Activity a, Uri uri) {
        worker.execute(() -> {
            try (InputStream in = a.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException("Cannot open history");
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (bytes.size() + n > 8 * 1024 * 1024) throw new IOException("History too large");
                    bytes.write(buffer, 0, n);
                }
                JSONObject doc = new JSONObject(bytes.toString("UTF-8"));
                if (!FORMAT.equals(doc.getString("format"))) throw new IOException("Unknown format");
                JSONArray rows = doc.getJSONArray("missions");
                Set<String> ids = new HashSet<>();
                for (int i = 0; i < rows.length(); i++) {
                    JSONObject row = rows.getJSONObject(i);
                    String key = row.getString("id");
                    LocalDate.parse(key.startsWith("workout-") ? key.substring(8) : key);
                    if (!ids.add(key)) throw new IOException("Duplicate mission");
                    String state = row.getString("state");
                    if (!Arrays.asList("완료", "미완료", "진행 중", UNKNOWN).contains(state))
                        throw new IOException("Unknown state");
                    if ("완료".equals(state) && (row.getLong("duration") < 0 || row.getLong("end") <= 0))
                        throw new IOException("Invalid time");
                }
                a.runOnUiThread(() -> {
                    try {
                        merge(a, rows);
                        schedule(a);
                        toast(a, "Stats restored.");
                    } catch (Exception e) { toast(a, "Could not save stats."); }
                });
            } catch (Exception e) { a.runOnUiThread(() -> toast(a, "Could not read the backup file.")); }
        });
    }

    // All lock and mission changes run on the main thread.
    private static void merge(Context c, JSONArray rows) throws Exception {
        SharedPreferences p = LockState.prefs(c);
        SharedPreferences.Editor edit = p.edit();
        Set<String> consumed = new HashSet<>(p.getStringSet("consumed", Collections.emptySet()));
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String id = row.getString("id"), state = row.getString("state");
            consumed.add(id);
            String key = "missionState/" + id;
            String local = p.getString(key, UNKNOWN);
            if (id.equals(p.getString("currentMission", null)) || "완료".equals(local)) continue;
            if ("완료".equals(state)) {
                edit.putLong("missionDuration/" + id, row.getLong("duration"));
                edit.putLong("missionEnd/" + id, row.getLong("end"));
            } else if (!UNKNOWN.equals(local)) continue;
            edit.putString(key, "진행 중".equals(state) ? "미완료" : state);
        }
        if (!edit.putStringSet("consumed", consumed).commit()) throw new IOException("Cannot persist history");
    }

    private static void toast(Context c, String message) {
        Toast.makeText(c, message, Toast.LENGTH_SHORT).show();
    }
}
