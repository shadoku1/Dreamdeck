package com.bubline.dexhub;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Optional ScreenScraper.fr API v2 client for retro ROM metadata, artwork, screenshots,
 * and normalized preview snap videos. Credentials are stored strictly in user SharedPreferences
 * (no private dev keys bundled in source).
 */
public class ScreenScraperClient {

    private static final String TAG = "DreamDeckSS";
    private static final int TIMEOUT_MS = 10_000;
    private static final String API_URL = "https://api.screenscraper.fr/api2/jeuInfos.php";

    private static final String KEY_USER = "ss_user";
    private static final String KEY_PASS = "ss_pass";
    private static final String KEY_DEV_ID = "ss_dev_id";
    private static final String KEY_DEV_PASS = "ss_dev_pass";

    public static class Credentials {
        public final String user;
        public final String pass;
        public final String devId;
        public final String devPass;

        public Credentials(String user, String pass, String devId, String devPass) {
            this.user = (user != null) ? user.trim() : "";
            this.pass = (pass != null) ? pass.trim() : "";
            this.devId = (devId != null) ? devId.trim() : "";
            this.devPass = (devPass != null) ? devPass.trim() : "";
        }

        public boolean isConfigured() {
            return (!user.isEmpty() && !pass.isEmpty()) || (!devId.isEmpty() && !devPass.isEmpty());
        }
    }

    public static Credentials getCredentials(Context ctx) {
        SharedPreferences sp = DeXAutoService.getPrefs(ctx);
        return new Credentials(
            sp.getString(KEY_USER, ""),
            sp.getString(KEY_PASS, ""),
            sp.getString(KEY_DEV_ID, ""),
            sp.getString(KEY_DEV_PASS, "")
        );
    }

    public static final int STATUS_NOT_SET = 0;
    public static final int STATUS_CHECKING = 1;
    public static final int STATUS_OK = 2;
    public static final int STATUS_AUTH_ERR = 3;
    public static final int STATUS_OFFLINE = 4;

    public interface VerifyCallback {
        void onResult(int status);
    }

    private static volatile String lastVerifiedFingerprint = null;
    private static volatile int cachedStatus = STATUS_NOT_SET;
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private static String fingerprint(Credentials c) {
        if (c == null) return "";
        return c.user + "|" + c.pass + "|" + c.devId + "|" + c.devPass;
    }

    public static int getCachedStatus(Context ctx) {
        Credentials c = getCredentials(ctx);
        if (!c.isConfigured()) return STATUS_NOT_SET;
        if (fingerprint(c).equals(lastVerifiedFingerprint)) return cachedStatus;
        return STATUS_CHECKING;
    }

    public static void invalidateStatus() {
        lastVerifiedFingerprint = null;
        cachedStatus = STATUS_NOT_SET;
    }

    public static void verifyCredentialsAsync(final Context ctx, final VerifyCallback cb) {
        final Credentials creds = getCredentials(ctx);
        final String fp = fingerprint(creds);
        if (!creds.isConfigured()) {
            lastVerifiedFingerprint = fp;
            cachedStatus = STATUS_NOT_SET;
            if (cb != null) UI.post(() -> cb.onResult(STATUS_NOT_SET));
            return;
        }
        Thread t = new Thread(() -> {
            int status = STATUS_OFFLINE;
            HttpURLConnection conn = null;
            try {
                StringBuilder u = new StringBuilder("https://api.screenscraper.fr/api2/ssuserInfos.php?softname=DreamDeck&output=json");
                if (!creds.devId.isEmpty() && !creds.devPass.isEmpty()) {
                    u.append("&devid=").append(URLEncoder.encode(creds.devId, "UTF-8"));
                    u.append("&devpassword=").append(URLEncoder.encode(creds.devPass, "UTF-8"));
                }
                if (!creds.user.isEmpty() && !creds.pass.isEmpty()) {
                    u.append("&ssid=").append(URLEncoder.encode(creds.user, "UTF-8"));
                    u.append("&sspassword=").append(URLEncoder.encode(creds.pass, "UTF-8"));
                }
                conn = (HttpURLConnection) new URL(u.toString()).openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.setRequestProperty("User-Agent", "DreamDeck/6.2");
                int code = conn.getResponseCode();
                if (code == 401 || code == 403 || code == 430 || code == 431) {
                    status = STATUS_AUTH_ERR;
                } else if (code == 200) {
                    InputStream is = conn.getInputStream();
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int r;
                    while ((r = is.read(buf)) != -1) bos.write(buf, 0, r);
                    is.close();
                    String body = bos.toString("UTF-8");
                    if (body.contains("\"ssuser\"")) {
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
            if (fp.equals(fingerprint(getCredentials(ctx)))) {
                lastVerifiedFingerprint = fp;
                cachedStatus = status;
            }
            final int fs = status;
            if (cb != null) UI.post(() -> cb.onResult(fs));
        }, "ss-verify");
        t.setDaemon(true);
        t.start();
    }

    public static void setCredentials(Context ctx, String user, String pass, String devId, String devPass) {
        invalidateStatus();
        DeXAutoService.getPrefs(ctx).edit()
            .putString(KEY_USER, user != null ? user.trim() : "")
            .putString(KEY_PASS, pass != null ? pass.trim() : "")
            .putString(KEY_DEV_ID, devId != null ? devId.trim() : "")
            .putString(KEY_DEV_PASS, devPass != null ? devPass.trim() : "")
            .apply();
    }

    public static boolean isConfigured(Context ctx) {
        return getCredentials(ctx).isConfigured();
    }

    public static boolean scrapeGame(Context ctx, String pkg, String title, int systemId,
                                     boolean forceOverwrite, ArtworkScraper.MediaPaths existing) {
        Credentials creds = getCredentials(ctx);
        if (!creds.isConfigured()) return false;
        try {
            String canon = NintendoTrailerScraper.canonicalGameTitle(pkg, title);
            JSONObject jeu = queryJeu(creds, canon, systemId);
            if (jeu == null) return false;

            File dir = ArtworkScraper.ensurePkgDirPublic(pkg);
            if (dir == null) return false;

            // 1) Save rich metadata
            GameMetadata meta = parseMetadata(jeu, title);
            if (meta.hasRichInfo()) {
                meta.source = "screenscraper";
                GameMetadata.save(pkg, meta);
            }

            // 2) Download artwork & preview snap video
            JSONArray medias = jeu.optJSONArray("medias");
            boolean any = meta.hasRichInfo();
            if (medias != null) {
                if (forceOverwrite || existing.portraitGrid == null) {
                    String u = pickMediaUrl(medias, new String[] { "box-2D", "box-3D", "box-2D-front" });
                    if (u != null && ArtworkScraper.downloadImagePublic(u, dir, "grid_portrait")) any = true;
                }
                if (forceOverwrite || existing.logo == null) {
                    String u = pickMediaUrl(medias, new String[] { "wheel-hd", "wheel", "wheel-carbon" });
                    if (u != null && ArtworkScraper.downloadImagePublic(u, dir, "logo")) any = true;
                }
                if (forceOverwrite || existing.heroBg == null) {
                    String u = pickMediaUrl(medias, new String[] { "fanart", "ss", "sstitle" });
                    if (u != null && ArtworkScraper.downloadImagePublic(u, dir, "hero")) any = true;
                }
                if (forceOverwrite || ArtworkScraper.resolveScreenshot(pkg) == null) {
                    String u = pickMediaUrl(medias, new String[] { "ss" });
                    if (u != null && ArtworkScraper.downloadImagePublic(u, dir, "screenshot")) any = true;
                    String u2 = pickMediaUrl(medias, new String[] { "sstitle" });
                    if (u2 != null && !u2.equals(u) && ArtworkScraper.downloadImagePublic(u2, dir, "screenshot_2")) any = true;
                    String u3 = pickMediaUrl(medias, new String[] { "fanart" });
                    if (u3 != null && !u3.equals(u) && !u3.equals(u2) && ArtworkScraper.downloadImagePublic(u3, dir, "screenshot_3")) any = true;
                }
                if (forceOverwrite || ArtworkScraper.resolveVideo(pkg) == null) {
                    String u = pickMediaUrl(medias, new String[] { "video-normalized", "video" });
                    if (u != null && ArtworkScraper.downloadVideoPublic(u, dir, "video")) any = true;
                }
            }
            return any;
        } catch (Throwable t) {
            Log.w(TAG, "ScreenScraper scrape failed for " + title + ": " + t.getMessage());
            return false;
        }
    }

    public static boolean scrapeTrailerOnly(Context ctx, String pkg, String title, int systemId) {
        if (systemId <= 0) return false;
        Credentials creds = getCredentials(ctx);
        if (!creds.isConfigured()) return false;
        try {
            String canon = NintendoTrailerScraper.canonicalGameTitle(pkg, title);
            JSONObject jeu = queryJeu(creds, canon, systemId);
            if (jeu == null) return false;
            JSONArray medias = jeu.optJSONArray("medias");
            if (medias == null) return false;
            String u = pickMediaUrl(medias, new String[] { "video-normalized", "video" });
            if (u == null) return false;
            File dir = ArtworkScraper.ensurePkgDirPublic(pkg);
            if (dir == null) return false;
            return ArtworkScraper.downloadVideoPublic(u, dir, "video");
        } catch (Throwable t) {
            Log.w(TAG, "ScreenScraper trailer fetch failed for " + title + ": " + t.getMessage());
            return false;
        }
    }

    public static List<ArtworkScraper.ArtCandidate> fetchCandidates(Context ctx, String title,
                                                                    int systemId, String slot) {
        List<ArtworkScraper.ArtCandidate> list = new ArrayList<ArtworkScraper.ArtCandidate>();
        Credentials creds = getCredentials(ctx);
        if (!creds.isConfigured()) return list;
        try {
            JSONObject jeu = queryJeu(creds, title, systemId);
            if (jeu == null) return list;
            JSONArray medias = jeu.optJSONArray("medias");
            if (medias == null) return list;
            String[] wanted;
            if ("grid_portrait".equals(slot)) {
                wanted = new String[] { "box-2D", "box-3D", "box-2D-front", "mixrbv2" };
            } else if ("logo".equals(slot)) {
                wanted = new String[] { "wheel-hd", "wheel", "wheel-carbon" };
            } else {
                wanted = new String[] { "fanart", "ss", "sstitle" };
            }
            for (String type : wanted) {
                for (int i = 0; i < medias.length(); i++) {
                    JSONObject m = medias.optJSONObject(i);
                    if (m == null) continue;
                    if (!type.equalsIgnoreCase(m.optString("type", ""))) continue;
                    String url = m.optString("url", "");
                    if (url.isEmpty()) continue;
                    String reg = m.optString("region", "");
                    String label = "ScreenScraper · " + type + (reg.isEmpty() ? "" : " (" + reg.toUpperCase() + ")");
                    list.add(new ArtworkScraper.ArtCandidate(url, url, label, "ScreenScraper"));
                    if (list.size() >= 10) return list;
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "ScreenScraper candidates failed: " + t.getMessage());
        }
        return list;
    }

    private static JSONObject queryJeu(Credentials creds, String title, int systemId) throws Exception {
        StringBuilder sb = new StringBuilder(API_URL).append("?softname=DreamDeck&output=json");
        if (!creds.devId.isEmpty() && !creds.devPass.isEmpty()) {
            sb.append("&devid=").append(URLEncoder.encode(creds.devId, "UTF-8"));
            sb.append("&devpassword=").append(URLEncoder.encode(creds.devPass, "UTF-8"));
        }
        if (!creds.user.isEmpty() && !creds.pass.isEmpty()) {
            sb.append("&ssid=").append(URLEncoder.encode(creds.user, "UTF-8"));
            sb.append("&sspassword=").append(URLEncoder.encode(creds.pass, "UTF-8"));
        }
        if (systemId > 0) {
            sb.append("&systemeid=").append(systemId);
        }
        String romnom = title.trim() + ".zip";
        sb.append("&romnom=").append(URLEncoder.encode(romnom, "UTF-8"));

        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(sb.toString()).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "DreamDeck/6.0");
            if (conn.getResponseCode() != 200) return null;
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int r;
            while ((r = is.read(buf)) != -1) {
                baos.write(buf, 0, r);
            }
            is.close();
            JSONObject root = new JSONObject(new String(baos.toByteArray(), StandardCharsets.UTF_8));
            JSONObject resp = root.optJSONObject("response");
            return (resp != null) ? resp.optJSONObject("jeu") : null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static GameMetadata parseMetadata(JSONObject jeu, String fallbackTitle) {
        GameMetadata m = new GameMetadata();
        m.title = pickLocalized(jeu.optJSONArray("noms"), "region", new String[] { "us", "wor", "eu", "ss" }, fallbackTitle);
        m.description = pickLocalized(jeu.optJSONArray("synopsis"), "langue", new String[] { "en" }, "");
        JSONObject dev = jeu.optJSONObject("developpeur");
        if (dev != null) m.developer = dev.optString("text", "");
        JSONObject sys = jeu.optJSONObject("systeme");
        if (sys != null) m.systemName = sys.optString("text", "");
        JSONObject players = jeu.optJSONObject("joueurs");
        if (players != null) m.players = players.optString("text", "");
        JSONObject note = jeu.optJSONObject("note");
        if (note != null) {
            int val = note.optInt("text", -1);
            if (val >= 0 && val <= 20) m.rating = val * 5;
            else if (val > 20 && val <= 100) m.rating = val;
        }
        String date = pickLocalized(jeu.optJSONArray("dates"), "region", new String[] { "us", "wor", "eu", "jp" }, "");
        if (date.length() >= 4) m.releaseYear = date.substring(0, 4);

        JSONArray genres = jeu.optJSONArray("genres");
        if (genres != null && genres.length() > 0) {
            JSONObject g0 = genres.optJSONObject(0);
            if (g0 != null) {
                m.genre = pickLocalized(g0.optJSONArray("noms"), "langue", new String[] { "en" }, "");
            }
        }
        return m;
    }

    private static String pickLocalized(JSONArray arr, String key, String[] prefs, String fallback) {
        if (arr == null || arr.length() == 0) return fallback;
        for (String want : prefs) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (want.equalsIgnoreCase(o.optString(key, ""))) {
                    String txt = o.optString("text", "").trim();
                    if (!txt.isEmpty()) return txt;
                }
            }
        }
        JSONObject first = arr.optJSONObject(0);
        if (first != null) {
            String txt = first.optString("text", "").trim();
            if (!txt.isEmpty()) return txt;
        }
        return fallback;
    }

    private static String pickMediaUrl(JSONArray medias, String[] types) {
        String[] regOrder = { "us", "wor", "eu", "en", "" };
        for (String t : types) {
            for (String reg : regOrder) {
                for (int i = 0; i < medias.length(); i++) {
                    JSONObject m = medias.optJSONObject(i);
                    if (m == null) continue;
                    if (!t.equalsIgnoreCase(m.optString("type", ""))) continue;
                    String mr = m.optString("region", "");
                    if (!reg.isEmpty() && !reg.equalsIgnoreCase(mr)) continue;
                    String url = m.optString("url", "");
                    if (!url.isEmpty()) return url;
                }
            }
        }
        return null;
    }
}
