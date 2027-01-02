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
import java.util.ArrayList;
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
        if (low.equals("dev.nxnative.android.peanuts") || low.equals("dev.nxnative.android")
            || low.equals("org.dolphinemu.dolphinemu")) {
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

    public static class ArtCandidate {
        public final String url;
        public final String thumbUrl;
        public final String label;
        public final String source;

        public ArtCandidate(String url, String thumbUrl, String label, String source) {
            this.url = url;
            this.thumbUrl = (thumbUrl != null && !thumbUrl.isEmpty()) ? thumbUrl : url;
            this.label = label;
            this.source = source;
        }
    }

    public interface CandidatesCallback {
        void onResults(List<ArtCandidate> results);
    }

    public interface SingleDownloadCallback {
        void onDone(boolean ok, MediaPaths refreshed);
    }

    public static class ScrapeTarget {
        public final String pkg;
        public final String title;
        public final int ssSystemId;
        public final String tag;

        public ScrapeTarget(String pkg, String title) {
            this(pkg, title, 0, "");
        }

        public ScrapeTarget(String pkg, String title, int ssSystemId) {
            this(pkg, title, ssSystemId, "");
        }

        public ScrapeTarget(String pkg, String title, int ssSystemId, String tag) {
            this.pkg = pkg;
            this.title = title;
            this.ssSystemId = ssSystemId;
            this.tag = (tag != null) ? tag : "";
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

    public static final int STATUS_NOT_SET = 0;
    public static final int STATUS_CHECKING = 1;
    public static final int STATUS_OK = 2;
    public static final int STATUS_AUTH_ERR = 3;
    public static final int STATUS_OFFLINE = 4;

    public interface KeyCheckCallback {
        void onResult(int status);
    }

    private static volatile String lastVerifiedKey = null;
    private static volatile int cachedKeyStatus = STATUS_NOT_SET;

    public static int getCachedKeyStatus(Context ctx) {
        String key = getApiKey(ctx);
        if (key.isEmpty()) return STATUS_NOT_SET;
        if (key.equals(lastVerifiedKey)) return cachedKeyStatus;
        return STATUS_CHECKING;
    }

    public static void invalidateKeyStatus() {
        lastVerifiedKey = null;
        cachedKeyStatus = STATUS_NOT_SET;
    }

    public static void verifyApiKeyAsync(final Context ctx, final KeyCheckCallback cb) {
        final String key = getApiKey(ctx);
        if (key.isEmpty()) {
            lastVerifiedKey = "";
            cachedKeyStatus = STATUS_NOT_SET;
            if (cb != null) UI.post(() -> cb.onResult(STATUS_NOT_SET));
            return;
        }
        Thread t = new Thread(() -> {
            int status = STATUS_OFFLINE;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL("https://www.steamgriddb.com/api/v2/search/autocomplete/mario").openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                conn.setRequestProperty("Authorization", "Bearer " + key);
                conn.setRequestProperty("User-Agent", "DreamDeck/8.0");
                int code = conn.getResponseCode();
                if (code == 401 || code == 403) {
                    status = STATUS_AUTH_ERR;
                } else if (code == 200) {
                    String body = readStreamText(conn.getInputStream());
                    if (body != null && new JSONObject(body).optBoolean("success", false)) {
                        status = STATUS_OK;
                    } else {
                        status = STATUS_AUTH_ERR;
                    }
                } else {
                    status = STATUS_OFFLINE;
                }
            } catch (Throwable ignored) {
                status = STATUS_OFFLINE;
            } finally {
                if (conn != null) conn.disconnect();
            }
            if (key.equals(getApiKey(ctx))) {
                lastVerifiedKey = key;
                cachedKeyStatus = status;
            }
            final int fs = status;
            if (cb != null) UI.post(() -> cb.onResult(fs));
        }, "sgdb-verify");
        t.setDaemon(true);
        t.start();
    }

    private static String readStreamText(InputStream is) {
        if (is == null) return null;
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            if (br != null) {
                try { br.close(); } catch (Throwable ignored) {}
            }
        }
    }

    public static void setApiKey(Context ctx, String rawKey) {
        String key = (rawKey != null) ? rawKey.trim() : "";
        invalidateKeyStatus();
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

    public static File resolveMetaFile(String pkg) {
        return resolveAuxFile(pkg, "meta.json", 2L);
    }

    public static String resolveScreenshot(String pkg) {
        for (String ext : new String[] { ".jpg", ".png", ".webp" }) {
            File f = resolveAuxFile(pkg, "screenshot" + ext, 1024L);
            if (f != null) return f.getAbsolutePath();
        }
        return null;
    }

    public static List<String> resolveScreenshots(String pkg) {
        List<String> out = new ArrayList<>();
        String[] bases = { "screenshot", "screenshot_2", "screenshot_3", "screenshot_4" };
        for (String base : bases) {
            for (String ext : new String[] { ".jpg", ".png", ".webp" }) {
                File f = resolveAuxFile(pkg, base + ext, 1024L);
                if (f != null) {
                    out.add(f.getAbsolutePath());
                    break;
                }
            }
        }
        return out;
    }

    public static String resolveVideo(String pkg) {
        File f = resolveAuxFile(pkg, "video.mp4", 10_000L);
        return (f != null) ? f.getAbsolutePath() : null;
    }

    private static File resolveAuxFile(String pkg, String fileName, long minBytes) {
        if (pkg == null || pkg.isEmpty()) return null;
        try {
            File f = new File(new File(BUB_MEDIA_ROOT, pkg), fileName);
            if (f.exists() && f.isFile() && f.length() >= minBytes) return f;
        } catch (Throwable ignored) {}
        try {
            File root = appMediaRoot;
            if (root != null) {
                File f = new File(new File(root, pkg), fileName);
                if (f.exists() && f.isFile() && f.length() >= minBytes) return f;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    public static File ensurePkgDirPublic(String pkg) {
        return ensurePkgDir(pkg);
    }

    public static boolean downloadImagePublic(String urlStr, File dir, String baseName) {
        return downloadImage(urlStr, dir, baseName);
    }

    public static boolean downloadVideoPublic(String urlStr, File dir, String baseName) {
        HttpURLConnection conn = null;
        FileOutputStream fos = null;
        File tmp = new File(dir, baseName + ".mp4.tmp");
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(35_000);
            conn.setRequestProperty("User-Agent", "DreamDeck/8.0");
            if (conn.getResponseCode() != 200) return false;
            File target = new File(dir, baseName + ".mp4");
            InputStream is = conn.getInputStream();
            fos = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            long total = 0L;
            int r;
            while ((r = is.read(buf)) != -1) {
                fos.write(buf, 0, r);
                total += r;
                if (total > 15L * 1024L * 1024L) { // 15 MB cap per trailer
                    throw new RuntimeException("Trailer too large");
                }
            }
            fos.close();
            fos = null;
            is.close();
            if (total < 10_000L) {
                tmp.delete();
                return false;
            }
            if (target.exists()) target.delete();
            return tmp.renameTo(target);
        } catch (Throwable t) {
            try { if (tmp.exists()) tmp.delete(); } catch (Throwable ignored) {}
            return false;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Throwable ignored) {}
            }
            if (conn != null) conn.disconnect();
        }
    }

    public static boolean importLocalVideo(Context ctx, String pkg, InputStream in) {
        if (in == null || pkg == null || pkg.isEmpty()) return false;
        init(ctx);
        File dir = ensurePkgDir(pkg);
        if (dir == null) return false;
        File tmp = new File(dir, "video.mp4.tmp");
        File target = new File(dir, "video.mp4");
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            long total = 0L;
            int r;
            while ((r = in.read(buf)) != -1) {
                fos.write(buf, 0, r);
                total += r;
                if (total > 50L * 1024L * 1024L) { // 50 MB cap for local import
                    throw new RuntimeException("Video too large (max 50 MB)");
                }
            }
            fos.close();
            fos = null;
            in.close();
            if (total < 10_000L) {
                tmp.delete();
                return false;
            }
            if (target.exists()) target.delete();
            boolean ok = tmp.renameTo(target);
            if (ok) {
                DeXAutoService.clearTrailerMiss(ctx, pkg);
            }
            return ok;
        } catch (Throwable t) {
            try { if (tmp.exists()) tmp.delete(); } catch (Throwable ignored) {}
            return false;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String resolveRelativeUrl(String baseUrl, String rel) {
        if (rel == null || rel.isEmpty()) return "";
        if (rel.startsWith("http://") || rel.startsWith("https://")) return rel;
        String cleanBase = baseUrl;
        int q = cleanBase.indexOf('?');
        if (q >= 0) cleanBase = cleanBase.substring(0, q);
        if (rel.startsWith("/")) {
            try {
                URL u = new URL(cleanBase);
                int port = u.getPort();
                String hostPort = (port > 0) ? (u.getHost() + ":" + port) : u.getHost();
                return u.getProtocol() + "://" + hostPort + rel;
            } catch (Throwable ignored) {}
        }
        int slash = cleanBase.lastIndexOf('/');
        String dirBase = (slash >= 0) ? cleanBase.substring(0, slash + 1) : cleanBase;
        return dirBase + rel;
    }

    private static byte[] httpGetBytes(String urlStr, int maxBytes) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(15_000);
            conn.setRequestProperty("User-Agent", "DreamDeck/8.0");
            if (conn.getResponseCode() != 200) return null;
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int r;
            int total = 0;
            while ((r = is.read(buf)) != -1) {
                total += r;
                if (total > maxBytes) {
                    is.close();
                    return null;
                }
                bos.write(buf, 0, r);
            }
            is.close();
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static boolean downloadSteamHlsVideo(String masterUrl, File dir, String baseName) {
        if (masterUrl == null || masterUrl.isEmpty() || dir == null) return false;
        File tmp = new File(dir, baseName + ".mp4.tmp");
        FileOutputStream fos = null;
        try {
            String masterText = httpGetText(masterUrl, null);
            if (masterText == null || masterText.isEmpty()) return false;

            String[] mLines = masterText.split("\\r?\\n");
            String pick480 = null;
            String pick360 = null;
            String pickFallback = null;
            String pendingInf = null;
            for (String raw : mLines) {
                String line = raw.trim();
                if (line.isEmpty()) continue;
                if (line.startsWith("#EXT-X-STREAM-INF")) {
                    pendingInf = line;
                    continue;
                }
                if (line.startsWith("#")) continue;
                if (pendingInf != null) {
                    if (pendingInf.contains("x480") && pick480 == null) pick480 = line;
                    else if (pendingInf.contains("x360") && pick360 == null) pick360 = line;
                    if (line.contains(".m3u8")) pickFallback = line;
                    pendingInf = null;
                } else if (line.contains(".m3u8")) {
                    pickFallback = line;
                }
            }
            String chosenRel = (pick480 != null) ? pick480 : ((pick360 != null) ? pick360 : pickFallback);
            if (chosenRel == null || chosenRel.isEmpty()) return false;

            String variantUrl = resolveRelativeUrl(masterUrl, chosenRel);
            String variantText = httpGetText(variantUrl, null);
            if (variantText == null || variantText.isEmpty()) return false;

            String initRel = null;
            List<String> segs = new ArrayList<>();
            for (String raw : variantText.split("\\r?\\n")) {
                String line = raw.trim();
                if (line.isEmpty()) continue;
                if (line.startsWith("#EXT-X-MAP:")) {
                    int idx = line.indexOf("URI=\"");
                    if (idx >= 0) {
                        int end = line.indexOf('"', idx + 5);
                        if (end > idx + 5) initRel = line.substring(idx + 5, end);
                    }
                    continue;
                }
                if (line.startsWith("#")) continue;
                if (segs.size() < 12) {
                    segs.add(line);
                }
            }
            if (initRel == null || segs.isEmpty()) return false;

            long maxTotal = 12L * 1024L * 1024L;
            byte[] initBytes = httpGetBytes(resolveRelativeUrl(variantUrl, initRel), 1024 * 1024);
            if (initBytes == null || initBytes.length == 0) return false;

            fos = new FileOutputStream(tmp);
            fos.write(initBytes);
            long total = initBytes.length;
            int chunksWritten = 0;

            for (String segRel : segs) {
                long remaining = maxTotal - total;
                if (remaining < 16_384L) break;
                int cap = (int) Math.min(remaining, 4L * 1024L * 1024L);
                byte[] segBytes = httpGetBytes(resolveRelativeUrl(variantUrl, segRel), cap);
                if (segBytes == null || segBytes.length == 0) break;
                fos.write(segBytes);
                total += segBytes.length;
                chunksWritten++;
            }
            fos.close();
            fos = null;

            if (chunksWritten == 0 || total < 50_000L) {
                tmp.delete();
                return false;
            }
            File target = new File(dir, baseName + ".mp4");
            if (target.exists()) target.delete();
            return tmp.renameTo(target);
        } catch (Throwable t) {
            Log.w(TAG, "Steam HLS trailer download failed: " + t.getMessage());
            try { if (tmp.exists()) tmp.delete(); } catch (Throwable ignored) {}
            return false;
        } finally {
            if (fos != null) {
                try { fos.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static boolean downloadSteamMovieToDir(JSONObject mv0, File dir) {
        if (mv0 == null || dir == null) return false;
        JSONObject mp4 = mv0.optJSONObject("mp4");
        if (mp4 != null) {
            String vu = mp4.optString("480", mp4.optString("max", ""));
            if (!vu.isEmpty() && downloadVideoPublic(vu, dir, "video")) return true;
        }
        String hls = mv0.optString("hls_h264", "");
        if (!hls.isEmpty()) {
            return downloadSteamHlsVideo(hls, dir, "video");
        }
        return false;
    }

    public static boolean importLocalImage(Context ctx, String pkg, String slot, InputStream in) {
        if (in == null || pkg == null || slot == null) return false;
        init(ctx);
        File dir = ensurePkgDir(pkg);
        if (dir == null) return false;
        FileOutputStream fos = null;
        try {
            String ext = "logo".equals(slot) ? ".png" : ".jpg";
            File tmp = new File(dir, slot + ".tmp");
            File target = new File(dir, slot + ext);
            fos = new FileOutputStream(tmp);
            byte[] buf = new byte[16384];
            long total = 0L;
            int r;
            while ((r = in.read(buf)) != -1) {
                fos.write(buf, 0, r);
                total += r;
                if (total > 15L * 1024L * 1024L) throw new RuntimeException("Image too large");
            }
            fos.close();
            fos = null;
            in.close();
            if (total < 1024L) {
                tmp.delete();
                return false;
            }
            for (String oldExt : new String[] { ".png", ".jpg", ".webp" }) {
                File old = new File(dir, slot + oldExt);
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
        }
    }

    public static void fetchCandidatesAsync(final Context ctx, final String pkg, final String title,
                                            final int ssSystemId, final String slot,
                                            final CandidatesCallback cb) {
        init(ctx);
        final String apiKey = getApiKey(ctx);
        EXEC.execute(() -> {
            List<ArtCandidate> results = new ArrayList<ArtCandidate>();
            try {
                // 1) SteamGridDB v2 candidates (up to 12)
                if (!apiKey.isEmpty()) {
                    int gameId = searchSgdbGameId(title, apiKey);
                    if (gameId <= 0) {
                        String cleaned = cleanTitle(title);
                        if (!cleaned.equalsIgnoreCase(title)) {
                            gameId = searchSgdbGameId(cleaned, apiKey);
                        }
                    }
                    if (gameId > 0) {
                        String ep;
                        if ("grid_portrait".equals(slot)) {
                            ep = "https://www.steamgriddb.com/api/v2/grids/game/" + gameId + "?dimensions=600x900&types=static&nsfw=false";
                        } else if ("grid_wide".equals(slot)) {
                            ep = "https://www.steamgriddb.com/api/v2/grids/game/" + gameId + "?dimensions=920x430,460x215&types=static&nsfw=false";
                        } else if ("logo".equals(slot)) {
                            ep = "https://www.steamgriddb.com/api/v2/logos/game/" + gameId + "?types=static&nsfw=false";
                        } else {
                            ep = "https://www.steamgriddb.com/api/v2/heroes/game/" + gameId + "?types=static&nsfw=false";
                        }
                        String body = httpGetText(ep, apiKey);
                        if (body != null) {
                            JSONObject root = new JSONObject(body);
                            JSONArray data = root.optJSONArray("data");
                            if (data != null) {
                                int lim = Math.min(data.length(), 12);
                                for (int i = 0; i < lim; i++) {
                                    JSONObject it = data.optJSONObject(i);
                                    if (it == null) continue;
                                    String url = it.optString("url", "");
                                    String thumb = it.optString("thumb", url);
                                    String style = it.optString("style", "");
                                    if (!url.isEmpty()) {
                                        results.add(new ArtCandidate(url, thumb,
                                            "SGDB · " + (style.isEmpty() ? ("#" + (i + 1)) : style), "SGDB"));
                                    }
                                }
                            }
                        }
                    }
                }
                // 2) ScreenScraper candidates (when configured)
                if (ScreenScraperClient.isConfigured(ctx)) {
                    results.addAll(ScreenScraperClient.fetchCandidates(ctx, title, ssSystemId, slot));
                }
                // 3) Zero-key Steam CDN fallback candidate
                String q = cleanTitle(title);
                String enc = URLEncoder.encode(q, "UTF-8");
                String body = httpGetText("https://store.steampowered.com/api/storesearch/?term=" + enc + "&l=english&cc=US", null);
                if (body != null) {
                    JSONObject root = new JSONObject(body);
                    JSONArray items = root.optJSONArray("items");
                    if (items != null && items.length() > 0) {
                        int appId = pickBestMatchId(items, q);
                        if (appId > 0) {
                            String base = "https://cdn.cloudflare.steamstatic.com/steam/apps/" + appId + "/";
                            String fn = "grid_portrait".equals(slot) ? "library_600x900.jpg"
                                : ("grid_wide".equals(slot) ? "header.jpg"
                                : ("logo".equals(slot) ? "logo.png" : "library_hero.jpg"));
                            results.add(new ArtCandidate(base + fn, base + fn, "Steam Official", "Steam"));
                        }
                    }
                }
            } catch (Throwable t) {
                Log.w(TAG, "fetchCandidatesAsync failed: " + t.getMessage());
            }
            if (cb != null) {
                UI.post(() -> cb.onResults(results));
            }
        });
    }

    public static void downloadCandidateAsync(final Context ctx, final String pkg, final String slot,
                                              final String url, final SingleDownloadCallback cb) {
        init(ctx);
        EXEC.execute(() -> {
            File dir = ensurePkgDir(pkg);
            boolean ok = (dir != null) && downloadImage(url, dir, slot);
            final MediaPaths refreshed = resolveMedia(pkg);
            if (cb != null) {
                UI.post(() -> cb.onDone(ok, refreshed));
            }
        });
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
                    boolean needsMeta = GameMetadata.load(t.pkg).description.isEmpty();
                    boolean needsVideo = (resolveVideo(t.pkg) == null);
                    if (!forceOverwrite && !existing.needsScrape() && !needsMeta && !needsVideo) continue;
                    checked++;

                    boolean gotAny = false;
                    // Engine 0: ScreenScraper.fr (when user configured credentials — rich retro metadata, art & snap trailers)
                    if (ScreenScraperClient.isConfigured(ctx) && (t.ssSystemId > 0 || t.pkg.startsWith("rom_"))) {
                        gotAny = ScreenScraperClient.scrapeGame(ctx, t.pkg, t.title, t.ssSystemId, forceOverwrite, existing);
                    }
                    // Engine 1: SteamGridDB v2 (when API key is configured)
                    if (!apiKey.isEmpty()) {
                        MediaPaths afterSs = resolveMedia(t.pkg);
                        if (forceOverwrite || afterSs.needsScrape()) {
                            boolean gotSgdb = scrapeViaSteamGridDb(t.pkg, t.title, apiKey, forceOverwrite, afterSs);
                            gotAny = gotAny || gotSgdb;
                        }
                    }
                    // Engine 2: Zero-key Steam Store Search + Valve CDN + appdetails metadata & preview trailer
                    boolean stillNeedsVideo = (resolveVideo(t.pkg) == null)
                        && (forceOverwrite || !DeXAutoService.isTrailerMissRecent(ctx, t.pkg));
                    if (!gotAny || forceOverwrite || needsMeta || stillNeedsVideo) {
                        MediaPaths afterSgdb = resolveMedia(t.pkg);
                        if (forceOverwrite || afterSgdb.needsScrape() || needsMeta || stillNeedsVideo) {
                            boolean gotSteam = scrapeViaSteamStore(t.pkg, t.title, forceOverwrite, afterSgdb);
                            gotAny = gotAny || gotSteam;
                        }
                    }
                    // Engine 2b: Zero-key official Nintendo US eShop CDN trailer fallback
                    if (resolveVideo(t.pkg) == null
                        && (forceOverwrite || !DeXAutoService.isTrailerMissRecent(ctx, t.pkg))) {
                        if (NintendoTrailerScraper.scrapeTrailer(t.pkg, t.title)) {
                            gotAny = true;
                        }
                    }
                    if (resolveVideo(t.pkg) != null) {
                        DeXAutoService.clearTrailerMiss(ctx, t.pkg);
                    } else if (needsVideo) {
                        DeXAutoService.setTrailerMissMs(ctx, t.pkg, System.currentTimeMillis());
                    }
                    // Engine 3: Free zero-key open metadata (Wikipedia + Play Store fallback) for missing descriptions
                    if (forceOverwrite || GameMetadata.load(t.pkg).description.isEmpty()) {
                        boolean gotOpen = OpenMetadataScraper.fetchAndSave(ctx, t.pkg, t.title, t.tag, forceOverwrite);
                        gotAny = gotAny || gotOpen;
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

    public interface TrailerCallback {
        void onComplete(boolean found, String detail);
    }

    public static boolean scrapeSteamTrailerOnly(String pkg, String title) {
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

            String detailsBody = httpGetText(
                "https://store.steampowered.com/api/appdetails?appids=" + appId + "&l=english&cc=US", null);
            if (detailsBody == null) return false;
            JSONObject dRoot = new JSONObject(detailsBody);
            JSONObject appObj = dRoot.optJSONObject(String.valueOf(appId));
            if (appObj == null || !appObj.optBoolean("success", false)) return false;
            JSONObject data = appObj.optJSONObject("data");
            if (data == null) return false;
            JSONArray movies = data.optJSONArray("movies");
            if (movies == null || movies.length() == 0) return false;
            JSONObject mv0 = movies.optJSONObject(0);
            if (mv0 == null) return false;
            File dir = ensurePkgDir(pkg);
            if (dir == null) return false;
            return downloadSteamMovieToDir(mv0, dir);
        } catch (Throwable t) {
            Log.w(TAG, "Steam trailer fetch failed for " + title + ": " + t.getMessage());
            return false;
        }
    }

    public static void scrapeTrailerAsync(final Context ctx, final ScrapeTarget target, final TrailerCallback cb) {
        if (ctx == null || target == null) {
            if (cb != null) UI.post(() -> cb.onComplete(false, "Invalid game target"));
            return;
        }
        new Thread(() -> {
            DeXAutoService.clearTrailerMiss(ctx, target.pkg);
            boolean found = false;
            String source = null;
            try {
                if (ScreenScraperClient.isConfigured(ctx) && target.ssSystemId > 0) {
                    if (ScreenScraperClient.scrapeTrailerOnly(ctx, target.pkg, target.title, target.ssSystemId)) {
                        found = true;
                        source = "ScreenScraper";
                    }
                }
                if (!found && scrapeSteamTrailerOnly(target.pkg, target.title)) {
                    found = true;
                    source = "Steam";
                }
                if (!found && NintendoTrailerScraper.scrapeTrailer(target.pkg, target.title)) {
                    found = true;
                    source = "Nintendo eShop";
                }
            } catch (Throwable t) {
                Log.w(TAG, "Trailer scrape error for " + target.title + ": " + t.getMessage());
            }
            final boolean fFound = found;
            final String fDetail = found
                ? source
                : (ScreenScraperClient.isConfigured(ctx)
                    ? "No trailer found on ScreenScraper, Steam, or Nintendo eShop"
                    : "No trailer on Steam or Nintendo eShop (set up ScreenScraper or import local .mp4)");
            if (cb != null) {
                UI.post(() -> cb.onComplete(fFound, fDetail));
            }
        }).start();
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
            // Fetch rich metadata, screenshot & 480p hover trailer from Steam appdetails (zero-key!)
            try {
                boolean needMeta = forceOverwrite || !GameMetadata.load(pkg).hasRichInfo();
                boolean needShot = forceOverwrite || resolveScreenshot(pkg) == null;
                boolean needVid = forceOverwrite || resolveVideo(pkg) == null;
                if (needMeta || needShot || needVid) {
                    String detailsBody = httpGetText(
                        "https://store.steampowered.com/api/appdetails?appids=" + appId + "&l=english&cc=US", null);
                    if (detailsBody != null) {
                        JSONObject dRoot = new JSONObject(detailsBody);
                        JSONObject appObj = dRoot.optJSONObject(String.valueOf(appId));
                        if (appObj != null && appObj.optBoolean("success", false)) {
                            JSONObject data = appObj.optJSONObject("data");
                            if (data != null) {
                                if (needMeta) {
                                    GameMetadata m = new GameMetadata();
                                    m.title = data.optString("name", title);
                                    m.description = stripHtml(data.optString("short_description", ""));
                                    JSONObject rel = data.optJSONObject("release_date");
                                    if (rel != null) {
                                        String dStr = rel.optString("date", "");
                                        java.util.regex.Matcher ym = java.util.regex.Pattern.compile("(\\d{4})").matcher(dStr);
                                        if (ym.find()) m.releaseYear = ym.group(1);
                                    }
                                    JSONArray gens = data.optJSONArray("genres");
                                    if (gens != null && gens.length() > 0) {
                                        JSONObject g0 = gens.optJSONObject(0);
                                        if (g0 != null) m.genre = g0.optString("description", "");
                                    }
                                    JSONArray devs = data.optJSONArray("developers");
                                    if (devs != null && devs.length() > 0) {
                                        m.developer = devs.optString(0, "");
                                    }
                                    JSONObject mc = data.optJSONObject("metacritic");
                                    if (mc != null) {
                                        m.rating = mc.optInt("score", -1);
                                    }
                                    m.source = "steam";
                                    if (m.hasRichInfo()) {
                                        GameMetadata.save(pkg, m);
                                        any = true;
                                    }
                                }
                                if (needShot) {
                                    JSONArray shots = data.optJSONArray("screenshots");
                                    if (shots != null && shots.length() > 0) {
                                        int lim = Math.min(4, shots.length());
                                        for (int si = 0; si < lim; si++) {
                                            JSONObject sObj = shots.optJSONObject(si);
                                            if (sObj == null) continue;
                                            String su = sObj.optString("path_full", sObj.optString("path_thumbnail", ""));
                                            String slotName = (si == 0) ? "screenshot" : ("screenshot_" + (si + 1));
                                            if (!su.isEmpty() && downloadImage(su, dir, slotName)) any = true;
                                        }
                                    }
                                }
                                if (needVid) {
                                    JSONArray movies = data.optJSONArray("movies");
                                    if (movies != null && movies.length() > 0) {
                                        JSONObject mv0 = movies.optJSONObject(0);
                                        if (mv0 != null && downloadSteamMovieToDir(mv0, dir)) {
                                            any = true;
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {}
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

            // Tier 3: strict word-coverage match (all query words required; no sequel/spinoff false positives)
            if (qWords.isEmpty()) continue;
            Set<String> nWords = sigWords(name);
            int shared = 0;
            int extra = 0;
            for (String w : nWords) {
                if (qWords.contains(w)) shared++;
                else extra++;
            }
            if (shared < qWords.size()) continue;
            if (qWords.size() == 1 && extra > 0) continue;
            boolean hasSeqMismatch = false;
            for (String sq : sequels) {
                if (hasToken(normN, sq) != hasToken(normQ, sq)) {
                    hasSeqMismatch = true;
                    break;
                }
            }
            if (hasSeqMismatch) continue;
            if (qWords.size() >= 2 && extra > 0) {
                boolean isPrefOrSuf = normN.startsWith(normQ + " ") || normN.endsWith(" " + normQ);
                if (!isPrefOrSuf || extra > 2) continue;
            }
            int score = shared * 10 - extra * 3;
            if (score > 0 && score > bestScore) {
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

    private static String stripHtml(String s) {
        if (s == null) return "";
        return s.replaceAll("<[^>]+>", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replaceAll("\\s+", " ")
            .trim();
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
