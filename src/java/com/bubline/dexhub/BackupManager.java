package com.bubline.dexhub;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class BackupManager {

    private static final int BACKUP_VERSION = 5;
    private static final String BACKUP_FILENAME = "backup.json";

    public static class BackupInfo {
        public final boolean exists;
        public final int entryCount;
        public final String exportedAt;
        public final String path;

        public BackupInfo(boolean exists, int entryCount, String exportedAt, String path) {
            this.exists = exists;
            this.entryCount = entryCount;
            this.exportedAt = exportedAt;
            this.path = path;
        }
    }

    public static File getBackupFile(Context ctx) {
        try {
            File extDir = new File(Environment.getExternalStorageDirectory(), "DreamDeck");
            if (extDir.exists() || extDir.mkdirs()) {
                if (extDir.canWrite()) {
                    return new File(extDir, BACKUP_FILENAME);
                }
            }
        } catch (Throwable ignored) {}
        File fallback = ctx.getExternalFilesDir(null);
        if (fallback == null) fallback = ctx.getFilesDir();
        if (!fallback.exists()) fallback.mkdirs();
        return new File(fallback, BACKUP_FILENAME);
    }

    private static boolean shouldSkipKey(String key) {
        if (key == null || key.isEmpty()) return true;
        if ("sgdb_api_key".equals(key)) return true;
        if ("ra_api_key".equals(key)) return true;
        if ("ss_pass".equals(key) || "ss_dev_pass".equals(key)) return true;
        if ("guest_pin_hash".equals(key) || "guest_pin_salt".equals(key)) return true;
        if (key.startsWith("active_session_")) return true;
        if (key.startsWith("trailer_miss_")) return true;
        return false;
    }

    public static String exportBackup(Context ctx) throws Exception {
        SharedPreferences sp = DeXAutoService.getPrefs(ctx);
        Map<String, ?> all = sp.getAll();

        JSONObject root = new JSONObject();
        root.put("version", BACKUP_VERSION);
        String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        root.put("exportedAt", ts);

        JSONObject data = new JSONObject();
        int count = 0;
        for (Map.Entry<String, ?> e : all.entrySet()) {
            String key = e.getKey();
            Object val = e.getValue();
            if (shouldSkipKey(key) || val == null) continue;

            JSONObject entry = new JSONObject();
            if (val instanceof Boolean) {
                entry.put("t", "b");
                entry.put("v", ((Boolean) val).booleanValue());
            } else if (val instanceof Integer) {
                entry.put("t", "i");
                entry.put("v", ((Integer) val).intValue());
            } else if (val instanceof Long) {
                entry.put("t", "l");
                entry.put("v", ((Long) val).longValue());
            } else if (val instanceof String) {
                entry.put("t", "s");
                entry.put("v", (String) val);
            } else if (val instanceof Set<?>) {
                entry.put("t", "ss");
                JSONArray arr = new JSONArray();
                for (Object item : (Set<?>) val) {
                    if (item instanceof String) arr.put((String) item);
                }
                entry.put("v", arr);
            } else {
                continue;
            }
            data.put(key, entry);
            count++;
        }
        root.put("entryCount", count);
        root.put("entries", data);

        File file = getBackupFile(ctx);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        File tmp = new File(parent, BACKUP_FILENAME + ".tmp");
        byte[] bytes = root.toString(2).getBytes(StandardCharsets.UTF_8);
        FileOutputStream fos = new FileOutputStream(tmp);
        try {
            fos.write(bytes);
            fos.flush();
        } finally {
            try { fos.close(); } catch (Throwable ignored) {}
        }
        if (file.exists()) file.delete();
        if (!tmp.renameTo(file)) {
            FileOutputStream fos2 = new FileOutputStream(file);
            try {
                fos2.write(bytes);
                fos2.flush();
            } finally {
                try { fos2.close(); } catch (Throwable ignored) {}
            }
            tmp.delete();
        }
        return "Saved " + count + " entries to " + file.getAbsolutePath();
    }

    public static BackupInfo inspectBackup(Context ctx) {
        File file = getBackupFile(ctx);
        if (!file.exists() || !file.isFile() || file.length() == 0L) {
            return new BackupInfo(false, 0, "", file.getAbsolutePath());
        }
        try {
            String text = readFileUtf8(file);
            JSONObject root = new JSONObject(text);
            JSONObject entries = root.optJSONObject("entries");
            int count = (entries != null) ? entries.length() : root.optInt("entryCount", 0);
            String ts = root.optString("exportedAt", "Unknown date");
            return new BackupInfo(true, count, ts, file.getAbsolutePath());
        } catch (Throwable t) {
            return new BackupInfo(false, 0, "Invalid JSON", file.getAbsolutePath());
        }
    }

    public static int importBackup(Context ctx) throws Exception {
        File file = getBackupFile(ctx);
        if (!file.exists() || !file.isFile()) {
            throw new IllegalStateException("Backup file not found at " + file.getAbsolutePath());
        }
        String text = readFileUtf8(file);
        JSONObject root = new JSONObject(text);
        JSONObject entries = root.optJSONObject("entries");
        if (entries == null) {
            throw new IllegalStateException("Backup JSON missing entries object");
        }

        SharedPreferences sp = DeXAutoService.getPrefs(ctx);
        SharedPreferences.Editor ed = sp.edit();
        int restored = 0;

        Iterator<String> keys = entries.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (shouldSkipKey(key)) continue;
            JSONObject item = entries.optJSONObject(key);
            if (item == null) continue;
            String type = item.optString("t", "");
            if ("b".equals(type)) {
                ed.putBoolean(key, item.optBoolean("v", false));
                restored++;
            } else if ("i".equals(type)) {
                ed.putInt(key, item.optInt("v", 0));
                restored++;
            } else if ("l".equals(type)) {
                ed.putLong(key, item.optLong("v", 0L));
                restored++;
            } else if ("s".equals(type)) {
                ed.putString(key, item.optString("v", ""));
                restored++;
            } else if ("ss".equals(type)) {
                JSONArray arr = item.optJSONArray("v");
                Set<String> set = new HashSet<String>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        String s = arr.optString(i, null);
                        if (s != null) set.add(s);
                    }
                }
                ed.putStringSet(key, set);
                restored++;
            }
        }
        if (!ed.commit()) {
            throw new IllegalStateException("Failed to commit restored preferences");
        }
        return restored;
    }

    private static String readFileUtf8(File file) throws Exception {
        FileInputStream fis = new FileInputStream(file);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
        } finally {
            try { fis.close(); } catch (Throwable ignored) {}
        }
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }
}
