package com.bubline.dexhub;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Rich per-game metadata (cached in meta.json alongside artwork) plus per-game launch overrides.
 */
public class GameMetadata {

    public String title = "";
    public String description = "";
    public String releaseYear = "";
    public String genre = "";
    public String developer = "";
    public String players = "";
    public int rating = -1; // 0..100
    public String systemName = "";
    public String source = "";

    public boolean hasRichInfo() {
        return !description.isEmpty() || !releaseYear.isEmpty() || !genre.isEmpty()
            || !developer.isEmpty() || rating >= 0;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("title", title);
            o.put("description", description);
            o.put("releaseYear", releaseYear);
            o.put("genre", genre);
            o.put("developer", developer);
            o.put("players", players);
            o.put("rating", rating);
            o.put("systemName", systemName);
            o.put("source", source);
        } catch (Throwable ignored) {}
        return o;
    }

    public static GameMetadata fromJson(JSONObject o) {
        GameMetadata m = new GameMetadata();
        if (o == null) return m;
        m.title = o.optString("title", "");
        m.description = o.optString("description", "");
        m.releaseYear = o.optString("releaseYear", "");
        m.genre = o.optString("genre", "");
        m.developer = o.optString("developer", "");
        m.players = o.optString("players", "");
        m.rating = o.optInt("rating", -1);
        m.systemName = o.optString("systemName", "");
        m.source = o.optString("source", "");
        return m;
    }

    public static GameMetadata load(String pkg) {
        File f = ArtworkScraper.resolveMetaFile(pkg);
        if (f == null || !f.exists() || f.length() <= 2L) return new GameMetadata();
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(f);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int r;
            while ((r = fis.read(buf)) != -1) {
                baos.write(buf, 0, r);
            }
            return fromJson(new JSONObject(new String(baos.toByteArray(), StandardCharsets.UTF_8)));
        } catch (Throwable t) {
            return new GameMetadata();
        } finally {
            if (fis != null) {
                try { fis.close(); } catch (Throwable ignored) {}
            }
        }
    }

    public static void save(String pkg, GameMetadata meta) {
        if (pkg == null || meta == null) return;
        File dir = ArtworkScraper.ensurePkgDirPublic(pkg);
        if (dir == null) return;
        FileOutputStream fos = null;
        try {
            File target = new File(dir, "meta.json");
            fos = new FileOutputStream(target);
            fos.write(meta.toJson().toString(2).getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Throwable ignored) {}
            }
        }
    }

    // --- Per-Game Launch Settings (stored in SharedPreferences, -1 = Global default) ---
    public static class LaunchSettings {
        /** -1 = Global, 0 = Windowed, 1 = Fullscreen */
        public int fullscreen = -1;
        /** -1 = Global, 0 = Phone Speaker, 1 = HDMI/Monitor */
        public int audio = -1;
        /** -1 = Global, 0 = Auto, 1 = Xbox/S9, 2 = PlayStation */
        public int glyphs = -1;
        /** -1 = Global, 10..100 = percent */
        public int brightness = -1;

        public boolean hasAnyOverride() {
            return fullscreen != -1 || audio != -1 || glyphs != -1 || brightness != -1;
        }
    }

    private static final String PREF_PREFIX = "launch_cfg_";

    public static LaunchSettings getLaunchSettings(Context ctx, String pkg) {
        LaunchSettings ls = new LaunchSettings();
        if (ctx == null || pkg == null || pkg.isEmpty()) return ls;
        try {
            SharedPreferences sp = DeXAutoService.getPrefs(ctx);
            String raw = sp.getString(PREF_PREFIX + pkg, "");
            if (raw != null && !raw.isEmpty()) {
                JSONObject o = new JSONObject(raw);
                ls.fullscreen = o.optInt("fs", -1);
                ls.audio = o.optInt("au", -1);
                ls.glyphs = o.optInt("gl", -1);
                ls.brightness = o.optInt("br", -1);
            }
        } catch (Throwable ignored) {}
        return ls;
    }

    public static void setLaunchSettings(Context ctx, String pkg, LaunchSettings ls) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return;
        SharedPreferences.Editor ed = DeXAutoService.getPrefs(ctx).edit();
        if (ls == null || !ls.hasAnyOverride()) {
            ed.remove(PREF_PREFIX + pkg).apply();
            return;
        }
        try {
            JSONObject o = new JSONObject();
            o.put("fs", ls.fullscreen);
            o.put("au", ls.audio);
            o.put("gl", ls.glyphs);
            o.put("br", ls.brightness);
            ed.putString(PREF_PREFIX + pkg, o.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static void clearLaunchSettings(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return;
        DeXAutoService.getPrefs(ctx).edit().remove(PREF_PREFIX + pkg).apply();
    }
}
