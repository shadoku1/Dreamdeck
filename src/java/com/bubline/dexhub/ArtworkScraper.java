package com.bubline.dexhub;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ArtworkScraper {

    private static final String TAG = "BubScraper";
    public static final String BUB_MEDIA_ROOT = "/sdcard/BubLauncher/media";
    public static final String WAVE_MEDIA_ROOT = "/sdcard/WaveLauncher/game_media/android";
    public static final String KEY_FILE_PATH = "/sdcard/BubLauncher/steamgriddb.key";
    private static final String PREFS = "bubline_dex_prefs";
    private static final String PREF_SGDB_KEY = "sgdb_api_key";

    private static final int TIMEOUT_MS = 8000;
    private static final long POLITE_DELAY_MS = 300L;
    private static final String[] SKIP_EMU_KEYWORDS = {
        "retroarch", "ppsspp", "yuzu", "eden", "citron", "azahar", "aethersx2", "nethersx2",
        "duckstation", "melonds", "drastic", "flycast", "vita3k", "winlator", "cemu", "rpcs"
    };

    private static boolean shouldSkipScrape(String pkg) {
        if (pkg == null) return true;
        String low = pkg.toLowerCase(Locale.US);
        if (low.startsWith("rom_")) return false;
        if (low.equals("dev.nxnative.android.peanuts") || low.equals("org.dolphinemu.dolphinemu")) {
            return true;
        }
        for (String kw : SKIP_EMU_KEYWORDS) {
            if (low.contains(kw)) return true;
        }
        return false;
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static volatile boolean running = false;
    private static volatile File appMediaRoot = null;

    public static void init(Context ctx) {
        if (ctx == null) return;
        Context app = ctx.getApplicationContext();
        File root = null;
        try {
            File ext = app.getExternalFilesDir("media");
            if (ext != null && (ext.exists() || ext.mkdirs())) {
                root = ext;
            }
        } catch (Throwable ignored) {}
        if (root == null) {
            File priv = new File(app.getFilesDir(), "media");
            if (!priv.exists()) priv.mkdirs();
            root = priv;
        }
        appMediaRoot = root;
    }

    public static class MediaPaths {
        public final String portraitGrid;
        public final String wideGrid;
        public final String logo;
        public final String heroBg;

        public MediaPaths(String portraitGrid, String wideGrid, String logo, String heroBg) {
            this.portraitGrid = portraitGrid;
            this.wideGrid = wideGrid;
            this.logo = logo;
            this.heroBg = heroBg;
        }

        public boolean needsScrape() {
            return (portraitGrid == null && logo == null) || heroBg == null;
        }

        public boolean hasPortraitArt() {
            return portraitGrid != null;
        }

        public boolean hasWideArt() {
            return wideGrid != null;
        }
    }

    public static class ScrapeTarget {
        public final String pkg;
        public final String title;

        public ScrapeTarget(String pkg, String title) {
            this.pkg = pkg;
            this.title = title;
        }
    }

    public interface ScrapeCallback {
        void onGameUpdated(String pkg, MediaPaths paths);
        void onComplete(int updatedCount, int totalChecked);
    }

    public static boolean isRunning() {
        return running;
    }

    public static String getApiKey(Context ctx) {
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String key = sp.getString(PREF_SGDB_KEY, "");
        if (key != null && !key.trim().isEmpty()) {
            return key.trim();
        }
        File f = new File(KEY_FILE_PATH);
        if (f.exists() && f.isFile() && f.length() > 0 && f.length() < 4096) {
            BufferedReader br = null;
            try {
                br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8));
                String line = br.readLine();
                if (line != null && !line.trim().isEmpty()) {
                    return line.trim();
                }
            } catch (Throwable ignored) {
            } finally {
                if (br != null) {
                    try { br.close(); } catch (Throwable ignored) {}
                }
            }
        }
        return "";
    }

    public static boolean hasApiKey(Context ctx) {
        return !getApiKey(ctx).isEmpty();
    }

    public static void setApiKey(Context ctx, String rawKey) {
        String key = (rawKey != null) ? rawKey.trim() : "";
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(PREF_SGDB_KEY, key).apply();
        try {
            File f = new File(KEY_FILE_PATH);
            if (key.isEmpty()) {
                if (f.exists()) f.delete();
            } else {
                File parent = f.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                FileOutputStream fos = new FileOutputStream(f);
                fos.write(key.getBytes(StandardCharsets.UTF_8));
                fos.close();
            }
        } catch (Throwable ignored) {}
    }

    public static MediaPaths resolveMedia(String pkg) {
        return resolveMedia(pkg, true);
    }

    public static MediaPaths resolveMedia(String pkg, boolean allowWaveFallback) {
        String portrait = null;
        String wide = null;
        String logo = null;
        String hero = null;

        // 1) Check BUB LAUNCHER's own scraped media cache first
        try {
            File bubDir = new File(BUB_MEDIA_ROOT, pkg);
            if (bubDir.exists() && bubDir.isDirectory()) {
                File[] files = bubDir.listFiles();
                if (files != null) {
                    for (File f : files) {
                        if (!f.isFile() || f.length() < 1024L) continue;
                        String n = f.getName().toLowerCase(Locale.US);
                        if (n.startsWith("grid_portrait.")) portrait = f.getAbsolutePath();
                        else if (n.startsWith("grid_wide.")) wide = f.getAbsolutePath();
                        else if (n.startsWith("logo.")) logo = f.getAbsolutePath();
                        else if (n.startsWith("hero.")) hero = f.getAbsolutePath();
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 2) Fill missing slots from app-scoped media cache (zero-permission storage)
        try {
            File root = appMediaRoot;
            if (root != null) {
                File appDir = new File(root, pkg);
                if (appDir.exists() && appDir.isDirectory()) {
                    File[] files = appDir.listFiles();
                    if (files != null) {
                        for (File f : files) {
                            if (!f.isFile() || f.length() < 1024L) continue;
                            String n = f.getName().toLowerCase(Locale.US);
                            if (portrait == null && n.startsWith("grid_portrait.")) portrait = f.getAbsolutePath();
                            else if (wide == null && n.startsWith("grid_wide.")) wide = f.getAbsolutePath();
                            else if (logo == null && n.startsWith("logo.")) logo = f.getAbsolutePath();
                            else if (hero == null && n.startsWith("hero.")) hero = f.getAbsolutePath();
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}

        // 3) Fill missing slots from Wave Launcher's local media (games only when allowWaveFallback is true)
        if (allowWaveFallback) try {
            File waveDir = new File(WAVE_MEDIA_ROOT, pkg);
            if (waveDir.exists() && waveDir.isDirectory()) {
                File[] files = waveDir.listFiles();
                if (files != null) {
                    String bestLogo = null;
                    long bestLogoLen = -1L;
                    String fallbackCover = null;
                    String bestBg = null;
                    long bestBgLen = -1L;

                    for (File f : files) {
                        if (!f.isFile() || f.length() == 0L) continue;
                        String n = f.getName().toLowerCase(Locale.US);
                        boolean isImg = n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".webp");
                        if (!isImg) continue;
                        if (n.startsWith("bg")) {
                            if (f.length() > bestBgLen) {
                                bestBgLen = f.length();
                                bestBg = f.getAbsolutePath();
                            }
                        } else if (n.startsWith("cover_")
                            && !n.contains("activity_icon")
                            && !n.contains("combined_fit")
                            && !n.contains("fg_fit")) {
                            if (f.length() > bestLogoLen) {
                                bestLogoLen = f.length();
                                bestLogo = f.getAbsolutePath();
                            }
                        } else if ((n.equals("cover.png") || n.equals("cover.jpg")) && f.length() != 45240L) {
                            fallbackCover = f.getAbsolutePath();
                        }
                    }

                    if (hero == null && bestBg != null) hero = bestBg;
                    if (logo == null && bestLogo != null) logo = bestLogo;
                    if (portrait == null && logo == null && fallbackCover != null) portrait = fallbackCover;
                }
            }
        } catch (Throwable ignored) {}

        return new MediaPaths(portrait, wide, logo, hero);
    }

    public static void scrapeTargetsAsync(final Context ctx, final List<ScrapeTarget> targets,
                                          final boolean forceOverwrite, final ScrapeCallback cb) {
        if (targets == null || targets.isEmpty()) {
            if (cb != null) UI.post(() -> cb.onComplete(0, 0));
            return;
        }
        init(ctx);
        final String apiKey = getApiKey(ctx);
        EXEC.execute(() -> {
            running = true;
            int updated = 0;
            int checked = 0;
            try {
                for (ScrapeTarget t : targets) {
                    if (t == null || t.pkg == null || t.title == null) continue;
                    if (shouldSkipScrape(t.pkg)) continue;
                    MediaPaths existing = resolveMedia(t.pkg);
                    if (!forceOverwrite && !existing.needsScrape()) continue;
                    checked++;

                    boolean gotAny = false;
                    // Engine 1: SteamGridDB v2 (when API key is configured)
                    if (!apiKey.isEmpty()) {
                        gotAny = scrapeViaSteamGridDb(t.pkg, t.title, apiKey, forceOverwrite, existing);
                    }
                    // Engine 2: Zero-key Steam Store Search + Valve CDN fallback
                    if (!gotAny || forceOverwrite) {
                        MediaPaths afterSgdb = resolveMedia(t.pkg);
                        if (forceOverwrite || afterSgdb.needsScrape()) {
                            boolean gotSteam = scrapeViaSteamStore(t.pkg, t.title, forceOverwrite, afterSgdb);
                            gotAny = gotAny || gotSteam;
                        }
                    }

                    if (gotAny) {
                        updated++;
                        final String fp = t.pkg;
                        final MediaPaths refreshed = resolveMedia(fp);
                        if (cb != null) {
                            UI.post(() -> cb.onGameUpdated(fp, refreshed));
                        }
                    }
                    try { Thread.sleep(POLITE_DELAY_MS); } catch (InterruptedException ie) { break; }
                }
            } finally {
                running = false;
                final int fUp = updated;
                final int fChk = checked;
                if (cb != null) {
                    UI.post(() -> cb.onComplete(fUp, fChk));
                }
            }
        });
    }

    private static boolean scrapeViaSteamGridDb(String pkg, String title, String apiKey,
                                                boolean forceOverwrite, MediaPaths existing) {
        try {
            int gameId = searchSgdbGameId(title, apiKey);
            if (gameId <= 0) {
                String cleaned = cleanTitle(title);
                if (!cleaned.equalsIgnoreCase(title)) {
                    gameId = searchSgdbGameId(cleaned, apiKey);
                }
            }
            if (gameId <= 0) return false;

            File dir = ensurePkgDir(pkg);
            if (dir == null) return false;

            boolean any = false;
            if (forceOverwrite || existing.portraitGrid == null) {
                String u = fetchSgdbFirstAssetUrl(
                    "https://www.steamgriddb.com/api/v2/grids/game/" + gameId + "?dimensions=600x900&types=static&nsfw=false",
                    apiKey);
                if (u != null && downloadImage(u, dir, "grid_portrait")) any = true;
            }
            if (forceOverwrite || existing.wideGrid == null) {
                String u = fetchSgdbFirstAssetUrl(
                    "https://www.steamgriddb.com/api/v2/grids/game/" + gameId + "?dimensions=920x430,460x215&types=static&nsfw=false",
                    apiKey);
                if (u != null && downloadImage(u, dir, "grid_wide")) any = true;
            }
            if (forceOverwrite || existing.heroBg == null) {
                String u = fetchSgdbFirstAssetUrl(
                    "https://www.steamgriddb.com/api/v2/heroes/game/" + gameId + "?types=static&nsfw=false",
                    apiKey);
                if (u != null && downloadImage(u, dir, "hero")) any = true;
            }
            if (forceOverwrite || existing.logo == null) {
                String u = fetchSgdbFirstAssetUrl(
                    "https://www.steamgriddb.com/api/v2/logos/game/" + gameId + "?types=static&nsfw=false",
                    apiKey);
                if (u != null && downloadImage(u, dir, "logo")) any = true;
            }
            return any;
        } catch (Throwable t) {
            Log.w(TAG, "SGDB scrape failed for " + title + ": " + t);
            return false;
        }
    }

    private static int searchSgdbGameId(String query, String apiKey) throws Exception {
        String enc = URLEncoder.encode(query, "UTF-8");
        String body = httpGetText("https://www.steamgriddb.com/api/v2/search/autocomplete/" + enc, apiKey);
        if (body == null) return -1;
        JSONObject root = new JSONObject(body);
        if (!root.optBoolean("success", false)) return -1;
        JSONArray data = root.optJSONArray("data");
        if (data == null || data.length() == 0) return -1;
        return pickBestMatchId(data, query);
    }

    private static String fetchSgdbFirstAssetUrl(String endpoint, String apiKey) {
        try {
            String body = httpGetText(endpoint, apiKey);
            if (body == null) return null;
            JSONObject root = new JSONObject(body);
            if (!root.optBoolean("success", false)) return null;
            JSONArray data = root.optJSONArray("data");
            if (data == null || data.length() == 0) return null;
            JSONObject first = data.optJSONObject(0);
            if (first == null) return null;
            String url = first.optString("url", null);
            return (url != null && !url.isEmpty()) ? url : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean scrapeViaSteamStore(String pkg, String title, boolean forceOverwrite, MediaPaths existing) {
        try {
            String q = cleanTitle(title);
            String enc = URLEncoder.encode(q, "UTF-8");
            String body = httpGetText("https://store.steampowered.com/api/storesearch/?term=" + enc + "&l=english&cc=US", null);
            if (body == null) return false;
            JSONObject root = new JSONObject(body);
            JSONArray items = root.optJSONArray("items");
            if (items == null || items.length() == 0) return false;

            int appId = pickBestMatchId(items, q);
            if (appId <= 0) return false;

            File dir = ensurePkgDir(pkg);
            if (dir == null) return false;

            String base = "https://cdn.cloudflare.steamstatic.com/steam/apps/" + appId + "/";
            boolean any = false;
            if (forceOverwrite || existing.portraitGrid == null) {
                if (downloadImage(base + "library_600x900_2x.jpg", dir, "grid_portrait")
                    || downloadImage(base + "library_600x900.jpg", dir, "grid_portrait")) {
                    any = true;
                }
            }
            if (forceOverwrite || existing.wideGrid == null) {
                if (downloadImage(base + "header.jpg", dir, "grid_wide")) any = true;
            }
            if (forceOverwrite || existing.heroBg == null) {
                if (downloadImage(base + "library_hero.jpg", dir, "hero")) any = true;
            }
            if (forceOverwrite || existing.logo == null) {
                if (downloadImage(base + "logo.png", dir, "logo")) any = true;
            }
            return any;
        } catch (Throwable t) {
            Log.w(TAG, "Steam CDN scrape failed for " + title + ": " + t);
            return false;
        }
    }

    private static String normalizeForMatch(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static boolean hasToken(String norm, String tok) {
        return (" " + norm + " ").contains(" " + tok + " ");
    }

    private static boolean isJunkExtra(String normName, String normQuery) {
        String[] junk = { "soundtrack", "ost", "artbook", "demo", "playtest", "dlc", "bundle" };
        for (String j : junk) {
            if (hasToken(normName, j) && !hasToken(normQuery, j)) return true;
        }
        return false;
    }

    private static int pickBestMatchId(JSONArray items, String query) {
        String normQ = normalizeForMatch(query);
        if (normQ.isEmpty()) return -1;
        Set<String> qWords = sigWords(query);
        String[] sequels = { "2", "3", "4", "ii", "iii", "iv" };

        int tier2Id = -1;
        int tier3Id = -1;
        int bestScore = Integer.MIN_VALUE;

        int limit = Math.min(items.length(), 10);
        for (int i = 0; i < limit; i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            int id = it.optInt("id", -1);
            String name = it.optString("name", "");
            if (id <= 0 || name.isEmpty()) continue;

            String normN = normalizeForMatch(name);
            // Tier 1: exact normalized title match
            if (normN.equals(normQ)) {
                return id;
            }
            if (isJunkExtra(normN, normQ)) continue;

            // Tier 2: exact match after stripping common edition suffixes
            if (tier2Id < 0 && normalizeForMatch(cleanTitle(name)).equals(normQ)) {
                tier2Id = id;
                continue;
            }

            // Tier 3: best word-overlap score (penalizing extra words and unrequested sequel tags)
            if (!hasWordOverlap(query, name)) continue;
            Set<String> nWords = sigWords(name);
            int shared = 0;
            int extra = 0;
            for (String w : nWords) {
                if (qWords.contains(w)) shared++;
                else extra++;
            }
            int score = shared * 10 - extra * 3;
            for (String sq : sequels) {
                if (hasToken(normN, sq) && !hasToken(normQ, sq)) {
                    score -= 15;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                tier3Id = id;
            }
        }
        if (tier2Id > 0) return tier2Id;
        return tier3Id;
    }

    private static boolean hasWordOverlap(String a, String b) {
        Set<String> wa = sigWords(a);
        Set<String> wb = sigWords(b);
        for (String w : wa) {
            if (wb.contains(w)) return true;
        }
        return false;
    }

    private static Set<String> sigWords(String s) {
        Set<String> set = new HashSet<String>();
        if (s == null) return set;
        String[] parts = s.toLowerCase(Locale.US).replaceAll("[^a-z0-9 ]", " ").split("\\s+");
        for (String p : parts) {
            if (p.length() >= 3 && !p.equals("the") && !p.equals("and") && !p.equals("for")) {
                set.add(p);
            }
        }
        return set;
    }

    private static String cleanTitle(String title) {
        if (title == null) return "";
        String s = title.replaceAll("\\([^)]*\\)", " ");
        s = s.replaceAll("(?i)\\b(remastered|hd|deluxe|paid|emulator|native|edition|recomp)\\b", " ");
        s = s.replace(":", " ").replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? title.trim() : s;
    }

    private static File ensurePkgDir(String pkg) {
        try {
            if (Environment.isExternalStorageManager()) {
                File dir = new File(BUB_MEDIA_ROOT, pkg);
                if (dir.exists() || dir.mkdirs()) return dir;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Shared media dir unavailable for " + pkg + ": " + t.getMessage());
        }
        try {
            File root = appMediaRoot;
            if (root != null) {
                File dir = new File(root, pkg);
                if (dir.exists() || dir.mkdirs()) return dir;
            }
        } catch (Throwable t) {
            Log.w(TAG, "App media dir unavailable for " + pkg + ": " + t.getMessage());
        }
        Log.w(TAG, "ensurePkgDir returned null for " + pkg + " (appMediaRoot=" + appMediaRoot + ")");
        return null;
    }

    private static String extFromUrl(String url) {
        String lower = url.toLowerCase(Locale.US);
        int q = lower.indexOf('?');
        if (q > 0) lower = lower.substring(0, q);
        if (lower.endsWith(".png")) return ".png";
        if (lower.endsWith(".webp")) return ".webp";
        return ".jpg";
    }

    private static String httpGetText(String urlStr, String bearerToken) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "BubLauncher/3.2");
            if (bearerToken != null && !bearerToken.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
            }
            int code = conn.getResponseCode();
            if (code != 200) return null;
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int r;
            while ((r = is.read(buf)) != -1) {
                baos.write(buf, 0, r);
            }
            is.close();
            return new String(baos.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static boolean downloadImage(String urlStr, File dir, String baseName) {
        HttpURLConnection conn = null;
        FileOutputStream fos = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "BubLauncher/3.2");
            int code = conn.getResponseCode();
            if (code != 200) return false;

            String ext = extFromUrl(urlStr);
            File target = new File(dir, baseName + ext);
            File tmp = new File(dir, baseName + ".tmp");
            InputStream is = conn.getInputStream();
            fos = new FileOutputStream(tmp);
            byte[] buf = new byte[8192];
            long total = 0L;
            int r;
            while ((r = is.read(buf)) != -1) {
                fos.write(buf, 0, r);
                total += r;
                if (total > 12L * 1024L * 1024L) { // 12 MB safety cap
                    throw new RuntimeException("Image too large");
                }
            }
            fos.close();
            fos = null;
            is.close();

            if (total < 1024L) {
                tmp.delete();
                return false;
            }
            // Remove older extensions for the same slot
            for (String oldExt : new String[] { ".png", ".jpg", ".webp" }) {
                File old = new File(dir, baseName + oldExt);
                if (old.exists() && !old.equals(target)) old.delete();
            }
            if (target.exists()) target.delete();
            return tmp.renameTo(target);
        } catch (Throwable t) {
            return false;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Throwable ignored) {}
            }
            if (conn != null) conn.disconnect();
        }
    }

    public static void shutdown() {
        // Keep static single-thread executor reusable across Activity restarts
    }
}
