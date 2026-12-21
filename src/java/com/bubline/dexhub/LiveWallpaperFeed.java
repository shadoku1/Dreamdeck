package com.bubline.dexhub;

import android.content.Context;
import android.os.Environment;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LiveWallpaperFeed {

    private static final String TAG = "LiveWallpaperFeed";
    private static final String UA =
        "Mozilla/5.0 (Linux; Android 15; SM-S921U) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";

    private static final long MIN_VALID_BYTES = 50_000L;
    private static final long MAX_1080_BYTES = 45_000_000L;
    private static final String ACTIVE_NAME = "active_wallpaper.mp4";
    private static final String TMP_NAME = "active_wallpaper.tmp";

    public static final String[] CATEGORIES = {
        "Abstract", "Dark", "Sci-Fi", "Space", "Cyberpunk", "Neon", "Games", "Nature"
    };
    public static final String[] CATEGORY_SLUGS = {
        "tag:abstract", "tag:dark", "tag:sci-fi", "tag:space",
        "tag:cyberpunk", "tag:neon", "tag:games", "tag:nature"
    };

    private static final Pattern CARD_PATTERN =
        Pattern.compile("src=(/i/c/364x205/media/(\\d+)/([a-z0-9-]+)[^\"'\\s>]*)");

    public static class WallpaperItem {
        public final String id;
        public final String slug;
        public final String title;
        public final String thumbUrl;
        public final String video1080Url;
        public final String video540Url;
        public final boolean isBuiltIn;

        public WallpaperItem(String id, String slug, String title, String thumbUrl,
                             String video1080Url, String video540Url, boolean isBuiltIn) {
            this.id = id;
            this.slug = slug;
            this.title = title;
            this.thumbUrl = thumbUrl;
            this.video1080Url = video1080Url;
            this.video540Url = video540Url;
            this.isBuiltIn = isBuiltIn;
        }

        public static WallpaperItem builtInXmb() {
            return new WallpaperItem(
                "builtin_xmb", "ps3-xmb-wave-noir",
                "PS3 XMB Wave Noir (Built-in)",
                "", "", "", true
            );
        }
    }

    public interface DownloadProgress {
        void onProgress(long done, long total);
    }

    public static File getCacheDir(Context ctx) {
        try {
            File ext = new File(Environment.getExternalStorageDirectory(), "DreamDeck/wallpaper");
            if (ext.exists() || ext.mkdirs()) {
                if (ext.canWrite()) return ext;
            }
        } catch (Throwable ignored) {}
        File priv = new File(ctx.getFilesDir(), "wallpaper");
        if (!priv.exists()) priv.mkdirs();
        return priv;
    }

    public static File getActiveWallpaperFile(Context ctx) {
        return new File(getCacheDir(ctx), ACTIVE_NAME);
    }

    public static boolean hasCachedWallpaper(Context ctx) {
        File f = getActiveWallpaperFile(ctx);
        return f.exists() && f.isFile() && f.length() > MIN_VALID_BYTES;
    }

    public static void clearCachedWallpaper(Context ctx) {
        try {
            File dir = getCacheDir(ctx);
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f != null && f.isFile()) {
                        String nm = f.getName().toLowerCase(Locale.US);
                        if (nm.endsWith(".mp4") || nm.endsWith(".tmp")) {
                            f.delete();
                        }
                    }
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "clearCachedWallpaper failed: " + t);
        }
    }

    public static List<WallpaperItem> fetchCategory(String catSlug) {
        List<WallpaperItem> out = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://motionbgs.com/" + catSlug);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Accept", "text/html,application/xhtml+xml");
            int code = conn.getResponseCode();
            if (code != 200) {
                Log.w(TAG, "fetchCategory " + catSlug + " HTTP " + code);
                return out;
            }
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = is.read(buf)) != -1 && total < 220_000) {
                bos.write(buf, 0, n);
                total += n;
            }
            is.close();
            String html = bos.toString("UTF-8");

            Set<String> seen = new HashSet<>();
            Matcher m = CARD_PATTERN.matcher(html);
            while (m.find() && out.size() < 24) {
                String path = m.group(1);
                String id = m.group(2);
                String slug = m.group(3);
                if (id == null || slug == null || !seen.add(id)) continue;
                String thumbUrl = "https://motionbgs.com" + path;
                String v1080 = "https://motionbgs.com/media/" + id + "/" + slug + ".1920x1080.mp4";
                String v540 = "https://motionbgs.com/media/" + id + "/" + slug + ".960x540.mp4";
                out.add(new WallpaperItem(id, slug, slugToTitle(slug), thumbUrl, v1080, v540, false));
            }
        } catch (Throwable t) {
            Log.e(TAG, "fetchCategory error for " + catSlug, t);
        } finally {
            if (conn != null) conn.disconnect();
        }
        return out;
    }

    public static byte[] fetchBytes(String urlStr, int maxBytes) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Referer", "https://motionbgs.com/");
            if (conn.getResponseCode() != 200) return null;
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = is.read(buf)) != -1) {
                total += n;
                if (total > maxBytes) {
                    is.close();
                    return null;
                }
                bos.write(buf, 0, n);
            }
            is.close();
            return bos.toByteArray();
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static File downloadAndCacheSingle(Context ctx, WallpaperItem item,
                                              AtomicBoolean cancelFlag,
                                              DownloadProgress progress) throws Exception {
        File dir = getCacheDir(ctx);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Cannot create cache dir: " + dir.getAbsolutePath());
        }
        File tmp = new File(dir, TMP_NAME);
        if (tmp.exists()) tmp.delete();

        String chosenUrl = item.video1080Url;
        HttpURLConnection conn = openVideoConn(chosenUrl);
        int code = conn.getResponseCode();
        long len = conn.getContentLengthLong();
        if (code != 200 || (len > 0L && len > MAX_1080_BYTES)) {
            conn.disconnect();
            chosenUrl = item.video540Url;
            conn = openVideoConn(chosenUrl);
            code = conn.getResponseCode();
            len = conn.getContentLengthLong();
        }
        if (code != 200) {
            conn.disconnect();
            throw new IllegalStateException("Download failed (HTTP " + code + ")");
        }

        try {
            InputStream is = conn.getInputStream();
            FileOutputStream fos = new FileOutputStream(tmp);
            byte[] buf = new byte[32768];
            long done = 0L;
            long lastReport = 0L;
            int n;
            try {
                while ((n = is.read(buf)) != -1) {
                    if (cancelFlag != null && cancelFlag.get()) {
                        throw new InterruptedException("Download cancelled");
                    }
                    fos.write(buf, 0, n);
                    done += n;
                    long now = System.currentTimeMillis();
                    if (progress != null && (now - lastReport >= 100L || (len > 0L && done >= len))) {
                        lastReport = now;
                        progress.onProgress(done, len);
                    }
                }
                fos.flush();
            } finally {
                try { fos.close(); } catch (Throwable ignored) {}
                try { is.close(); } catch (Throwable ignored) {}
            }
        } catch (Exception e) {
            if (tmp.exists()) tmp.delete();
            throw e;
        } finally {
            conn.disconnect();
        }

        if (!tmp.exists() || tmp.length() < MIN_VALID_BYTES) {
            if (tmp.exists()) tmp.delete();
            throw new IllegalStateException("Downloaded file was incomplete");
        }

        // Enforce strictly ONE cached wallpaper file on device storage
        File[] existing = dir.listFiles();
        if (existing != null) {
            for (File f : existing) {
                if (f != null && f.isFile() && !TMP_NAME.equals(f.getName())) {
                    f.delete();
                }
            }
        }

        File dest = new File(dir, ACTIVE_NAME);
        if (!tmp.renameTo(dest)) {
            copyFile(tmp, dest);
            tmp.delete();
        }
        return dest;
    }

    private static HttpURLConnection openVideoConn(String urlStr) throws Exception {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("User-Agent", UA);
        conn.setRequestProperty("Referer", "https://motionbgs.com/");
        return conn;
    }

    private static void copyFile(File src, File dst) throws Exception {
        FileInputStream in = new FileInputStream(src);
        FileOutputStream out = new FileOutputStream(dst);
        try {
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            out.flush();
        } finally {
            try { in.close(); } catch (Throwable ignored) {}
            try { out.close(); } catch (Throwable ignored) {}
        }
    }

    private static String slugToTitle(String slug) {
        String[] parts = slug.split("-");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            if (p.length() == 1) {
                sb.append(p.toUpperCase(Locale.US));
            } else {
                sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
            }
        }
        String res = sb.toString().trim();
        return res.isEmpty() ? "Live Wallpaper" : res;
    }
}
