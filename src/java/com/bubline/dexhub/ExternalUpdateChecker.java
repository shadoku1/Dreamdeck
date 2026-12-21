package com.bubline.dexhub;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.InstallSourceInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Checks installed recomps, decomp ports, emulators, recomp engines (Peanuts Native / Banana Native),
 * and companion launchers against their official release APIs (GitHub, Forgejo/Gitea, Dolphin Beta JSON),
 * with 6-hour caching, custom per-app GitHub repo overrides, and Play Store / Galaxy Store detection.
 */
public class ExternalUpdateChecker {

    private static final String TAG = "DreamDeckExtUpd";
    private static final long CACHE_TTL_MS = 6L * 3_600_000L;
    private static final int TIMEOUT_MS = 6500;
    private static final String PREF_PREFIX = "ext_upd_";
    private static final String PREF_CUSTOM_REPO_PREFIX = "ext_repo_";

    private static final int API_GITHUB_LATEST = 0;   // /releases/latest JSON object
    private static final int API_RELEASE_ARRAY = 1;   // JSON array (Forgejo/Gitea or GitHub ?per_page=5)
    private static final int API_DOLPHIN_BETA = 2;    // dolphin-emu.org/update/latest/beta/ {"shortrev":...}

    public static class TrackedApp {
        public final String pkg;
        public final String displayName;
        public final String primaryUrl;
        public final int primaryType;
        public final String releasePageUrl;
        public final String fallbackApiUrl;
        public final int fallbackType;

        static TrackedApp github(String pkg, String name, String repo) {
            return new TrackedApp(pkg, name,
                "https://api.github.com/repos/" + repo + "/releases/latest", API_GITHUB_LATEST,
                "https://github.com/" + repo + "/releases/latest",
                null, API_GITHUB_LATEST);
        }

        static TrackedApp githubWithFallback(String pkg, String name, String repo,
                                             String fallbackApi, int fallbackType) {
            return new TrackedApp(pkg, name,
                "https://api.github.com/repos/" + repo + "/releases/latest", API_GITHUB_LATEST,
                "https://github.com/" + repo + "/releases/latest",
                fallbackApi, fallbackType);
        }

        static TrackedApp arrayApi(String pkg, String name, String apiUrl, String releasePage) {
            return new TrackedApp(pkg, name, apiUrl, API_RELEASE_ARRAY, releasePage, null, API_RELEASE_ARRAY);
        }

        TrackedApp(String pkg, String displayName, String primaryUrl, int primaryType,
                   String releasePageUrl, String fallbackApiUrl, int fallbackType) {
            this.pkg = pkg;
            this.displayName = displayName;
            this.primaryUrl = primaryUrl;
            this.primaryType = primaryType;
            this.releasePageUrl = releasePageUrl;
            this.fallbackApiUrl = fallbackApiUrl;
            this.fallbackType = fallbackType;
        }
    }

    public static class Status {
        public final String pkg;
        public final String displayName;
        public final String installedVersion;
        public final String latestVersion;
        public final String releaseUrl;
        public final long checkedAtMs;
        public final boolean updateAvailable;
        public final boolean checked;

        Status(String pkg, String displayName, String installedVersion, String latestVersion,
               String releaseUrl, long checkedAtMs, boolean updateAvailable, boolean checked) {
            this.pkg = pkg;
            this.displayName = displayName;
            this.installedVersion = installedVersion;
            this.latestVersion = latestVersion;
            this.releaseUrl = releaseUrl;
            this.checkedAtMs = checkedAtMs;
            this.updateAvailable = updateAvailable;
            this.checked = checked;
        }
    }

    public static class StoreInfo {
        public final String versionName;
        public final String sourceLabel; // "Play Store", "Galaxy Store", or ""
        public final boolean isPlayStore;

        StoreInfo(String versionName, String sourceLabel, boolean isPlayStore) {
            this.versionName = versionName;
            this.sourceLabel = sourceLabel;
            this.isPlayStore = isPlayStore;
        }
    }

    public interface Callback {
        void onComplete(int checkedCount, int updatesCount);
    }

    public static final TrackedApp[] REGISTRY = {
        // --- Recomp Engines ---
        TrackedApp.githubWithFallback(
            "dev.nxnative.android.peanuts", "Peanuts Native", "igawa6/peanuts-native",
            "https://git.peanuts-native.dev/api/v1/repos/igawa6/peanuts-native/releases/latest",
            API_GITHUB_LATEST),
        TrackedApp.arrayApi(
            "dev.nxnative.android", "Banana Native",
            "https://git.eden-emu.dev/api/v1/repos/moceure/BananaNative/releases?limit=1",
            "https://git.eden-emu.dev/moceure/BananaNative/releases"),

        // --- Native Recomps & Decomp Ports ---
        TrackedApp.github("com.mhgu.recomp", "MHGU Native", "khorne-hub/gu-native"),
        TrackedApp.github("org.wwhdrecomp.wwhd", "Wind Waker HD", "ZeldaWWHDRecomp/ZeldaWWHDRecomp"),
        TrackedApp.github("com.linkzenic.soh", "Ship of Harkinian", "linkzenic/Shipwright-Ports"),
        TrackedApp.github("com.dishii.soh", "Ship of Harkinian", "Waterdish/Shipwright-Android"),
        TrackedApp.github("com.linkzenic.two_ship", "2Ship2Harkinian", "linkzenic/2ship2harkinian-Ports"),
        TrackedApp.github("com.linkzenic.twoship", "2Ship2Harkinian", "linkzenic/2ship2harkinian-Ports"),
        TrackedApp.github("com.dishii.two_ship", "2Ship2Harkinian", "Waterdish/2ship2harkinian-Android"),
        TrackedApp.github("com.waterdish.twoship", "2Ship2Harkinian", "Waterdish/2ship2harkinian-Android"),
        TrackedApp.github("com.linkzenic.zelda64recomp", "Zelda64Recomp", "linkzenic/Zelda64Recomp-Android"),
        TrackedApp.github("com.izzy2lost.spaghettikart", "SpaghettiKart", "izzy2lost/SpaghettiKart"),
        TrackedApp.github("com.harbourmasters.spaghettikart", "SpaghettiKart", "izzy2lost/SpaghettiKart"),
        TrackedApp.github("com.izzy2lost.starship", "Starship", "izzy2lost/Starship"),
        TrackedApp.github("com.harbourmasters.starship", "Starship", "izzy2lost/Starship"),
        TrackedApp.github("org.diasurgical.devilutionx", "DevilutionX", "diasurgical/devilutionX"),
        TrackedApp.github("is.xyz.omw", "OpenMW", "Sisah2/openmw-android"),
        TrackedApp.github("is.xyz.omw_nightly", "OpenMW", "Sisah2/openmw-android"),
        TrackedApp.github("com.sisah.openmw", "OpenMW", "Sisah2/openmw-android"),
        TrackedApp.github("com.rsdk.sonicmania", "RSDKv5", "RSDKModding/RSDKv5-Decompilation"),
        TrackedApp.github("org.rsdkv5.android", "RSDKv5", "RSDKModding/RSDKv5-Decompilation"),

        // --- Emulators & PC Translation Layers ---
        new TrackedApp("org.dolphinemu.dolphinemu", "Dolphin",
            "https://dolphin-emu.org/update/latest/beta/", API_DOLPHIN_BETA,
            "https://dolphin-emu.org/download/", null, API_DOLPHIN_BETA),
        TrackedApp.arrayApi(
            "dev.eden.eden_emulator", "Eden",
            "https://git.eden-emu.dev/api/v1/repos/eden-emu/eden/releases?limit=1",
            "https://git.eden-emu.dev/eden-emu/eden/releases"),
        TrackedApp.github("org.azahar_emu.azahar", "Azahar", "azahar-emu/azahar"),
        TrackedApp.github("org.ppsspp.ppsspp", "PPSSPP", "hrydgard/ppsspp"),
        TrackedApp.github("org.ppsspp.ppssppgold", "PPSSPP Gold", "hrydgard/ppsspp"),
        TrackedApp.arrayApi(
            "com.github.stenzek.duckstation", "DuckStation",
            "https://api.github.com/repos/stenzek/duckstation/releases?per_page=5",
            "https://github.com/stenzek/duckstation/releases"),
        TrackedApp.github("xyz.aethersx2.android", "NetherSX2", "Trixarian/NetherSX2-patch"),
        TrackedApp.github("me.magnum.melonds", "melonDS", "rafaelvcaetano/melonDS-android"),
        TrackedApp.github("com.flycast.emulator", "Flycast", "flyinghead/flycast"),
        TrackedApp.github("org.vita3k.emulator", "Vita3K", "Vita3K/Vita3K-Android"),
        TrackedApp.github("info.cemu.cemu", "Cemu", "SSimco/Cemu"),
        TrackedApp.github("com.retroarch.aarch64", "RetroArch", "libretro/RetroArch"),
        TrackedApp.github("com.retroarch", "RetroArch", "libretro/RetroArch"),
        TrackedApp.github("com.winlator", "Winlator", "brunodev85/winlator"),
        TrackedApp.github("com.winlator.cmod", "Winlator CMod", "coffincolors/winlator"),

        // --- Companion Launchers ---
        TrackedApp.github("com.ruby.wavelauncher", "Wave Launcher", "WaveLauncher/WaveLauncher"),
        TrackedApp.github("com.magneticchen.daijishou", "Daijisho", "TapiocaFox/Daijishou")
    };

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final Map<String, Status> CACHE = new ConcurrentHashMap<String, Status>();
    private static volatile boolean hydrated = false;
    private static volatile boolean running = false;

    public static boolean isRunning() {
        return running;
    }

    public static String getCustomRepo(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return "";
        String raw = DeXAutoService.getPrefs(ctx).getString(PREF_CUSTOM_REPO_PREFIX + pkg, "");
        return (raw != null) ? raw.trim() : "";
    }

    public static void setCustomRepo(Context ctx, String pkg, String ownerSlashRepo) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return;
        String clean = (ownerSlashRepo != null) ? ownerSlashRepo.trim() : "";
        // Allow pasting full GitHub URLs like https://github.com/owner/repo
        if (clean.startsWith("https://github.com/")) clean = clean.substring("https://github.com/".length());
        else if (clean.startsWith("http://github.com/")) clean = clean.substring("http://github.com/".length());
        if (clean.endsWith("/")) clean = clean.substring(0, clean.length() - 1);
        SharedPreferences.Editor ed = DeXAutoService.getPrefs(ctx).edit();
        if (clean.isEmpty()) {
            ed.remove(PREF_CUSTOM_REPO_PREFIX + pkg);
        } else {
            ed.putString(PREF_CUSTOM_REPO_PREFIX + pkg, clean);
        }
        ed.remove(PREF_PREFIX + pkg);
        ed.apply();
        CACHE.remove(pkg);
    }

    public static TrackedApp findTracked(String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        for (TrackedApp app : REGISTRY) {
            if (app.pkg.equals(pkg)) return app;
        }
        return null;
    }

    public static String resolveTrackedPackage(Context ctx, String pkg, String emulatorPkg) {
        if (pkg != null && !getCustomRepo(ctx, pkg).isEmpty()) return pkg;
        if (findTracked(pkg) != null) return pkg;
        if (pkg != null && pkg.equals("com.bubline.mkwdeluxex")) {
            return "org.dolphinemu.dolphinemu";
        }
        if (pkg != null && pkg.startsWith("com.bubline.") && !pkg.equals("com.bubline.dexhub")) {
            return PeanutsManager.PEANUTS_PKG;
        }
        if (emulatorPkg != null && (!getCustomRepo(ctx, emulatorPkg).isEmpty() || findTracked(emulatorPkg) != null)) {
            return emulatorPkg;
        }
        return null;
    }

    public static StoreInfo getStoreInfo(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty() || pkg.startsWith("rom_")) return null;
        try {
            PackageManager pm = ctx.getPackageManager();
            PackageInfo pi = pm.getPackageInfo(pkg, 0);
            String ver = (pi != null && pi.versionName != null) ? pi.versionName.trim() : "";
            if (ver.isEmpty()) return null;
            String installer = "";
            try {
                InstallSourceInfo isi = pm.getInstallSourceInfo(pkg);
                if (isi != null && isi.getInstallingPackageName() != null) {
                    installer = isi.getInstallingPackageName();
                }
            } catch (Throwable ignored) {}
            String src = "";
            boolean isPlay = false;
            if ("com.android.vending".equals(installer)) {
                src = "Play Store";
                isPlay = true;
            } else if ("com.sec.android.app.samsungapps".equals(installer)) {
                src = "Galaxy Store";
            }
            return new StoreInfo(ver, src, isPlay);
        } catch (Throwable t) {
            return null;
        }
    }

    private static synchronized void ensureHydrated(Context ctx) {
        if (hydrated || ctx == null) return;
        hydrated = true;
        try {
            SharedPreferences sp = DeXAutoService.getPrefs(ctx);
            PackageManager pm = ctx.getPackageManager();
            for (TrackedApp app : getAllTrackedApps(ctx)) {
                String raw = sp.getString(PREF_PREFIX + app.pkg, "");
                if (raw == null || raw.isEmpty()) continue;
                try {
                    JSONObject o = new JSONObject(raw);
                    String cachedInst = o.optString("inst", "");
                    String latest = o.optString("latest", "");
                    String url = o.optString("url", "");
                    long ts = o.optLong("ts", 0L);
                    String curInst = getInstalledVersion(pm, app.pkg);
                    if (curInst == null || curInst.isEmpty()) continue;
                    boolean valid = !latest.isEmpty() && curInst.equals(cachedInst);
                    boolean hasUpd = valid && isNewerVersion(latest, curInst);
                    CACHE.put(app.pkg, new Status(app.pkg, app.displayName, curInst, latest, url, ts, hasUpd, valid));
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    private static List<TrackedApp> getAllTrackedApps(Context ctx) {
        List<TrackedApp> list = new ArrayList<TrackedApp>();
        SharedPreferences sp = DeXAutoService.getPrefs(ctx);
        // Built-in entries (custom repo overrides take priority)
        for (TrackedApp app : REGISTRY) {
            String custom = sp.getString(PREF_CUSTOM_REPO_PREFIX + app.pkg, "");
            if (custom != null && !custom.trim().isEmpty()) {
                list.add(TrackedApp.github(app.pkg, app.displayName, custom.trim()));
            } else {
                list.add(app);
            }
        }
        // Any custom repos attached to non-registry packages
        try {
            Map<String, ?> all = sp.getAll();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                String k = e.getKey();
                if (!k.startsWith(PREF_CUSTOM_REPO_PREFIX)) continue;
                String pkg = k.substring(PREF_CUSTOM_REPO_PREFIX.length());
                if (findTracked(pkg) != null) continue;
                String repo = (e.getValue() instanceof String) ? ((String) e.getValue()).trim() : "";
                if (!repo.isEmpty()) {
                    list.add(TrackedApp.github(pkg, pkg, repo));
                }
            }
        } catch (Throwable ignored) {}
        return list;
    }

    public static Status getStatus(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        ensureHydrated(ctx);
        return CACHE.get(pkg);
    }

    public static int countAvailableUpdates(Context ctx) {
        ensureHydrated(ctx);
        int cnt = 0;
        for (Status st : CACHE.values()) {
            if (st != null && st.checked && st.updateAvailable) cnt++;
        }
        return cnt;
    }

    public static List<Status> getUpdatesList(Context ctx) {
        ensureHydrated(ctx);
        List<Status> out = new ArrayList<Status>();
        for (TrackedApp app : getAllTrackedApps(ctx)) {
            Status st = CACHE.get(app.pkg);
            if (st != null && st.checked && st.updateAvailable) {
                out.add(st);
            }
        }
        return out;
    }

    public static void checkAllInstalledAsync(final Context ctx, final boolean force, final Callback cb) {
        if (ctx == null) {
            if (cb != null) UI.post(() -> cb.onComplete(0, 0));
            return;
        }
        final Context appCtx = ctx.getApplicationContext();
        ensureHydrated(appCtx);
        if (running) return;
        EXEC.execute(() -> {
            running = true;
            int checked = 0;
            int updates = 0;
            try {
                PackageManager pm = appCtx.getPackageManager();
                SharedPreferences sp = DeXAutoService.getPrefs(appCtx);
                long now = System.currentTimeMillis();

                for (TrackedApp app : getAllTrackedApps(appCtx)) {
                    String instVer = getInstalledVersion(pm, app.pkg);
                    if (instVer == null || instVer.isEmpty()) {
                        CACHE.remove(app.pkg);
                        continue;
                    }
                    checked++;

                    Status prev = CACHE.get(app.pkg);
                    if (!force && prev != null && prev.checked
                        && instVer.equals(prev.installedVersion)
                        && (now - prev.checkedAtMs) < CACHE_TTL_MS) {
                        if (prev.updateAvailable) updates++;
                        continue;
                    }

                    String[] parsed = fetchLatestTagAndUrl(app.primaryUrl, app.primaryType, app.releasePageUrl);
                    if (parsed == null && app.fallbackApiUrl != null) {
                        parsed = fetchLatestTagAndUrl(app.fallbackApiUrl, app.fallbackType, app.releasePageUrl);
                    }
                    if (parsed == null) {
                        if (prev != null && prev.checked && instVer.equals(prev.installedVersion) && prev.updateAvailable) {
                            updates++;
                        }
                        continue;
                    }

                    String tag = parsed[0];
                    String htmlUrl = parsed[1];
                    if (tag == null || tag.isEmpty()) continue;

                    boolean hasUpd = isNewerVersion(tag, instVer);
                    Status st = new Status(app.pkg, app.displayName, instVer, tag, htmlUrl, now, hasUpd, true);
                    CACHE.put(app.pkg, st);
                    if (hasUpd) updates++;

                    try {
                        JSONObject o = new JSONObject();
                        o.put("inst", instVer);
                        o.put("latest", tag);
                        o.put("url", htmlUrl);
                        o.put("ts", now);
                        sp.edit().putString(PREF_PREFIX + app.pkg, o.toString()).apply();
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable t) {
                Log.w(TAG, "External update check failed: " + t.getMessage());
            } finally {
                running = false;
                final int fc = checked;
                final int fu = updates;
                if (cb != null) {
                    UI.post(() -> cb.onComplete(fc, fu));
                }
            }
        });
    }

    private static String[] fetchLatestTagAndUrl(String apiUrl, int type, String defaultReleaseUrl) {
        String body = httpGet(apiUrl);
        if (body == null || body.isEmpty()) return null;
        try {
            if (type == API_DOLPHIN_BETA) {
                JSONObject o = new JSONObject(body);
                String shortRev = o.optString("shortrev", "").trim();
                if (shortRev.isEmpty()) return null;
                return new String[] { shortRev, defaultReleaseUrl };
            }
            if (type == API_RELEASE_ARRAY) {
                JSONArray arr = new JSONArray(body);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String tag = o.optString("tag_name", o.optString("name", "")).trim();
                    if (tag.isEmpty() || "latest".equalsIgnoreCase(tag) || "nightly".equalsIgnoreCase(tag)) {
                        continue;
                    }
                    String html = o.optString("html_url", defaultReleaseUrl).trim();
                    return new String[] { tag, html.isEmpty() ? defaultReleaseUrl : html };
                }
                return null;
            }
            // API_GITHUB_LATEST (or Forgejo/Gitea /releases/latest JSON object)
            JSONObject o = new JSONObject(body);
            String tag = o.optString("tag_name", o.optString("name", "")).trim();
            if (tag.isEmpty()) return null;
            String html = o.optString("html_url", defaultReleaseUrl).trim();
            return new String[] { tag, html.isEmpty() ? defaultReleaseUrl : html };
        } catch (Throwable t) {
            return null;
        }
    }

    private static String getInstalledVersion(PackageManager pm, String pkg) {
        try {
            PackageInfo pi = pm.getPackageInfo(pkg, 0);
            if (pi != null && pi.versionName != null) {
                return pi.versionName.trim();
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String httpGet(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "DreamDeck/6.1");
            if (conn.getResponseCode() != 200) return null;
            InputStream is = conn.getInputStream();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int r;
            while ((r = is.read(buf)) != -1) {
                baos.write(buf, 0, r);
            }
            is.close();
            return new String(baos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    static boolean isNewerVersion(String latestRaw, String installedRaw) {
        ParsedVer l = parseVersion(latestRaw);
        ParsedVer i = parseVersion(installedRaw);
        if (l.nums.length == 0 || i.nums.length == 0) return false;
        int max = Math.max(l.nums.length, i.nums.length);
        for (int k = 0; k < max; k++) {
            int lv = (k < l.nums.length) ? l.nums[k] : 0;
            int iv = (k < i.nums.length) ? i.nums[k] : 0;
            if (lv != iv) return lv > iv;
        }
        // Tie on numeric segments: compare optional single trailing letter (e.g. Dolphin 2609a < 2609b, NetherSX2 2.2m < 2.2n)
        if (l.letter != 0 || i.letter != 0) {
            return l.letter > i.letter;
        }
        return false;
    }

    private static class ParsedVer {
        final int[] nums;
        final char letter;

        ParsedVer(int[] nums, char letter) {
            this.nums = nums;
            this.letter = letter;
        }
    }

    private static ParsedVer parseVersion(String raw) {
        if (raw == null) return new ParsedVer(new int[0], (char) 0);
        String s = raw.trim().toLowerCase(Locale.US);
        int start = -1;
        for (int k = 0; k < s.length(); k++) {
            char c = s.charAt(k);
            if (c >= '0' && c <= '9') {
                start = k;
                break;
            }
        }
        if (start < 0) return new ParsedVer(new int[0], (char) 0);
        List<Integer> parts = new ArrayList<Integer>();
        int idx = start;
        char trailingLetter = 0;
        while (idx < s.length()) {
            int end = idx;
            while (end < s.length() && s.charAt(end) >= '0' && s.charAt(end) <= '9') {
                end++;
            }
            if (end > idx) {
                try {
                    parts.add(Integer.parseInt(s.substring(idx, end)));
                } catch (Throwable ignored) {}
            }
            if (end >= s.length()) break;
            char sep = s.charAt(end);
            if (sep == '.') {
                idx = end + 1;
            } else {
                // Single trailing letter directly after digits (e.g. 2609b, 2.2n)
                if (sep >= 'a' && sep <= 'z') {
                    boolean isSingleLetter = (end + 1 >= s.length())
                        || !((s.charAt(end + 1) >= 'a' && s.charAt(end + 1) <= 'z'));
                    if (isSingleLetter) trailingLetter = sep;
                }
                break;
            }
        }
        int[] out = new int[parts.size()];
        for (int k = 0; k < parts.size(); k++) {
            out[k] = parts.get(k).intValue();
        }
        return new ParsedVer(out, trailingLetter);
    }
}
