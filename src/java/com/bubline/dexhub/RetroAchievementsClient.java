package com.bubline.dexhub;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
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
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Free official RetroAchievements.org Web API integration.
 * Resolves retro ROM titles against RA console game lists (7-day disk cache) and shows live
 * earned count, completion %, and next recommended unlockable achievement (6-hour cache).
 */
public class RetroAchievementsClient {

    private static final String TAG = "DreamDeckRA";
    private static final int TIMEOUT_MS = 7000;
    private static final long LIST_TTL_MS = 7L * 24L * 3_600_000L;
    private static final long PROG_TTL_MS = 6L * 3_600_000L;

    private static final String KEY_USER = "ra_user";
    private static final String KEY_API_KEY = "ra_api_key";
    private static final String KEY_GID_PREFIX = "ra_gid_";
    private static final String KEY_PROG_PREFIX = "ra_prog_";

    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final Map<String, RAProgress> MEM_CACHE = new ConcurrentHashMap<>();

    public static class RAProgress {
        public final int gameId;
        public final String gameTitle;
        public final int earned;
        public final int total;
        public final int earnedHardcore;
        public final int completionPct;
        public final int pointsEarned;
        public final int pointsTotal;
        public final String nextTitle;
        public final String nextDesc;
        public final int nextPoints;
        public final long fetchedAtMs;

        public RAProgress(int gameId, String gameTitle, int earned, int total, int earnedHardcore,
                          int completionPct, int pointsEarned, int pointsTotal,
                          String nextTitle, String nextDesc, int nextPoints, long fetchedAtMs) {
            this.gameId = gameId;
            this.gameTitle = gameTitle;
            this.earned = earned;
            this.total = total;
            this.earnedHardcore = earnedHardcore;
            this.completionPct = completionPct;
            this.pointsEarned = pointsEarned;
            this.pointsTotal = pointsTotal;
            this.nextTitle = nextTitle;
            this.nextDesc = nextDesc;
            this.nextPoints = nextPoints;
            this.fetchedAtMs = fetchedAtMs;
        }
    }

    public interface ProgressCallback {
        void onResult(RAProgress progress, String error);
    }

    public static String getUser(Context ctx) {
        return DeXAutoService.getPrefs(ctx).getString(KEY_USER, "").trim();
    }

    public static String getApiKey(Context ctx) {
        return DeXAutoService.getPrefs(ctx).getString(KEY_API_KEY, "").trim();
    }

    public static boolean isConfigured(Context ctx) {
        return !getUser(ctx).isEmpty() && !getApiKey(ctx).isEmpty();
    }

    public static void setCredentials(Context ctx, String user, String apiKey) {
        String u = (user != null) ? user.trim() : "";
        String k = (apiKey != null) ? apiKey.trim() : "";
        DeXAutoService.getPrefs(ctx).edit()
            .putString(KEY_USER, u)
            .putString(KEY_API_KEY, k)
            .apply();
        MEM_CACHE.clear();
    }

    public static int getConsoleId(String tag, String romPath) {
        String t = (tag != null) ? tag.toLowerCase(Locale.US) : "";
        String p = (romPath != null) ? romPath.toLowerCase(Locale.US) : "";
        if (t.contains("gamecube") || t.equals("gc") || p.contains("/gc/") || p.contains("/gamecube/") || p.endsWith(".gcm")) return 16;
        if (t.contains("wii") || p.contains("/wii/") || p.endsWith(".wbfs") || p.endsWith(".wad")) return 19;
        if (t.contains("dolphin")) return 16;
        if (t.contains("psp") || t.contains("ppsspp")) return 41;
        if (t.contains("ps2") || t.contains("nethersx") || t.contains("aethersx")) return 21;
        if (t.contains("ps1") || t.contains("psx") || t.contains("duckstation")) return 12;
        if (t.contains("3ds") || t.contains("azahar") || t.contains("citra")) return 62;
        if (t.contains("nds") || t.contains("ds") || t.contains("melonds") || t.contains("drastic")) return 18;
        if (t.contains("snes")) return 3;
        if (t.contains("nes")) return 7;
        if (t.contains("gba")) return 5;
        if (t.contains("gbc")) return 6;
        if (t.equals("gb")) return 4;
        if (t.contains("n64")) return 2;
        if (t.contains("genesis") || t.contains("megadrive")) return 1;
        if (t.contains("dreamcast") || t.contains("flycast")) return 40;
        if (t.contains("pce") || t.contains("turbografx")) return 8;
        return 0;
    }

    public static boolean isRetroCandidate(String tag, String romPath) {
        return getConsoleId(tag, romPath) > 0;
    }

    public static void fetchProgressAsync(final Context ctx, final String pkg, final String title,
                                          final String tag, final String romPath,
                                          final ProgressCallback cb) {
        if (ctx == null || pkg == null || cb == null) return;
        final Context appCtx = ctx.getApplicationContext();
        final String user = getUser(appCtx);
        final String key = getApiKey(appCtx);
        if (user.isEmpty() || key.isEmpty()) {
            UI.post(() -> cb.onResult(null, "Not configured"));
            return;
        }
        final int consoleId = getConsoleId(tag, romPath);
        if (consoleId <= 0) {
            UI.post(() -> cb.onResult(null, "Unsupported platform"));
            return;
        }

        // Check in-memory cache first
        RAProgress cached = MEM_CACHE.get(pkg);
        long now = System.currentTimeMillis();
        if (cached != null && (now - cached.fetchedAtMs) < PROG_TTL_MS) {
            final RAProgress fc = cached;
            UI.post(() -> cb.onResult(fc, null));
            return;
        }

        Thread t = new Thread(() -> {
            try {
                SharedPreferences sp = DeXAutoService.getPrefs(appCtx);
                // Check persisted cache
                String rawProg = sp.getString(KEY_PROG_PREFIX + pkg, "");
                if (rawProg != null && !rawProg.isEmpty()) {
                    try {
                        JSONObject po = new JSONObject(rawProg);
                        long ts = po.optLong("ts", 0L);
                        if ((now - ts) < PROG_TTL_MS) {
                            RAProgress fromDisk = new RAProgress(
                                po.optInt("gid"), po.optString("gt", ""),
                                po.optInt("e"), po.optInt("t"), po.optInt("hc"),
                                po.optInt("pct"), po.optInt("pe"), po.optInt("pt"),
                                po.optString("nt", ""), po.optString("nd", ""), po.optInt("np"), ts);
                            MEM_CACHE.put(pkg, fromDisk);
                            UI.post(() -> cb.onResult(fromDisk, null));
                            return;
                        }
                    } catch (Throwable ignored) {}
                }

                // Resolve RA Game ID
                int gameId = sp.getInt(KEY_GID_PREFIX + pkg, -1);
                if (gameId <= 0) {
                    gameId = resolveGameId(appCtx, consoleId, title, key);
                    if (gameId <= 0 && consoleId == 16) {
                        gameId = resolveGameId(appCtx, 19, title, key);
                    } else if (gameId <= 0 && consoleId == 19) {
                        gameId = resolveGameId(appCtx, 16, title, key);
                    }
                    if (gameId > 0) {
                        sp.edit().putInt(KEY_GID_PREFIX + pkg, gameId).apply();
                    }
                }
                if (gameId <= 0) {
                    UI.post(() -> cb.onResult(null, "Game not found on RetroAchievements"));
                    return;
                }

                String url = "https://retroachievements.org/API/API_GetGameInfoAndUserProgress.php?u="
                    + URLEncoder.encode(user, "UTF-8")
                    + "&g=" + gameId
                    + "&y=" + URLEncoder.encode(key, "UTF-8");
                String body = httpGet(url);
                if (body == null || body.isEmpty()) {
                    UI.post(() -> cb.onResult(null, "Network error"));
                    return;
                }
                JSONObject o = new JSONObject(body);
                String gTitle = o.optString("Title", title);
                int total = o.optInt("NumAchievements", 0);
                int earned = o.optInt("NumAwardedToUser", 0);
                int earnedHc = o.optInt("NumAwardedToUserHardcore", 0);
                int pct = (total > 0) ? Math.round(earned * 100f / total) : 0;

                int ptsEarned = 0;
                int ptsTotal = 0;
                String nextTitle = "";
                String nextDesc = "";
                int nextPts = 0;
                int bestNumAwarded = -1;

                JSONObject achs = o.optJSONObject("Achievements");
                if (achs != null) {
                    Iterator<String> keys = achs.keys();
                    while (keys.hasNext()) {
                        JSONObject a = achs.optJSONObject(keys.next());
                        if (a == null) continue;
                        int pts = a.optInt("Points", 0);
                        ptsTotal += pts;
                        String dEarned = a.optString("DateEarned", "");
                        if (!dEarned.isEmpty()) {
                            ptsEarned += pts;
                        } else {
                            int awarded = a.optInt("NumAwarded", 0);
                            if (awarded > bestNumAwarded) {
                                bestNumAwarded = awarded;
                                nextTitle = a.optString("Title", "");
                                nextDesc = a.optString("Description", "");
                                nextPts = pts;
                            }
                        }
                    }
                }

                RAProgress prog = new RAProgress(gameId, gTitle, earned, total, earnedHc,
                    pct, ptsEarned, ptsTotal, nextTitle, nextDesc, nextPts, now);
                MEM_CACHE.put(pkg, prog);
                try {
                    JSONObject save = new JSONObject();
                    save.put("gid", gameId);
                    save.put("gt", gTitle);
                    save.put("e", earned);
                    save.put("t", total);
                    save.put("hc", earnedHc);
                    save.put("pct", pct);
                    save.put("pe", ptsEarned);
                    save.put("pt", ptsTotal);
                    save.put("nt", nextTitle);
                    save.put("nd", nextDesc);
                    save.put("np", nextPts);
                    save.put("ts", now);
                    sp.edit().putString(KEY_PROG_PREFIX + pkg, save.toString()).apply();
                } catch (Throwable ignored) {}

                UI.post(() -> cb.onResult(prog, null));
            } catch (Throwable ex) {
                Log.w(TAG, "RA fetch failed for " + title + ": " + ex.getMessage());
                UI.post(() -> cb.onResult(null, "Error loading achievements"));
            }
        }, "ra-fetch");
        t.setDaemon(true);
        t.start();
    }

    private static int resolveGameId(Context ctx, int consoleId, String rawTitle, String apiKey) {
        try {
            File cacheFile = new File(ctx.getCacheDir(), "ra_list_" + consoleId + ".json");
            String body = null;
            if (cacheFile.exists() && (System.currentTimeMillis() - cacheFile.lastModified()) < LIST_TTL_MS) {
                body = readFile(cacheFile);
            }
            if (body == null || body.isEmpty()) {
                String url = "https://retroachievements.org/API/API_GetGameList.php?i=" + consoleId
                    + "&f=1&y=" + URLEncoder.encode(apiKey, "UTF-8");
                body = httpGet(url);
                if (body != null && body.startsWith("[")) {
                    writeFile(cacheFile, body);
                }
            }
            if (body == null || !body.startsWith("[")) return -1;

            String cleaned = rawTitle.replaceAll("\\([^)]*\\)", " ")
                .replaceAll("(?i)\\b(deluxe|hd|remastered|recomp|native|edition)\\b", " ")
                .replaceAll("\\s+", " ").trim();
            String normQ = normalize(cleaned);
            Set<String> qw = sigWords(cleaned);
            if (normQ.isEmpty()) return -1;

            JSONArray arr = new JSONArray(body);
            int bestId = -1;
            int bestScore = 0;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String t = o.optString("Title", "");
                int id = o.optInt("ID", -1);
                if (id <= 0 || t.isEmpty()) continue;
                String normT = normalize(t.replaceAll("\\([^)]*\\)", " "));
                if (normT.equals(normQ)) return id;
                Set<String> tw = sigWords(t);
                int shared = 0;
                int extra = 0;
                for (String w : tw) {
                    if (qw.contains(w)) shared++;
                    else extra++;
                }
                if (shared == 0) continue;
                if (qw.size() >= 2 && shared < 2) continue;
                int score = shared * 20 - extra * 4 - Math.max(0, qw.size() - shared) * 6;
                if (t.toLowerCase(Locale.US).contains("subset") || t.toLowerCase(Locale.US).contains("hack")) {
                    score -= 15;
                }
                if (score > bestScore) {
                    bestScore = score;
                    bestId = id;
                }
            }
            return (bestScore >= 16) ? bestId : -1;
        } catch (Throwable t) {
            return -1;
        }
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static Set<String> sigWords(String s) {
        Set<String> out = new HashSet<>();
        for (String w : normalize(s).split("\\s+")) {
            if (w.length() >= 2 && !w.equals("the") && !w.equals("and") && !w.equals("of")) {
                out.add(w);
            }
        }
        return out;
    }

    private static String readFile(File f) {
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int off = 0;
            while (off < buf.length) {
                int r = fis.read(buf, off, buf.length - off);
                if (r < 0) break;
                off += r;
            }
            return new String(buf, 0, off, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return null;
        } finally {
            if (fis != null) try { fis.close(); } catch (Throwable ignored) {}
        }
    }

    private static void writeFile(File f, String content) {
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(f);
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        } finally {
            if (fos != null) try { fos.close(); } catch (Throwable ignored) {}
        }
    }

    private static String httpGet(String urlStr) {
        HttpURLConnection conn = null;
        BufferedReader br = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "DreamDeck/7.0");
            if (conn.getResponseCode() != 200) return null;
            InputStream is = conn.getInputStream();
            br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (Throwable t) {
            return null;
        } finally {
            if (br != null) try { br.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }
}
