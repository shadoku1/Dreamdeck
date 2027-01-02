package com.bubline.dexhub;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.SparseArray;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class DeXAutoService extends AccessibilityService {

    private static final String TAG = "BublineDexAuto";
    private static final String PREFS = "bubline_dex_prefs";
    private static final String KEY_AUTO_LAUNCH_HDMI = "auto_launch_hdmi";
    private static final String KEY_AUTO_FULLSCREEN = "auto_fullscreen";
    private static final String KEY_UI_SOUNDS = "ui_sounds";
    private static final String KEY_BACKDROP_MODE = "backdrop_mode"; // 0=LIVE, 1=BLEND, 2=STATIC
    private static final String KEY_TRAILER_MISS_PREFIX = "trailer_miss_";
    private static final long TRAILER_MISS_COOLDOWN_MS = 7L * 86_400_000L;
    private static final String SELF_PKG = "com.bubline.dexhub";
    private static final String PEANUTS_PKG = "dev.nxnative.android.peanuts";
    private static final String DOLPHIN_PKG = "org.dolphinemu.dolphinemu";
    private static final int MAX_RETRIES = 3;

    private static volatile DeXAutoService instance;
    private static volatile long selfWatchUntilMs = 0L;
    private static volatile long selfSuppressUntilMs = 0L;
    private static volatile long gameWatchUntilMs = 0L;
    private static volatile int watchedDisplayId = -1;
    private static final Set<String> watchedGamePkgs = Collections.synchronizedSet(new HashSet<String>());
    private static final Set<Integer> launchedExternalDisplays = Collections.synchronizedSet(new HashSet<Integer>());
    private static final Handler SHARED_UI = new Handler(Looper.getMainLooper());
    private static volatile String lastSnappedTaskKey = "";
    private static volatile int retryCount = 0;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private DisplayManager displayManager;
    private boolean listenerRegistered = false;

    private final Runnable checkRunnable = new Runnable() {
        @Override
        public void run() {
            checkAndSnapFullscreen();
        }
    };

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayAdded(int displayId) {
            maybeAutoLaunchOnExternal(DeXAutoService.this, displayId);
        }

        @Override
        public void onDisplayRemoved(int displayId) {
            onExternalDisplayRemoved(displayId);
        }

        @Override
        public void onDisplayChanged(int displayId) {
            maybeAutoLaunchOnExternal(DeXAutoService.this, displayId);
        }
    };

    public static boolean isRunning() {
        return instance != null;
    }

    public static boolean isAutoLaunchHdmi(Context ctx) {
        return prefs(ctx).getBoolean(KEY_AUTO_LAUNCH_HDMI, true);
    }

    public static void setAutoLaunchHdmi(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_AUTO_LAUNCH_HDMI, enabled).apply();
    }

    public static boolean isAutoFullscreen(Context ctx) {
        return prefs(ctx).getBoolean(KEY_AUTO_FULLSCREEN, true);
    }

    public static void setAutoFullscreen(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_AUTO_FULLSCREEN, enabled).apply();
    }

    public static boolean isUiSoundsEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_UI_SOUNDS, true);
    }

    public static void setUiSoundsEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_UI_SOUNDS, enabled).apply();
    }

    public static int getBackdropMode(Context ctx) {
        return prefs(ctx).getInt(KEY_BACKDROP_MODE, 0);
    }

    public static void setBackdropMode(Context ctx, int mode) {
        prefs(ctx).edit().putInt(KEY_BACKDROP_MODE, mode).apply();
    }

    private static final String KEY_WP_TYPE = "wp_type";
    private static final String KEY_WP_ID = "wp_id";
    private static final String KEY_WP_TITLE = "wp_title";

    public static String getWallpaperType(Context ctx) {
        return prefs(ctx).getString(KEY_WP_TYPE, "shader");
    }

    public static void setWallpaperType(Context ctx, String type) {
        prefs(ctx).edit().putString(KEY_WP_TYPE, type).apply();
    }

    public static String getWallpaperId(Context ctx) {
        return prefs(ctx).getString(KEY_WP_ID, "");
    }

    public static void setWallpaperId(Context ctx, String id) {
        prefs(ctx).edit().putString(KEY_WP_ID, id).apply();
    }

    public static String getWallpaperTitle(Context ctx) {
        return prefs(ctx).getString(KEY_WP_TITLE, "PS3 XMB Wave Noir");
    }

    public static void setWallpaperTitle(Context ctx, String title) {
        prefs(ctx).edit().putString(KEY_WP_TITLE, title).apply();
    }

    // 0 = AUTO, 1 = S9 / XBOX, 2 = PLAYSTATION
    private static final String KEY_GLYPH_MODE = "glyph_mode";
    private static final String KEY_MANUAL_GAMES = "manual_games";
    private static final String KEY_MANUAL_APPS = "manual_apps";

    public static int getGlyphMode(Context ctx) {
        return prefs(ctx).getInt(KEY_GLYPH_MODE, 0);
    }

    public static void setGlyphMode(Context ctx, int mode) {
        prefs(ctx).edit().putInt(KEY_GLYPH_MODE, mode).apply();
    }

    public static Set<String> getManualGames(Context ctx) {
        Set<String> stored = prefs(ctx).getStringSet(KEY_MANUAL_GAMES, null);
        return (stored != null) ? new HashSet<String>(stored) : new HashSet<String>();
    }

    public static Set<String> getManualApps(Context ctx) {
        Set<String> stored = prefs(ctx).getStringSet(KEY_MANUAL_APPS, null);
        return (stored != null) ? new HashSet<String>(stored) : new HashSet<String>();
    }

    public static void setManualCategory(Context ctx, String pkg, boolean asGame) {
        if (pkg == null || pkg.isEmpty()) return;
        Set<String> games = getManualGames(ctx);
        Set<String> apps = getManualApps(ctx);
        if (asGame) {
            games.add(pkg);
            apps.remove(pkg);
        } else {
            apps.add(pkg);
            games.remove(pkg);
        }
        prefs(ctx).edit()
            .putStringSet(KEY_MANUAL_GAMES, games)
            .putStringSet(KEY_MANUAL_APPS, apps)
            .apply();
    }

    public static void markExternalDisplayPresent(int displayId) {
        launchedExternalDisplays.add(displayId);
    }

    public static void onExternalDisplayRemoved(int displayId) {
        launchedExternalDisplays.remove(displayId);
        if (watchedDisplayId == displayId) {
            watchedDisplayId = -1;
        }
        Log.i(TAG, "Display removed: " + displayId);
    }

    public static void recordGameLaunched(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        SharedPreferences sp = prefs(ctx);
        long now = System.currentTimeMillis();
        int count = sp.getInt("play_count_" + pkg, 0);
        Set<String> days = getPlayDays(ctx);
        String today = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new java.util.Date(now));
        days.add(today);
        sp.edit()
            .putLong("last_played_" + pkg, now)
            .putInt("play_count_" + pkg, count + 1)
            .putStringSet(KEY_PLAY_DAYS, days)
            .putString("active_session_pkg", pkg)
            .putLong("active_session_start_ms", now)
            .apply();
    }

    public static void finishActiveSessionIfAny(Context ctx) {
        SharedPreferences sp = prefs(ctx);
        String pkg = sp.getString("active_session_pkg", "");
        long startMs = sp.getLong("active_session_start_ms", 0L);
        if (pkg == null || pkg.isEmpty() || startMs <= 0L) return;
        long elapsed = System.currentTimeMillis() - startMs;
        SharedPreferences.Editor ed = sp.edit()
            .remove("active_session_pkg")
            .remove("active_session_start_ms");
        if (elapsed >= 5_000L && elapsed <= 12L * 3_600_000L) {
            long prev = sp.getLong("total_play_ms_" + pkg, 0L);
            ed.putLong("total_play_ms_" + pkg, prev + elapsed);
        }
        ed.apply();
    }

    public static long getTotalPlayMs(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return 0L;
        return prefs(ctx).getLong("total_play_ms_" + pkg, 0L);
    }

    public static long getLastPlayedMs(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return 0L;
        return prefs(ctx).getLong("last_played_" + pkg, 0L);
    }

    public static int getPlayCount(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return 0;
        return prefs(ctx).getInt("play_count_" + pkg, 0);
    }

    public static Set<String> getFavorites(Context ctx) {
        Set<String> stored = prefs(ctx).getStringSet("favorites", null);
        return (stored != null) ? new HashSet<String>(stored) : new HashSet<String>();
    }

    public static boolean isFavorite(Context ctx, String pkg) {
        return pkg != null && getFavorites(ctx).contains(pkg);
    }

    public static boolean toggleFavorite(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        Set<String> favs = getFavorites(ctx);
        boolean added;
        if (favs.contains(pkg)) {
            favs.remove(pkg);
            added = false;
        } else {
            favs.add(pkg);
            added = true;
        }
        prefs(ctx).edit().putStringSet("favorites", favs).apply();
        return added;
    }

    public static Set<String> getHiddenApps(Context ctx) {
        Set<String> stored = prefs(ctx).getStringSet("hidden_apps", null);
        return (stored != null) ? new HashSet<String>(stored) : new HashSet<String>();
    }

    public static void hideApp(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        Set<String> hidden = getHiddenApps(ctx);
        hidden.add(pkg);
        prefs(ctx).edit().putStringSet("hidden_apps", hidden).apply();
    }

    public static void unhideAllApps(Context ctx) {
        prefs(ctx).edit().remove("hidden_apps").apply();
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static SharedPreferences getPrefs(Context ctx) {
        return prefs(ctx);
    }

    // --- v5.0 Preferences Helpers ---
    private static final String KEY_SORT_MODE = "sort_mode"; // 0=RECENT, 1=MOST_PLAYED, 2=AZ
    private static final String KEY_PLATFORM_FILTER = "platform_filter";
    private static final String KEY_XMB_THEME = "xmb_theme"; // 0..5
    private static final String KEY_DYNAMIC_ACCENT = "dynamic_accent";
    private static final String KEY_HERO_LOGOS = "hero_logos";
    private static final String KEY_BOOT_ANIM = "boot_anim";
    private static final String KEY_PREVIEW_VIDEOS = "preview_videos";
    private static final String KEY_SHOW_PERF_STATS = "show_perf_stats";
    private static final String KEY_SOUND_PACK = "sound_pack";
    private static final String KEY_LIBRARY_LAYOUT = "library_layout"; // 0=CAROUSEL, 1=VERTICAL
    private static final String KEY_PLAY_DAYS = "play_days";
    private static final String KEY_SAVED_BRIGHTNESS = "saved_brightness"; // -1=AUTO, 10..100
    private static final String KEY_LAST_UPDATE_CHECK_MS = "last_update_check_ms";
    private static final String KEY_CACHED_UPDATE_TAG = "cached_update_tag";
    private static final String KEY_ROM_FOLDERS = "rom_folders";

    public static String getCustomTitle(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return "";
        return prefs(ctx).getString("custom_title_" + pkg, "");
    }

    public static void setCustomTitle(Context ctx, String pkg, String title) {
        if (pkg == null || pkg.isEmpty()) return;
        String clean = (title != null) ? title.trim() : "";
        SharedPreferences.Editor ed = prefs(ctx).edit();
        if (clean.isEmpty()) ed.remove("custom_title_" + pkg);
        else ed.putString("custom_title_" + pkg, clean);
        ed.apply();
    }

    public static String getCustomTag(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return "";
        return prefs(ctx).getString("custom_tag_" + pkg, "");
    }

    public static void setCustomTag(Context ctx, String pkg, String tag) {
        if (pkg == null || pkg.isEmpty()) return;
        String clean = (tag != null) ? tag.trim().toUpperCase(Locale.US) : "";
        SharedPreferences.Editor ed = prefs(ctx).edit();
        if (clean.isEmpty()) ed.remove("custom_tag_" + pkg);
        else ed.putString("custom_tag_" + pkg, clean);
        ed.apply();
    }

    public static int getSortMode(Context ctx) {
        return prefs(ctx).getInt(KEY_SORT_MODE, 0);
    }

    public static void setSortMode(Context ctx, int mode) {
        prefs(ctx).edit().putInt(KEY_SORT_MODE, mode).apply();
    }

    public static String getPlatformFilter(Context ctx) {
        return prefs(ctx).getString(KEY_PLATFORM_FILTER, "");
    }

    public static void setPlatformFilter(Context ctx, String filter) {
        prefs(ctx).edit().putString(KEY_PLATFORM_FILTER, filter != null ? filter : "").apply();
    }

    public static int getXmbTheme(Context ctx) {
        return prefs(ctx).getInt(KEY_XMB_THEME, 0);
    }

    public static void setXmbTheme(Context ctx, int theme) {
        prefs(ctx).edit().putInt(KEY_XMB_THEME, theme).apply();
    }

    public static boolean isDynamicAccent(Context ctx) {
        return prefs(ctx).getBoolean(KEY_DYNAMIC_ACCENT, true);
    }

    public static void setDynamicAccent(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_DYNAMIC_ACCENT, enabled).apply();
    }

    public static boolean isHeroLogosEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_HERO_LOGOS, true);
    }

    public static void setHeroLogosEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_HERO_LOGOS, enabled).apply();
    }

    public static boolean isBootAnimEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_BOOT_ANIM, true);
    }

    public static void setBootAnimEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_BOOT_ANIM, enabled).apply();
    }

    public static boolean isPreviewVideosEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_PREVIEW_VIDEOS, true);
    }

    public static void setPreviewVideosEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_PREVIEW_VIDEOS, enabled).apply();
    }

    public static boolean isShowPerfStats(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SHOW_PERF_STATS, false);
    }

    public static void setShowPerfStats(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_SHOW_PERF_STATS, enabled).apply();
    }

    public static int getSoundPack(Context ctx) {
        return prefs(ctx).getInt(KEY_SOUND_PACK, 0);
    }

    public static void setSoundPack(Context ctx, int packId) {
        prefs(ctx).edit().putInt(KEY_SOUND_PACK, packId).apply();
    }

    public static int getLibraryLayout(Context ctx) {
        return prefs(ctx).getInt(KEY_LIBRARY_LAYOUT, 0);
    }

    public static void setLibraryLayout(Context ctx, int layout) {
        prefs(ctx).edit().putInt(KEY_LIBRARY_LAYOUT, layout).apply();
    }

    public static long getTrailerMissMs(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return 0L;
        return prefs(ctx).getLong(KEY_TRAILER_MISS_PREFIX + pkg, 0L);
    }

    public static void setTrailerMissMs(Context ctx, String pkg, long ms) {
        if (pkg == null || pkg.isEmpty()) return;
        prefs(ctx).edit().putLong(KEY_TRAILER_MISS_PREFIX + pkg, ms).apply();
    }

    public static void clearTrailerMiss(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        prefs(ctx).edit().remove(KEY_TRAILER_MISS_PREFIX + pkg).apply();
    }

    public static boolean isTrailerMissRecent(Context ctx, String pkg) {
        long ts = getTrailerMissMs(ctx, pkg);
        return ts > 0L && (System.currentTimeMillis() - ts) < TRAILER_MISS_COOLDOWN_MS;
    }

    public static Set<String> getPlayDays(Context ctx) {
        Set<String> stored = prefs(ctx).getStringSet(KEY_PLAY_DAYS, null);
        return (stored != null) ? new HashSet<String>(stored) : new HashSet<String>();
    }

    public static int getSavedBrightness(Context ctx) {
        return prefs(ctx).getInt(KEY_SAVED_BRIGHTNESS, -1);
    }

    public static void setSavedBrightness(Context ctx, int pct) {
        prefs(ctx).edit().putInt(KEY_SAVED_BRIGHTNESS, pct).apply();
    }

    public static long getLastUpdateCheckMs(Context ctx) {
        return prefs(ctx).getLong(KEY_LAST_UPDATE_CHECK_MS, 0L);
    }

    public static void setLastUpdateCheckMs(Context ctx, long ms) {
        prefs(ctx).edit().putLong(KEY_LAST_UPDATE_CHECK_MS, ms).apply();
    }

    public static String getCachedUpdateTag(Context ctx) {
        return prefs(ctx).getString(KEY_CACHED_UPDATE_TAG, "");
    }

    public static void setCachedUpdateTag(Context ctx, String tag) {
        prefs(ctx).edit().putString(KEY_CACHED_UPDATE_TAG, tag != null ? tag : "").apply();
    }

    public static Set<String> getRomFolders(Context ctx) {
        Set<String> stored = prefs(ctx).getStringSet(KEY_ROM_FOLDERS, null);
        return (stored != null) ? new HashSet<String>(stored) : new HashSet<String>();
    }

    public static void addRomFolder(Context ctx, String path) {
        if (path == null || path.trim().isEmpty()) return;
        Set<String> folders = getRomFolders(ctx);
        folders.add(path.trim());
        prefs(ctx).edit().putStringSet(KEY_ROM_FOLDERS, folders).apply();
    }

    public static void removeRomFolder(Context ctx, String path) {
        if (path == null || path.trim().isEmpty()) return;
        Set<String> folders = getRomFolders(ctx);
        folders.remove(path.trim());
        prefs(ctx).edit().putStringSet(KEY_ROM_FOLDERS, folders).apply();
    }

    public static void clearRomFolders(Context ctx) {
        prefs(ctx).edit().remove(KEY_ROM_FOLDERS).apply();
    }

    public static void armSelfFullscreen(int displayId) {
        watchedDisplayId = displayId;
        selfWatchUntilMs = SystemClock.uptimeMillis() + 10_000L;
        retryCount = 0;
        DeXAutoService svc = instance;
        if (svc != null) {
            svc.scheduleCheck(280);
        }
    }

    public static void suppressSelf(long durationMs) {
        selfSuppressUntilMs = SystemClock.uptimeMillis() + durationMs;
    }

    public static void armGameFullscreen(String pkg, int displayId) {
        watchedGamePkgs.clear();
        if (pkg != null && !pkg.isEmpty()) {
            watchedGamePkgs.add(pkg);
            if (pkg.startsWith("com.bubline.")) {
                watchedGamePkgs.add(PEANUTS_PKG);
                watchedGamePkgs.add(DOLPHIN_PKG);
            }
        }
        watchedDisplayId = displayId;
        gameWatchUntilMs = SystemClock.uptimeMillis() + 20_000L;
        lastSnappedTaskKey = "";
        retryCount = 0;
        DeXAutoService svc = instance;
        if (svc != null) {
            svc.scheduleCheck(450);
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        displayManager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        if (displayManager != null && !listenerRegistered) {
            // Seed currently attached external displays so enabling the service doesn't unexpectedly hijack the screen
            Display[] existing = displayManager.getDisplays();
            if (existing != null) {
                for (Display d : existing) {
                    if (isExternalMonitor(d)) {
                        launchedExternalDisplays.add(d.getDisplayId());
                    }
                }
            }
            displayManager.registerDisplayListener(displayListener, handler);
            listenerRegistered = true;
        }
        Log.i(TAG, "DeXAutoService connected");
    }

    @Override
    public boolean onUnbind(Intent intent) {
        cleanup();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        cleanup();
        super.onDestroy();
    }

    private void cleanup() {
        handler.removeCallbacksAndMessages(null);
        if (displayManager != null && listenerRegistered) {
            try {
                displayManager.unregisterDisplayListener(displayListener);
            } catch (Throwable ignored) {}
            listenerRegistered = false;
        }
        if (instance == this) {
            instance = null;
        }
        Log.i(TAG, "DeXAutoService stopped");
    }

    @Override
    public void onInterrupt() {
        // No-op
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!isAutoFullscreen(this)) return;
        long now = SystemClock.uptimeMillis();
        boolean selfActive = now < selfWatchUntilMs && now > selfSuppressUntilMs;
        boolean gameActive = now < gameWatchUntilMs && !watchedGamePkgs.isEmpty();
        if (selfActive || gameActive) {
            scheduleCheck(250);
        }
    }

    private void scheduleCheck(long delayMs) {
        handler.removeCallbacks(checkRunnable);
        handler.postDelayed(checkRunnable, delayMs);
    }

    public static boolean isExternalMonitor(Display d) {
        if (d == null) return false;
        if (d.getDisplayId() == Display.DEFAULT_DISPLAY) return false;
        int flags = d.getFlags();
        return (flags & Display.FLAG_PRESENTATION) != 0
            && (flags & Display.FLAG_PRIVATE) == 0
            && d.getState() != Display.STATE_OFF;
    }

    public static void maybeAutoLaunchOnExternal(final Context ctx, final int displayId) {
        if (ctx == null || !isAutoLaunchHdmi(ctx)) return;
        final DisplayManager dm = (DisplayManager) ctx.getSystemService(Context.DISPLAY_SERVICE);
        if (dm == null) return;
        Display d = dm.getDisplay(displayId);
        if (!isExternalMonitor(d)) return;
        if (!launchedExternalDisplays.add(displayId)) return;

        final Context appCtx = ctx.getApplicationContext();
        Log.i(TAG, "External monitor detected on display " + displayId + "; scheduling auto-launch");

        SHARED_UI.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!isAutoLaunchHdmi(appCtx)) return;
                Display cur = dm.getDisplay(displayId);
                if (!isExternalMonitor(cur)) {
                    launchedExternalDisplays.remove(displayId);
                    return;
                }
                if (isAutoFullscreen(appCtx)) {
                    armSelfFullscreen(displayId);
                }
                try {
                    Intent intent = new Intent(appCtx, DeXActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                    ActivityOptions opts = ActivityOptions.makeBasic();
                    opts.setLaunchDisplayId(displayId);
                    appCtx.startActivity(intent, opts.toBundle());
                    Log.i(TAG, "Auto-launched DeXActivity on display " + displayId);
                } catch (Throwable t) {
                    Log.w(TAG, "Auto-launch failed on display " + displayId + ": " + t);
                }
            }
        }, 1100L);
    }

    private void checkAndSnapFullscreen() {
        if (!isAutoFullscreen(this) || displayManager == null) return;
        long now = SystemClock.uptimeMillis();
        boolean selfActive = now < selfWatchUntilMs && now > selfSuppressUntilMs;
        boolean gameActive = now < gameWatchUntilMs && !watchedGamePkgs.isEmpty();
        if (!selfActive && !gameActive) return;

        SparseArray<List<AccessibilityWindowInfo>> all = getWindowsOnAllDisplays();
        if (all == null || all.size() == 0) return;

        int targetDisp = -1;
        if (watchedDisplayId != Display.DEFAULT_DISPLAY && watchedDisplayId >= 0) {
            Display wd = displayManager.getDisplay(watchedDisplayId);
            if (isExternalMonitor(wd) && all.get(watchedDisplayId) != null) {
                targetDisp = watchedDisplayId;
            }
        }
        if (targetDisp == -1) {
            for (int i = 0; i < all.size(); i++) {
                int dispId = all.keyAt(i);
                if (dispId == Display.DEFAULT_DISPLAY) continue;
                Display d = displayManager.getDisplay(dispId);
                if (isExternalMonitor(d)) {
                    targetDisp = dispId;
                    break;
                }
            }
        }
        if (targetDisp == -1) return;

        Display d = displayManager.getDisplay(targetDisp);
        if (d == null) return;

        int dispW = 0;
        int dispH = 0;
        try {
            Display.Mode mode = d.getMode();
            if (mode != null) {
                dispW = mode.getPhysicalWidth();
                dispH = mode.getPhysicalHeight();
            }
        } catch (Throwable ignored) {}
        if (dispW <= 0 || dispH <= 0) {
            Point sz = new Point();
            d.getRealSize(sz);
            dispW = sz.x;
            dispH = sz.y;
        }

        float density = 1.0f;
        try {
            Context dctx = createDisplayContext(d);
            float dd = dctx.getResources().getDisplayMetrics().density;
            if (dd > 0f) density = dd;
        } catch (Throwable ignored) {}

        List<AccessibilityWindowInfo> windows = all.get(targetDisp);
        if (windows == null || windows.isEmpty()) return;

        AccessibilityWindowInfo targetWin = null;
        String matchedPkg = null;

        for (AccessibilityWindowInfo w : windows) {
            if (w == null || w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            String pkg = extractWindowPackage(w);
            CharSequence titleCs = w.getTitle();
            String title = (titleCs != null) ? titleCs.toString() : "";

            boolean isSelf = SELF_PKG.equals(pkg) || "DreamDeck".equals(title);
            boolean isGame = pkg != null && watchedGamePkgs.contains(pkg);

            if ((gameActive && isGame) || (selfActive && isSelf)) {
                targetWin = w;
                matchedPkg = (pkg != null && !pkg.isEmpty()) ? pkg : SELF_PKG;
                break;
            }
        }

        if (targetWin == null || matchedPkg == null) return;

        Rect winBounds = new Rect();
        targetWin.getBoundsInScreen(winBounds);
        Log.i(TAG, "Inspect pkg=" + matchedPkg + " disp=" + targetDisp
            + " bounds=" + winBounds + " dispSize=" + dispW + "x" + dispH + " density=" + density);

        if (winBounds.width() >= dispW - 4 && winBounds.height() >= dispH - 4) {
            lastSnappedTaskKey = matchedPkg + ":" + targetWin.getId();
            retryCount = 0;
            if (watchedGamePkgs.contains(matchedPkg)) {
                gameWatchUntilMs = 0L;
            } else if (SELF_PKG.equals(matchedPkg)) {
                selfWatchUntilMs = 0L;
            }
            Log.i(TAG, "Already fullscreen: " + lastSnappedTaskKey);
            return;
        }

        if (retryCount >= MAX_RETRIES) {
            Log.w(TAG, "Max fullscreen retries reached for " + matchedPkg);
            return;
        }
        retryCount++;

        // Strategy 1: Try locating the caption Maximize / Fullscreen button node
        boolean triggered = tryClickCaptionMaximizeNode(windows, targetDisp, winBounds, density);
        if (triggered) {
            Log.i(TAG, "Triggered fullscreen via Strategy 1 (caption node) for " + matchedPkg);
            scheduleCheck(750);
            return;
        }

        // Strategy 2: Verified One UI 9 DeX caption coordinate fallback
        float tapX = winBounds.right - (77f * density);
        float tapY = winBounds.top + (20f * density);
        tapX = clamp(tapX, winBounds.left + 8f, winBounds.right - 8f);
        tapY = clamp(tapY, Math.max(4f, winBounds.top + 4f), Math.min(dispH - 4f, winBounds.top + 48f * density));

        boolean ok = dispatchTapOnDisplay(targetDisp, tapX, tapY);
        Log.i(TAG, "Triggered fullscreen via Strategy 2 (tap " + tapX + "," + tapY + ") ok=" + ok + " for " + matchedPkg);
        scheduleCheck(750);
    }

    private String extractWindowPackage(AccessibilityWindowInfo w) {
        AccessibilityNodeInfo root = null;
        try {
            root = w.getRoot();
            if (root != null && root.getPackageName() != null) {
                return root.getPackageName().toString();
            }
        } catch (Throwable ignored) {
        } finally {
            if (root != null) {
                try { root.recycle(); } catch (Throwable ignored) {}
            }
        }
        return null;
    }

    private boolean tryClickCaptionMaximizeNode(List<AccessibilityWindowInfo> windows,
                                                int dispId, Rect winBounds, float density) {
        int topBandMin = winBounds.top - Math.round(48f * density);
        int topBandMax = winBounds.top + Math.round(64f * density);
        int[] visited = new int[] { 0 };

        for (AccessibilityWindowInfo w : windows) {
            if (w == null) continue;
            AccessibilityNodeInfo root = null;
            try {
                root = w.getRoot();
                if (root == null) continue;
                AccessibilityNodeInfo match = findMaximizeNode(root, topBandMin, topBandMax, 0, visited);
                if (match != null) {
                    try {
                        Rect nr = new Rect();
                        match.getBoundsInScreen(nr);
                        boolean clicked = false;
                        try {
                            clicked = match.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                        } catch (Throwable ignored) {}
                        if (!clicked && nr.width() > 0 && nr.height() > 0) {
                            clicked = dispatchTapOnDisplay(dispId, nr.centerX(), nr.centerY());
                        }
                        if (clicked) {
                            return true;
                        }
                    } finally {
                        try { match.recycle(); } catch (Throwable ignored) {}
                    }
                }
            } catch (Throwable ignored) {
            } finally {
                if (root != null) {
                    try { root.recycle(); } catch (Throwable ignored) {}
                }
            }
        }
        return false;
    }

    private AccessibilityNodeInfo findMaximizeNode(AccessibilityNodeInfo node,
                                                   int topBandMin, int topBandMax,
                                                   int depth, int[] visited) {
        if (node == null || depth > 10 || visited[0] > 200) return null;
        visited[0]++;

        CharSequence resIdCs = node.getViewIdResourceName();
        CharSequence descCs = node.getContentDescription();
        String resId = (resIdCs != null) ? resIdCs.toString().toLowerCase(Locale.US) : "";
        String desc = (descCs != null) ? descCs.toString().toLowerCase(Locale.US) : "";

        if (resId.contains("maximize") || resId.contains("fullscreen") || resId.contains("full_screen")
            || desc.contains("maximize") || desc.contains("full screen") || desc.contains("fullscreen")) {
            Rect r = new Rect();
            node.getBoundsInScreen(r);
            if (r.width() > 0 && r.height() > 0 && r.top >= topBandMin && r.bottom <= topBandMax) {
                return AccessibilityNodeInfo.obtain(node);
            }
        }

        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = null;
            try {
                child = node.getChild(i);
                if (child == null) continue;
                AccessibilityNodeInfo found = findMaximizeNode(child, topBandMin, topBandMax, depth + 1, visited);
                if (found != null) {
                    return found;
                }
            } catch (Throwable ignored) {
            } finally {
                if (child != null) {
                    try { child.recycle(); } catch (Throwable ignored) {}
                }
            }
        }
        return null;
    }

    private boolean dispatchTapOnDisplay(int dispId, float x, float y) {
        try {
            Path p = new Path();
            p.moveTo(x, y);
            GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(p, 0L, 40L);
            GestureDescription gd = new GestureDescription.Builder()
                .setDisplayId(dispId)
                .addStroke(stroke)
                .build();
            return dispatchGesture(gd, null, null);
        } catch (Throwable t) {
            Log.w(TAG, "dispatchTapOnDisplay failed: " + t);
            return false;
        }
    }

    private static float clamp(float v, float min, float max) {
        if (max < min) return min;
        return Math.max(min, Math.min(max, v));
    }
}
