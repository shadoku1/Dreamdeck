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
import java.util.Arrays;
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
    private static final long MAX_LOCAL_BYTES = 150_000_000L;
    private static final String ACTIVE_NAME = "active_wallpaper.mp4";
    private static final String TMP_NAME = "active_wallpaper.tmp";

    public static final String[] CATEGORIES = {
        "Featured", "Abstract", "Space", "Nature", "Landscape",
        "Synthwave", "Zelda", "Minecraft", "Hollow Knight"
    };
    public static final String[] CATEGORY_SLUGS = {
        "curated:featured", "tag:abstract", "tag:space", "tag:nature", "tag:landscape",
        "tag:synthwave", "tag:zelda", "tag:minecraft", "tag:hollow-knight"
    };

    private static final Pattern CARD_PATTERN =
        Pattern.compile("src=(/i/c/364x205/media/(\\d+)/([a-z0-9-]+)[^\"'\\s>]*)");
    private static final Pattern TITLE_SPAN_PATTERN =
        Pattern.compile("<span\\s+class=[\"']?ttl[\"']?[^>]*>([^<]+)</span>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ALT_ATTR_PATTERN =
        Pattern.compile("alt=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    // Layer 3: Strict exact-token SFW & anti-anime-girl blocklist
    private static final Set<String> BLOCKED_TOKENS = new HashSet<>(Arrays.asList(
        "nsfw", "nude", "naked", "bikini", "swimsuit", "lingerie", "underwear",
        "panties", "cleavage", "boob", "boobs", "busty", "ecchi", "hentai", "lewd",
        "sexy", "seductive", "boudoir", "erotic", "sensual", "curvy", "barefoot",
        "feet", "towel", "bath", "shower", "onsen", "bed", "bedroom", "bunny",
        "succubus", "demoness", "temptress", "corset", "latex", "stockings",
        "thigh", "thighs", "skirt", "dress", "bridal", "bride", "maid", "nurse",
        "schoolgirl", "cosplay", "pinup", "glamour", "curtain", "blush", "kiss",
        "lips", "anime", "waifu", "girl", "girls", "woman", "women", "lady",
        "female", "babe", "beauty", "goddess", "moongoddess", "empress", "queen",
        "enchantress", "witch", "valkyrie", "angel", "catgirl", "neko", "kitsune",
        "elf", "vampire", "gothic", "doll", "idol", "vtuber", "genshin", "honkai",
        "zenless", "wuthering", "nikke", "azur", "arknights", "fgo", "nier", "2b",
        "tifa", "aerith", "jinx", "ahri", "dva", "widowmaker", "mercy", "lucy",
        "talia", "arlecchino", "columbina", "raiden", "furina", "kafka", "firefly",
        "makima", "rem", "asuka", "mai", "yor", "frieren", "miku", "hatsune",
        "saber", "marin", "nami", "boa", "nezuko", "shinobu", "mitsuri", "esdeath",
        "rias", "akeno", "blonde", "brunette", "redhead", "portrait", "pragmata",
        "sniper", "batman", "breaking"
    ));

    private static final String[] BLOCKED_PHRASES = {
        "blind-faith", "blind faith",
        "orbital-mirror-terrace", "orbital mirror terrace",
        "hot-spring", "hot spring",
        "star-rail", "star rail",
        "blue-archive", "blue archive",
        "hu-tao", "hu tao",
        "zero-two", "zero two",
        "fox-girl", "fox girl",
        "magical-girl", "magical girl",
        "pink-hair", "pink hair",
        "white-hair", "white hair",
        "silver-hair", "silver hair",
        "pin-up", "pin up",
        "floating-bed", "floating bed",
        "beneath-the-seventh", "beneath the seventh"
    };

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

    private static WallpaperItem curated(String id, String slug, String title, String thumbPath) {
        return new WallpaperItem(
            id, slug, title,
            "https://motionbgs.com" + thumbPath,
            "https://motionbgs.com/media/" + id + "/" + slug + ".1920x1080.mp4",
            "https://motionbgs.com/media/" + id + "/" + slug + ".960x540.mp4",
            false
        );
    }

    // Layer 1: 16 hand-verified 100% SFW abstract, space, nature, synthwave & game-world loops
    public static List<WallpaperItem> getCuratedFeatured() {
        List<WallpaperItem> list = new ArrayList<>();
        list.add(curated("86", "ps3-wave", "PS3 Wave", "/i/c/364x205/media/86/ps3-wave.1920x1080.jpg"));
        list.add(curated("10046", "black-silk-waves", "Black Silk Waves", "/i/c/364x205/media/10046/black-silk-waves.3840x2160.jpg"));
        list.add(curated("3335", "topographic-textures", "Topographic Textures", "/i/c/364x205/media/3335/topographic-textures.jpg"));
        list.add(curated("10271", "quantum-plexus", "Quantum Plexus", "/i/c/364x205/media/10271/quantum-plexus.3840x2160.jpg"));
        list.add(curated("5332", "circuit-board", "Circuit Board", "/i/c/364x205/media/5332/circuit-board.jpg"));
        list.add(curated("53", "black-hole", "Black Hole", "/i/c/364x205/media/53/black-hole.jpg"));
        list.add(curated("7498", "earth-from-space", "Earth From Space", "/i/c/364x205/media/7498/earth-from-space.3840x2160.jpg"));
        list.add(curated("10314", "cosmic-violet-nebula", "Cosmic Violet Nebula", "/i/c/364x205/media/10314/cosmic-violet-nebula.3840x2160.jpg"));
        list.add(curated("7365", "aurora-lake", "Aurora Lake", "/i/c/364x205/media/7365/aurora-lake.3840x2160.jpg"));
        list.add(curated("1041", "snowfall-in-forest", "Snowfall In Forest", "/i/c/364x205/media/1041/snowfall-in-forest.jpg"));
        list.add(curated("9969", "synthwave-delorean", "Synthwave DeLorean", "/i/c/364x205/media/9969/synthwave-delorean.3840x2160.jpg"));
        list.add(curated("10506", "great-deku-tree", "Great Deku Tree", "/i/c/364x205/media/10506/great-deku-tree.3840x2160.jpg"));
        list.add(curated("2978", "minecraft-sunset", "Minecraft Sunset", "/i/c/364x205/media/2978/minecraft-sunset.jpg"));
        list.add(curated("490", "alone-hollow-knight", "Alone Hollow Knight", "/i/c/364x205/media/490/alone-hollow-knight.jpg"));
        list.add(curated("9629", "omi-village-ghost-of-tsushima", "Omi Village (Ghost of Tsushima)", "/i/c/364x205/media/9629/omi-village-ghost-of-tsushima.3840x2160.jpg"));
        list.add(curated("7417", "rdr-snowy-cabin", "RDR Snowy Cabin", "/i/c/364x205/media/7417/rdr-snowy-cabin.3840x2160.jpg"));
        return list;
    }

    public static boolean isSafeWallpaper(String slug, String title, String catSlug) {
        String sLow = (slug != null) ? slug.toLowerCase(Locale.US) : "";
        String tLow = (title != null) ? title.toLowerCase(Locale.US) : "";

        for (String phrase : BLOCKED_PHRASES) {
            if (sLow.contains(phrase) || tLow.contains(phrase)) {
                return false;
            }
        }

        boolean allowPrincess = "tag:zelda".equals(catSlug);
        String combined = sLow + " " + tLow;
        String[] tokens = combined.split("[^a-z0-9]+");
        for (String tok : tokens) {
            if (tok.isEmpty()) continue;
            if (BLOCKED_TOKENS.contains(tok)) return false;
            if ("princess".equals(tok) && !allowPrincess) return false;
        }
        return true;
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

    private static void purgeDir(File dir, String keepName) {
        if (dir == null || !dir.exists()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f != null && f.isFile()) {
                String nm = f.getName();
                if (keepName != null && keepName.equals(nm)) continue;
                String low = nm.toLowerCase(Locale.US);
                if (low.endsWith(".mp4") || low.endsWith(".tmp")) {
                    f.delete();
                }
            }
        }
    }

    public static void clearCachedWallpaper(Context ctx) {
        try {
            purgeDir(new File(Environment.getExternalStorageDirectory(), "DreamDeck/wallpaper"), null);
            purgeDir(new File(ctx.getFilesDir(), "wallpaper"), null);
        } catch (Throwable t) {
            Log.w(TAG, "clearCachedWallpaper failed: " + t);
        }
    }

    public static File importLocalWallpaper(Context ctx, InputStream in) throws Exception {
        if (in == null) throw new IllegalArgumentException("Missing input stream");
        clearCachedWallpaper(ctx);
        File dir = getCacheDir(ctx);
        File tmp = new File(dir, TMP_NAME);
        File dst = new File(dir, ACTIVE_NAME);
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(tmp);
            byte[] buf = new byte[32768];
            long total = 0L;
            int n;
            while ((n = in.read(buf)) != -1) {
                fos.write(buf, 0, n);
                total += n;
                if (total > MAX_LOCAL_BYTES) {
                    throw new IllegalStateException("Video exceeds 150 MB limit");
                }
            }
            fos.flush();
            fos.close();
            fos = null;
            if (total < MIN_VALID_BYTES) {
                tmp.delete();
                throw new IllegalStateException("Selected file is too small or invalid");
            }
            if (dst.exists()) dst.delete();
            if (!tmp.renameTo(dst)) {
                throw new IllegalStateException("Could not save imported wallpaper");
            }
            purgeDir(new File(Environment.getExternalStorageDirectory(), "DreamDeck/wallpaper"), ACTIVE_NAME);
            purgeDir(new File(ctx.getFilesDir(), "wallpaper"), ACTIVE_NAME);
            return dst;
        } catch (Exception e) {
            if (fos != null) {
                try { fos.close(); } catch (Throwable ignored) {}
            }
            if (tmp.exists()) tmp.delete();
            throw e;
        } finally {
            try { in.close(); } catch (Throwable ignored) {}
        }
    }

    public static List<WallpaperItem> fetchCategory(String catSlug) {
        if ("curated:featured".equals(catSlug)) {
            return getCuratedFeatured();
        }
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

                // Extract nearby title span / alt text for accurate SFW filtering
                int wStart = Math.max(0, m.start() - 160);
                int wEnd = Math.min(html.length(), m.end() + 220);
                String snippet = html.substring(wStart, wEnd);
                String title = slugToTitle(slug);
                Matcher tm = TITLE_SPAN_PATTERN.matcher(snippet);
                if (tm.find() && tm.group(1) != null && !tm.group(1).trim().isEmpty()) {
                    title = tm.group(1).trim();
                }
                String altText = "";
                Matcher am = ALT_ATTR_PATTERN.matcher(snippet);
                if (am.find() && am.group(1) != null) {
                    altText = am.group(1).trim();
                }

                if (!isSafeWallpaper(slug, title + " " + altText, catSlug)) {
                    continue;
                }

                String thumbUrl = "https://motionbgs.com" + path;
                String v1080 = "https://motionbgs.com/media/" + id + "/" + slug + ".1920x1080.mp4";
                String v540 = "https://motionbgs.com/media/" + id + "/" + slug + ".960x540.mp4";
                out.add(new WallpaperItem(id, slug, title, thumbUrl, v1080, v540, false));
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

        // Enforce strictly ONE cached wallpaper file across BOTH external & internal dirs
        purgeDir(new File(Environment.getExternalStorageDirectory(), "DreamDeck/wallpaper"), TMP_NAME);
        purgeDir(new File(ctx.getFilesDir(), "wallpaper"), TMP_NAME);
        purgeDir(dir, TMP_NAME);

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
