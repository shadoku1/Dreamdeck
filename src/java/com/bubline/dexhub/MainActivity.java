package com.bubline.dexhub;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.input.InputManager;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.OutcomeReceiver;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {

    private static final String KEY_EXT_AUDIO = "external_display_audio_output";

    private static final int TAB_GAMES = 0;
    private static final int TAB_FAVORITES = 1;
    private static final int TAB_ALL_APPS = 2;

    private static final int COL_BG_DARK = Color.parseColor("#0E141B");
    private static final int COL_STEAM_BLUE = Color.parseColor("#1A9FFF");
    private static final int COL_STEAM_ICE = Color.parseColor("#66C0F4");
    private static final int COL_STEAM_GREEN_TOP = Color.parseColor("#59BF40");
    private static final int COL_STEAM_GREEN_BOT = Color.parseColor("#429A2E");
    private static final int COL_STEAM_HAIRLINE = Color.parseColor("#FF25303F");
    private static final int COL_PANEL_BORDER = Color.parseColor("#FF2A3646");
    private static final int COL_TEXT = Color.parseColor("#FFFFFF");
    private static final int COL_MUTED = Color.parseColor("#8B929A");
    private static final int COL_GREEN = Color.parseColor("#59BF40");
    private static final int COL_AMBER = Color.parseColor("#FBBF24");
    private static final int COL_RED = Color.parseColor("#F87171");

    private static final int CARD_RADIUS_DP = 6;

    private static final String BULLET = "\u2022";
    private static final String DEG = "\u00B0";
    private static final String PLAY = "\u25B6";
    private static final String BOLT = "\u26A1";

    private static class CuratedDef {
        final String pkg;
        final String title;
        final String tag;
        final int tagColor;
        CuratedDef(String pkg, String title, String tag, int tagColor) {
            this.pkg = pkg;
            this.title = title;
            this.tag = tag;
            this.tagColor = tagColor;
        }
    }

    private static class AppEntry {
        final String pkg;
        final String title;
        final String tag;
        final int tagColor;
        final int curatedOrder;
        final boolean isGame;
        ArtworkScraper.MediaPaths media;

        AppEntry(String pkg, String title, String tag, int tagColor, int curatedOrder,
                 boolean isGame, ArtworkScraper.MediaPaths media) {
            this.pkg = pkg;
            this.title = title;
            this.tag = tag;
            this.tagColor = tagColor;
            this.curatedOrder = curatedOrder;
            this.isGame = isGame;
            this.media = media;
        }
    }

    private static final CuratedDef[] CURATED_GAMES = new CuratedDef[] {
        new CuratedDef("com.bubline.totk", "Tears of the Kingdom", "PEANUTS NATIVE", Color.parseColor("#34D399")),
        new CuratedDef("com.bubline.smo", "Super Mario Odyssey", "PEANUTS NATIVE", Color.parseColor("#F87171")),
        new CuratedDef("com.bubline.metroidprime", "Metroid Prime Remastered", "PEANUTS NATIVE", Color.parseColor("#F59E0B")),
        new CuratedDef("com.bubline.mkwdeluxex", "Mario Kart Deluxe", "DOLPHIN", Color.parseColor("#38BDF8")),
        new CuratedDef("com.bubline.burnout", "Burnout Paradise", "PEANUTS NATIVE", Color.parseColor("#FB923C")),
        new CuratedDef("com.bubline.mcd2", "Minecraft Dungeons II", "PEANUTS NATIVE", Color.parseColor("#A78BFA")),
        new CuratedDef("com.mhgu.recomp", "Monster Hunter GU", "RECOMP", Color.parseColor("#FBBF24")),
        new CuratedDef("com.linkzenic.soh", "Ship of Harkinian", "RECOMP", Color.parseColor("#4ADE80")),
        new CuratedDef("org.wwhdrecomp.wwhd", "Wind Waker HD", "RECOMP", Color.parseColor("#38BDF8")),
        new CuratedDef("com.mojang.minecraftpe", "Minecraft", "ANDROID GAME", Color.parseColor("#4ADE80")),
        new CuratedDef("com.dogbytegames.otrnext", "Off The Road 2", "ANDROID GAME", Color.parseColor("#FB923C")),
        new CuratedDef("com.and.games505.TerrariaPaid", "Terraria", "ANDROID GAME", Color.parseColor("#34D399")),
        new CuratedDef("com.brotato.shooting.survivors.games.paid.android", "Brotato", "ANDROID GAME", Color.parseColor("#FBBF24")),
        new CuratedDef("com.gameloft.android.ANMP.GloftA9HM", "Asphalt Legends", "ANDROID GAME", Color.parseColor("#F472B6")),
    };

    private static final String[] EMU_KEYWORDS = {
        "retroarch", "ppsspp", "yuzu", "eden", "citron", "azahar", "aethersx2", "nethersx2",
        "duckstation", "melonds", "drastic", "flycast", "vita3k", "winlator", "cemu", "rpcs"
    };

    private static boolean isEmulatorOrEngine(String pkg) {
        if (pkg == null) return false;
        String low = pkg.toLowerCase(Locale.US);
        if (low.equals("dev.nxnative.android.peanuts") || low.equals("org.dolphinemu.dolphinemu")) {
            return true;
        }
        for (String kw : EMU_KEYWORDS) {
            if (low.contains(kw)) return true;
        }
        return false;
    }

    // Responsive layout metrics
    private boolean isCompact = false;
    private boolean isPortrait = false;
    private boolean isNarrow = false;
    private int topBarHDp = 58;
    private int footerHDp = 46;
    private int contentPadXDp = 44;
    private int cardWDp = 210;
    private int wideCardWDp = 420;
    private int cardHDp = 315;
    private int cardGapDp = 20;
    private int heroTitleSp = 34;
    private int playPadXDp = 34;
    private int drawerWDp = 460;
    private int lastBucketKey = -1;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newFixedThreadPool(3);
    private LruCache<String, Bitmap> coverCache;
    private LruCache<String, Bitmap> bgCache;

    private final List<AppEntry> rawGames = new ArrayList<>();
    private final List<AppEntry> rawAllApps = new ArrayList<>();
    private final List<AppEntry> gameEntries = new ArrayList<>();
    private final List<AppEntry> favoriteEntries = new ArrayList<>();
    private final List<AppEntry> allAppEntries = new ArrayList<>();
    private final List<FrameLayout> cardViews = new ArrayList<>();
    private final List<View> dotViews = new ArrayList<>();

    private int activeTab = TAB_GAMES;
    private int selectedIndex = 0;
    private String lastBgKey = null;
    private boolean bgToggle = false;
    private boolean isFullscreenRequested = true;
    private boolean fullscreenAttemptedThisStart = false;
    private boolean needsReloadOnStart = false;
    private boolean needsResortOnResume = false;
    private boolean startupSplashShown = false;
    private boolean startupChimePlayed = false;
    private boolean autoScrapeQueued = false;

    // Controller & display detection
    private InputManager inputManager;
    private DisplayManager phoneDisplayManager;
    private boolean phoneDisplayListenerRegistered = false;
    private boolean isPlayStationPad = false;
    private String connectedPadName = null;

    // Smooth hold-to-scroll state
    private int holdDir = 0;
    private int holdRepeatCount = 0;
    private int stickHoldDir = 0;
    private long lastMenuNavMs = 0;
    private long lastTabMs = 0;

    // UI elements
    private FrameLayout rootLayout;
    private LiveBackdropView liveBackdrop;
    private VideoWallpaperView videoBackdrop;
    private ImageView bgViewA;
    private ImageView bgViewB;
    private View scrimV;
    private View scrimL;
    private View ambientGlowOrb;
    private View topAccentBar;
    private TextView brandView;
    private TextView l1Badge;
    private TextView r1Badge;
    private TextView tabGamesView;
    private TextView tabFavView;
    private View tabFavSpacer;
    private TextView tabAppsView;
    private TextView padPill;
    private TextView audioPill;
    private TextView tempPill;
    private TextView batPill;
    private TextView clockView;
    private TextView shelfHeaderView;
    private TextView shelfCountView;
    private LinearLayout heroLeft;
    private TextView heroTagView;
    private TextView heroTitleView;
    private TextView heroSubView;
    private TextView playBtnView;
    private HorizontalScrollView carouselScroll;
    private LinearLayout carouselRow;
    private LinearLayout dotsRow;
    private TextView emptyHintView;
    private TextView footerMenuChip;
    private TextView footerHintsView;

    // Animators
    private ValueAnimator pulseAnim;
    private ValueAnimator scrollAnim;
    private float pulseFactor = 0.72f;
    private Runnable pendingBgRunnable;

    // Quick Access drawer overlay
    private FrameLayout menuOverlay;
    private LinearLayout menuCard;
    private TextView menuTitleView;
    private TextView menuSubView;
    private TextView drawerTempView;
    private TextView drawerBatView;
    private TextView drawerPadView;
    private ScrollView menuScroll;
    private LinearLayout menuListCol;
    private TextView drawerFooterView;
    private boolean menuOpen = false;
    private int menuIndex = 0;
    private int menuScreen = MENU_ROOT;
    private int menuRootIndex = 0;
    private static final int MENU_ROOT = 0;
    private static final int MENU_APP = 1;
    private static final int MENU_DISPLAY = 2;
    private static final int MENU_AUDIO = 3;
    private static final int MENU_LIBRARY = 4;
    private static final int MENU_SYSTEM = 5;

    private static class MenuEntry {
        final String id;
        final String label;
        final String pillOn;
        final String pillOff;
        final boolean active;

        MenuEntry(String id, String label, boolean active, String pillOn, String pillOff) {
            this.id = id;
            this.label = label;
            this.active = active;
            this.pillOn = pillOn;
            this.pillOff = pillOff;
        }
    }

    private final List<MenuEntry> menuEntries = new ArrayList<>();
    private final List<LinearLayout> menuRows = new ArrayList<>();
    private final List<TextView> menuLabels = new ArrayList<>();
    private final List<TextView> menuBadges = new ArrayList<>();

    // Live Wallpaper Picker overlay
    private FrameLayout wpOverlay;
    private LinearLayout wpCatRow;
    private ScrollView wpScroll;
    private LinearLayout wpGridCol;
    private TextView wpStatusView;
    private View wpProgressWrap;
    private View wpProgressFill;
    private TextView wpProgressText;
    private TextView wpFooterView;
    private boolean wpOpen = false;
    private int wpCatIndex = 0;
    private int wpFocusIndex = 0;
    private int wpCols = 3;
    private int wpFetchGen = 0;
    private boolean wpDownloading = false;
    private AtomicBoolean wpCancelFlag = new AtomicBoolean(false);
    private final List<LiveWallpaperFeed.WallpaperItem> wpItems = new ArrayList<>();
    private final List<FrameLayout> wpCardViews = new ArrayList<>();
    private final List<TextView> wpCatChips = new ArrayList<>();
    private LruCache<String, Bitmap> wpThumbCache;

    // UI sound effects
    private SoundPool soundPool;
    private int sfxScrollId;
    private int sfxLaunchId;
    private int sfxTabId;
    private int sfxMenuOpenId;
    private int sfxMenuBackId;
    private int sfxStartupId;
    private boolean soundPoolReady = false;

    private final SimpleDateFormat clockFmt = new SimpleDateFormat("h:mm a", Locale.US);

    private final Runnable telemetryTick = new Runnable() {
        @Override
        public void run() {
            updateTelemetry();
            ui.postDelayed(this, 3000);
        }
    };

    private final Runnable holdRunnable = new Runnable() {
        @Override
        public void run() {
            if (holdDir == 0 || menuOpen) return;
            holdRepeatCount++;
            stepSelection(holdDir, holdRepeatCount >= 2);
            long nextDelay = (holdRepeatCount <= 3) ? 135L : 72L;
            ui.postDelayed(this, nextDelay);
        }
    };

    private final InputManager.InputDeviceListener inputListener = new InputManager.InputDeviceListener() {
        @Override
        public void onInputDeviceAdded(int deviceId) {
            detectController();
            updateControllerGlyphs();
        }

        @Override
        public void onInputDeviceRemoved(int deviceId) {
            detectController();
            updateControllerGlyphs();
        }

        @Override
        public void onInputDeviceChanged(int deviceId) {
            detectController();
            updateControllerGlyphs();
        }
    };

    private final DisplayManager.DisplayListener phoneDisplayListener = new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayAdded(int displayId) {
            DeXAutoService.maybeAutoLaunchOnExternal(MainActivity.this, displayId);
            updateTelemetry();
        }

        @Override
        public void onDisplayRemoved(int displayId) {
            DeXAutoService.onExternalDisplayRemoved(displayId);
            updateTelemetry();
        }

        @Override
        public void onDisplayChanged(int displayId) {
            DeXAutoService.maybeAutoLaunchOnExternal(MainActivity.this, displayId);
            updateTelemetry();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window win = getWindow();
        win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        win.setStatusBarColor(Color.TRANSPARENT);
        win.setNavigationBarColor(Color.TRANSPARENT);

        coverCache = new LruCache<String, Bitmap>(16 * 1024) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
        bgCache = new LruCache<String, Bitmap>(12 * 1024) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };

        inputManager = (InputManager) getSystemService(Context.INPUT_SERVICE);
        if (inputManager != null) {
            inputManager.registerInputDeviceListener(inputListener, ui);
        }

        // Phone Home instance also listens for HDMI plug-in so DeX auto-launch never depends solely on a11y binding
        if (!isExternalDisplay()) {
            phoneDisplayManager = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
            if (phoneDisplayManager != null && !phoneDisplayListenerRegistered) {
                Display[] existing = phoneDisplayManager.getDisplays();
                if (existing != null) {
                    for (Display d : existing) {
                        if (DeXAutoService.isExternalMonitor(d)) {
                            DeXAutoService.markExternalDisplayPresent(d.getDisplayId());
                        }
                    }
                }
                phoneDisplayManager.registerDisplayListener(phoneDisplayListener, ui);
                phoneDisplayListenerRegistered = true;
            }
        }

        computeLayoutMetrics();
        initSounds();
        detectController();
        buildUi();
        updateControllerGlyphs();
        hideSystemBars();

        if (savedInstanceState == null && !startupSplashShown) {
            startupSplashShown = true;
            showStartupSplash();
        }

        scanLibraryAsync();

        if (isExternalDisplay()) {
            ui.postDelayed(() -> {
                if (isFullscreenRequested && !fullscreenAttemptedThisStart) {
                    fullscreenAttemptedThisStart = true;
                    requestDeXFullscreen(true);
                }
            }, 450);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        int prevBucket = lastBucketKey;
        computeLayoutMetrics();
        if (lastBucketKey != prevBucket) {
            stopHoldScroll();
            int prevTab = activeTab;
            int prevSel = selectedIndex;
            buildUi();
            updateControllerGlyphs();
            hideSystemBars();
            activeTab = prevTab;
            selectedIndex = prevSel;
            updateTabVisuals();
            rebuildCarousel();
            updateTelemetry();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        fullscreenAttemptedThisStart = false;
        detectController();
        updateControllerGlyphs();
        if (needsReloadOnStart && !activeList().isEmpty()) {
            needsReloadOnStart = false;
            lastBgKey = null;
            reloadVisibleBitmaps();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        DeXAutoService.finishActiveSessionIfAny(this);
        hideSystemBars();
        detectController();
        updateControllerGlyphs();
        if (needsResortOnResume) {
            needsResortOnResume = false;
            rebuildFilteredLists();
            if (activeTab == TAB_GAMES) {
                selectedIndex = 0;
            }
            rebuildCarousel();
        }
        updateTelemetry();
        applyBackdropMode();
        startPulseAnimator();
        ui.removeCallbacks(telemetryTick);
        ui.postDelayed(telemetryTick, 3000);
        if (isExternalDisplay()) {
            Display d = getDisplay();
            if (isFullscreenRequested && !fullscreenAttemptedThisStart) {
                ui.postDelayed(() -> {
                    if (isFullscreenRequested && !fullscreenAttemptedThisStart) {
                        fullscreenAttemptedThisStart = true;
                        requestDeXFullscreen(true);
                    }
                }, 350);
            }
            if (d != null) {
                DeXAutoService.armSelfFullscreen(d.getDisplayId());
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopHoldScroll();
        stickHoldDir = 0;
        ui.removeCallbacks(telemetryTick);
        if (pendingBgRunnable != null) {
            ui.removeCallbacks(pendingBgRunnable);
            pendingBgRunnable = null;
        }
        if (liveBackdrop != null) {
            liveBackdrop.setRunning(false);
        }
        if (videoBackdrop != null) {
            videoBackdrop.setPlaying(false);
        }
        stopPulseAnimator();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (liveBackdrop != null) {
            liveBackdrop.setRunning(false);
        }
        if (videoBackdrop != null) {
            videoBackdrop.releasePlayer();
        }
        releaseBitmapsForBackground();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            releaseBitmapsForBackground();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopHoldScroll();
        ui.removeCallbacksAndMessages(null);
        stopPulseAnimator();
        if (scrollAnim != null) scrollAnim.cancel();
        if (inputManager != null) {
            try { inputManager.unregisterInputDeviceListener(inputListener); } catch (Throwable ignored) {}
        }
        if (phoneDisplayManager != null && phoneDisplayListenerRegistered) {
            try { phoneDisplayManager.unregisterDisplayListener(phoneDisplayListener); } catch (Throwable ignored) {}
            phoneDisplayListenerRegistered = false;
        }
        if (liveBackdrop != null) {
            liveBackdrop.setRunning(false);
        }
        if (videoBackdrop != null) {
            videoBackdrop.releasePlayer();
        }
        if (wpCancelFlag != null) {
            wpCancelFlag.set(true);
        }
        if (wpThumbCache != null) {
            wpThumbCache.evictAll();
        }
        releaseBitmapsForBackground();
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
            soundPoolReady = false;
        }
        ArtworkScraper.shutdown();
        pool.shutdownNow();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
            updateTelemetry();
        } else {
            stopHoldScroll();
            stickHoldDir = 0;
        }
    }

    private void computeLayoutMetrics() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float d = (dm.density > 0f) ? dm.density : 1f;
        float wDp = dm.widthPixels / d;
        float hDp = dm.heightPixels / d;

        isCompact = (hDp < 520f) || (wDp < 700f);
        isPortrait = (hDp > wDp);
        isNarrow = (wDp < 500f);
        lastBucketKey = (isCompact ? 1 : 0) | (isPortrait ? 2 : 0) | (isNarrow ? 4 : 0);

        if (!isCompact) {
            // DeX 1920x1080 desktop monitor
            topBarHDp = 58;
            footerHDp = 46;
            contentPadXDp = 44;
            cardWDp = 210;
            wideCardWDp = 420;
            cardHDp = 315;
            cardGapDp = 20;
            heroTitleSp = 34;
            playPadXDp = 34;
            drawerWDp = 460;
        } else if (!isPortrait) {
            // Phone landscape (~780x360 dp, e.g. Abxylute S9)
            topBarHDp = 38;
            footerHDp = 32;
            contentPadXDp = 20;
            cardWDp = 100;
            wideCardWDp = 216;
            cardHDp = 148;
            cardGapDp = 12;
            heroTitleSp = 20;
            playPadXDp = 20;
            drawerWDp = 340;
        } else {
            // Phone portrait (~360x780 dp)
            topBarHDp = 44;
            footerHDp = 38;
            contentPadXDp = 16;
            cardWDp = 148;
            wideCardWDp = 280;
            cardHDp = 220;
            cardGapDp = 14;
            heroTitleSp = 24;
            playPadXDp = 20;
            drawerWDp = 310;
        }
    }

    private boolean isExternalDisplay() {
        Display d = getDisplay();
        return d != null && d.getDisplayId() != Display.DEFAULT_DISPLAY;
    }

    private boolean hasExternalDisplayConnected() {
        try {
            DisplayManager dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
            if (dm == null) return false;
            Display[] displays = dm.getDisplays();
            if (displays == null) return false;
            for (Display d : displays) {
                if (d == null || d.getDisplayId() == Display.DEFAULT_DISPLAY) continue;
                int flags = d.getFlags();
                if ((flags & Display.FLAG_PRESENTATION) != 0
                    && (flags & Display.FLAG_PRIVATE) == 0
                    && d.getState() != Display.STATE_OFF) {
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private boolean hasUsbDualSenseDevice() {
        try {
            UsbManager um = (UsbManager) getSystemService(Context.USB_SERVICE);
            if (um == null) return false;
            Map<String, UsbDevice> map = um.getDeviceList();
            if (map == null || map.isEmpty()) return false;
            for (UsbDevice dev : map.values()) {
                if (dev != null && dev.getVendorId() == 0x054c && dev.getProductId() == 0x0ce6) {
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private void detectController() {
        boolean foundPs = false;
        String foundName = null;
        boolean usbDs = hasUsbDualSenseDevice();
        try {
            int[] ids = InputDevice.getDeviceIds();
            for (int id : ids) {
                InputDevice dev = InputDevice.getDevice(id);
                if (dev == null || dev.isVirtual()) continue;
                int src = dev.getSources();
                if ((src & InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD) continue;
                String raw = dev.getName();
                if (raw == null || raw.trim().isEmpty()) continue;
                String low = raw.toLowerCase(Locale.US);
                if (low.contains("fingerprint") || low.contains("gpio") || low.contains("uinput-")) continue;

                boolean isDsVidPid = (dev.getVendorId() == 0x054c && dev.getProductId() == 0x0ce6);
                boolean isPs = isDsVidPid || low.contains("dualsense") || low.contains("dualshock")
                    || low.contains("wireless controller") || low.contains("sony") || low.contains("playstation");
                if (isPs) {
                    // Abxylute S9 USB-C handheld enumerates as USB 054c:0ce6 in PS mode
                    if ((isDsVidPid || usbDs) && !isExternalDisplay()) {
                        foundPs = false;
                        foundName = "Abxylute S9";
                    } else {
                        foundPs = true;
                        foundName = low.contains("dualshock") ? "DualShock" : "DualSense";
                    }
                    break;
                }
                if (foundName == null) {
                    if (low.contains("abxylute") || low.contains("s9")) {
                        foundName = "Abxylute S9";
                    } else if (low.contains("xbox")) {
                        foundName = "Xbox Pad";
                    } else {
                        String trimmed = raw.trim();
                        foundName = trimmed.length() > 14 ? trimmed.substring(0, 14) : trimmed;
                    }
                }
            }
        } catch (Throwable ignored) {}

        int glyphMode = DeXAutoService.getGlyphMode(this);
        if (glyphMode == 1) {
            foundPs = false;
            if ("DualSense".equals(foundName) && usbDs) foundName = "Abxylute S9";
        } else if (glyphMode == 2) {
            foundPs = true;
        }
        isPlayStationPad = foundPs;
        connectedPadName = foundName;
    }

    private void updateControllerGlyphs() {
        if (padPill != null) {
            if (connectedPadName != null && !isNarrow) {
                padPill.setText("PAD: " + connectedPadName);
                padPill.setVisibility(View.VISIBLE);
            } else {
                padPill.setVisibility(View.GONE);
            }
        }
        if (drawerPadView != null) {
            drawerPadView.setText(connectedPadName != null ? ("PAD: " + connectedPadName) : "TOUCH MODE");
        }
        if (l1Badge != null) l1Badge.setText(isPlayStationPad ? "L1" : "LB");
        if (r1Badge != null) r1Badge.setText(isPlayStationPad ? "R1" : "RB");

        if (footerMenuChip != null) {
            footerMenuChip.setText(isPlayStationPad ? "[Triangle]  MENU" : "[Y]  MENU");
        }
        if (footerHintsView != null) {
            if (isNarrow) {
                footerHintsView.setText(isPlayStationPad ? "Cross: Play   " + BULLET + "   Triangle: Menu"
                    : "A: Play   " + BULLET + "   Y: Menu");
            } else if (isCompact) {
                footerHintsView.setText(isPlayStationPad
                    ? "D-Pad: Browse  " + BULLET + "  Cross: Play  " + BULLET + "  Select: Fav  " + BULLET + "  Triangle: Menu"
                    : "D-Pad: Browse  " + BULLET + "  A: Play  " + BULLET + "  Select: Fav  " + BULLET + "  Y: Menu");
            } else {
                footerHintsView.setText(isPlayStationPad
                    ? "D-Pad / Stick: Browse   " + BULLET + "   Cross: Play   " + BULLET
                        + "   Square: Audio   " + BULLET + "   Select: Fav   " + BULLET
                        + "   L1 / R1: Tabs   " + BULLET + "   Triangle: Quick Access"
                    : "D-Pad / Stick: Browse   " + BULLET + "   A: Play   " + BULLET
                        + "   X: Audio   " + BULLET + "   Select: Fav   " + BULLET
                        + "   LB / RB: Tabs   " + BULLET + "   Y: Quick Access");
            }
        }
        if (drawerFooterView != null) {
            drawerFooterView.setText(isPlayStationPad
                ? "Up/Down: Select   " + BULLET + "   Cross: Confirm   " + BULLET + "   Circle: Close"
                : "Up/Down: Select   " + BULLET + "   A: Confirm   " + BULLET + "   B: Close");
        }
    }

    private void initSounds() {
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            soundPool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build();
            soundPool.setOnLoadCompleteListener((pool1, sampleId, status) -> {
                if (status == 0 && sampleId == sfxStartupId && !startupChimePlayed) {
                    startupChimePlayed = true;
                    playSfx(sfxStartupId, 0.60f, 1.0f);
                }
            });
            sfxScrollId = soundPool.load(this, R.raw.sfx_scroll, 1);
            sfxLaunchId = soundPool.load(this, R.raw.sfx_launch, 1);
            sfxTabId = soundPool.load(this, R.raw.sfx_tab, 1);
            sfxMenuOpenId = soundPool.load(this, R.raw.sfx_menu_open, 1);
            sfxMenuBackId = soundPool.load(this, R.raw.sfx_menu_back, 1);
            sfxStartupId = soundPool.load(this, R.raw.sfx_startup, 1);
            soundPoolReady = true;
        } catch (Throwable t) {
            android.util.Log.w("BublineDexHub", "initSounds failed: " + t);
            soundPoolReady = false;
        }
    }

    private void playSfx(int soundId, float volume, float rate) {
        if (soundPool == null || !soundPoolReady || soundId == 0) return;
        if (!DeXAutoService.isUiSoundsEnabled(this)) return;
        try {
            soundPool.play(soundId, volume, volume, 1, 0, rate);
        } catch (Throwable ignored) {}
    }

    private void showStartupSplash() {
        if (rootLayout == null) return;
        final FrameLayout splash = new FrameLayout(this);
        splash.setBackgroundColor(Color.parseColor("#FF0B1016"));
        splash.setClickable(true);
        splash.setFocusable(false);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER;
        splash.addView(col, colLp);

        TextView badge = new TextView(this);
        badge.setText("DreamDeck");
        badge.setTextColor(COL_TEXT);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 18 : 24);
        badge.setLetterSpacing(0.18f);
        badge.setPadding(dp(isCompact ? 20 : 28), dp(isCompact ? 10 : 14), dp(isCompact ? 20 : 28), dp(isCompact ? 10 : 14));
        badge.setBackground(roundBg(COL_STEAM_BLUE, 6, Color.parseColor("#66FFFFFF"), 1));
        col.addView(badge);

        TextView sub = new TextView(this);
        sub.setText(isExternalDisplay() ? "DEX GAMING MODE" : "GAMING MODE");
        sub.setTextColor(COL_STEAM_ICE);
        sub.setTypeface(Typeface.DEFAULT_BOLD);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 12);
        sub.setLetterSpacing(0.28f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(14);
        col.addView(sub, subLp);

        View barTrack = new View(this);
        barTrack.setBackground(roundBg(Color.parseColor("#FF1C2735"), 2, 0, 0));
        FrameLayout barWrap = new FrameLayout(this);
        barWrap.addView(barTrack, new FrameLayout.LayoutParams(dp(isCompact ? 160 : 220), dp(4)));

        View barFill = new View(this);
        barFill.setBackground(roundBg(COL_STEAM_BLUE, 2, 0, 0));
        barFill.setPivotX(0f);
        barFill.setScaleX(0.05f);
        barWrap.addView(barFill, new FrameLayout.LayoutParams(dp(isCompact ? 160 : 220), dp(4)));

        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barLp.topMargin = dp(18);
        col.addView(barWrap, barLp);

        rootLayout.addView(splash, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        barFill.animate().scaleX(1.0f).setDuration(480)
            .setInterpolator(new DecelerateInterpolator(2f)).start();

        ui.postDelayed(() -> splash.animate().alpha(0f).setDuration(260)
            .withEndAction(() -> {
                if (rootLayout != null) rootLayout.removeView(splash);
            }).start(), 580);
    }

    private void releaseBitmapsForBackground() {
        needsReloadOnStart = true;
        lastBgKey = null;
        if (bgViewA != null) bgViewA.setImageDrawable(null);
        if (bgViewB != null) bgViewB.setImageDrawable(null);
        for (FrameLayout card : cardViews) {
            ImageView coverIv = card.findViewWithTag("cover");
            ImageView logoIv = card.findViewWithTag("logo");
            if (coverIv != null) coverIv.setImageDrawable(null);
            if (logoIv != null) logoIv.setImageDrawable(null);
        }
        if (coverCache != null) coverCache.evictAll();
        if (bgCache != null) bgCache.evictAll();
    }

    private void reloadVisibleBitmaps() {
        List<AppEntry> list = activeList();
        for (int i = 0; i < Math.min(list.size(), cardViews.size()); i++) {
            FrameLayout card = cardViews.get(i);
            ImageView coverIv = card.findViewWithTag("cover");
            ImageView logoIv = card.findViewWithTag("logo");
            View shadeV = card.findViewWithTag("shade");
            ImageView iconIv = card.findViewWithTag("icon");
            View fallbackBox = card.findViewWithTag("fallback");
            boolean isWide = (activeTab == TAB_GAMES && i == 0);
            if (coverIv != null && logoIv != null && shadeV != null && iconIv != null && fallbackBox != null) {
                loadCardArtAsync(list.get(i), isWide, coverIv, logoIv, shadeV, iconIv, fallbackBox);
            }
        }
        if (!list.isEmpty() && selectedIndex >= 0 && selectedIndex < list.size()) {
            updateHeroBackground(list.get(selectedIndex), 0, true);
        }
    }

    private void requestDeXFullscreen(boolean enter) {
        isFullscreenRequested = enter;
        if (Build.VERSION.SDK_INT >= 35 && isExternalDisplay()) {
            try {
                int mode = enter ? Activity.FULLSCREEN_MODE_REQUEST_ENTER : Activity.FULLSCREEN_MODE_REQUEST_EXIT;
                requestFullscreenMode(mode, new OutcomeReceiver<Void, Throwable>() {
                    @Override
                    public void onResult(Void result) {
                        ui.post(() -> hideSystemBars());
                    }
                    @Override
                    public void onError(Throwable error) {}
                });
            } catch (Throwable ignored) {}
        }
    }

    private void hideSystemBars() {
        try {
            WindowInsetsController ctrl = getWindow().getInsetsController();
            if (ctrl != null) {
                ctrl.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                ctrl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } catch (Throwable ignored) {}
    }

    private void startPulseAnimator() {
        if (pulseAnim != null && pulseAnim.isRunning()) return;
        pulseAnim = ValueAnimator.ofFloat(0.45f, 1.0f);
        pulseAnim.setDuration(1500);
        pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnim.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        pulseAnim.addUpdateListener(anim -> {
            pulseFactor = (Float) anim.getAnimatedValue();
            if (ambientGlowOrb != null) {
                ambientGlowOrb.setAlpha(0.16f + pulseFactor * 0.10f);
            }
            if (!cardViews.isEmpty() && selectedIndex >= 0 && selectedIndex < cardViews.size()) {
                View border = cardViews.get(selectedIndex).findViewWithTag("border");
                if (border != null) {
                    int glowAlpha = Math.round(205 + pulseFactor * 50);
                    int c = Color.argb(glowAlpha, 255, 255, 255);
                    border.setBackground(roundBg(Color.TRANSPARENT, CARD_RADIUS_DP, c, isCompact ? 2 : 3));
                }
            }
        });
        pulseAnim.start();
    }

    private void stopPulseAnimator() {
        if (pulseAnim != null) {
            pulseAnim.cancel();
            pulseAnim = null;
        }
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private GradientDrawable roundBg(int fillColor, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) {
            d.setStroke(dp(strokeDp), strokeColor);
        }
        return d;
    }

    private GradientDrawable makeGlowOrb(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setColors(new int[] {
            Color.argb(145, Color.red(color), Color.green(color), Color.blue(color)),
            Color.argb(42, Color.red(color), Color.green(color), Color.blue(color)),
            Color.TRANSPARENT
        });
        g.setGradientRadius(dp(isCompact ? 260 : 440));
        return g;
    }

    private GradientDrawable makeSteamPlayBg() {
        GradientDrawable g = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { COL_STEAM_GREEN_TOP, COL_STEAM_GREEN_BOT }
        );
        g.setCornerRadius(dp(6));
        g.setStroke(dp(1), Color.parseColor("#66FFFFFF"));
        return g;
    }

    private Drawable makeDrawerBg() {
        GradientDrawable edge = new GradientDrawable();
        edge.setColor(Color.parseColor("#FF2A3748"));
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(Color.parseColor("#F5141B24"));
        LayerDrawable ld = new LayerDrawable(new Drawable[] { edge, fill });
        ld.setLayerInset(1, dp(1), 0, 0, 0);
        return ld;
    }

    private Drawable makeActiveTabBg() {
        GradientDrawable line = new GradientDrawable();
        line.setColor(COL_STEAM_BLUE);
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(Color.parseColor("#241A9FFF"));
        fill.setCornerRadius(dp(4));
        LayerDrawable ld = new LayerDrawable(new Drawable[] { fill, line });
        ld.setLayerGravity(1, Gravity.BOTTOM);
        ld.setLayerHeight(1, dp(3));
        return ld;
    }

    private TextView makeBumperBadge(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(COL_MUTED);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9 : 10);
        tv.setPadding(dp(isCompact ? 5 : 7), dp(isCompact ? 2 : 3), dp(isCompact ? 5 : 7), dp(isCompact ? 2 : 3));
        tv.setBackground(roundBg(Color.parseColor("#FF1F2A38"), 4, COL_STEAM_HAIRLINE, 1));
        return tv;
    }

    private void buildUi() {
        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(COL_BG_DARK);
        rootLayout.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        rootLayout.setFocusable(false);
        rootLayout.setFocusableInTouchMode(false);
        rootLayout.setDefaultFocusHighlightEnabled(false);

        // Layer 0: SteamOS slate gradient backdrop
        View baseGrad = new View(this);
        baseGrad.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { Color.parseColor("#0E141B"), Color.parseColor("#151D27"), Color.parseColor("#0B1016") }
        ));
        rootLayout.addView(baseGrad, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 1: Cross-fading hero wallpapers with parallax drift
        bgViewA = new ImageView(this);
        bgViewA.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bgViewA.setAlpha(0f);
        rootLayout.addView(bgViewA, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        bgViewB = new ImageView(this);
        bgViewB.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bgViewB.setAlpha(0f);
        rootLayout.addView(bgViewB, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 1.5: Seamless 60 FPS PS3 XMB Wave Noir (OpenGL ES 2.0)
        liveBackdrop = new LiveBackdropView(this);
        rootLayout.addView(liveBackdrop, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 1.6: Full-screen hardware-decoded looping video wallpaper (offline single-file cache)
        videoBackdrop = new VideoWallpaperView(this);
        videoBackdrop.setVisibility(View.GONE);
        videoBackdrop.setOnVideoErrorListener(() -> {
            DeXAutoService.setWallpaperType(MainActivity.this, "shader");
            Toast.makeText(MainActivity.this, "Video wallpaper error — switched to XMB Wave", Toast.LENGTH_SHORT).show();
            applyBackdropMode();
        });
        rootLayout.addView(videoBackdrop, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 2: Obsidian dark scrim (tuned softly in LIVE mode so PS3 XMB Wave Noir stays vivid)
        scrimV = new View(this);
        scrimV.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] {
                Color.parseColor("#80000000"),
                Color.parseColor("#00000000"),
                Color.parseColor("#44000000"),
                Color.parseColor("#CC000000")
            }
        ));
        rootLayout.addView(scrimV, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        scrimL = new View(this);
        scrimL.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] {
                Color.parseColor("#880E141B"),
                Color.parseColor("#220E141B"),
                Color.parseColor("#000E141B")
            }
        ));
        rootLayout.addView(scrimL, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 2.5: Subtle Steam Blue atmospheric wash
        ambientGlowOrb = new View(this);
        ambientGlowOrb.setBackground(makeGlowOrb(COL_STEAM_BLUE));
        ambientGlowOrb.setAlpha(0.22f);
        FrameLayout.LayoutParams orbLp = new FrameLayout.LayoutParams(
            dp(isCompact ? 560 : 980), dp(isCompact ? 340 : 580));
        orbLp.gravity = Gravity.CENTER;
        rootLayout.addView(ambientGlowOrb, orbLp);

        topAccentBar = new View(this);
        topAccentBar.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] { Color.TRANSPARENT, COL_STEAM_BLUE, Color.TRANSPARENT }
        ));
        rootLayout.addView(topAccentBar, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));

        // Layer 3: Edge-to-edge SteamOS shell
        LinearLayout mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        rootLayout.addView(mainCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- TOP HEADER BAR ---
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(isCompact ? 16 : 36), 0, dp(isCompact ? 16 : 36), 0);
        topBar.setBackgroundColor(Color.parseColor("#D80B1016"));
        mainCol.addView(topBar, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(topBarHDp)));

        brandView = new TextView(this);
        brandView.setText("DreamDeck");
        brandView.setTextColor(COL_TEXT);
        brandView.setTypeface(Typeface.DEFAULT_BOLD);
        brandView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 12.5f);
        brandView.setLetterSpacing(isNarrow ? 0.10f : 0.14f);
        brandView.setPadding(dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6), dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6));
        brandView.setBackground(roundBg(COL_STEAM_BLUE, 4, 0, 0));
        topBar.addView(brandView);

        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(isCompact ? 8 : 16), 1));
        l1Badge = makeBumperBadge("LB");
        if (isNarrow) l1Badge.setVisibility(View.GONE);
        topBar.addView(l1Badge);
        if (!isNarrow) topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));

        tabGamesView = makeTabPill("GAMES", TAB_GAMES);
        topBar.addView(tabGamesView);

        tabFavSpacer = new View(this);
        topBar.addView(tabFavSpacer, new LinearLayout.LayoutParams(dp(4), 1));
        tabFavView = makeTabPill(isNarrow ? "FAV" : "FAVORITES", TAB_FAVORITES);
        topBar.addView(tabFavView);

        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(4), 1));
        tabAppsView = makeTabPill("APPS", TAB_ALL_APPS);
        topBar.addView(tabAppsView);

        if (!isNarrow) topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));
        r1Badge = makeBumperBadge("RB");
        if (isNarrow) r1Badge.setVisibility(View.GONE);
        topBar.addView(r1Badge);

        topBar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        padPill = makeTelemetryPill("PAD");
        padPill.setTextColor(COL_STEAM_ICE);
        padPill.setVisibility(View.GONE);
        topBar.addView(padPill);

        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));
        audioPill = makeTelemetryPill("HDMI");
        audioPill.setOnClickListener(v -> toggleAudioOutput());
        if (isNarrow || !hasExternalDisplayConnected()) audioPill.setVisibility(View.GONE);
        topBar.addView(audioPill);

        if (!isNarrow) topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));
        tempPill = makeTelemetryPill("--.-" + DEG + "C");
        if (isNarrow) tempPill.setVisibility(View.GONE);
        topBar.addView(tempPill);

        if (!isNarrow) topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));
        batPill = makeTelemetryPill("--%");
        if (isNarrow) batPill.setVisibility(View.GONE);
        topBar.addView(batPill);

        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(isCompact ? 8 : 14), 1));
        clockView = new TextView(this);
        clockView.setTextColor(COL_TEXT);
        clockView.setTypeface(Typeface.DEFAULT_BOLD);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 12.5f : 16);
        topBar.addView(clockView);

        View topHairline = new View(this);
        topHairline.setBackgroundColor(COL_STEAM_HAIRLINE);
        mainCol.addView(topHairline, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // --- INNER CONTENT CONTAINER ---
        LinearLayout contentCol = new LinearLayout(this);
        contentCol.setOrientation(LinearLayout.VERTICAL);
        contentCol.setPadding(dp(contentPadXDp), 0, dp(contentPadXDp), 0);
        mainCol.addView(contentCol, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        contentCol.addView(new View(this), new LinearLayout.LayoutParams(1, 0, isCompact ? 0.55f : 0.85f));

        // --- SHELF HEADER ROW ---
        LinearLayout shelfHeaderRow = new LinearLayout(this);
        shelfHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        shelfHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        shelfHeaderRow.setPadding(dp(8), 0, dp(8), dp(isCompact ? 0 : 2));
        contentCol.addView(shelfHeaderRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        shelfHeaderView = new TextView(this);
        shelfHeaderView.setText("RECENT GAMES");
        shelfHeaderView.setTextColor(COL_MUTED);
        shelfHeaderView.setTypeface(Typeface.DEFAULT_BOLD);
        shelfHeaderView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12);
        shelfHeaderView.setLetterSpacing(0.14f);
        shelfHeaderRow.addView(shelfHeaderView, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        shelfCountView = new TextView(this);
        shelfCountView.setText("0 / 0");
        shelfCountView.setTextColor(Color.parseColor("#6B7480"));
        shelfCountView.setTypeface(Typeface.DEFAULT_BOLD);
        shelfCountView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12);
        shelfHeaderRow.addView(shelfCountView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- HORIZONTAL STEAM CAPSULE CAROUSEL ---
        carouselScroll = new HorizontalScrollView(this);
        carouselScroll.setHorizontalScrollBarEnabled(false);
        carouselScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        carouselScroll.setClipToPadding(false);
        carouselScroll.setClipChildren(false);
        carouselScroll.setFocusable(false);
        carouselScroll.setPadding(dp(8), dp(isCompact ? 12 : 22), dp(8), dp(isCompact ? 12 : 22));

        carouselRow = new LinearLayout(this);
        carouselRow.setOrientation(LinearLayout.HORIZONTAL);
        carouselRow.setGravity(Gravity.CENTER_VERTICAL);
        carouselRow.setClipToPadding(false);
        carouselRow.setClipChildren(false);
        carouselScroll.addView(carouselRow, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout carouselWrap = new FrameLayout(this);
        carouselWrap.setClipChildren(false);
        carouselWrap.setClipToPadding(false);
        carouselWrap.addView(carouselScroll, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        emptyHintView = new TextView(this);
        emptyHintView.setText("No favorites yet — press Select or use Quick Access to pin");
        emptyHintView.setTextColor(COL_MUTED);
        emptyHintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 12 : 15);
        emptyHintView.setGravity(Gravity.CENTER);
        emptyHintView.setVisibility(View.GONE);
        carouselWrap.addView(emptyHintView, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(cardHDp)));

        contentCol.addView(carouselWrap, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- PROGRESS DOTS ---
        dotsRow = new LinearLayout(this);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dotsLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(isCompact ? 6 : 8));
        dotsLp.bottomMargin = dp(isCompact ? 6 : 12);
        contentCol.addView(dotsRow, dotsLp);

        // --- GAME DETAIL + STEAM GREEN PLAY BUTTON ---
        LinearLayout heroRow = new LinearLayout(this);
        heroRow.setOrientation(isPortrait ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        heroRow.setGravity(isPortrait ? Gravity.START : Gravity.CENTER_VERTICAL);
        heroRow.setPadding(dp(8), dp(2), dp(8), dp(2));
        contentCol.addView(heroRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        heroLeft = new LinearLayout(this);
        heroLeft.setOrientation(LinearLayout.VERTICAL);
        heroRow.addView(heroLeft, isPortrait
            ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        heroTagView = new TextView(this);
        heroTagView.setText("LOADING");
        heroTagView.setTextColor(COL_STEAM_ICE);
        heroTagView.setTypeface(Typeface.DEFAULT_BOLD);
        heroTagView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9 : 10.5f);
        heroTagView.setLetterSpacing(0.12f);
        heroTagView.setPadding(dp(isCompact ? 8 : 10), dp(isCompact ? 2 : 4), dp(isCompact ? 8 : 10), dp(isCompact ? 2 : 4));
        heroTagView.setBackground(roundBg(Color.parseColor("#FF232C37"), 4, COL_STEAM_HAIRLINE, 1));
        LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tagLp.bottomMargin = dp(isCompact ? 4 : 8);
        heroLeft.addView(heroTagView, tagLp);

        heroTitleView = new TextView(this);
        heroTitleView.setText("DreamDeck");
        heroTitleView.setTextColor(COL_TEXT);
        heroTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        heroTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, heroTitleSp);
        heroTitleView.setMaxLines(1);
        heroTitleView.setEllipsize(TextUtils.TruncateAt.END);
        heroTitleView.setShadowLayer(14f, 0f, 4f, Color.parseColor("#CC000000"));
        heroLeft.addView(heroTitleView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        heroSubView = new TextView(this);
        heroSubView.setText("Scanning installed library...");
        heroSubView.setTextColor(COL_MUTED);
        heroSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 13);
        heroSubView.setMaxLines(1);
        heroSubView.setEllipsize(TextUtils.TruncateAt.END);
        heroSubView.setPadding(dp(1), dp(isCompact ? 2 : 4), 0, 0);
        heroLeft.addView(heroSubView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        playBtnView = new TextView(this);
        playBtnView.setText(PLAY + "  PLAY");
        playBtnView.setTextColor(COL_TEXT);
        playBtnView.setTypeface(Typeface.DEFAULT_BOLD);
        playBtnView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 12.5f : 15);
        playBtnView.setLetterSpacing(0.12f);
        playBtnView.setPadding(dp(playPadXDp), dp(isCompact ? 8 : 13), dp(playPadXDp), dp(isCompact ? 8 : 13));
        playBtnView.setElevation(dp(8));
        playBtnView.setBackground(makeSteamPlayBg());
        playBtnView.setOnClickListener(v -> launchSelected());
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (isPortrait) playLp.topMargin = dp(12);
        else playLp.leftMargin = dp(isCompact ? 14 : 24);
        heroRow.addView(playBtnView, playLp);

        contentCol.addView(new View(this), new LinearLayout.LayoutParams(1, 0, isCompact ? 0.45f : 0.65f));

        // --- BOTTOM FOOTER BAR ---
        View botHairline = new View(this);
        botHairline.setBackgroundColor(COL_STEAM_HAIRLINE);
        mainCol.addView(botHairline, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout footerBar = new LinearLayout(this);
        footerBar.setOrientation(LinearLayout.HORIZONTAL);
        footerBar.setGravity(Gravity.CENTER_VERTICAL);
        footerBar.setPadding(dp(isCompact ? 16 : 36), 0, dp(isCompact ? 16 : 36), 0);
        footerBar.setBackgroundColor(Color.parseColor("#EB0A0F15"));
        mainCol.addView(footerBar, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(footerHDp)));

        footerMenuChip = new TextView(this);
        footerMenuChip.setText("[Y]  MENU");
        footerMenuChip.setTextColor(COL_TEXT);
        footerMenuChip.setTypeface(Typeface.DEFAULT_BOLD);
        footerMenuChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12);
        footerMenuChip.setLetterSpacing(0.06f);
        footerMenuChip.setPadding(dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6), dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6));
        footerMenuChip.setBackground(roundBg(Color.parseColor("#FF1E2733"), 4, Color.parseColor("#FF334155"), 1));
        footerMenuChip.setOnClickListener(v -> toggleQuickMenu());
        footerBar.addView(footerMenuChip);

        footerBar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        footerHintsView = new TextView(this);
        footerHintsView.setTextColor(Color.parseColor("#CBD5E1"));
        footerHintsView.setTypeface(Typeface.DEFAULT_BOLD);
        footerHintsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12);
        footerHintsView.setSingleLine(true);
        footerHintsView.setEllipsize(TextUtils.TruncateAt.END);
        footerBar.addView(footerHintsView);

        // --- QUICK ACCESS DRAWER ---
        menuOverlay = buildQuickMenu();
        menuOverlay.setVisibility(View.GONE);
        rootLayout.addView(menuOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- LIVE WALLPAPER PICKER OVERLAY ---
        wpOverlay = buildWallpaperPickerOverlay();
        wpOverlay.setVisibility(View.GONE);
        rootLayout.addView(wpOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(rootLayout);
        applyBackdropMode();
        updateTabVisuals();
    }

    private void applyBackdropMode() {
        if (liveBackdrop == null || bgViewA == null || bgViewB == null) return;
        int mode = DeXAutoService.getBackdropMode(this);
        boolean useVideo = "video".equals(DeXAutoService.getWallpaperType(this))
            && LiveWallpaperFeed.hasCachedWallpaper(this);
        String videoPath = useVideo ? LiveWallpaperFeed.getActiveWallpaperFile(this).getAbsolutePath() : null;

        if (mode == 0) {
            bgViewA.setVisibility(View.GONE);
            bgViewB.setVisibility(View.GONE);
            if (ambientGlowOrb != null) ambientGlowOrb.setVisibility(View.GONE);
            if (useVideo && videoBackdrop != null) {
                liveBackdrop.setRunning(false);
                liveBackdrop.setVisibility(View.GONE);
                videoBackdrop.setVisibility(View.VISIBLE);
                videoBackdrop.setAlpha(1.0f);
                videoBackdrop.setVideoPath(videoPath);
                videoBackdrop.setPlaying(true);
                if (scrimV != null) scrimV.setAlpha(0.55f);
                if (scrimL != null) scrimL.setAlpha(0.28f);
            } else {
                if (videoBackdrop != null) {
                    videoBackdrop.setPlaying(false);
                    videoBackdrop.setVisibility(View.GONE);
                }
                if (scrimV != null) scrimV.setAlpha(0.32f);
                if (scrimL != null) scrimL.setAlpha(0.0f);
                liveBackdrop.setVisibility(View.VISIBLE);
                liveBackdrop.setOpaqueBase(true);
                liveBackdrop.setAlpha(1.0f);
                liveBackdrop.setRunning(true);
            }
        } else if (mode == 1) {
            bgViewA.setVisibility(View.VISIBLE);
            bgViewB.setVisibility(View.VISIBLE);
            if (ambientGlowOrb != null) ambientGlowOrb.setVisibility(View.GONE);
            if (scrimV != null) scrimV.setAlpha(1.0f);
            if (scrimL != null) scrimL.setAlpha(1.0f);
            if (useVideo && videoBackdrop != null) {
                liveBackdrop.setRunning(false);
                liveBackdrop.setVisibility(View.GONE);
                videoBackdrop.setVisibility(View.VISIBLE);
                videoBackdrop.setAlpha(0.62f);
                videoBackdrop.setVideoPath(videoPath);
                videoBackdrop.setPlaying(true);
            } else {
                if (videoBackdrop != null) {
                    videoBackdrop.setPlaying(false);
                    videoBackdrop.setVisibility(View.GONE);
                }
                liveBackdrop.setVisibility(View.VISIBLE);
                liveBackdrop.setOpaqueBase(false);
                liveBackdrop.setAlpha(0.76f);
                liveBackdrop.setRunning(true);
            }
            AppEntry cur = getSelectedEntry();
            if (cur != null) {
                lastBgKey = null;
                updateHeroBackground(cur, 0, true);
            }
        } else {
            bgViewA.setVisibility(View.VISIBLE);
            bgViewB.setVisibility(View.VISIBLE);
            if (ambientGlowOrb != null) ambientGlowOrb.setVisibility(View.VISIBLE);
            if (scrimV != null) scrimV.setAlpha(1.0f);
            if (scrimL != null) scrimL.setAlpha(1.0f);
            liveBackdrop.setRunning(false);
            liveBackdrop.setVisibility(View.GONE);
            if (videoBackdrop != null) {
                videoBackdrop.setPlaying(false);
                videoBackdrop.setVisibility(View.GONE);
            }
            AppEntry cur = getSelectedEntry();
            if (cur != null) {
                lastBgKey = null;
                updateHeroBackground(cur, 0, true);
            }
        }
    }

    private boolean hasFavorites() {
        return !favoriteEntries.isEmpty();
    }

    private TextView makeTabPill(String label, final int tabId) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 13);
        tv.setLetterSpacing(isNarrow ? 0.05f : 0.10f);
        tv.setPadding(dp(isCompact ? 9 : 16), dp(isCompact ? 6 : 10), dp(isCompact ? 9 : 16), dp(isCompact ? 6 : 10));
        tv.setOnClickListener(v -> {
            if (tabId == TAB_FAVORITES && !hasFavorites()) return;
            if (activeTab != tabId) {
                activeTab = tabId;
                selectedIndex = 0;
                playSfx(sfxTabId, 0.52f, 1.0f);
                updateTabVisuals();
                rebuildCarousel();
            }
        });
        tv.setFocusable(false);
        tv.setFocusableInTouchMode(false);
        tv.setDefaultFocusHighlightEnabled(false);
        return tv;
    }

    private TextView makeTelemetryPill(String initial) {
        TextView tv = new TextView(this);
        tv.setText(initial);
        tv.setTextColor(COL_TEXT);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 11.5f);
        tv.setPadding(dp(isCompact ? 7 : 11), dp(isCompact ? 3 : 5), dp(isCompact ? 7 : 11), dp(isCompact ? 3 : 5));
        tv.setBackground(roundBg(Color.parseColor("#FF18202B"), 4, COL_PANEL_BORDER, 1));
        return tv;
    }

    private void updateTabVisuals() {
        if (tabGamesView == null || tabFavView == null || tabAppsView == null) return;
        boolean showFav = hasFavorites();
        if (!showFav && activeTab == TAB_FAVORITES) {
            activeTab = TAB_GAMES;
        }
        int favVis = showFav ? View.VISIBLE : View.GONE;
        tabFavView.setVisibility(favVis);
        if (tabFavSpacer != null) tabFavSpacer.setVisibility(favVis);

        tabGamesView.setTextColor(activeTab == TAB_GAMES ? COL_TEXT : COL_MUTED);
        tabGamesView.setBackground(activeTab == TAB_GAMES ? makeActiveTabBg() : null);

        tabFavView.setTextColor(activeTab == TAB_FAVORITES ? COL_TEXT : COL_MUTED);
        tabFavView.setBackground(activeTab == TAB_FAVORITES ? makeActiveTabBg() : null);

        tabAppsView.setTextColor(activeTab == TAB_ALL_APPS ? COL_TEXT : COL_MUTED);
        tabAppsView.setBackground(activeTab == TAB_ALL_APPS ? makeActiveTabBg() : null);

        if (shelfHeaderView != null) {
            if (activeTab == TAB_GAMES) shelfHeaderView.setText("RECENT GAMES");
            else if (activeTab == TAB_FAVORITES) shelfHeaderView.setText("FAVORITES");
            else shelfHeaderView.setText("APPS");
        }
    }

    private void rebuildDots(int count) {
        dotsRow.removeAllViews();
        dotViews.clear();
        int shown = Math.min(count, 24);
        for (int i = 0; i < shown; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(6), dp(4));
            lp.leftMargin = dp(4);
            lp.rightMargin = dp(4);
            dotsRow.addView(dot, lp);
            dotViews.add(dot);
        }
        updateDots();
    }

    private void updateDots() {
        if (dotViews.isEmpty()) return;
        int active = Math.min(selectedIndex, dotViews.size() - 1);
        for (int i = 0; i < dotViews.size(); i++) {
            View d = dotViews.get(i);
            boolean sel = (i == active);
            ViewGroup.LayoutParams lp = d.getLayoutParams();
            int targetW = dp(sel ? 22 : 6);
            if (lp.width != targetW) {
                lp.width = targetW;
                d.setLayoutParams(lp);
            }
            d.setBackground(roundBg(
                sel ? COL_STEAM_BLUE : Color.parseColor("#FF364252"),
                2, 0, 0));
        }
    }

    private FrameLayout buildQuickMenu() {
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(Color.parseColor("#4406090E"));
        backdrop.setFocusable(false);
        backdrop.setFocusableInTouchMode(false);
        backdrop.setOnClickListener(v -> closeQuickMenu());

        menuCard = new LinearLayout(this);
        menuCard.setOrientation(LinearLayout.VERTICAL);
        menuCard.setFocusable(false);
        menuCard.setFocusableInTouchMode(false);
        menuCard.setPadding(dp(isCompact ? 16 : 22), dp(isCompact ? 14 : 24), dp(isCompact ? 16 : 22), dp(isCompact ? 12 : 18));
        menuCard.setBackground(makeDrawerBg());
        menuCard.setOnClickListener(v -> {});
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(dp(drawerWDp), ViewGroup.LayoutParams.MATCH_PARENT);
        cardLp.gravity = Gravity.END;
        backdrop.addView(menuCard, cardLp);

        menuTitleView = new TextView(this);
        menuTitleView.setText("QUICK ACCESS");
        menuTitleView.setTextColor(COL_STEAM_ICE);
        menuTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        menuTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 12.5f : 14);
        menuTitleView.setLetterSpacing(0.16f);
        menuTitleView.setPadding(dp(4), 0, dp(4), dp(2));
        menuTitleView.setOnClickListener(v -> {
            if (menuScreen != MENU_ROOT) {
                menuScreen = MENU_ROOT;
                menuIndex = menuRootIndex;
                playSfx(sfxMenuBackId, 0.45f, 1.0f);
                renderMenuScreen();
            }
        });
        menuCard.addView(menuTitleView);

        menuSubView = new TextView(this);
        menuSubView.setText("DreamDeck   " + BULLET + "   " + (isExternalDisplay() ? "DeX Mode" : "Handheld Mode"));
        menuSubView.setTextColor(COL_MUTED);
        menuSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 11.5f);
        menuSubView.setPadding(dp(4), 0, dp(4), dp(isCompact ? 8 : 10));
        menuCard.addView(menuSubView);

        // Live Telemetry Strip inside Quick Access drawer
        LinearLayout teleStrip = new LinearLayout(this);
        teleStrip.setOrientation(LinearLayout.HORIZONTAL);
        teleStrip.setPadding(dp(2), 0, dp(2), dp(isCompact ? 8 : 12));
        drawerTempView = makeDrawerStatPill("--.-" + DEG + "C");
        drawerBatView = makeDrawerStatPill("--%");
        drawerPadView = makeDrawerStatPill("TOUCH MODE");
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        stLp.rightMargin = dp(6);
        teleStrip.addView(drawerTempView, stLp);
        LinearLayout.LayoutParams stLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        stLp2.rightMargin = dp(6);
        teleStrip.addView(drawerBatView, stLp2);
        teleStrip.addView(drawerPadView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        menuCard.addView(teleStrip);

        View divider = new View(this);
        divider.setBackgroundColor(COL_STEAM_HAIRLINE);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divLp.bottomMargin = dp(isCompact ? 8 : 12);
        menuCard.addView(divider, divLp);

        // ScrollView for organized root menu & submenus
        menuScroll = new ScrollView(this);
        menuScroll.setVerticalScrollBarEnabled(false);
        menuScroll.setFocusable(false);
        menuListCol = new LinearLayout(this);
        menuListCol.setOrientation(LinearLayout.VERTICAL);
        menuScroll.addView(menuListCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        menuCard.addView(menuScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View footDiv = new View(this);
        footDiv.setBackgroundColor(COL_STEAM_HAIRLINE);
        LinearLayout.LayoutParams fdl = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        fdl.topMargin = dp(8);
        fdl.bottomMargin = dp(8);
        menuCard.addView(footDiv, fdl);

        drawerFooterView = new TextView(this);
        drawerFooterView.setTextColor(COL_MUTED);
        drawerFooterView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 11);
        drawerFooterView.setGravity(Gravity.CENTER);
        menuCard.addView(drawerFooterView);

        return backdrop;
    }

    private String getAppVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null && pi.versionName != null) return pi.versionName;
        } catch (Throwable ignored) {}
        return "4.2";
    }

    private void buildMenuEntries() {
        menuEntries.clear();
        AppEntry cur = getSelectedEntry();
        boolean isFav = (cur != null) && DeXAutoService.isFavorite(this, cur.pkg);
        int audioMode = readAudioMode();
        boolean autoHdmi = DeXAutoService.isAutoLaunchHdmi(this);
        boolean autoFs = DeXAutoService.isAutoFullscreen(this);
        int bgMode = DeXAutoService.getBackdropMode(this);
        String bgLabel = (bgMode == 0) ? "LIVE" : (bgMode == 1 ? "BLEND" : "STATIC");
        boolean wpIsVideo = "video".equals(DeXAutoService.getWallpaperType(this))
            && LiveWallpaperFeed.hasCachedWallpaper(this);
        boolean uiSfx = DeXAutoService.isUiSoundsEnabled(this);
        int glyphMode = DeXAutoService.getGlyphMode(this);
        String glyphLabel = (glyphMode == 1) ? "S9 / XBOX" : (glyphMode == 2 ? "PS" : "AUTO");
        boolean svcOn = DeXAutoService.isRunning();
        boolean hasKey = ArtworkScraper.hasApiKey(this);
        int hiddenCount = DeXAutoService.getHiddenApps(this).size();
        String verLabel = "v" + getAppVersionName();

        switch (menuScreen) {
            case MENU_ROOT:
                if (menuTitleView != null) menuTitleView.setText("QUICK ACCESS");
                menuEntries.add(new MenuEntry("sub_app", cur != null ? ("Selected: " + cur.title) : "Selected App", false, "OPEN", "OPEN"));
                menuEntries.add(new MenuEntry("sub_display", "Display & Wallpaper", bgMode != 2, bgLabel, "STATIC"));
                menuEntries.add(new MenuEntry("sub_audio", "Audio & Controls", audioMode == 1, "HDMI", "PHONE"));
                menuEntries.add(new MenuEntry("sub_library", "Library & Artwork", false, gameEntries.size() + " GAMES", gameEntries.size() + " GAMES"));
                menuEntries.add(new MenuEntry("sub_system", "System & Updates", true, verLabel, verLabel));
                menuEntries.add(new MenuEntry("android_settings", "Android Settings", false, "OPEN", "OPEN"));
                if (isExternalDisplay()) {
                    menuEntries.add(new MenuEntry("exit_desktop", "Exit to Desktop", false, "EXIT", "EXIT"));
                }
                break;

            case MENU_APP:
                if (menuTitleView != null) menuTitleView.setText("SELECTED APP");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("fav", cur != null ? ("Favorite: " + cur.title) : "Pin Favorite", isFav, "PINNED", "PIN"));
                if (cur != null) {
                    menuEntries.add(new MenuEntry("toggle_category",
                        cur.isGame ? "Move to Apps" : "Categorize as Game",
                        cur.isGame, "GAME", "APP"));
                }
                menuEntries.add(new MenuEntry("scrape_one", "Scrape Artwork", ArtworkScraper.isRunning(), "BUSY", "AUTO"));
                menuEntries.add(new MenuEntry("hide_app", cur != null ? ("Hide: " + cur.title) : "Hide App", false, "HIDE", "HIDE"));
                break;

            case MENU_DISPLAY:
                if (menuTitleView != null) menuTitleView.setText("DISPLAY & WALLPAPER");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("live_wp", "Live Wallpapers", wpIsVideo, "VIDEO", "XMB"));
                menuEntries.add(new MenuEntry("bg_mode", "Wallpaper Mode", bgMode != 2, bgLabel, "STATIC"));
                menuEntries.add(new MenuEntry("disp_mode", "Display Mode", isFullscreenRequested, "FULL", "WIN"));
                menuEntries.add(new MenuEntry("auto_hdmi", "Auto-Launch on HDMI", autoHdmi, "ON", "OFF"));
                menuEntries.add(new MenuEntry("auto_fs", "Auto-Fullscreen Games", autoFs, "ON", "OFF"));
                menuEntries.add(new MenuEntry("auto_svc", "Auto Service", svcOn, "ACTIVE", "SETUP"));
                break;

            case MENU_AUDIO:
                if (menuTitleView != null) menuTitleView.setText("AUDIO & CONTROLS");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("audio_out", "Audio Output", audioMode == 1, "HDMI", "PHONE"));
                menuEntries.add(new MenuEntry("ui_sfx", "UI Sounds", uiSfx, "ON", "MUTED"));
                menuEntries.add(new MenuEntry("glyph_mode", "Controller Glyphs", glyphMode != 0, glyphLabel, glyphLabel));
                break;

            case MENU_LIBRARY:
                if (menuTitleView != null) menuTitleView.setText("LIBRARY & ARTWORK");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("scrape_all", "Scrape Missing Artwork", ArtworkScraper.isRunning(), "BUSY", "AUTO"));
                menuEntries.add(new MenuEntry("sgdb_key", "SteamGridDB Key", hasKey, "SET", "NONE"));
                menuEntries.add(new MenuEntry("unhide_all", "Unhide All Apps (" + hiddenCount + ")", hiddenCount > 0, "RESTORE", "NONE"));
                menuEntries.add(new MenuEntry("refresh_lib", "Refresh Library", false, "SYNC", "SYNC"));
                break;

            case MENU_SYSTEM:
                if (menuTitleView != null) menuTitleView.setText("SYSTEM & UPDATES");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("check_update", "Check for Updates", true, verLabel, verLabel));
                menuEntries.add(new MenuEntry("restart_app", "Restart DreamDeck", false, "RELOAD", "RELOAD"));
                menuEntries.add(new MenuEntry("android_settings", "Android Settings", false, "OPEN", "OPEN"));
                break;
        }
    }

    private void renderMenuScreen() {
        if (menuListCol == null) return;
        if (menuOverlay != null) {
            menuOverlay.setBackgroundColor(Color.parseColor(
                menuScreen == MENU_DISPLAY ? "#1806090E" : "#4406090E"));
        }
        buildMenuEntries();
        if (menuIndex >= menuEntries.size()) menuIndex = 0;
        if (menuIndex < 0) menuIndex = 0;

        menuListCol.removeAllViews();
        menuRows.clear();
        menuLabels.clear();
        menuBadges.clear();

        for (int i = 0; i < menuEntries.size(); i++) {
            final int idx = i;
            MenuEntry me = menuEntries.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(isCompact ? 9 : 11), dp(10), dp(isCompact ? 9 : 11));
            row.setOnClickListener(v -> {
                menuIndex = idx;
                executeMenuItem(idx);
            });

            TextView lbl = new TextView(this);
            lbl.setText(me.label);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 11.5f : 13);
            lbl.setTypeface(Typeface.DEFAULT_BOLD);
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView badge = new TextView(this);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 10.5f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setLetterSpacing(0.06f);
            badge.setPadding(dp(10), dp(4), dp(10), dp(4));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.leftMargin = dp(8);
            row.addView(badge, bLp);

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(isCompact ? 5 : 7);
            menuListCol.addView(row, rlp);

            menuRows.add(row);
            menuLabels.add(lbl);
            menuBadges.add(badge);
        }
        updateMenuVisuals();
        if (menuScroll != null) {
            menuScroll.post(() -> menuScroll.scrollTo(0, 0));
        }
    }

    private TextView makeDrawerStatPill(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COL_TEXT);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9 : 10.5f);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setPadding(dp(6), dp(5), dp(6), dp(5));
        tv.setBackground(roundBg(Color.parseColor("#FF1C2532"), 4, COL_STEAM_HAIRLINE, 1));
        return tv;
    }

    private void stylePill(TextView badge, boolean on, String onText, String offText, boolean focused) {
        badge.setText(on ? onText : offText);
        if (on) {
            badge.setTextColor(COL_TEXT);
            badge.setBackground(roundBg(COL_STEAM_BLUE, 12, 0, 0));
        } else if (focused) {
            badge.setTextColor(Color.parseColor("#DCE3EC"));
            badge.setBackground(roundBg(Color.parseColor("#FF1C2532"), 12, 0, 0));
        } else {
            badge.setTextColor(Color.parseColor("#94A3B8"));
            badge.setBackground(roundBg(Color.parseColor("#FF2C3847"), 12, 0, 0));
        }
    }

    private void updateMenuVisuals() {
        buildMenuEntries();
        if (menuRows.size() != menuEntries.size()) {
            renderMenuScreen();
            return;
        }
        for (int i = 0; i < menuRows.size(); i++) {
            boolean sel = (i == menuIndex);
            MenuEntry me = menuEntries.get(i);
            LinearLayout row = menuRows.get(i);
            TextView lbl = menuLabels.get(i);
            TextView badge = menuBadges.get(i);
            lbl.setText(me.label);
            lbl.setTextColor(sel ? COL_BG_DARK : Color.parseColor("#DCE3EC"));
            row.setBackground(sel
                ? roundBg(COL_TEXT, 6, 0, 0)
                : roundBg(Color.parseColor("#FF1C2532"), 6, Color.parseColor("#FF2A3544"), 1));
            stylePill(badge, me.active, me.pillOn, me.pillOff, sel);
        }

        if (menuScroll != null && menuIndex >= 0 && menuIndex < menuRows.size()) {
            final View row = menuRows.get(menuIndex);
            menuScroll.post(() -> {
                int targetY = row.getTop() - Math.max(0, (menuScroll.getHeight() - row.getHeight()) / 2);
                menuScroll.smoothScrollTo(0, Math.max(0, targetY));
            });
        }
    }

    private void toggleQuickMenu() {
        stopHoldScroll();
        if (menuOpen) {
            closeQuickMenu();
        } else {
            menuOpen = true;
            menuScreen = MENU_ROOT;
            menuIndex = 0;
            menuRootIndex = 0;
            updateTelemetry();
            renderMenuScreen();
            playSfx(sfxMenuOpenId, 0.52f, 1.0f);
            menuOverlay.setAlpha(0f);
            menuCard.setTranslationX(dp(48));
            menuOverlay.setVisibility(View.VISIBLE);
            menuOverlay.animate().alpha(1f).setDuration(160).start();
            menuCard.animate().translationX(0f).setDuration(200)
                .setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    private void closeQuickMenu() {
        closeQuickMenu(true);
    }

    private void closeQuickMenu(boolean playSound) {
        if (menuOpen && playSound) {
            playSfx(sfxMenuBackId, 0.50f, 1.0f);
        }
        menuOpen = false;
        menuScreen = MENU_ROOT;
        menuOverlay.setVisibility(View.GONE);
    }

    private void navigateMenuBack() {
        if (menuScreen != MENU_ROOT) {
            menuScreen = MENU_ROOT;
            menuIndex = menuRootIndex;
            playSfx(sfxMenuBackId, 0.45f, 1.0f);
            renderMenuScreen();
        } else {
            closeQuickMenu();
        }
    }

    private void openSubMenu(int screen, int rootIdx) {
        menuRootIndex = rootIdx;
        menuScreen = screen;
        menuIndex = 0;
        playSfx(sfxTabId, 0.45f, 1.04f);
        renderMenuScreen();
    }

    private void executeMenuItem(int idx) {
        if (idx < 0 || idx >= menuEntries.size()) return;
        String id = menuEntries.get(idx).id;

        if ("back".equals(id)) { navigateMenuBack(); return; }
        if ("sub_app".equals(id)) { openSubMenu(MENU_APP, idx); return; }
        if ("sub_display".equals(id)) { openSubMenu(MENU_DISPLAY, idx); return; }
        if ("sub_audio".equals(id)) { openSubMenu(MENU_AUDIO, idx); return; }
        if ("sub_library".equals(id)) { openSubMenu(MENU_LIBRARY, idx); return; }
        if ("sub_system".equals(id)) { openSubMenu(MENU_SYSTEM, idx); return; }

        switch (id) {
            case "fav":
                toggleFavoriteSelected();
                updateMenuVisuals();
                break;
            case "toggle_category": {
                AppEntry cur = getSelectedEntry();
                if (cur != null) {
                    boolean makeGame = !cur.isGame;
                    DeXAutoService.setManualCategory(this, cur.pkg, makeGame);
                    Toast.makeText(this,
                        cur.title + (makeGame ? " moved to GAMES" : " moved to APPS"),
                        Toast.LENGTH_SHORT).show();
                    closeQuickMenu(false);
                    scanLibraryAsync();
                }
                break;
            }
            case "scrape_one": {
                closeQuickMenu();
                AppEntry cur = getSelectedEntry();
                if (cur != null) {
                    Toast.makeText(this, "Re-scraping art for " + cur.title + "...", Toast.LENGTH_SHORT).show();
                    List<ArtworkScraper.ScrapeTarget> one = new ArrayList<>();
                    one.add(new ArtworkScraper.ScrapeTarget(cur.pkg, cur.title));
                    runScraper(one, true);
                }
                break;
            }
            case "hide_app": {
                AppEntry cur = getSelectedEntry();
                if (cur != null) {
                    DeXAutoService.hideApp(this, cur.pkg);
                    Toast.makeText(this, "Hidden: " + cur.title, Toast.LENGTH_SHORT).show();
                    rebuildFilteredLists();
                    rebuildCarousel();
                }
                updateMenuVisuals();
                break;
            }
            case "live_wp":
                closeQuickMenu(false);
                openWallpaperPicker();
                break;
            case "bg_mode": {
                int next = (DeXAutoService.getBackdropMode(this) + 1) % 3;
                DeXAutoService.setBackdropMode(this, next);
                applyBackdropMode();
                String nm = (next == 0) ? "Live Wallpaper" : (next == 1 ? "Blended Waves + Art" : "Static Key Art");
                Toast.makeText(this, "Wallpaper Mode: " + nm, Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "disp_mode":
                if (isFullscreenRequested) {
                    DeXAutoService.suppressSelf(10_000L);
                }
                requestDeXFullscreen(!isFullscreenRequested);
                updateMenuVisuals();
                break;
            case "auto_hdmi": {
                boolean next = !DeXAutoService.isAutoLaunchHdmi(this);
                DeXAutoService.setAutoLaunchHdmi(this, next);
                Toast.makeText(this, next ? "Auto-Launch on HDMI: ON" : "Auto-Launch on HDMI: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "auto_fs": {
                boolean next = !DeXAutoService.isAutoFullscreen(this);
                DeXAutoService.setAutoFullscreen(this, next);
                Toast.makeText(this, next ? "Auto-Fullscreen Games: ON" : "Auto-Fullscreen Games: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "auto_svc":
                closeQuickMenu(false);
                openAccessibilitySettings();
                break;
            case "audio_out":
                toggleAudioOutput();
                updateMenuVisuals();
                break;
            case "ui_sfx": {
                boolean next = !DeXAutoService.isUiSoundsEnabled(this);
                DeXAutoService.setUiSoundsEnabled(this, next);
                if (next) playSfx(sfxScrollId, 0.55f, 1.05f);
                Toast.makeText(this, next ? "UI Sounds: ON" : "UI Sounds: MUTED", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "glyph_mode": {
                int next = (DeXAutoService.getGlyphMode(this) + 1) % 3;
                DeXAutoService.setGlyphMode(this, next);
                detectController();
                updateControllerGlyphs();
                String gName = (next == 1) ? "Abxylute S9 / Xbox" : (next == 2 ? "PlayStation" : "Auto");
                Toast.makeText(this, "Controller Glyphs: " + gName, Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "scrape_all":
                closeQuickMenu();
                Toast.makeText(this, "Scraping missing game artwork...", Toast.LENGTH_SHORT).show();
                triggerAutoScrape(true);
                break;
            case "sgdb_key":
                closeQuickMenu();
                showApiKeyDialog();
                break;
            case "unhide_all":
                DeXAutoService.unhideAllApps(this);
                Toast.makeText(this, "Restored all hidden apps", Toast.LENGTH_SHORT).show();
                rebuildFilteredLists();
                rebuildCarousel();
                updateMenuVisuals();
                break;
            case "refresh_lib":
                closeQuickMenu();
                Toast.makeText(this, "Refreshing library...", Toast.LENGTH_SHORT).show();
                coverCache.evictAll();
                bgCache.evictAll();
                lastBgKey = null;
                autoScrapeQueued = false;
                scanLibraryAsync();
                break;
            case "check_update":
                closeQuickMenu(false);
                checkForUpdatesAsync();
                break;
            case "restart_app":
                closeQuickMenu(false);
                restartLauncher();
                break;
            case "android_settings":
                closeQuickMenu(false);
                launchPackage("com.android.settings", false);
                break;
            case "exit_desktop":
                closeQuickMenu(false);
                finish();
                break;
        }
    }

    private void restartLauncher() {
        try {
            if (liveBackdrop != null) liveBackdrop.setRunning(false);
            if (videoBackdrop != null) videoBackdrop.releasePlayer();
            Intent intent = new Intent(this, getClass());
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            ActivityOptions opts = ActivityOptions.makeBasic();
            Display d = getDisplay();
            if (d != null) {
                opts.setLaunchDisplayId(d.getDisplayId());
            }
            startActivity(intent, opts.toBundle());
            finish();
            overridePendingTransition(0, 0);
        } catch (Throwable t) {
            Toast.makeText(this, "Restart failed: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void checkForUpdatesAsync() {
        Toast.makeText(this, "Checking GitHub for updates...", Toast.LENGTH_SHORT).show();
        final String curVer = getAppVersionName();
        pool.execute(() -> {
            try {
                final AppUpdater.ReleaseInfo info = AppUpdater.fetchLatestRelease();
                final boolean newer = AppUpdater.isNewerVersion(info.version, curVer);
                ui.post(() -> {
                    String msg = (info.notes != null && !info.notes.isEmpty())
                        ? (info.notes.length() > 420 ? info.notes.substring(0, 420) + "..." : info.notes)
                        : ("Release " + info.tag);
                    AlertDialog.Builder b = new AlertDialog.Builder(MainActivity.this,
                        android.R.style.Theme_DeviceDefault_Dialog_Alert);
                    if (newer) {
                        b.setTitle("Update Available: " + info.tag + " (installed v" + curVer + ")")
                            .setMessage(msg)
                            .setPositiveButton("Update Now", (d, w) -> startInPlaceUpdate(info))
                            .setNegativeButton("Later", null);
                    } else {
                        b.setTitle("DreamDeck v" + curVer + " is up to date")
                            .setMessage("Latest GitHub release is " + info.tag + ".")
                            .setPositiveButton("OK", null)
                            .setNeutralButton("Reinstall " + info.tag, (d, w) -> startInPlaceUpdate(info));
                    }
                    b.show();
                });
            } catch (final Throwable t) {
                ui.post(() -> Toast.makeText(MainActivity.this,
                    "Update check failed: " + t.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void startInPlaceUpdate(final AppUpdater.ReleaseInfo info) {
        if (!getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, "Allow 'Install unknown apps' for DreamDeck, then retry", Toast.LENGTH_LONG).show();
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Throwable ignored) {}
            return;
        }

        final TextView progTv = new TextView(this);
        progTv.setTextColor(COL_TEXT);
        progTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        progTv.setPadding(dp(20), dp(16), dp(20), dp(16));
        progTv.setText("Downloading " + info.apkName + "...");

        final AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Updating to " + info.tag)
            .setView(progTv)
            .setCancelable(false)
            .show();

        pool.execute(() -> {
            try {
                AppUpdater.downloadAndInstall(MainActivity.this, info, (done, total) -> ui.post(() -> {
                    if (total > 0L) {
                        int pct = Math.round(done * 100f / total);
                        progTv.setText(String.format(Locale.US,
                            "Downloading %s... %d%% (%.0f / %.0f KB)",
                            info.apkName, pct, done / 1024f, total / 1024f));
                    } else {
                        progTv.setText(String.format(Locale.US,
                            "Downloading %s... %.0f KB", info.apkName, done / 1024f));
                    }
                }));
                ui.post(() -> {
                    try { dlg.dismiss(); } catch (Throwable ignored) {}
                    Toast.makeText(MainActivity.this, "Ready — tap Update when prompted", Toast.LENGTH_SHORT).show();
                });
            } catch (final Throwable t) {
                ui.post(() -> {
                    try { dlg.dismiss(); } catch (Throwable ignored) {}
                    Toast.makeText(MainActivity.this, "Update failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void showApiKeyDialog() {
        final EditText input = new EditText(this);
        input.setHint("Paste SteamGridDB API key (blank to clear)");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSingleLine(true);
        input.setText(ArtworkScraper.getApiKey(this));
        int pad = dp(18);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(pad, dp(8), pad, 0);
        wrap.addView(input);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("SteamGridDB API Key")
            .setMessage("Free key from steamgriddb.com/profile/preferences/api unlocks custom grids, heroes & logos. Without a key, zero-key Steam CDN fallback runs automatically.")
            .setView(wrap)
            .setPositiveButton("Save & Scrape", (d, w) -> {
                ArtworkScraper.setApiKey(this, input.getText().toString());
                Toast.makeText(this,
                    ArtworkScraper.hasApiKey(this) ? "SteamGridDB key saved! Scraping..." : "Key cleared (using Steam CDN fallback)",
                    Toast.LENGTH_SHORT).show();
                triggerAutoScrape(true);
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void toggleFavoriteSelected() {
        AppEntry cur = getSelectedEntry();
        if (cur == null) return;
        boolean added = DeXAutoService.toggleFavorite(this, cur.pkg);
        playSfx(sfxTabId, 0.50f, added ? 1.08f : 0.92f);
        Toast.makeText(this, (added ? "Pinned to Favorites: " : "Unpinned: ") + cur.title, Toast.LENGTH_SHORT).show();
        boolean wasFavTab = (activeTab == TAB_FAVORITES);
        rebuildFilteredLists();
        if (wasFavTab || activeTab == TAB_FAVORITES) {
            rebuildCarousel();
        }
    }

    private AppEntry getSelectedEntry() {
        List<AppEntry> list = activeList();
        if (list.isEmpty()) return null;
        int idx = Math.max(0, Math.min(selectedIndex, list.size() - 1));
        return list.get(idx);
    }

    private void openAccessibilitySettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ActivityOptions opts = ActivityOptions.makeBasic();
            opts.setLaunchDisplayId(Display.DEFAULT_DISPLAY);
            startActivity(intent, opts.toBundle());
        } catch (Throwable t) {
            Toast.makeText(this, "Open Settings -> Accessibility -> Installed apps", Toast.LENGTH_LONG).show();
        }
    }

    private int readAudioMode() {
        try {
            return Settings.Global.getInt(getContentResolver(), KEY_EXT_AUDIO, 0);
        } catch (Throwable t) {
            return 0;
        }
    }

    private void toggleAudioOutput() {
        int next = (readAudioMode() == 1) ? 0 : 1;
        try {
            Settings.Global.putInt(getContentResolver(), KEY_EXT_AUDIO, next);
            Toast.makeText(this, next == 1 ? "Audio -> Monitor (HDMI)" : "Audio -> Phone Speaker", Toast.LENGTH_SHORT).show();
        } catch (SecurityException se) {
            Toast.makeText(this, "WRITE_SECURE_SETTINGS permission required", Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Audio toggle failed: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
        updateTelemetry();
    }

    private void updateTelemetry() {
        int ext = readAudioMode();
        boolean showExtAudio = hasExternalDisplayConnected();
        if (audioPill != null) {
            audioPill.setVisibility((!isNarrow && showExtAudio) ? View.VISIBLE : View.GONE);
            if (ext == 1) {
                audioPill.setText("HDMI");
                audioPill.setTextColor(COL_STEAM_ICE);
                audioPill.setBackground(roundBg(Color.parseColor("#FF18202B"), 4, COL_PANEL_BORDER, 1));
            } else {
                audioPill.setText("PHONE");
                audioPill.setTextColor(COL_AMBER);
                audioPill.setBackground(roundBg(Color.parseColor("#FF18202B"), 4, Color.parseColor("#66FBBF24"), 1));
            }
        }

        Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = -1;
        int voltMv = 0;
        float tempC = 0f;
        boolean charging = false;
        boolean plugged = false;
        if (bat != null) {
            int rawLvl = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (rawLvl >= 0 && scale > 0) level = Math.round(rawLvl * 100f / scale);
            voltMv = bat.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            tempC = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0f;
            int status = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            int plug = bat.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            plugged = (plug != 0);
            charging = (status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL);
        }

        int thermalStatus = 0;
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) thermalStatus = pm.getCurrentThermalStatus();
        } catch (Throwable ignored) {}

        String tLabel;
        int tColor;
        if (thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE || tempC >= 41.5f) {
            tLabel = "HOT";
            tColor = COL_RED;
        } else if (thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE || tempC >= 37.5f) {
            tLabel = "WARM";
            tColor = COL_AMBER;
        } else {
            tLabel = "COOL";
            tColor = COL_GREEN;
        }
        String tempStr = String.format(Locale.US, "%.1f%sC %s %s", tempC, DEG, BULLET, tLabel);
        if (tempPill != null) {
            tempPill.setText(tempStr);
            tempPill.setTextColor(tColor);
        }
        if (drawerTempView != null) {
            drawerTempView.setText(String.format(Locale.US, "%.1f%sC %s", tempC, DEG, tLabel));
            drawerTempView.setTextColor(tColor);
        }

        double watts = 0.0;
        boolean hasWatts = false;
        try {
            BatteryManager bm = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
            if (bm != null && voltMv > 0) {
                long rawCurr = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                if (rawCurr != 0 && rawCurr != Integer.MIN_VALUE) {
                    double ma = (Math.abs(rawCurr) > 20000L) ? (rawCurr / 1000.0) : rawCurr;
                    watts = (voltMv * ma) / 1_000_000.0;
                    hasWatts = true;
                }
            }
        } catch (Throwable ignored) {}

        String batText;
        String batShort;
        if (plugged && level >= 99 && Math.abs(watts) < 0.2) {
            batText = String.format(Locale.US, "%s %d%% AC", BOLT, level);
            batShort = batText;
        } else if (hasWatts) {
            batText = String.format(Locale.US, "%s%d%% (%+.1fW)", charging ? (BOLT + " ") : "", level, watts);
            batShort = String.format(Locale.US, "%s%d%% %+.1fW", charging ? BOLT : "", level, watts);
        } else {
            batText = String.format(Locale.US, "%s%d%%", charging ? (BOLT + " ") : "", level);
            batShort = batText;
        }
        if (batPill != null) {
            batPill.setText(batText);
            batPill.setTextColor(plugged ? COL_GREEN : COL_TEXT);
        }
        if (drawerBatView != null) {
            drawerBatView.setText(batShort);
            drawerBatView.setTextColor(plugged ? COL_GREEN : COL_TEXT);
        }

        if (clockView != null) {
            clockView.setText(clockFmt.format(new Date()));
        }
    }

    private void scanLibraryAsync() {
        pool.execute(() -> {
            PackageManager pm = getPackageManager();
            Intent q = new Intent(Intent.ACTION_MAIN);
            q.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(q, 0);

            Map<String, ResolveInfo> byPkg = new HashMap<>();
            for (ResolveInfo ri : resolved) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (pkg == null || pkg.equals(getPackageName())) continue;
                if (!byPkg.containsKey(pkg)) byPkg.put(pkg, ri);
            }

            List<AppEntry> games = new ArrayList<>();
            Set<String> seenGames = new HashSet<>();
            Set<String> manualGames = DeXAutoService.getManualGames(this);
            Set<String> manualApps = DeXAutoService.getManualApps(this);

            for (int i = 0; i < CURATED_GAMES.length; i++) {
                CuratedDef def = CURATED_GAMES[i];
                if (manualApps.contains(def.pkg)) continue;
                if (pm.getLaunchIntentForPackage(def.pkg) == null) continue;
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(def.pkg);
                games.add(new AppEntry(def.pkg, def.title, def.tag, def.tagColor, i, true, media));
                seenGames.add(def.pkg);
            }

            List<AppEntry> extraGames = new ArrayList<>();
            for (Map.Entry<String, ResolveInfo> e : byPkg.entrySet()) {
                String pkg = e.getKey();
                if (seenGames.contains(pkg)) continue;
                ApplicationInfo ai = e.getValue().activityInfo.applicationInfo;
                boolean forcedGame = manualGames.contains(pkg);
                boolean forcedApp = manualApps.contains(pkg);
                boolean autoGame = ((ai != null && ai.category == ApplicationInfo.CATEGORY_GAME)
                    || pkg.startsWith("com.bubline.")) && !isEmulatorOrEngine(pkg);
                if (!forcedGame && (forcedApp || !autoGame)) continue;
                String label = safeLabel(pm, e.getValue(), pkg);
                if (pkg.equals("dev.nxnative.android.peanuts")) label = "Peanuts Native";
                else if (pkg.equals("org.dolphinemu.dolphinemu")) label = "Dolphin Emulator";
                String tag = pkg.startsWith("com.bubline.") ? "PEANUTS NATIVE"
                    : (forcedGame ? "GAME" : "ANDROID GAME");
                int tagCol = pkg.startsWith("com.bubline.") ? COL_STEAM_BLUE : COL_GREEN;
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(pkg);
                extraGames.add(new AppEntry(pkg, label, tag, tagCol, 1000, true, media));
                seenGames.add(pkg);
            }
            Collections.sort(extraGames, (a, b) -> a.title.compareToIgnoreCase(b.title));
            games.addAll(extraGames);

            List<AppEntry> all = new ArrayList<>();
            for (Map.Entry<String, ResolveInfo> e : byPkg.entrySet()) {
                String pkg = e.getKey();
                if (seenGames.contains(pkg)) continue;
                String label = safeLabel(pm, e.getValue(), pkg);
                if (pkg.equals("dev.nxnative.android.peanuts")) label = "Peanuts Native";
                else if (pkg.equals("org.dolphinemu.dolphinemu")) label = "Dolphin Emulator";
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(pkg);
                boolean isEmu = isEmulatorOrEngine(pkg);
                String tag = pkg.equals("dev.nxnative.android.peanuts") ? "RECOMP ENGINE"
                    : (isEmu ? "EMULATOR" : "APP");
                int tagCol = isEmu ? Color.parseColor("#60A5FA") : Color.parseColor("#64748B");
                all.add(new AppEntry(pkg, label, tag, tagCol, 2000, false, media));
            }
            Collections.sort(all, (a, b) -> a.title.compareToIgnoreCase(b.title));

            ui.post(() -> {
                rawGames.clear();
                rawGames.addAll(games);
                rawAllApps.clear();
                rawAllApps.addAll(all);
                rebuildFilteredLists();
                if (selectedIndex >= activeList().size()) selectedIndex = 0;
                needsReloadOnStart = false;
                rebuildCarousel();
                if (!autoScrapeQueued) {
                    autoScrapeQueued = true;
                    triggerAutoScrape(false);
                }
            });
        });
    }

    private void rebuildFilteredLists() {
        Set<String> hidden = DeXAutoService.getHiddenApps(this);
        Set<String> favs = DeXAutoService.getFavorites(this);

        gameEntries.clear();
        for (AppEntry e : rawGames) {
            if (!hidden.contains(e.pkg)) gameEntries.add(e);
        }
        sortGamesByRecency(gameEntries);

        allAppEntries.clear();
        for (AppEntry e : rawAllApps) {
            if (!hidden.contains(e.pkg)) allAppEntries.add(e);
        }

        favoriteEntries.clear();
        Set<String> seenFav = new HashSet<>();
        for (AppEntry e : gameEntries) {
            if (favs.contains(e.pkg) && seenFav.add(e.pkg)) favoriteEntries.add(e);
        }
        for (AppEntry e : allAppEntries) {
            if (favs.contains(e.pkg) && seenFav.add(e.pkg)) favoriteEntries.add(e);
        }
        Collections.sort(favoriteEntries, (a, b) -> {
            long la = DeXAutoService.getLastPlayedMs(MainActivity.this, a.pkg);
            long lb = DeXAutoService.getLastPlayedMs(MainActivity.this, b.pkg);
            if (la != lb) return Long.compare(lb, la);
            return a.title.compareToIgnoreCase(b.title);
        });
        if (activeTab == TAB_FAVORITES && !hasFavorites()) {
            activeTab = TAB_GAMES;
            selectedIndex = 0;
        }
        updateTabVisuals();
    }

    private void sortGamesByRecency(List<AppEntry> list) {
        Collections.sort(list, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                long la = DeXAutoService.getLastPlayedMs(MainActivity.this, a.pkg);
                long lb = DeXAutoService.getLastPlayedMs(MainActivity.this, b.pkg);
                if (la > 0L && lb > 0L) return Long.compare(lb, la);
                if (la > 0L) return -1;
                if (lb > 0L) return 1;
                if (a.curatedOrder != b.curatedOrder) return Integer.compare(a.curatedOrder, b.curatedOrder);
                return a.title.compareToIgnoreCase(b.title);
            }
        });
    }

    private void triggerAutoScrape(boolean showToast) {
        List<ArtworkScraper.ScrapeTarget> targets = new ArrayList<>();
        for (AppEntry e : rawGames) {
            if (showToast || e.media.needsScrape()) {
                targets.add(new ArtworkScraper.ScrapeTarget(e.pkg, e.title));
            }
        }
        if (targets.isEmpty()) return;
        runScraper(targets, false);
    }

    private void runScraper(List<ArtworkScraper.ScrapeTarget> targets, boolean forceOverwrite) {
        ArtworkScraper.scrapeTargetsAsync(this, targets, forceOverwrite, new ArtworkScraper.ScrapeCallback() {
            @Override
            public void onGameUpdated(String pkg, ArtworkScraper.MediaPaths paths) {
                updateMediaForPkg(pkg, paths);
            }

            @Override
            public void onComplete(int updatedCount, int totalChecked) {
                if (updatedCount > 0) {
                    Toast.makeText(MainActivity.this,
                        "Artwork updated for " + updatedCount + " game" + (updatedCount == 1 ? "" : "s"),
                        Toast.LENGTH_SHORT).show();
                } else if (forceOverwrite && totalChecked > 0) {
                    Toast.makeText(MainActivity.this, "No new artwork found", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void updateMediaForPkg(String pkg, ArtworkScraper.MediaPaths paths) {
        for (AppEntry e : rawGames) {
            if (e.pkg.equals(pkg)) e.media = paths;
        }
        for (AppEntry e : rawAllApps) {
            if (e.pkg.equals(pkg)) e.media = paths;
        }
        evictPkgCaches(pkg);
        List<AppEntry> list = activeList();
        for (int i = 0; i < Math.min(list.size(), cardViews.size()); i++) {
            AppEntry e = list.get(i);
            if (!e.pkg.equals(pkg)) continue;
            FrameLayout card = cardViews.get(i);
            ImageView coverIv = card.findViewWithTag("cover");
            ImageView logoIv = card.findViewWithTag("logo");
            View shadeV = card.findViewWithTag("shade");
            ImageView iconIv = card.findViewWithTag("icon");
            View fallbackBox = card.findViewWithTag("fallback");
            boolean isWide = (activeTab == TAB_GAMES && i == 0);
            if (coverIv != null && logoIv != null && shadeV != null && iconIv != null && fallbackBox != null) {
                loadCardArtAsync(e, isWide, coverIv, logoIv, shadeV, iconIv, fallbackBox);
            }
            if (i == selectedIndex) {
                lastBgKey = null;
                updateHeroBackground(e, 0, true);
            }
        }
    }

    private void evictPkgCaches(String pkg) {
        Map<String, Bitmap> cSnap = coverCache.snapshot();
        for (String k : cSnap.keySet()) {
            if (k.contains(pkg)) coverCache.remove(k);
        }
        Map<String, Bitmap> bSnap = bgCache.snapshot();
        for (String k : bSnap.keySet()) {
            if (k.contains(pkg)) bgCache.remove(k);
        }
    }

    private String formatGameMeta(String pkg) {
        long ts = DeXAutoService.getLastPlayedMs(this, pkg);
        if (ts <= 0L) return "Ready to Play";

        long diffMs = Math.max(0L, System.currentTimeMillis() - ts);
        long mins = diffMs / 60_000L;
        long hrs = mins / 60L;
        long days = hrs / 24L;
        String when;
        if (mins < 2) when = "Just now";
        else if (mins < 60) when = mins + "m ago";
        else if (hrs < 24) when = hrs + "h ago";
        else if (days == 1) when = "Yesterday";
        else when = days + "d ago";

        long totalMs = DeXAutoService.getTotalPlayMs(this, pkg);
        String playStr;
        if (totalMs >= 3_600_000L) {
            playStr = String.format(Locale.US, "%.1f hrs played", totalMs / 3_600_000.0);
        } else if (totalMs >= 60_000L) {
            long pm = totalMs / 60_000L;
            playStr = pm + (pm == 1 ? " min played" : " mins played");
        } else {
            playStr = "< 1 min played";
        }
        return "Last played " + when + "   " + BULLET + "   " + playStr;
    }

    private String safeLabel(PackageManager pm, ResolveInfo ri, String fallback) {
        try {
            CharSequence cs = ri.loadLabel(pm);
            if (cs != null && cs.length() > 0) return cs.toString().trim();
        } catch (Throwable ignored) {}
        return fallback;
    }

    private List<AppEntry> activeList() {
        if (activeTab == TAB_GAMES) return gameEntries;
        if (activeTab == TAB_FAVORITES) return favoriteEntries;
        return allAppEntries;
    }

    private void rebuildCarousel() {
        carouselRow.removeAllViews();
        cardViews.clear();
        List<AppEntry> list = activeList();
        if (list.isEmpty()) {
            emptyHintView.setVisibility(View.VISIBLE);
            if (shelfCountView != null) shelfCountView.setText("0 / 0");
            heroTagView.setText(activeTab == TAB_FAVORITES ? "FAVORITES" : (activeTab == TAB_GAMES ? "HOME" : "ALL APPS"));
            heroTitleView.setText(activeTab == TAB_FAVORITES ? "No Favorites Pinned" : "No Items Found");
            heroSubView.setText(activeTab == TAB_FAVORITES
                ? "Press Select on any game or pin it in Quick Access"
                : "Open Quick Access -> Refresh Library");
            rebuildDots(0);
            return;
        }
        emptyHintView.setVisibility(View.GONE);

        int ch = dp(cardHDp);
        int gap = dp(cardGapDp);
        int rad = dp(CARD_RADIUS_DP);

        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            final AppEntry entry = list.get(i);
            final boolean isWide = (activeTab == TAB_GAMES && i == 0);
            int cw = dp(isWide ? wideCardWDp : cardWDp);

            FrameLayout card = new FrameLayout(this);
            card.setFocusable(false);
            card.setClipChildren(true);
            card.setClipToOutline(true);
            card.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), rad);
                }
            });
            card.setBackground(roundBg(Color.parseColor("#11192B"), CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));

            ImageView coverIv = new ImageView(this);
            coverIv.setTag("cover");
            coverIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(coverIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            View shadeV = new View(this);
            shadeV.setTag("shade");
            shadeV.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { Color.parseColor("#38070B14"), Color.parseColor("#55070B14"), Color.parseColor("#CC050810") }
            ));
            shadeV.setVisibility(View.GONE);
            card.addView(shadeV, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            ImageView logoIv = new ImageView(this);
            logoIv.setTag("logo");
            logoIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int logoPadX = dp(isCompact ? 10 : 18);
            int logoPadY = dp(isCompact ? 12 : 24);
            logoIv.setPadding(logoPadX, logoPadY, logoPadX, logoPadY);
            logoIv.setVisibility(View.GONE);
            card.addView(logoIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            FrameLayout fallbackBox = new FrameLayout(this);
            fallbackBox.setTag("fallback");
            fallbackBox.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] { Color.parseColor("#18243C"), Color.parseColor("#0D1524") }
            ));
            ImageView iconIv = new ImageView(this);
            iconIv.setTag("icon");
            iconIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int iconSz = dp(isCompact ? 50 : 84);
            FrameLayout.LayoutParams icoLp = new FrameLayout.LayoutParams(iconSz, iconSz);
            icoLp.gravity = Gravity.CENTER;
            icoLp.bottomMargin = dp(isCompact ? 10 : 18);
            fallbackBox.addView(iconIv, icoLp);

            TextView fbTitle = new TextView(this);
            fbTitle.setText(entry.title);
            fbTitle.setTextColor(COL_TEXT);
            fbTitle.setTypeface(Typeface.DEFAULT_BOLD);
            fbTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 13);
            fbTitle.setGravity(Gravity.CENTER);
            fbTitle.setMaxLines(2);
            fbTitle.setEllipsize(TextUtils.TruncateAt.END);
            fbTitle.setPadding(dp(8), dp(14), dp(8), dp(10));
            fbTitle.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { Color.TRANSPARENT, Color.parseColor("#DD060A12") }
            ));
            FrameLayout.LayoutParams fbtLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            fbtLp.gravity = Gravity.BOTTOM;
            fallbackBox.addView(fbTitle, fbtLp);
            card.addView(fallbackBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            if (isWide && DeXAutoService.getLastPlayedMs(this, entry.pkg) > 0L) {
                TextView lpBadge = new TextView(this);
                lpBadge.setText("LAST PLAYED");
                lpBadge.setTextColor(COL_STEAM_ICE);
                lpBadge.setTypeface(Typeface.DEFAULT_BOLD);
                lpBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 8 : 9.5f);
                lpBadge.setLetterSpacing(0.10f);
                lpBadge.setPadding(dp(8), dp(3), dp(8), dp(3));
                lpBadge.setBackground(roundBg(Color.parseColor("#CC0B1016"), 4, COL_STEAM_HAIRLINE, 1));
                FrameLayout.LayoutParams lbp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lbp.gravity = Gravity.TOP | Gravity.START;
                lbp.leftMargin = dp(10);
                lbp.topMargin = dp(10);
                card.addView(lpBadge, lbp);
            }

            View borderOverlay = new View(this);
            borderOverlay.setTag("border");
            borderOverlay.setBackground(roundBg(Color.TRANSPARENT, CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));
            card.addView(borderOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(cw, ch);
            clp.rightMargin = (i < list.size() - 1) ? gap : dp(isCompact ? 32 : 64);
            carouselRow.addView(card, clp);
            cardViews.add(card);

            card.setOnClickListener(v -> {
                if (selectedIndex == idx) {
                    launchPackage(entry.pkg, (activeTab == TAB_GAMES) || entry.isGame);
                } else {
                    int dir = (idx > selectedIndex) ? 1 : -1;
                    selectedIndex = idx;
                    playSfx(sfxScrollId, 0.55f, dir > 0 ? 1.04f : 0.95f);
                    updateSelection(true, false, dir, false);
                }
            });

            loadCardArtAsync(entry, isWide, coverIv, logoIv, shadeV, iconIv, fallbackBox);
        }

        rebuildDots(list.size());
        if (selectedIndex >= list.size()) selectedIndex = list.size() - 1;
        if (selectedIndex < 0) selectedIndex = 0;
        carouselScroll.post(() -> updateSelection(false, false, 0, false));
    }

    private void loadCardArtAsync(final AppEntry entry, final boolean isWide,
                                  final ImageView coverIv, final ImageView logoIv,
                                  final View shadeV, final ImageView iconIv,
                                  final View fallbackBox) {
        pool.execute(() -> {
            ArtworkScraper.MediaPaths m = entry.media;
            String bgSource;
            boolean hasDedicatedGrid;
            if (isWide) {
                if (m.wideGrid != null) {
                    bgSource = m.wideGrid;
                    hasDedicatedGrid = true;
                } else if (m.heroBg != null) {
                    bgSource = m.heroBg;
                    hasDedicatedGrid = false;
                } else {
                    bgSource = m.portraitGrid;
                    hasDedicatedGrid = (m.portraitGrid != null);
                }
            } else {
                if (m.portraitGrid != null) {
                    bgSource = m.portraitGrid;
                    hasDedicatedGrid = true;
                } else if (m.heroBg != null) {
                    bgSource = m.heroBg;
                    hasDedicatedGrid = false;
                } else {
                    bgSource = m.wideGrid;
                    hasDedicatedGrid = (m.wideGrid != null);
                }
            }

            Bitmap bgCard = null;
            Bitmap logoBmp = null;

            if (bgSource != null) {
                int reqW = isWide ? 640 : 380;
                int reqH = isWide ? 400 : 500;
                String k = (isWide ? "widebg:" : "cardbg:") + bgSource;
                bgCard = coverCache.get(k);
                if (bgCard == null) {
                    bgCard = decodeSampled(bgSource, reqW, reqH, false);
                    if (bgCard != null) coverCache.put(k, bgCard);
                }
            }
            if (!hasDedicatedGrid && m.logo != null) {
                String lk = "logo:" + m.logo;
                logoBmp = coverCache.get(lk);
                if (logoBmp == null) {
                    logoBmp = decodeSampled(m.logo, isWide ? 460 : 360, isWide ? 240 : 260, true);
                    if (logoBmp != null) coverCache.put(lk, logoBmp);
                }
            }

            final Bitmap fBg = bgCard;
            final Bitmap fLogo = logoBmp;
            final boolean fShowLogo = !hasDedicatedGrid && fLogo != null;

            if (fBg != null) {
                ui.post(() -> {
                    if (needsReloadOnStart) return;
                    coverIv.setImageBitmap(fBg);
                    fallbackBox.setVisibility(View.GONE);
                    if (fShowLogo) {
                        shadeV.setVisibility(View.VISIBLE);
                        logoIv.setImageBitmap(fLogo);
                        logoIv.setVisibility(View.VISIBLE);
                    } else {
                        shadeV.setVisibility(View.GONE);
                        logoIv.setVisibility(View.GONE);
                    }
                });
            } else if (m.logo != null) {
                Bitmap onlyLogo = coverCache.get("logo:" + m.logo);
                if (onlyLogo == null) {
                    onlyLogo = decodeSampled(m.logo, 360, 260, true);
                    if (onlyLogo != null) coverCache.put("logo:" + m.logo, onlyLogo);
                }
                final Bitmap fOnly = onlyLogo;
                if (fOnly != null) {
                    ui.post(() -> {
                        if (needsReloadOnStart) return;
                        coverIv.setImageDrawable(null);
                        shadeV.setVisibility(View.GONE);
                        logoIv.setImageBitmap(fOnly);
                        logoIv.setVisibility(View.VISIBLE);
                        fallbackBox.setVisibility(View.GONE);
                    });
                    return;
                }
            } else {
                try {
                    final Drawable icon = getPackageManager().getApplicationIcon(entry.pkg);
                    ui.post(() -> {
                        if (needsReloadOnStart) return;
                        shadeV.setVisibility(View.GONE);
                        logoIv.setVisibility(View.GONE);
                        iconIv.setImageDrawable(icon);
                        fallbackBox.setVisibility(View.VISIBLE);
                    });
                } catch (Throwable ignored) {}
            }
        });
    }

    private void updateSelection(boolean smooth, boolean fast, int dir, boolean wrapped) {
        List<AppEntry> list = activeList();
        if (list.isEmpty() || cardViews.isEmpty()) return;
        selectedIndex = Math.max(0, Math.min(selectedIndex, list.size() - 1));
        AppEntry cur = list.get(selectedIndex);

        int liftDp = isCompact ? 4 : 8;
        int sinkDp = isCompact ? 2 : 4;
        long cardDur = fast ? 110L : 210L;

        // Depth-of-field spring lift on cards
        for (int i = 0; i < cardViews.size(); i++) {
            FrameLayout card = cardViews.get(i);
            View border = card.findViewWithTag("border");
            int dist = Math.abs(i - selectedIndex);
            boolean sel = (dist == 0);
            float tScale = sel ? 1.09f : (dist == 1 ? 0.97f : 0.93f);
            float tTransY = sel ? -dp(liftDp) : (dist == 1 ? 0f : dp(sinkDp));
            float tAlpha = sel ? 1.0f : (dist == 1 ? 0.84f : 0.66f);

            card.animate().cancel();
            if (smooth) {
                card.animate()
                    .scaleX(tScale)
                    .scaleY(tScale)
                    .translationY(tTransY)
                    .alpha(tAlpha)
                    .setDuration(cardDur)
                    .setInterpolator((sel && !fast) ? new OvershootInterpolator(1.25f) : new DecelerateInterpolator(1.8f))
                    .start();
            } else {
                card.setScaleX(tScale);
                card.setScaleY(tScale);
                card.setTranslationY(tTransY);
                card.setAlpha(tAlpha);
            }
            card.setElevation(sel ? dp(22) : (dist == 1 ? dp(6) : dp(2)));
            if (border != null) {
                border.setBackground(sel
                    ? roundBg(Color.TRANSPARENT, CARD_RADIUS_DP, COL_TEXT, isCompact ? 2 : 3)
                    : roundBg(Color.TRANSPARENT, CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));
            }
        }

        // Custom smooth ValueAnimator horizontal scroll
        final FrameLayout target = cardViews.get(selectedIndex);
        int scrollW = carouselScroll.getWidth();
        if (scrollW > 0) {
            int maxScroll = Math.max(0, carouselRow.getWidth() - scrollW);
            int dest = target.getLeft() - Math.max(dp(isCompact ? 14 : 28), (scrollW - target.getWidth()) / 3);
            if (dest < 0) dest = 0;
            if (dest > maxScroll) dest = maxScroll;
            if (scrollAnim != null) scrollAnim.cancel();
            if (smooth) {
                int startX = carouselScroll.getScrollX();
                long sDur = wrapped ? 310L : (fast ? 125L : 230L);
                scrollAnim = ValueAnimator.ofInt(startX, dest);
                scrollAnim.setDuration(sDur);
                scrollAnim.setInterpolator(new DecelerateInterpolator(2.2f));
                scrollAnim.addUpdateListener(a -> carouselScroll.scrollTo((Integer) a.getAnimatedValue(), 0));
                scrollAnim.start();
            } else {
                carouselScroll.scrollTo(dest, 0);
            }
        }

        if (shelfCountView != null) {
            shelfCountView.setText((selectedIndex + 1) + " / " + list.size());
        }

        // Directional slide-fade on hero detail block
        heroTagView.setText(cur.tag);
        heroTitleView.setText(cur.title);
        heroSubView.setText(formatGameMeta(cur.pkg));
        if (smooth && !fast && dir != 0 && heroLeft != null) {
            heroLeft.animate().cancel();
            heroLeft.setTranslationX(dir * dp(20));
            heroLeft.setAlpha(0.25f);
            heroLeft.animate()
                .translationX(0f)
                .alpha(1.0f)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator(2f))
                .start();
            if (playBtnView != null) {
                playBtnView.animate().cancel();
                playBtnView.setScaleX(1.04f);
                playBtnView.setScaleY(1.04f);
                playBtnView.animate().scaleX(1.0f).scaleY(1.0f).setDuration(150).start();
            }
        } else if (heroLeft != null) {
            heroLeft.setTranslationX(0f);
            heroLeft.setAlpha(1.0f);
        }

        updateDots();
        updateHeroBackground(cur, dir, !fast);
    }

    private void updateHeroBackground(final AppEntry entry, final int dir, boolean immediate) {
        if (pendingBgRunnable != null) {
            ui.removeCallbacks(pendingBgRunnable);
            pendingBgRunnable = null;
        }
        if (immediate) {
            applyHeroBackgroundNow(entry, dir);
        } else {
            // Debounce rapid turbo hold-scroll so framerate stays locked at 60 FPS
            pendingBgRunnable = () -> applyHeroBackgroundNow(entry, dir);
            ui.postDelayed(pendingBgRunnable, 110L);
        }
    }

    private void applyHeroBackgroundNow(final AppEntry entry, final int dir) {
        ArtworkScraper.MediaPaths m = entry.media;
        final String path = (m.heroBg != null) ? m.heroBg : ((m.wideGrid != null) ? m.wideGrid : m.portraitGrid);
        if (path == null) {
            lastBgKey = null;
            bgViewA.animate().alpha(0f).setDuration(260).start();
            bgViewB.animate().alpha(0f).setDuration(260).start();
            return;
        }
        if (path.equals(lastBgKey)) return;
        lastBgKey = path;

        Bitmap cached = bgCache.get(path);
        if (cached != null) {
            crossFadeBg(cached, dir);
            return;
        }

        pool.execute(() -> {
            final Bitmap bmp = decodeSampled(path, 1280, 720, false);
            if (bmp != null) {
                bgCache.put(path, bmp);
                ui.post(() -> {
                    if (!needsReloadOnStart && path.equals(lastBgKey)) {
                        crossFadeBg(bmp, dir);
                    }
                });
            }
        });
    }

    private void crossFadeBg(Bitmap bmp, int dir) {
        bgToggle = !bgToggle;
        ImageView in = bgToggle ? bgViewA : bgViewB;
        ImageView out = bgToggle ? bgViewB : bgViewA;
        in.animate().cancel();
        out.animate().cancel();
        in.setImageBitmap(bmp);
        in.setScaleX(1.06f);
        in.setScaleY(1.06f);
        in.setTranslationX(dir * dp(18));
        in.setAlpha(0f);
        in.animate()
            .alpha(0.72f)
            .scaleX(1.00f)
            .scaleY(1.00f)
            .translationX(0f)
            .setDuration(460)
            .setInterpolator(new DecelerateInterpolator(1.8f))
            .start();
        out.animate().alpha(0f).setDuration(280).start();
    }

    private Bitmap decodeSampled(String path, int reqW, int reqH, boolean keepAlpha) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int inSample = 1;
            int h = o.outHeight;
            int w = o.outWidth;
            while ((h / inSample) > reqH * 1.4 && (w / inSample) > reqW * 1.4) {
                inSample *= 2;
            }
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = inSample;
            o2.inPreferredConfig = keepAlpha ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
            Bitmap raw = BitmapFactory.decodeFile(path, o2);
            if (raw == null) return null;
            if (raw.getWidth() > reqW * 1.25f || raw.getHeight() > reqH * 1.25f) {
                float scale = Math.min((float) reqW / raw.getWidth(), (float) reqH / raw.getHeight());
                int nw = Math.max(1, Math.round(raw.getWidth() * scale));
                int nh = Math.max(1, Math.round(raw.getHeight() * scale));
                Bitmap scaled = Bitmap.createScaledBitmap(raw, nw, nh, true);
                if (scaled != raw) raw.recycle();
                return scaled;
            }
            return raw;
        } catch (Throwable t) {
            return null;
        }
    }

    private void launchSelected() {
        AppEntry e = getSelectedEntry();
        if (e != null) {
            launchPackage(e.pkg, (activeTab == TAB_GAMES) || e.isGame);
        }
    }

    private void launchPackage(String pkg, boolean autoFullscreen) {
        try {
            PackageManager pm = getPackageManager();
            Intent intent = pm.getLaunchIntentForPackage(pkg);
            if (intent == null) {
                Toast.makeText(this, "Cannot launch " + pkg, Toast.LENGTH_SHORT).show();
                return;
            }
            playSfx(sfxLaunchId, 0.68f, 1.0f);
            DeXAutoService.recordGameLaunched(this, pkg);
            needsResortOnResume = true;
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ActivityOptions opts = ActivityOptions.makeBasic();
            Display d = getDisplay();
            if (d != null) {
                opts.setLaunchDisplayId(d.getDisplayId());
                if (autoFullscreen && d.getDisplayId() != Display.DEFAULT_DISPLAY) {
                    DeXAutoService.armGameFullscreen(pkg, d.getDisplayId());
                }
            }
            startActivity(intent, opts.toBundle());
        } catch (Throwable t) {
            Toast.makeText(this, "Launch error: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void startHoldScroll(int dir) {
        if (dir == 0) return;
        stopHoldScroll();
        holdDir = dir;
        holdRepeatCount = 0;
        stepSelection(dir, false);
        ui.postDelayed(holdRunnable, 300L);
    }

    private void stopHoldScroll() {
        ui.removeCallbacks(holdRunnable);
        holdDir = 0;
        holdRepeatCount = 0;
    }

    private void stepSelection(int delta, boolean fast) {
        List<AppEntry> list = activeList();
        int count = list.size();
        if (count <= 1) return;
        int next = (selectedIndex + delta + count) % count;
        boolean wrapped = Math.abs(next - selectedIndex) > 1;
        selectedIndex = next;
        float vol = fast ? 0.42f : 0.55f;
        float rate = wrapped ? (delta > 0 ? 1.08f : 0.90f) : (delta > 0 ? 1.04f : 0.95f);
        playSfx(sfxScrollId, vol, rate);
        updateSelection(true, fast, delta > 0 ? 1 : -1, wrapped);
    }

    private FrameLayout buildWallpaperPickerOverlay() {
        wpCols = isCompact ? 2 : 3;
        if (wpThumbCache == null) {
            wpThumbCache = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };
        }

        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#EC0A0E14"));
        overlay.setClickable(true);
        overlay.setFocusable(false);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(isCompact ? 18 : 42), dp(isCompact ? 14 : 26), dp(isCompact ? 18 : 42), dp(isCompact ? 12 : 18));
        overlay.addView(col, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Header
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(hdr, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView titleTv = new TextView(this);
        titleTv.setText("LIVE WALLPAPERS");
        titleTv.setTextColor(COL_TEXT);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 16 : 22);
        titleTv.setLetterSpacing(0.12f);
        titleCol.addView(titleTv);

        wpStatusView = new TextView(this);
        wpStatusView.setTextColor(COL_STEAM_ICE);
        wpStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12);
        wpStatusView.setPadding(0, dp(2), 0, 0);
        titleCol.addView(wpStatusView);
        hdr.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = new TextView(this);
        closeBtn.setText("CLOSE");
        closeBtn.setTextColor(COL_TEXT);
        closeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 11.5f);
        closeBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        closeBtn.setBackground(roundBg(Color.parseColor("#FF1F2A38"), 4, COL_STEAM_HAIRLINE, 1));
        closeBtn.setOnClickListener(v -> closeWallpaperPicker());
        hdr.addView(closeBtn);

        // Category strip (LB / RB)
        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.setFocusable(false);
        wpCatRow = new LinearLayout(this);
        wpCatRow.setOrientation(LinearLayout.HORIZONTAL);
        wpCatRow.setGravity(Gravity.CENTER_VERTICAL);
        wpCatRow.setPadding(0, dp(isCompact ? 8 : 14), 0, dp(isCompact ? 8 : 12));
        catScroll.addView(wpCatRow);
        col.addView(catScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        wpCatChips.clear();
        for (int i = 0; i < LiveWallpaperFeed.CATEGORIES.length; i++) {
            final int ci = i;
            TextView chip = new TextView(this);
            chip.setText(LiveWallpaperFeed.CATEGORIES[i].toUpperCase(Locale.US));
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 11.5f);
            chip.setLetterSpacing(0.08f);
            chip.setPadding(dp(isCompact ? 10 : 14), dp(isCompact ? 5 : 7), dp(isCompact ? 10 : 14), dp(isCompact ? 5 : 7));
            chip.setOnClickListener(v -> {
                if (wpCatIndex != ci) {
                    wpCatIndex = ci;
                    wpFocusIndex = 0;
                    playSfx(sfxTabId, 0.48f, 1.0f);
                    updateWallpaperCatChips();
                    fetchWallpaperCategory(ci);
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = dp(8);
            wpCatRow.addView(chip, clp);
            wpCatChips.add(chip);
        }

        // Download progress banner
        LinearLayout progBox = new LinearLayout(this);
        progBox.setOrientation(LinearLayout.VERTICAL);
        progBox.setPadding(dp(12), dp(8), dp(12), dp(10));
        progBox.setBackground(roundBg(Color.parseColor("#FF16202C"), 6, COL_STEAM_BLUE, 1));
        wpProgressText = new TextView(this);
        wpProgressText.setTextColor(COL_TEXT);
        wpProgressText.setTypeface(Typeface.DEFAULT_BOLD);
        wpProgressText.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 12);
        progBox.addView(wpProgressText);

        FrameLayout track = new FrameLayout(this);
        track.setBackground(roundBg(Color.parseColor("#FF253242"), 3, 0, 0));
        wpProgressFill = new View(this);
        wpProgressFill.setBackground(roundBg(COL_STEAM_BLUE, 3, 0, 0));
        wpProgressFill.setPivotX(0f);
        wpProgressFill.setScaleX(0.02f);
        track.addView(wpProgressFill, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(5)));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(5));
        tlp.topMargin = dp(6);
        progBox.addView(track, tlp);

        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pblp.bottomMargin = dp(10);
        progBox.setVisibility(View.GONE);
        wpProgressWrap = progBox;
        col.addView(progBox, pblp);

        // Scrollable card grid
        wpScroll = new ScrollView(this);
        wpScroll.setVerticalScrollBarEnabled(false);
        wpScroll.setFocusable(false);
        wpGridCol = new LinearLayout(this);
        wpGridCol.setOrientation(LinearLayout.VERTICAL);
        wpScroll.addView(wpGridCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(wpScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Footer hints
        wpFooterView = new TextView(this);
        wpFooterView.setTextColor(COL_MUTED);
        wpFooterView.setTypeface(Typeface.DEFAULT_BOLD);
        wpFooterView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 11.5f);
        wpFooterView.setGravity(Gravity.CENTER);
        wpFooterView.setPadding(0, dp(8), 0, 0);
        col.addView(wpFooterView);

        return overlay;
    }

    private void openWallpaperPicker() {
        stopHoldScroll();
        wpOpen = true;
        wpFocusIndex = 0;
        wpDownloading = false;
        wpCancelFlag = new AtomicBoolean(false);
        wpProgressWrap.setVisibility(View.GONE);
        updateWallpaperStatusLine();
        updateWallpaperCatChips();
        if (wpFooterView != null) {
            wpFooterView.setText(isPlayStationPad
                ? "D-Pad: Browse   " + BULLET + "   Cross: Download & Apply   " + BULLET
                    + "   L1 / R1: Category   " + BULLET + "   Circle: Close"
                : "D-Pad: Browse   " + BULLET + "   A: Download & Apply   " + BULLET
                    + "   LB / RB: Category   " + BULLET + "   B: Close");
        }
        playSfx(sfxMenuOpenId, 0.52f, 1.0f);
        wpOverlay.setAlpha(0f);
        wpOverlay.setVisibility(View.VISIBLE);
        wpOverlay.animate().alpha(1f).setDuration(180).start();
        fetchWallpaperCategory(wpCatIndex);
    }

    private void closeWallpaperPicker() {
        if (wpDownloading) {
            wpCancelFlag.set(true);
            wpDownloading = false;
        }
        if (wpOpen) {
            playSfx(sfxMenuBackId, 0.48f, 1.0f);
        }
        wpOpen = false;
        wpFetchGen++;
        if (wpProgressWrap != null) wpProgressWrap.setVisibility(View.GONE);
        if (wpOverlay != null) wpOverlay.setVisibility(View.GONE);
        if (wpThumbCache != null) wpThumbCache.evictAll();
    }

    private void updateWallpaperStatusLine() {
        if (wpStatusView == null) return;
        boolean hasVid = "video".equals(DeXAutoService.getWallpaperType(this))
            && LiveWallpaperFeed.hasCachedWallpaper(this);
        if (hasVid) {
            File f = LiveWallpaperFeed.getActiveWallpaperFile(this);
            String mb = String.format(Locale.US, "%.1f MB", f.length() / (1024f * 1024f));
            wpStatusView.setText("Active Offline Video: " + DeXAutoService.getWallpaperTitle(this)
                + "  (" + mb + " " + BULLET + " 1 file max cached)");
        } else {
            wpStatusView.setText("Active: PS3 XMB Wave Noir (Built-in GPU Shader " + BULLET + " 1 video max cached when picked)");
        }
    }

    private void updateWallpaperCatChips() {
        for (int i = 0; i < wpCatChips.size(); i++) {
            boolean sel = (i == wpCatIndex);
            TextView c = wpCatChips.get(i);
            c.setTextColor(sel ? COL_TEXT : COL_MUTED);
            c.setBackground(sel
                ? roundBg(COL_STEAM_BLUE, 4, 0, 0)
                : roundBg(Color.parseColor("#FF1A2330"), 4, COL_STEAM_HAIRLINE, 1));
        }
    }

    private void fetchWallpaperCategory(final int catIdx) {
        final int gen = ++wpFetchGen;
        wpItems.clear();
        wpItems.add(LiveWallpaperFeed.WallpaperItem.builtInXmb());
        renderWallpaperGrid("Loading " + LiveWallpaperFeed.CATEGORIES[catIdx] + " live wallpapers...");

        final String slug = LiveWallpaperFeed.CATEGORY_SLUGS[catIdx];
        pool.execute(() -> {
            final List<LiveWallpaperFeed.WallpaperItem> fetched = LiveWallpaperFeed.fetchCategory(slug);
            ui.post(() -> {
                if (!wpOpen || gen != wpFetchGen) return;
                wpItems.clear();
                wpItems.add(LiveWallpaperFeed.WallpaperItem.builtInXmb());
                wpItems.addAll(fetched);
                if (wpFocusIndex >= wpItems.size()) wpFocusIndex = 0;
                String note = fetched.isEmpty()
                    ? "Could not load online feed — Built-in XMB Wave is available offline."
                    : null;
                renderWallpaperGrid(note);
            });
        });
    }

    private void renderWallpaperGrid(String noticeText) {
        wpGridCol.removeAllViews();
        wpCardViews.clear();

        if (noticeText != null && wpItems.size() <= 1) {
            TextView note = new TextView(this);
            note.setText(noticeText);
            note.setTextColor(COL_MUTED);
            note.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 11 : 13);
            note.setPadding(dp(4), dp(4), dp(4), dp(10));
            wpGridCol.addView(note);
        }

        String activeType = DeXAutoService.getWallpaperType(this);
        String activeId = DeXAutoService.getWallpaperId(this);
        boolean activeVidExists = LiveWallpaperFeed.hasCachedWallpaper(this);

        LinearLayout row = null;
        int gapDp = isCompact ? 10 : 14;
        int thumbHDp = isCompact ? 92 : 146;

        for (int i = 0; i < wpItems.size(); i++) {
            if (i % wpCols == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = dp(gapDp);
                wpGridCol.addView(row, rlp);
            }
            final int idx = i;
            final LiveWallpaperFeed.WallpaperItem item = wpItems.get(i);
            boolean isActive = item.isBuiltIn
                ? (!"video".equals(activeType) || !activeVidExists)
                : ("video".equals(activeType) && activeVidExists && item.id.equals(activeId));

            FrameLayout card = new FrameLayout(this);
            card.setClipToOutline(true);
            card.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(8));
                }
            });
            card.setBackground(roundBg(Color.parseColor("#FF141B24"), 8, 0, 0));

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (item.isBuiltIn) {
                iv.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[] { Color.parseColor("#FF050608"), Color.parseColor("#FF1C2026"), Color.parseColor("#FF08090C") }
                ));
            }
            card.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(thumbHDp)));

            if (item.isBuiltIn) {
                TextView builtLbl = new TextView(this);
                builtLbl.setText("BUILT-IN SHADER\nPS3 XMB NOIR");
                builtLbl.setTextColor(Color.parseColor("#E2E8F0"));
                builtLbl.setTypeface(Typeface.DEFAULT_BOLD);
                builtLbl.setGravity(Gravity.CENTER);
                builtLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12.5f);
                builtLbl.setLetterSpacing(0.10f);
                card.addView(builtLbl, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(thumbHDp)));
            } else {
                loadWallpaperThumbAsync(item.thumbUrl, iv);
            }

            View shade = new View(this);
            shade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { Color.TRANSPARENT, Color.parseColor("#E606090D") }
            ));
            FrameLayout.LayoutParams shLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
            shLp.gravity = Gravity.BOTTOM;
            card.addView(shade, shLp);

            TextView nameTv = new TextView(this);
            nameTv.setText(item.title);
            nameTv.setTextColor(COL_TEXT);
            nameTv.setTypeface(Typeface.DEFAULT_BOLD);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12);
            nameTv.setSingleLine(true);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            nameTv.setPadding(dp(10), 0, dp(10), dp(8));
            FrameLayout.LayoutParams nLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nLp.gravity = Gravity.BOTTOM;
            card.addView(nameTv, nLp);

            if (isActive) {
                TextView badge = new TextView(this);
                badge.setText("ACTIVE");
                badge.setTextColor(COL_TEXT);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
                badge.setLetterSpacing(0.10f);
                badge.setPadding(dp(7), dp(3), dp(7), dp(3));
                badge.setBackground(roundBg(COL_GREEN, 4, 0, 0));
                FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                bLp.gravity = Gravity.TOP | Gravity.END;
                bLp.topMargin = dp(8);
                bLp.rightMargin = dp(8);
                card.addView(badge, bLp);
            }

            View border = new View(this);
            border.setTag("wp_border");
            card.addView(border, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(thumbHDp)));

            card.setOnClickListener(v -> {
                wpFocusIndex = idx;
                updateWallpaperFocus();
                selectWallpaperItem(item);
            });

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(thumbHDp), 1f);
            if (i % wpCols != wpCols - 1) clp.rightMargin = dp(gapDp);
            row.addView(card, clp);
            wpCardViews.add(card);
        }

        int rem = wpItems.size() % wpCols;
        if (row != null && rem != 0) {
            for (int k = rem; k < wpCols; k++) {
                LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, dp(1), 1f);
                if (k != wpCols - 1) spLp.rightMargin = dp(gapDp);
                row.addView(new View(this), spLp);
            }
        }
        updateWallpaperFocus();
    }

    private void loadWallpaperThumbAsync(final String url, final ImageView iv) {
        if (url == null || url.isEmpty()) return;
        Bitmap cached = wpThumbCache.get(url);
        if (cached != null) {
            iv.setImageBitmap(cached);
            return;
        }
        iv.setTag(url);
        pool.execute(() -> {
            byte[] data = LiveWallpaperFeed.fetchBytes(url, 800_000);
            if (data == null || data.length == 0) return;
            Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (bmp != null) {
                wpThumbCache.put(url, bmp);
                ui.post(() -> {
                    if (wpOpen && url.equals(iv.getTag())) {
                        iv.setImageBitmap(bmp);
                    }
                });
            }
        });
    }

    private void updateWallpaperFocus() {
        if (wpCardViews.isEmpty()) return;
        wpFocusIndex = Math.max(0, Math.min(wpFocusIndex, wpCardViews.size() - 1));
        for (int i = 0; i < wpCardViews.size(); i++) {
            FrameLayout c = wpCardViews.get(i);
            View border = c.findViewWithTag("wp_border");
            boolean sel = (i == wpFocusIndex);
            c.setAlpha(sel ? 1.0f : 0.78f);
            c.setElevation(sel ? dp(10) : dp(1));
            if (border != null) {
                border.setBackground(sel
                    ? roundBg(Color.TRANSPARENT, 8, COL_TEXT, isCompact ? 2 : 3)
                    : roundBg(Color.TRANSPARENT, 8, Color.parseColor("#FF2A3544"), 1));
            }
        }
        final View target = wpCardViews.get(wpFocusIndex);
        if (wpScroll != null && target != null && target.getParent() instanceof View) {
            final View row = (View) target.getParent();
            wpScroll.post(() -> {
                int targetY = row.getTop() - Math.max(0, (wpScroll.getHeight() - row.getHeight()) / 3);
                wpScroll.smoothScrollTo(0, Math.max(0, targetY));
            });
        }
    }

    private void stepWallpaperFocus(int delta) {
        long now = SystemClock.uptimeMillis();
        if (now - lastMenuNavMs < 110) return;
        lastMenuNavMs = now;
        int n = wpCardViews.size();
        if (n == 0) return;
        int next = Math.max(0, Math.min(n - 1, wpFocusIndex + delta));
        if (next != wpFocusIndex) {
            wpFocusIndex = next;
            playSfx(sfxScrollId, 0.44f, delta > 0 ? 0.98f : 1.03f);
            updateWallpaperFocus();
        }
    }

    private void switchWallpaperCategory(int delta) {
        long now = SystemClock.uptimeMillis();
        if (now - lastTabMs < 180) return;
        lastTabMs = now;
        int count = LiveWallpaperFeed.CATEGORIES.length;
        wpCatIndex = (wpCatIndex + delta + count) % count;
        wpFocusIndex = 0;
        playSfx(sfxTabId, 0.48f, 1.0f);
        updateWallpaperCatChips();
        fetchWallpaperCategory(wpCatIndex);
    }

    private void selectWallpaperItem(final LiveWallpaperFeed.WallpaperItem item) {
        if (item == null || wpDownloading) return;
        if (item.isBuiltIn) {
            if (videoBackdrop != null) videoBackdrop.releasePlayer();
            LiveWallpaperFeed.clearCachedWallpaper(this);
            DeXAutoService.setWallpaperType(this, "shader");
            DeXAutoService.setWallpaperId(this, "");
            DeXAutoService.setWallpaperTitle(this, "PS3 XMB Wave Noir");
            if (DeXAutoService.getBackdropMode(this) == 2) {
                DeXAutoService.setBackdropMode(this, 0);
            }
            Toast.makeText(this, "Switched to PS3 XMB Wave Noir — restarting...", Toast.LENGTH_SHORT).show();
            closeWallpaperPicker();
            restartLauncher();
            return;
        }

        if (videoBackdrop != null) videoBackdrop.releasePlayer();
        wpDownloading = true;
        final AtomicBoolean cancel = new AtomicBoolean(false);
        wpCancelFlag = cancel;
        wpProgressWrap.setVisibility(View.VISIBLE);
        wpProgressFill.setScaleX(0.02f);
        wpProgressText.setText("Downloading " + item.title + "...");

        pool.execute(() -> {
            try {
                final File saved = LiveWallpaperFeed.downloadAndCacheSingle(
                    MainActivity.this, item, cancel,
                    (done, total) -> ui.post(() -> {
                        if (!wpOpen || cancel.get()) return;
                        if (total > 0L) {
                            float frac = Math.max(0.02f, Math.min(1f, (float) done / (float) total));
                            wpProgressFill.setScaleX(frac);
                            wpProgressText.setText(String.format(Locale.US,
                                "Downloading %s...  %d%%  (%.1f / %.1f MB)",
                                item.title, Math.round(frac * 100f),
                                done / (1024f * 1024f), total / (1024f * 1024f)));
                        } else {
                            wpProgressText.setText(String.format(Locale.US,
                                "Downloading %s...  (%.1f MB)",
                                item.title, done / (1024f * 1024f)));
                        }
                    })
                );
                ui.post(() -> {
                    wpDownloading = false;
                    if (cancel.get()) return;
                    DeXAutoService.setWallpaperType(MainActivity.this, "video");
                    DeXAutoService.setWallpaperId(MainActivity.this, item.id);
                    DeXAutoService.setWallpaperTitle(MainActivity.this, item.title);
                    if (DeXAutoService.getBackdropMode(MainActivity.this) == 2) {
                        DeXAutoService.setBackdropMode(MainActivity.this, 0);
                    }
                    Toast.makeText(MainActivity.this,
                        String.format(Locale.US, "Cached %s (%.1f MB) — restarting...",
                            item.title, saved.length() / (1024f * 1024f)),
                        Toast.LENGTH_SHORT).show();
                    closeWallpaperPicker();
                    restartLauncher();
                });
            } catch (InterruptedException ignored) {
                ui.post(() -> {
                    wpDownloading = false;
                    if (wpProgressWrap != null) wpProgressWrap.setVisibility(View.GONE);
                });
            } catch (final Throwable t) {
                ui.post(() -> {
                    wpDownloading = false;
                    if (wpProgressWrap != null) wpProgressWrap.setVisibility(View.GONE);
                    Toast.makeText(MainActivity.this, "Wallpaper download failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void stepMenu(int delta) {
        long now = SystemClock.uptimeMillis();
        if (now - lastMenuNavMs < 110) return;
        lastMenuNavMs = now;
        int count = menuRows.size();
        if (count == 0) return;
        menuIndex = (menuIndex + delta + count) % count;
        playSfx(sfxScrollId, 0.45f, delta > 0 ? 0.96f : 1.03f);
        updateMenuVisuals();
    }

    private void switchTab(int delta) {
        long now = SystemClock.uptimeMillis();
        if (now - lastTabMs < 180) return;
        lastTabMs = now;
        stopHoldScroll();
        if (hasFavorites()) {
            activeTab = (activeTab + delta + 3) % 3;
        } else {
            activeTab = (activeTab == TAB_GAMES) ? TAB_ALL_APPS : TAB_GAMES;
        }
        selectedIndex = 0;
        playSfx(sfxTabId, 0.52f, 1.0f);
        updateTabVisuals();
        rebuildCarousel();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int kc = event.getKeyCode();
        int action = event.getAction();

        if (!wpOpen && !menuOpen && (kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            int dir = (kc == KeyEvent.KEYCODE_DPAD_RIGHT) ? 1 : -1;
            if (wpOpen) {
            if (action == KeyEvent.ACTION_UP) return true;
        }
        if (menuOpen) {
            if (action == KeyEvent.ACTION_UP) return true;
        }

        if (action == KeyEvent.ACTION_DOWN) {
                if (event.getRepeatCount() == 0) {
                    startHoldScroll(dir);
                }
                return true;
            } else if (action == KeyEvent.ACTION_UP) {
                stopHoldScroll();
                return true;
            }
        }

        if (wpOpen) {
            if (action == KeyEvent.ACTION_UP) return true;
        }
        if (menuOpen) {
            if (action == KeyEvent.ACTION_UP) return true;
        }

        if (action == KeyEvent.ACTION_DOWN) {
            if (wpOpen) {
                if (kc == KeyEvent.KEYCODE_DPAD_LEFT) { stepWallpaperFocus(-1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_RIGHT) { stepWallpaperFocus(1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_UP) { stepWallpaperFocus(-wpCols); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN) { stepWallpaperFocus(wpCols); return true; }
                if (kc == KeyEvent.KEYCODE_BUTTON_L1) {
                    if (event.getRepeatCount() == 0) switchWallpaperCategory(-1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_R1) {
                    if (event.getRepeatCount() == 0) switchWallpaperCategory(1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER) {
                    if (event.getRepeatCount() == 0 && wpFocusIndex >= 0 && wpFocusIndex < wpItems.size()) {
                        selectWallpaperItem(wpItems.get(wpFocusIndex));
                    }
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK
                    || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) closeWallpaperPicker();
                    return true;
                }
                return true;
            }
            if (menuOpen) {
                if (kc == KeyEvent.KEYCODE_DPAD_UP) { stepMenu(-1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN) { stepMenu(1); return true; }
                if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER) {
                    if (event.getRepeatCount() == 0) executeMenuItem(menuIndex);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK
                    || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) navigateMenuBack();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_Y || kc == KeyEvent.KEYCODE_MENU) {
                    if (event.getRepeatCount() == 0) closeQuickMenu();
                    return true;
                }
                return true;
            }

            if (kc == KeyEvent.KEYCODE_BUTTON_L1) {
                if (event.getRepeatCount() == 0) switchTab(-1);
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_R1) {
                if (event.getRepeatCount() == 0) switchTab(1);
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER) {
                if (event.getRepeatCount() == 0) launchSelected();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_X) {
                if (event.getRepeatCount() == 0 && hasExternalDisplayConnected()) toggleAudioOutput();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_SELECT) {
                if (event.getRepeatCount() == 0) toggleFavoriteSelected();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_Y || kc == KeyEvent.KEYCODE_MENU || kc == KeyEvent.KEYCODE_BUTTON_START) {
                if (event.getRepeatCount() == 0) toggleQuickMenu();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK) {
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if ((event.getSource() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            && event.getAction() == MotionEvent.ACTION_MOVE) {
            float hx = event.getAxisValue(MotionEvent.AXIS_HAT_X);
            float hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y);
            float lx = event.getAxisValue(MotionEvent.AXIS_X);
            float ly = event.getAxisValue(MotionEvent.AXIS_Y);

            if (wpOpen) {
                if (hx < -0.50f || lx < -0.50f) { stepWallpaperFocus(-1); return true; }
                if (hx > 0.50f || lx > 0.50f) { stepWallpaperFocus(1); return true; }
                if (hy < -0.50f || ly < -0.50f) { stepWallpaperFocus(-wpCols); return true; }
                if (hy > 0.50f || ly > 0.50f) { stepWallpaperFocus(wpCols); return true; }
                return true;
            }
            if (menuOpen) {
                if (hy < -0.50f || ly < -0.50f) { stepMenu(-1); return true; }
                if (hy > 0.50f || ly > 0.50f) { stepMenu(1); return true; }
                return true;
            }

            int newDir = 0;
            if (hx < -0.50f || lx < -0.50f) newDir = -1;
            else if (hx > 0.50f || lx > 0.50f) newDir = 1;

            if (newDir != stickHoldDir) {
                stickHoldDir = newDir;
                if (newDir != 0) startHoldScroll(newDir);
                else stopHoldScroll();
            }
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }
}
