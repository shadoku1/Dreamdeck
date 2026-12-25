package com.bubline.dexhub;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.content.ComponentCallbacks2;
import android.content.ComponentName;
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
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.hardware.BatteryState;
import android.hardware.display.DisplayManager;
import android.hardware.input.InputManager;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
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
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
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
import android.widget.VideoView;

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
import java.io.InputStream;
import java.util.LinkedHashSet;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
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
        final String romPath;
        final String emulatorPkg;
        ArtworkScraper.MediaPaths media;

        AppEntry(String pkg, String title, String tag, int tagColor, int curatedOrder,
                 boolean isGame, ArtworkScraper.MediaPaths media) {
            this(pkg, title, tag, tagColor, curatedOrder, isGame, null, null, media);
        }

        AppEntry(String pkg, String title, String tag, int tagColor, int curatedOrder,
                 boolean isGame, String romPath, String emulatorPkg, ArtworkScraper.MediaPaths media) {
            this.pkg = pkg;
            this.title = title;
            this.tag = tag;
            this.tagColor = tagColor;
            this.curatedOrder = curatedOrder;
            this.isGame = isGame;
            this.romPath = romPath;
            this.emulatorPkg = emulatorPkg;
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
        if (low.equals("dev.nxnative.android.peanuts") || low.equals("dev.nxnative.android")
            || low.equals("org.dolphinemu.dolphinemu")) {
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
    private LinearLayout mainCol;
    private LiveBackdropView liveBackdrop;
    private VideoWallpaperView videoBackdrop;
    private FrameLayout bgStage;
    private ImageView bgViewA;
    private ImageView bgViewB;
    private FrameLayout shellStage;
    private boolean shellBlurred = false;
    private ValueAnimator accentColorAnim;
    private FrameLayout tabsWrap;
    private View tabIndicator;
    private ValueAnimator tabIndAnim;
    private FrameLayout menuListWrap;
    private View menuFocusPill;
    private LinearLayout detailCard;
    private ImageView detailHeroBannerIv;
    private FrameLayout detailOptionsWrap;
    private View detailFocusPill;
    private LinearLayout searchCard;
    private LinearLayout statsCard;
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
    private TextView guestBadge;
    private int connectedPadDeviceId = -1;
    private int connectedPadBatteryPct = -1;
    private boolean connectedPadCharging = false;
    private TextView audioPill;
    private TextView tempPill;
    private View tempPillSpacer;
    private TextView batPill;
    private TextView clockView;
    private TextView shelfHeaderView;
    private TextView filterPill;
    private TextView sortPill;
    private TextView layoutPill;
    private TextView searchPill;
    private LinearLayout contentCol;
    private View carouselTopSpacer;
    private View carouselBotSpacer;
    private LinearLayout heroRow;
    private FrameLayout carouselWrap;
    private LinearLayout verticalStage;
    private ScrollView verticalScroll;
    private LinearLayout verticalCol;
    private LinearLayout verticalHeroSlot;
    private int verticalItemStride = 0;
    private ValueAnimator kenBurnsAnim;
    private TextView shelfCountView;
    private LinearLayout heroLeft;
    private TextView heroTagView;
    private FrameLayout heroTitleSlot;
    private ImageView heroLogoView;
    private TextView heroTitleView;
    private TextView heroSubView;
    private TextView playBtnView;

    // v5.0 / v6.0 state
    private static final int REQ_IMPORT_WP = 9001;
    private static final int REQ_PICK_ROM_FOLDER = 9002;
    private static final int REQ_IMPORT_ART = 9003;
    private static final String EXTRA_SKIP_BOOT = "skip_boot_anim";

    // v6.0 Hover Preview Trailer, Per-Game Override Restore, Hold-Select, Game Details & Manual Artwork Picker
    private VideoWallpaperView previewVideoView;
    private Runnable pendingPreviewRunnable;
    private String activePreviewPath = null;
    private boolean restoreAudioOnResume = false;
    private int savedGlobalAudio = 0;
    private boolean restoreGlyphOnResume = false;
    private int savedGlobalGlyph = 0;
    private boolean restoreBrightnessOnResume = false;
    private int savedGlobalBrightness = -1;
    private boolean selectDown = false;
    private boolean selectHoldFired = false;
    private final Runnable selectHoldRunnable = this::handleSelectHold;

    private void handleSelectHold() {
        if (selectDown && !selectHoldFired && !menuOpen && !wpOpen && !detailOpen && !artOpen) {
            selectHoldFired = true;
            openGameDetails(getSelectedEntry());
        }
    }

    private FrameLayout detailOverlay;
    private boolean detailOpen = false;
    private AppEntry detailEntry = null;
    private ImageView detailCoverIv;
    private HorizontalScrollView detailShotsScroll;
    private LinearLayout detailShotsRow;
    private LinearLayout detailRaBox;
    private TextView detailRaTitleTv;
    private TextView detailRaStatsTv;
    private View detailRaBarFill;
    private View detailRaBarEmpty;
    private TextView detailRaNextTv;
    private TextView detailRaSetupBtn;
    private LinearLayout detailSrcBox;
    private TextView detailTitleTv;
    private TextView detailMetaTv;
    private TextView detailPlaytimeTv;
    private TextView detailDescTv;
    private TextView detailFavBtn;
    private TextView detailPlayBtn;
    private TextView detailArtBtn;
    private TextView detailScrapeBtn;
    private TextView detailUpdateBtn;
    private TextView detailSgdbStatusTv;
    private TextView detailSgdbBtn;
    private TextView detailSsStatusTv;
    private TextView detailSsBtn;
    private ScrollView detailScroll;
    private TextView detailOptionsHdr;
    private LinearLayout detailOptionsCol;
    private TextView detailFooterTv;
    private final List<MenuEntry> detailOptions = new ArrayList<>();
    private final List<LinearLayout> detailOptionRows = new ArrayList<>();
    private final List<TextView> detailOptionLabels = new ArrayList<>();
    private final List<TextView> detailOptionBadges = new ArrayList<>();
    private int detailFocusIdx = -1;
    private boolean detailLaunchSubmenu = false;
    private long lastDetailNavMs = 0L;
    private boolean detailScraping = false;
    private String detailScrapingPkg = null;
    private boolean detailScrapingTrailer = false;
    private String detailScrapingTrailerPkg = null;
    private final Set<String> attemptedOpenDescPkgs = new HashSet<>();
    private int peanutsGameCount = 0;

    private FrameLayout artOverlay;
    private boolean artOpen = false;
    private AppEntry artEntry = null;
    private String artSlot = "grid_portrait";
    private int artSlotIdx = 0;
    private int artFetchGen = 0;
    private String pendingArtPkg = null;
    private String pendingArtSlot = null;
    private String artCustomQuery = null;
    private FrameLayout mediaOverlay;
    private boolean mediaOpen = false;
    private ImageView mediaIv;
    private VideoView mediaVideo;
    private TextView mediaTitleTv;
    private TextView mediaCounterTv;
    private final List<String> mediaItems = new ArrayList<>();
    private final List<Boolean> mediaIsVideo = new ArrayList<>();
    private int mediaIndex = 0;

    private FrameLayout searchOverlay;
    private boolean searchOpen = false;
    private EditText searchInputEt;
    private LinearLayout searchAlphaRow;
    private ScrollView searchScroll;
    private LinearLayout searchResultsCol;
    private String searchLetterFilter = "";
    private final List<AppEntry> searchResults = new ArrayList<>();
    private final List<LinearLayout> searchResultRows = new ArrayList<>();
    private int searchFocusIdx = 0;

    private FrameLayout statsOverlay;
    private boolean statsOpen = false;
    private LinearLayout statsBodyCol;

    private final List<ExternalUpdateChecker.Status> pendingBatchUpdates = new ArrayList<>();
    private boolean batchPromptPending = false;

    private TextView artTitleTv;
    private TextView artStatusTv;
    private ScrollView artScroll;
    private LinearLayout artGridCol;
    private TextView[] artSlotChips;
    private final List<ArtworkScraper.ArtCandidate> artCandidates = new ArrayList<>();
    private static final String[] SORT_LABELS = { "RECENT", "MOST PLAYED", "A-Z" };
    private static final long UPDATE_CHECK_INTERVAL_MS = 24L * 3_600_000L;
    private int currentAccentColor = COL_STEAM_BLUE;
    private String lastHeroLogoKey = null;
    private String availableUpdateTag = null;
    private long lastSliderStepMs = 0L;
    private boolean l2Held = false;
    private boolean r2Held = false;
    private final Map<String, Integer> accentCache = new ConcurrentHashMap<>();
    private final List<String> availablePlatformTags = new ArrayList<>();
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
    private boolean wpReturnToMenu = false;
    private int wpReturnScreen = MENU_DISPLAY;
    private int wpReturnIndex = 0;
    private int wpReturnRootIndex = 0;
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

    // UI sound effects & boot intro
    private SoundPool soundPool;
    private int sfxScrollId;
    private int sfxLaunchId;
    private int sfxTabId;
    private int sfxMenuOpenId;
    private int sfxMenuBackId;
    private BootSplashView activeBootSplash = null;
    private MediaPlayer bootSoundPlayer = null;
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
        applySavedBrightness();
        updateControllerGlyphs();
        hideSystemBars();

        if (savedInstanceState == null && !startupSplashShown) {
            startupSplashShown = true;
            boolean skipBoot = getIntent() != null && getIntent().getBooleanExtra(EXTRA_SKIP_BOOT, false);
            if (skipBoot) {
                getIntent().removeExtra(EXTRA_SKIP_BOOT);
            } else if (DeXAutoService.isBootAnimEnabled(this)) {
                showStartupSplash();
            }
        }

        ArtworkScraper.init(this);
        scanLibraryAsync();
        ui.postDelayed(this::maybeCheckUpdatesQuietly, 4000L);
        ui.postDelayed(() -> ExternalUpdateChecker.checkAllInstalledAsync(
            this, false, (chk, upd) -> refreshCurrentHeroMeta()), 2200L);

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
            stopPreviewVideo();
            int prevTab = activeTab;
            int prevSel = selectedIndex;

            boolean wasMenu = menuOpen;
            int prevMenuScreen = menuScreen;
            int prevMenuIndex = menuIndex;
            int prevMenuRootIndex = menuRootIndex;
            boolean wasDetail = detailOpen;
            AppEntry prevDetailEntry = detailEntry;
            int prevDetailFocus = detailFocusIdx;
            boolean prevDetailLaunch = detailLaunchSubmenu;
            boolean wasWp = wpOpen;
            int prevWpCat = wpCatIndex;
            int prevWpFocus = wpFocusIndex;
            boolean prevWpRet = wpReturnToMenu;
            int prevWpRetScreen = wpReturnScreen;
            int prevWpRetIndex = wpReturnIndex;
            int prevWpRetRootIndex = wpReturnRootIndex;
        boolean wasArt = artOpen;
        AppEntry prevArtEntry = artEntry;
        int prevArtSlot = artSlotIdx;
        boolean wasMedia = mediaOpen;
        int prevMediaIdx = mediaIndex;
        List<String> prevMediaItems = new ArrayList<>(mediaItems);
        List<Boolean> prevMediaIsVid = new ArrayList<>(mediaIsVideo);
        boolean wasSearch = searchOpen;
        String prevSearchQ = (searchInputEt != null) ? searchInputEt.getText().toString() : "";
        boolean wasStats = statsOpen;

        menuOpen = false;
        detailOpen = false;
        detailLaunchSubmenu = false;
        wpOpen = false;
        artOpen = false;
        mediaOpen = false;
        searchOpen = false;
        statsOpen = false;
        if (mediaVideo != null) {
            try { mediaVideo.stopPlayback(); } catch (Throwable ignored) {}
        }

            buildUi();
            updateControllerGlyphs();
            hideSystemBars();
            activeTab = prevTab;
            selectedIndex = prevSel;
            updateTabVisuals();
            rebuildCarousel();
            updateTelemetry();
            applyBackdropMode();

            if (wasMenu) {
                menuOpen = true;
                menuScreen = prevMenuScreen;
                menuIndex = prevMenuIndex;
                menuRootIndex = prevMenuRootIndex;
                renderMenuScreen();
                menuOverlay.setAlpha(1f);
                menuCard.setTranslationX(0f);
                menuOverlay.setVisibility(View.VISIBLE);
            } else if (wasDetail && prevDetailEntry != null) {
                openGameDetails(prevDetailEntry);
                if (prevDetailLaunch) {
                    detailLaunchSubmenu = true;
                    renderDetailOptions();
                }
                detailFocusIdx = Math.max(-1, Math.min(prevDetailFocus, detailOptions.size() - 1));
                updateDetailOptionFocus(true);
                detailOverlay.animate().cancel();
                detailOverlay.setAlpha(1f);
            } else if (wasWp) {
                wpOpen = true;
                wpReturnToMenu = prevWpRet;
                wpReturnScreen = prevWpRetScreen;
                wpReturnIndex = prevWpRetIndex;
                wpReturnRootIndex = prevWpRetRootIndex;
                wpCatIndex = prevWpCat;
                wpFocusIndex = prevWpFocus;
                updateWallpaperStatusLine();
                updateWallpaperCatChips();
                if (wpFooterView != null) {
                    wpFooterView.setText(isPlayStationPad
                        ? "D-Pad: Browse   " + BULLET + "   Cross: Download & Apply   " + BULLET
                            + "   L1 / R1: Category   " + BULLET + "   Circle: Back"
                        : "D-Pad: Browse   " + BULLET + "   A: Download & Apply   " + BULLET
                            + "   LB / RB: Category   " + BULLET + "   B: Back");
                }
                wpOverlay.setAlpha(1f);
                wpOverlay.setVisibility(View.VISIBLE);
                if (wpItems.isEmpty()) fetchWallpaperCategory(wpCatIndex);
                else renderWallpaperGrid(null);
            } else if (wasArt && prevArtEntry != null) {
                openArtPicker(prevArtEntry, prevArtSlot);
                artOverlay.animate().cancel();
                artOverlay.setAlpha(1f);
            } else if (wasMedia && !prevMediaItems.isEmpty()) {
                mediaItems.clear();
                mediaItems.addAll(prevMediaItems);
                mediaIsVideo.clear();
                mediaIsVideo.addAll(prevMediaIsVid);
                openMediaViewer(prevMediaIdx, (detailEntry != null ? detailEntry.title : "Media"));
            } else if (wasSearch) {
                openSearchOverlay();
                if (searchInputEt != null) searchInputEt.setText(prevSearchQ);
            } else if (wasStats) {
                openStatsOverlay();
            }
            shellBlurred = false;
            syncOverlayBackdropBlur();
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
        restorePerGameOverrides();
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
        if (shellStage != null) {
            shellStage.animate().cancel();
            shellStage.setScaleX(1f);
            shellStage.setScaleY(1f);
            shellStage.setAlpha(1f);
        }
        shellBlurred = false;
        syncOverlayBackdropBlur();
        startPulseAnimator();
        ExternalUpdateChecker.checkAllInstalledAsync(this, false, (c, u) -> {
            refreshCurrentHeroMeta();
            if (detailOpen && detailEntry != null) openGameDetails(detailEntry);
        });
        if (!pendingBatchUpdates.isEmpty() && !batchPromptPending) {
            batchPromptPending = true;
            ui.postDelayed(() -> {
                batchPromptPending = false;
                if (!pendingBatchUpdates.isEmpty()) promptNextBatchUpdate();
            }, 650L);
        }
        startKenBurnsIfActive();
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
        stopPreviewVideo();
        stopPulseAnimator();
        stopKenBurns();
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
        stopPreviewVideo();
        releaseBootIntro();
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
        stopPreviewVideo();
        releaseBootIntro();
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
                        connectedPadDeviceId = -1;
                        connectedPadBatteryPct = -1;
                        connectedPadCharging = false;
                    } else {
                        foundPs = true;
                        foundName = low.contains("dualshock") ? "DualShock" : "DualSense";
                        connectedPadDeviceId = dev.getId();
                        readGamepadBattery(dev);
                    }
                    break;
                }
                if (foundName == null) {
                    if (low.contains("abxylute") || low.contains("s9")) {
                        foundName = "Abxylute S9";
                        connectedPadDeviceId = -1;
                        connectedPadBatteryPct = -1;
                        connectedPadCharging = false;
                    } else if (low.contains("xbox")) {
                        foundName = "Xbox Gamepad";
                        connectedPadDeviceId = dev.getId();
                        readGamepadBattery(dev);
                    } else {
                        String trimmed = raw.trim();
                        foundName = trimmed.length() > 14 ? trimmed.substring(0, 14) : trimmed;
                        connectedPadDeviceId = dev.getId();
                        readGamepadBattery(dev);
                    }
                }
            }
        } catch (Throwable ignored) {}

        int glyphMode = DeXAutoService.getGlyphMode(this);
        if (glyphMode == 1) {
            foundPs = false;
            if ("DualSense".equals(foundName) && usbDs) {
                foundName = "Abxylute S9";
                connectedPadDeviceId = -1;
                connectedPadBatteryPct = -1;
                connectedPadCharging = false;
            }
        } else if (glyphMode == 2) {
            foundPs = true;
        }
        isPlayStationPad = foundPs;
        connectedPadName = foundName;
        if (foundName == null) {
            connectedPadDeviceId = -1;
            connectedPadBatteryPct = -1;
            connectedPadCharging = false;
        }
    }

    private void readGamepadBattery(InputDevice dev) {
        connectedPadBatteryPct = -1;
        connectedPadCharging = false;
        if (dev == null) return;
        try {
            BatteryState bs = dev.getBatteryState();
            if (bs != null && bs.isPresent() && bs.getCapacity() > 0f) {
                connectedPadBatteryPct = Math.max(1, Math.min(100, Math.round(bs.getCapacity() * 100f)));
                connectedPadCharging = (bs.getStatus() == BatteryState.STATUS_CHARGING);
            }
        } catch (Throwable ignored) {}
    }

    private String formatPadPillLabel(String name) {
        if (name == null) return "TOUCH MODE";
        if (connectedPadBatteryPct > 0) {
            return "GAMEPAD: " + name + " (" + (connectedPadCharging ? BOLT : "") + connectedPadBatteryPct + "%)";
        }
        return "GAMEPAD: " + name;
    }

    private void updateControllerGlyphs() {
        if (padPill != null) {
            if (connectedPadName != null && !isNarrow) {
                padPill.setText(formatPadPillLabel(connectedPadName));
                padPill.setVisibility(View.VISIBLE);
            } else {
                padPill.setVisibility(View.GONE);
            }
        }
        if (drawerPadView != null) {
            drawerPadView.setText(connectedPadName != null ? formatPadPillLabel(connectedPadName) : "TOUCH MODE");
        }
        if (guestBadge != null) {
            guestBadge.setVisibility(GuestModeManager.isActive(this) ? View.VISIBLE : View.GONE);
        }
        if (l1Badge != null) l1Badge.setText(isPlayStationPad ? "L1" : "LB");
        if (r1Badge != null) r1Badge.setText(isPlayStationPad ? "R1" : "RB");

        if (footerMenuChip != null) {
            String base = isPlayStationPad ? "[Triangle]  MENU" : "[Y]  MENU";
            if (availableUpdateTag != null && !availableUpdateTag.isEmpty()) {
                footerMenuChip.setText(base + "  " + BULLET + "  UPDATE");
                footerMenuChip.setBackground(roundBg(Color.parseColor("#FF1C2D42"), 4, COL_STEAM_BLUE, 1));
            } else {
                footerMenuChip.setText(base);
                footerMenuChip.setBackground(roundBg(Color.parseColor("#FF1E2733"), 4, Color.parseColor("#FF334155"), 1));
            }
        }
        if (footerHintsView != null) {
            String xHint = hasExternalDisplayConnected()
                ? (isPlayStationPad ? "Square: Audio" : "X: Audio")
                : (isPlayStationPad ? "Square: Game Settings" : "X: Game Settings");
            if (isNarrow) {
                footerHintsView.setText(isPlayStationPad
                    ? "Cross: Play   " + BULLET + "   " + xHint + "   " + BULLET + "   Triangle: Menu"
                    : "A: Play   " + BULLET + "   " + xHint + "   " + BULLET + "   Y: Menu");
            } else if (isCompact) {
                footerHintsView.setText(isPlayStationPad
                    ? "D-Pad: Browse  " + BULLET + "  Cross: Play  " + BULLET + "  " + xHint + "  " + BULLET + "  Select: Fav  " + BULLET + "  Triangle: Menu"
                    : "D-Pad: Browse  " + BULLET + "  A: Play  " + BULLET + "  " + xHint + "  " + BULLET + "  Select: Fav  " + BULLET + "  Y: Menu");
            } else {
                footerHintsView.setText(isPlayStationPad
                    ? "D-Pad / Stick: Browse   " + BULLET + "   Cross: Play   " + BULLET
                        + "   " + xHint + "   " + BULLET + "   L2/R2: Jump   " + BULLET
                        + "   L1 / R1: Tabs   " + BULLET + "   Triangle: Menu"
                    : "D-Pad / Stick: Browse   " + BULLET + "   A: Play   " + BULLET
                        + "   " + xHint + "   " + BULLET + "   LT/RT: Jump   " + BULLET
                        + "   LB / RB: Tabs   " + BULLET + "   Y: Menu");
            }
        }
        if (drawerFooterView != null) {
            drawerFooterView.setText(isPlayStationPad
                ? "Up/Down: Select  " + BULLET + "  Left/Right: Adjust  " + BULLET + "  Cross: OK  " + BULLET + "  Circle: Back"
                : "Up/Down: Select  " + BULLET + "  Left/Right: Adjust  " + BULLET + "  A: OK  " + BULLET + "  B: Back");
        }
        if (detailFooterTv != null) {
            detailFooterTv.setText(isPlayStationPad
                ? "D-Pad: Select  " + BULLET + "  Cross: Confirm  " + BULLET + "  Select: Fav  " + BULLET + "  Circle: Close"
                : "D-Pad: Select  " + BULLET + "  A: Confirm  " + BULLET + "  Select: Fav  " + BULLET + "  B: Close");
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
            int[] ids = SoundPackManager.loadIntoSoundPool(this, soundPool, DeXAutoService.getSoundPack(this));
            sfxScrollId = ids[0];
            sfxLaunchId = ids[1];
            sfxTabId = ids[2];
            sfxMenuOpenId = ids[3];
            sfxMenuBackId = ids[4];
            soundPoolReady = true;
        } catch (Throwable t) {
            android.util.Log.w("BublineDexHub", "initSounds failed: " + t);
            soundPoolReady = false;
        }
    }

    private void reloadSoundPack() {
        soundPoolReady = false;
        if (soundPool != null) {
            try { soundPool.release(); } catch (Throwable ignored) {}
            soundPool = null;
        }
        initSounds();
    }

    private void playSfx(int soundId, float volume, float rate) {
        if (soundPool == null || !soundPoolReady || soundId == 0) return;
        if (!DeXAutoService.isUiSoundsEnabled(this)) return;
        try {
            soundPool.play(soundId, volume, volume, 1, 0, rate);
        } catch (Throwable ignored) {}
    }

    private void playBootSound() {
        if (!DeXAutoService.isUiSoundsEnabled(this)) return;
        releaseBootSound();
        try {
            final MediaPlayer mp = MediaPlayer.create(this, R.raw.sfx_startup);
            if (mp == null) return;
            AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            mp.setAudioAttributes(attrs);
            mp.setVolume(0.62f, 0.62f);
            mp.setOnCompletionListener(p -> releaseBootSound());
            mp.setOnErrorListener((p, what, extra) -> {
                releaseBootSound();
                return true;
            });
            bootSoundPlayer = mp;
            mp.start();
        } catch (Throwable t) {
            releaseBootSound();
        }
    }

    private void releaseBootSound() {
        if (bootSoundPlayer != null) {
            try {
                if (bootSoundPlayer.isPlaying()) bootSoundPlayer.stop();
            } catch (Throwable ignored) {}
            try {
                bootSoundPlayer.release();
            } catch (Throwable ignored) {}
            bootSoundPlayer = null;
        }
    }

    private void resetMainReveal() {
        if (mainCol != null) {
            mainCol.setAlpha(1f);
            mainCol.setScaleX(1f);
            mainCol.setScaleY(1f);
            mainCol.setTranslationY(0f);
        }
        if (topAccentBar != null) {
            topAccentBar.setAlpha(1f);
        }
    }

    private void applyBootReveal(float t) {
        if (mainCol != null) {
            mainCol.setAlpha(t);
            float sc = 0.968f + 0.032f * t;
            mainCol.setScaleX(sc);
            mainCol.setScaleY(sc);
            mainCol.setTranslationY(dp(12) * (1f - t));
        }
        if (topAccentBar != null) {
            topAccentBar.setAlpha(t);
        }
    }

    private void releaseBootIntro() {
        releaseBootSound();
        if (activeBootSplash != null) {
            activeBootSplash.cancelSilently();
            if (rootLayout != null) rootLayout.removeView(activeBootSplash);
            activeBootSplash = null;
        }
        resetMainReveal();
    }

    private void showStartupSplash() {
        if (rootLayout == null) return;
        releaseBootIntro();

        final BootSplashView[] ref = new BootSplashView[1];
        BootSplashView splash = new BootSplashView(
            this,
            () -> {
                releaseBootSound();
                if (rootLayout != null && ref[0] != null) {
                    rootLayout.removeView(ref[0]);
                }
                if (activeBootSplash == ref[0]) {
                    activeBootSplash = null;
                }
                resetMainReveal();
            },
            this::applyBootReveal
        );
        ref[0] = splash;
        activeBootSplash = splash;
        applyBootReveal(0f);
        rootLayout.addView(splash, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        splash.start();
        startupChimePlayed = true;
        playBootSound();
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
        edge.setColor(Color.parseColor("#38FFFFFF"));
        GradientDrawable fill = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { Color.parseColor("#D80D1521"), Color.parseColor("#E8080D16") }
        );
        LayerDrawable ld = new LayerDrawable(new Drawable[] { edge, fill });
        ld.setLayerInset(1, dp(1), 0, 0, 0);
        return ld;
    }

    private Drawable makeActiveTabBg() {
        GradientDrawable fill = new GradientDrawable();
        int tintAlpha = Color.argb(34, Color.red(currentAccentColor), Color.green(currentAccentColor), Color.blue(currentAccentColor));
        fill.setColor(tintAlpha);
        fill.setCornerRadius(dp(6));
        return fill;
    }

    private void syncOverlayBackdropBlur() {
        if (shellStage == null) return;
        boolean anyOpen = menuOpen || wpOpen || detailOpen || artOpen || mediaOpen || searchOpen || statsOpen;
        boolean wantBlur = anyOpen && !(menuOpen && menuScreen == MENU_DISPLAY) && !wpOpen;
        if (wantBlur == shellBlurred) return;
        shellBlurred = wantBlur;
        shellStage.animate().cancel();
        if (wantBlur) {
            if (Build.VERSION.SDK_INT >= 31) {
                shellStage.setRenderEffect(RenderEffect.createBlurEffect(dp(14), dp(14), Shader.TileMode.CLAMP));
            }
            shellStage.animate().scaleX(0.965f).scaleY(0.965f)
                .setDuration(220L).setInterpolator(new DecelerateInterpolator(2.2f)).start();
        } else {
            if (Build.VERSION.SDK_INT >= 31) {
                shellStage.setRenderEffect(null);
            }
            shellStage.animate().scaleX(1f).scaleY(1f)
                .setDuration(200L).setInterpolator(new DecelerateInterpolator(2f)).start();
        }
    }

    private void animateFocusPill(final View pill, final View row, final boolean snap) {
        if (pill == null) return;
        if (row == null) {
            pill.setVisibility(View.GONE);
            return;
        }
        Runnable apply = () -> {
            int h = row.getHeight();
            if (h <= 0) return;
            ViewGroup.LayoutParams lp = pill.getLayoutParams();
            if (lp != null && lp.height != h) {
                lp.height = h;
                pill.setLayoutParams(lp);
            }
            pill.setVisibility(View.VISIBLE);
            float ty = row.getTop();
            pill.animate().cancel();
            if (snap || pill.getAlpha() < 0.05f) {
                pill.setTranslationY(ty);
                pill.setAlpha(1f);
            } else {
                pill.animate().translationY(ty).setDuration(170L)
                    .setInterpolator(new DecelerateInterpolator(2.4f)).start();
            }
        };
        if (row.getHeight() > 0) apply.run();
        else row.post(apply);
    }

    private void moveTabIndicator(boolean snap) {
        if (tabIndicator == null) return;
        final TextView active = (activeTab == TAB_GAMES) ? tabGamesView
            : (activeTab == TAB_FAVORITES ? tabFavView : tabAppsView);
        if (active == null || active.getVisibility() != View.VISIBLE) {
            tabIndicator.setVisibility(View.GONE);
            return;
        }
        tabIndicator.setBackground(roundBg(currentAccentColor, 2, 0, 0));
        Runnable apply = () -> {
            int w = active.getWidth();
            if (w <= 0) return;
            int targetX = active.getLeft() + dp(6);
            int targetW = Math.max(dp(16), w - dp(12));
            tabIndicator.setVisibility(View.VISIBLE);
            if (tabIndAnim != null) tabIndAnim.cancel();
            if (snap) {
                tabIndicator.setTranslationX(targetX);
                ViewGroup.LayoutParams lp = tabIndicator.getLayoutParams();
                if (lp != null && lp.width != targetW) {
                    lp.width = targetW;
                    tabIndicator.setLayoutParams(lp);
                }
            } else {
                final float startX = tabIndicator.getTranslationX();
                final int startW = Math.max(dp(16), tabIndicator.getWidth());
                tabIndAnim = ValueAnimator.ofFloat(0f, 1f);
                tabIndAnim.setDuration(210L);
                tabIndAnim.setInterpolator(new DecelerateInterpolator(2.2f));
                tabIndAnim.addUpdateListener(a -> {
                    float f = (Float) a.getAnimatedValue();
                    tabIndicator.setTranslationX(startX + (targetX - startX) * f);
                    ViewGroup.LayoutParams lp = tabIndicator.getLayoutParams();
                    int nw = Math.round(startW + (targetW - startW) * f);
                    if (lp != null && lp.width != nw) {
                        lp.width = nw;
                        tabIndicator.setLayoutParams(lp);
                    }
                });
                tabIndAnim.start();
            }
        };
        if (active.getWidth() > 0) apply.run();
        else active.post(apply);
    }

    private void attachPressFeedback(final View v) {
        if (v == null) return;
        v.setOnTouchListener((view, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                view.animate().cancel();
                view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80L)
                    .setInterpolator(new DecelerateInterpolator()).start();
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                view.animate().cancel();
                view.animate().scaleX(1f).scaleY(1f).setDuration(120L)
                    .setInterpolator(new OvershootInterpolator(1.2f)).start();
            }
            return false;
        });
    }

    private void playLaunchZoomEffect() {
        if (shellStage == null) return;
        shellStage.animate().cancel();
        shellStage.animate().scaleX(1.04f).scaleY(1.04f).alpha(0.35f)
            .setDuration(180L).setInterpolator(new DecelerateInterpolator(1.8f)).start();
    }

    private TextView makeBumperBadge(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(COL_MUTED);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9 : 10);
        tv.setPadding(dp(isCompact ? 5 : 7), dp(isCompact ? 2 : 3), dp(isCompact ? 5 : 7), dp(isCompact ? 2 : 3));
        tv.setBackground(roundBg(Color.parseColor("#8C121B28"), 6, Color.parseColor("#2AFFFFFF"), 1));
        return tv;
    }

    private void buildUi() {
        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(COL_BG_DARK);
        rootLayout.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        rootLayout.setFocusable(false);
        rootLayout.setFocusableInTouchMode(false);
        rootLayout.setDefaultFocusHighlightEnabled(false);

        // GPU-blurrable shell stage holding all content beneath modal overlays
        shellStage = new FrameLayout(this);
        shellStage.setClipChildren(false);
        shellBlurred = false;
        rootLayout.addView(shellStage, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 0: SteamOS slate gradient backdrop
        View baseGrad = new View(this);
        baseGrad.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { Color.parseColor("#0E141B"), Color.parseColor("#151D27"), Color.parseColor("#0B1016") }
        ));
        shellStage.addView(baseGrad, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 1: Cross-fading hero wallpapers inside a dedicated GPU-layered Ken Burns stage
        bgStage = new FrameLayout(this);
        shellStage.addView(bgStage, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        bgViewA = new ImageView(this);
        bgViewA.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bgViewA.setAlpha(0f);
        bgStage.addView(bgViewA, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        bgViewB = new ImageView(this);
        bgViewB.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bgViewB.setAlpha(0f);
        bgStage.addView(bgViewB, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 1.5: Seamless 60 FPS PS3 XMB Wave Noir (OpenGL ES 2.0)
        liveBackdrop = new LiveBackdropView(this);
        liveBackdrop.setThemePreset(DeXAutoService.getXmbTheme(this));
        shellStage.addView(liveBackdrop, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 1.6: Full-screen hardware-decoded looping video wallpaper (offline single-file cache)
        videoBackdrop = new VideoWallpaperView(this);
        videoBackdrop.setVisibility(View.GONE);
        videoBackdrop.setOnVideoErrorListener(() -> {
            DeXAutoService.setWallpaperType(MainActivity.this, "shader");
            Toast.makeText(MainActivity.this, "Video wallpaper error — switched to XMB Wave", Toast.LENGTH_SHORT).show();
            applyBackdropMode();
        });
        shellStage.addView(videoBackdrop, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 1.7: Muted hover preview snap trailer (fades in after 5s on focused game)
        previewVideoView = new VideoWallpaperView(this);
        previewVideoView.setVisibility(View.GONE);
        previewVideoView.setAlpha(0f);
        previewVideoView.setOnVideoErrorListener(this::stopPreviewVideo);
        shellStage.addView(previewVideoView, new FrameLayout.LayoutParams(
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
        shellStage.addView(scrimV, new FrameLayout.LayoutParams(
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
        shellStage.addView(scrimL, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Layer 2.5: Subtle dynamic atmospheric wash
        ambientGlowOrb = new View(this);
        ambientGlowOrb.setBackground(makeGlowOrb(COL_STEAM_BLUE));
        ambientGlowOrb.setAlpha(0.22f);
        FrameLayout.LayoutParams orbLp = new FrameLayout.LayoutParams(
            dp(isCompact ? 560 : 980), dp(isCompact ? 340 : 580));
        orbLp.gravity = Gravity.CENTER;
        shellStage.addView(ambientGlowOrb, orbLp);

        topAccentBar = new View(this);
        topAccentBar.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] { Color.TRANSPARENT, COL_STEAM_BLUE, Color.TRANSPARENT }
        ));
        shellStage.addView(topAccentBar, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));

        // Layer 3: Edge-to-edge Obsidian Glass shell
        mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        shellStage.addView(mainCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- FLOATING TRANSLUCENT TOP HEADER ---
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(isCompact ? 16 : 36), 0, dp(isCompact ? 16 : 36), 0);
        topBar.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { Color.parseColor("#CC070B12"), Color.parseColor("#66070B12"), Color.parseColor("#00070B12") }
        ));
        mainCol.addView(topBar, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(topBarHDp)));

        brandView = new TextView(this);
        brandView.setText("DreamDeck");
        brandView.setTextColor(COL_TEXT);
        brandView.setTypeface(Typeface.DEFAULT_BOLD);
        brandView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 12.5f);
        brandView.setLetterSpacing(isNarrow ? 0.10f : 0.14f);
        brandView.setPadding(dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6), dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6));
        brandView.setBackground(roundBg(COL_STEAM_BLUE, 6, Color.parseColor("#44FFFFFF"), 1));
        topBar.addView(brandView);

        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(isCompact ? 8 : 16), 1));
        l1Badge = makeBumperBadge("LB");
        if (isNarrow) l1Badge.setVisibility(View.GONE);
        topBar.addView(l1Badge);
        if (!isNarrow) topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));

        tabsWrap = new FrameLayout(this);
        LinearLayout tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setGravity(Gravity.CENTER_VERTICAL);

        tabGamesView = makeTabPill("GAMES", TAB_GAMES);
        tabsRow.addView(tabGamesView);

        tabFavSpacer = new View(this);
        tabsRow.addView(tabFavSpacer, new LinearLayout.LayoutParams(dp(4), 1));
        tabFavView = makeTabPill(isNarrow ? "FAV" : "FAVORITES", TAB_FAVORITES);
        tabsRow.addView(tabFavView);

        tabsRow.addView(new View(this), new LinearLayout.LayoutParams(dp(4), 1));
        tabAppsView = makeTabPill("APPS", TAB_ALL_APPS);
        tabsRow.addView(tabAppsView);

        tabsWrap.addView(tabsRow, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        tabIndicator = new View(this);
        tabIndicator.setBackground(roundBg(currentAccentColor, 2, 0, 0));
        FrameLayout.LayoutParams tiLp = new FrameLayout.LayoutParams(dp(40), dp(3));
        tiLp.gravity = Gravity.BOTTOM | Gravity.START;
        tabsWrap.addView(tabIndicator, tiLp);
        topBar.addView(tabsWrap, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (!isNarrow) topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));
        r1Badge = makeBumperBadge("RB");
        if (isNarrow) r1Badge.setVisibility(View.GONE);
        topBar.addView(r1Badge);

        topBar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        guestBadge = makeTelemetryPill("GUEST");
        guestBadge.setTextColor(COL_AMBER);
        guestBadge.setBackground(roundBg(Color.parseColor("#B82A2112"), 6, Color.parseColor("#99FBBF24"), 1));
        guestBadge.setVisibility(GuestModeManager.isActive(this) ? View.VISIBLE : View.GONE);
        topBar.addView(guestBadge);
        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));

        padPill = makeTelemetryPill("GAMEPAD");
        padPill.setTextColor(COL_STEAM_ICE);
        padPill.setVisibility(View.GONE);
        topBar.addView(padPill);

        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));
        audioPill = makeTelemetryPill("HDMI");
        audioPill.setOnClickListener(v -> toggleAudioOutput());
        if (isNarrow || !hasExternalDisplayConnected()) audioPill.setVisibility(View.GONE);
        topBar.addView(audioPill);

        boolean initPerfStats = DeXAutoService.isShowPerfStats(this);
        tempPillSpacer = new View(this);
        if (isNarrow || !initPerfStats) tempPillSpacer.setVisibility(View.GONE);
        topBar.addView(tempPillSpacer, new LinearLayout.LayoutParams(dp(6), 1));
        tempPill = makeTelemetryPill("--.-" + DEG + "C");
        if (isNarrow || !initPerfStats) tempPill.setVisibility(View.GONE);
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
        topHairline.setBackgroundColor(Color.parseColor("#1AFFFFFF"));
        mainCol.addView(topHairline, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // --- INNER CONTENT CONTAINER ---
        contentCol = new LinearLayout(this);
        contentCol.setOrientation(LinearLayout.VERTICAL);
        contentCol.setPadding(dp(contentPadXDp), 0, dp(contentPadXDp), 0);
        mainCol.addView(contentCol, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        carouselTopSpacer = new View(this);
        contentCol.addView(carouselTopSpacer, new LinearLayout.LayoutParams(1, 0, isCompact ? 0.55f : 0.85f));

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

        searchPill = makeShelfChip("SEARCH");
        searchPill.setOnClickListener(v -> openSearchOverlay());
        LinearLayout.LayoutParams srpLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srpLp.rightMargin = dp(8);
        shelfHeaderRow.addView(searchPill, srpLp);

        layoutPill = makeShelfChip(DeXAutoService.getLibraryLayout(this) == 1 ? "VERTICAL" : "CAROUSEL");
        layoutPill.setOnClickListener(v -> toggleLibraryLayout());
        LinearLayout.LayoutParams lpLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpLp.rightMargin = dp(8);
        shelfHeaderRow.addView(layoutPill, lpLp);

        filterPill = makeShelfChip("ALL");
        filterPill.setVisibility(View.GONE);
        filterPill.setOnClickListener(v -> showFilterPickerDialog());
        LinearLayout.LayoutParams fpLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fpLp.rightMargin = dp(8);
        shelfHeaderRow.addView(filterPill, fpLp);

        sortPill = makeShelfChip(SORT_LABELS[Math.max(0, Math.min(2, DeXAutoService.getSortMode(this)))]);
        sortPill.setOnClickListener(v -> cycleSortMode());
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spLp.rightMargin = dp(10);
        shelfHeaderRow.addView(sortPill, spLp);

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
        carouselScroll.setHorizontalFadingEdgeEnabled(true);
        carouselScroll.setFadingEdgeLength(dp(isCompact ? 24 : 44));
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

        carouselWrap = new FrameLayout(this);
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

        // --- LEFT-OF-CENTER VERTICAL CAROUSEL (toggled via Library Layout / VERTICAL chip) ---
        verticalStage = new LinearLayout(this);
        verticalStage.setOrientation(isPortrait ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        verticalStage.setClipChildren(false);
        verticalStage.setClipToPadding(false);
        verticalStage.setVisibility(View.GONE);

        verticalScroll = new ScrollView(this);
        verticalScroll.setVerticalScrollBarEnabled(false);
        verticalScroll.setVerticalFadingEdgeEnabled(true);
        verticalScroll.setFadingEdgeLength(dp(isCompact ? 34 : 56));
        verticalScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        verticalScroll.setClipChildren(false);
        verticalScroll.setClipToPadding(false);
        verticalScroll.setFocusable(false);
        verticalScroll.setDefaultFocusHighlightEnabled(false);

        verticalCol = new LinearLayout(this);
        verticalCol.setOrientation(LinearLayout.VERTICAL);
        verticalCol.setGravity(Gravity.CENTER_HORIZONTAL);
        verticalCol.setClipChildren(false);
        verticalCol.setClipToPadding(false);
        verticalScroll.addView(verticalCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (isPortrait) {
            LinearLayout portRow = new LinearLayout(this);
            portRow.setOrientation(LinearLayout.HORIZONTAL);
            portRow.setClipChildren(false);
            portRow.setClipToPadding(false);
            portRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 0.10f));
            portRow.addView(verticalScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.68f));
            portRow.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 0.22f));
            verticalStage.addView(portRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            verticalHeroSlot = null;
        } else {
            // Left breathing spacer places the vertical wheel slightly left of center
            verticalStage.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 0.14f));
            verticalStage.addView(verticalScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.36f));

            verticalHeroSlot = new LinearLayout(this);
            verticalHeroSlot.setOrientation(LinearLayout.VERTICAL);
            verticalHeroSlot.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            verticalHeroSlot.setPadding(dp(isCompact ? 22 : 44), dp(8), dp(isCompact ? 12 : 24), dp(8));
            verticalStage.addView(verticalHeroSlot, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.50f));
        }

        contentCol.addView(verticalStage, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // --- PROGRESS DOTS ---
        dotsRow = new LinearLayout(this);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dotsLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(isCompact ? 6 : 8));
        dotsLp.bottomMargin = dp(isCompact ? 6 : 12);
        contentCol.addView(dotsRow, dotsLp);

        // --- GAME DETAIL + STEAM GREEN PLAY BUTTON ---
        heroRow = new LinearLayout(this);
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

        // Fixed-height hero title slot prevents ANY vertical layout jitter when switching between logos & text
        heroTitleSlot = new FrameLayout(this);
        LinearLayout.LayoutParams slotLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(isCompact ? 46 : 66));
        slotLp.bottomMargin = dp(2);
        heroLeft.addView(heroTitleSlot, slotLp);

        heroLogoView = new ImageView(this);
        heroLogoView.setScaleType(ImageView.ScaleType.FIT_START);
        heroLogoView.setAdjustViewBounds(false);
        heroLogoView.setVisibility(View.GONE);
        FrameLayout.LayoutParams hlLp = new FrameLayout.LayoutParams(
            dp(isCompact ? 240 : 380), dp(isCompact ? 42 : 60));
        hlLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        heroTitleSlot.addView(heroLogoView, hlLp);

        heroTitleView = new TextView(this);
        heroTitleView.setText("DreamDeck");
        heroTitleView.setTextColor(COL_TEXT);
        heroTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        heroTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, heroTitleSp);
        heroTitleView.setMaxLines(1);
        heroTitleView.setEllipsize(TextUtils.TruncateAt.END);
        heroTitleView.setShadowLayer(14f, 0f, 4f, Color.parseColor("#CC000000"));
        FrameLayout.LayoutParams htLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        htLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        heroTitleSlot.addView(heroTitleView, htLp);
        heroTitleView.setFocusable(false);
        heroTitleView.setDefaultFocusHighlightEnabled(false);
        heroTitleView.setOnClickListener(v -> openGameDetails(getSelectedEntry()));

        heroSubView = new TextView(this);
        heroSubView.setText("Scanning installed library...");
        heroSubView.setTextColor(COL_MUTED);
        heroSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 13);
        heroSubView.setMaxLines(isPortrait ? 2 : 1);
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
        attachPressFeedback(playBtnView);
        playBtnView.setOnClickListener(v -> launchSelected());
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (isPortrait) playLp.topMargin = dp(12);
        else playLp.leftMargin = dp(isCompact ? 14 : 24);
        heroRow.addView(playBtnView, playLp);

        carouselBotSpacer = new View(this);
        contentCol.addView(carouselBotSpacer, new LinearLayout.LayoutParams(1, 0, isCompact ? 0.45f : 0.65f));

        // --- FLOATING TRANSLUCENT BOTTOM FOOTER ---
        View botHairline = new View(this);
        botHairline.setBackgroundColor(Color.parseColor("#1AFFFFFF"));
        mainCol.addView(botHairline, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout footerBar = new LinearLayout(this);
        footerBar.setOrientation(LinearLayout.HORIZONTAL);
        footerBar.setGravity(Gravity.CENTER_VERTICAL);
        footerBar.setPadding(dp(isCompact ? 16 : 36), 0, dp(isCompact ? 16 : 36), 0);
        footerBar.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { Color.parseColor("#00070B12"), Color.parseColor("#80070B12"), Color.parseColor("#D8070B12") }
        ));
        mainCol.addView(footerBar, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(footerHDp)));

        footerMenuChip = new TextView(this);
        footerMenuChip.setText("[Y]  MENU");
        footerMenuChip.setTextColor(COL_TEXT);
        footerMenuChip.setTypeface(Typeface.DEFAULT_BOLD);
        footerMenuChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12);
        footerMenuChip.setLetterSpacing(0.06f);
        footerMenuChip.setPadding(dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6), dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6));
        footerMenuChip.setBackground(roundBg(Color.parseColor("#8C121B28"), 6, Color.parseColor("#2AFFFFFF"), 1));
        attachPressFeedback(footerMenuChip);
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

        // --- GAME DETAILS OVERLAY ---
        detailOverlay = buildGameDetailsOverlay();
        detailOverlay.setVisibility(View.GONE);
        rootLayout.addView(detailOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- MANUAL ARTWORK PICKER OVERLAY ---
        artOverlay = buildArtPickerOverlay();
        artOverlay.setVisibility(View.GONE);
        rootLayout.addView(artOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- FULLSCREEN MEDIA VIEWER OVERLAY ---
        mediaOverlay = buildMediaViewerOverlay();
        mediaOverlay.setVisibility(View.GONE);
        rootLayout.addView(mediaOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- INSTANT SEARCH OVERLAY ---
        searchOverlay = buildSearchOverlay();
        searchOverlay.setVisibility(View.GONE);
        rootLayout.addView(searchOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- LIBRARY STATS & RECAP OVERLAY ---
        statsOverlay = buildStatsOverlay();
        statsOverlay.setVisibility(View.GONE);
        rootLayout.addView(statsOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(rootLayout);
        applyBackdropMode();
        updateTabVisuals();
        startKenBurnsIfActive();
    }

    private void startKenBurnsIfActive() {
        int mode = DeXAutoService.getBackdropMode(this);
        boolean shouldDrift = (mode != 0) && bgStage != null && bgStage.getVisibility() == View.VISIBLE;
        if (!shouldDrift) {
            stopKenBurns();
            return;
        }
        if (kenBurnsAnim != null && kenBurnsAnim.isRunning()) return;
        bgStage.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        kenBurnsAnim = ValueAnimator.ofFloat(0f, 1f);
        kenBurnsAnim.setDuration(24_000L);
        kenBurnsAnim.setRepeatCount(ValueAnimator.INFINITE);
        kenBurnsAnim.setRepeatMode(ValueAnimator.REVERSE);
        kenBurnsAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        final float maxShift = dp(8);
        kenBurnsAnim.addUpdateListener(a -> {
            float t = (Float) a.getAnimatedValue();
            float sc = 1.02f + 0.04f * t;
            float tx = (t - 0.5f) * maxShift * 2f;
            float ty = (0.5f - t) * maxShift;
            if (bgStage != null) {
                bgStage.setScaleX(sc);
                bgStage.setScaleY(sc);
                bgStage.setTranslationX(tx);
                bgStage.setTranslationY(ty);
            }
        });
        kenBurnsAnim.start();
    }

    private void stopKenBurns() {
        if (kenBurnsAnim != null) {
            kenBurnsAnim.cancel();
            kenBurnsAnim = null;
        }
        if (bgStage != null) {
            bgStage.setLayerType(View.LAYER_TYPE_NONE, null);
            bgStage.setScaleX(1f);
            bgStage.setScaleY(1f);
            bgStage.setTranslationX(0f);
            bgStage.setTranslationY(0f);
        }
        if (bgViewA != null) {
            bgViewA.setScaleX(1f);
            bgViewA.setScaleY(1f);
            bgViewA.setTranslationX(0f);
            bgViewA.setTranslationY(0f);
        }
        if (bgViewB != null) {
            bgViewB.setScaleX(1f);
            bgViewB.setScaleY(1f);
            bgViewB.setTranslationX(0f);
            bgViewB.setTranslationY(0f);
        }
    }

    private void applyBackdropMode() {
        if (liveBackdrop == null || bgViewA == null || bgViewB == null) return;
        int mode = DeXAutoService.getBackdropMode(this);
        boolean useVideo = "video".equals(DeXAutoService.getWallpaperType(this))
            && LiveWallpaperFeed.hasCachedWallpaper(this);
        String videoPath = useVideo ? LiveWallpaperFeed.getActiveWallpaperFile(this).getAbsolutePath() : null;

        if (mode == 0) {
            if (bgStage != null) bgStage.setVisibility(View.GONE);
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
            if (bgStage != null) bgStage.setVisibility(View.VISIBLE);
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
            if (bgStage != null) bgStage.setVisibility(View.VISIBLE);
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
        startKenBurnsIfActive();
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
        tv.setBackground(roundBg(Color.parseColor("#8C121B28"), 6, Color.parseColor("#2AFFFFFF"), 1));
        return tv;
    }

    private void updateTabVisuals() {
        if (tabGamesView == null || tabFavView == null || tabAppsView == null) return;
        boolean guestOn = GuestModeManager.isActive(this);
        boolean showFav = hasFavorites();
        if (!showFav && activeTab == TAB_FAVORITES) {
            activeTab = TAB_GAMES;
        }
        if (guestOn && activeTab == TAB_ALL_APPS) {
            activeTab = TAB_GAMES;
        }
        int favVis = showFav ? View.VISIBLE : View.GONE;
        tabFavView.setVisibility(favVis);
        if (tabFavSpacer != null) tabFavSpacer.setVisibility(favVis);
        tabAppsView.setVisibility(guestOn ? View.GONE : View.VISIBLE);
        if (guestBadge != null) guestBadge.setVisibility(guestOn ? View.VISIBLE : View.GONE);

        tabGamesView.setTextColor(activeTab == TAB_GAMES ? COL_TEXT : COL_MUTED);
        tabGamesView.setBackground(activeTab == TAB_GAMES ? makeActiveTabBg() : null);

        tabFavView.setTextColor(activeTab == TAB_FAVORITES ? COL_TEXT : COL_MUTED);
        tabFavView.setBackground(activeTab == TAB_FAVORITES ? makeActiveTabBg() : null);

        tabAppsView.setTextColor(activeTab == TAB_ALL_APPS ? COL_TEXT : COL_MUTED);
        tabAppsView.setBackground(activeTab == TAB_ALL_APPS ? makeActiveTabBg() : null);
        moveTabIndicator(false);

        if (shelfHeaderView != null) {
            if (activeTab == TAB_GAMES) {
                int sm = DeXAutoService.getSortMode(this);
                shelfHeaderView.setText(sm == 1 ? "MOST PLAYED GAMES" : (sm == 2 ? "ALL GAMES (A-Z)" : "RECENT GAMES"));
            } else if (activeTab == TAB_FAVORITES) {
                shelfHeaderView.setText("FAVORITES");
            } else {
                shelfHeaderView.setText("APPS");
            }
        }
        updateShelfChips();
    }

    private TextView makeShelfChip(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COL_STEAM_ICE);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 8.5f : 10f);
        tv.setLetterSpacing(0.08f);
        tv.setPadding(dp(isCompact ? 7 : 9), dp(isCompact ? 2 : 3), dp(isCompact ? 7 : 9), dp(isCompact ? 2 : 3));
        tv.setBackground(roundBg(Color.parseColor("#8C121B28"), 6, Color.parseColor("#2AFFFFFF"), 1));
        tv.setFocusable(false);
        tv.setFocusableInTouchMode(false);
        tv.setDefaultFocusHighlightEnabled(false);
        return tv;
    }

    private void updateShelfChips() {
        if (sortPill != null) {
            int sm = Math.max(0, Math.min(2, DeXAutoService.getSortMode(this)));
            sortPill.setText("SORT: " + SORT_LABELS[sm]);
            sortPill.setVisibility(activeTab == TAB_GAMES || activeTab == TAB_ALL_APPS ? View.VISIBLE : View.GONE);
        }
        if (layoutPill != null) {
            boolean isVert = DeXAutoService.getLibraryLayout(this) == 1;
            layoutPill.setText(isVert ? "VERTICAL" : "CAROUSEL");
            layoutPill.setVisibility(View.VISIBLE);
        }
        if (searchPill != null) {
            searchPill.setVisibility(isNarrow ? View.GONE : View.VISIBLE);
        }
        if (filterPill != null) {
            String f = DeXAutoService.getPlatformFilter(this);
            boolean showFilter = (activeTab == TAB_GAMES);
            filterPill.setVisibility(showFilter ? View.VISIBLE : View.GONE);
            if (showFilter) {
                boolean active = (f != null && !f.isEmpty());
                filterPill.setText(active ? ("FILTER: " + CollectionManager.formatFilterLabel(f)) : "FILTER: ALL");
                filterPill.setTextColor(active ? COL_TEXT : COL_STEAM_ICE);
                filterPill.setBackground(roundBg(
                    active ? currentAccentColor : Color.parseColor("#B8141E2B"),
                    4, active ? currentAccentColor : COL_STEAM_HAIRLINE, 1));
            }
        }
    }

    private void cycleSortMode() {
        int next = (DeXAutoService.getSortMode(this) + 1) % 3;
        DeXAutoService.setSortMode(this, next);
        selectedIndex = 0;
        rebuildFilteredLists();
        rebuildCarousel();
        playSfx(sfxTabId, 0.45f, 1.04f);
        Toast.makeText(this, "Sort: " + SORT_LABELS[next], Toast.LENGTH_SHORT).show();
    }

    private void toggleLibraryLayout() {
        int next = (DeXAutoService.getLibraryLayout(this) == 0) ? 1 : 0;
        DeXAutoService.setLibraryLayout(this, next);
        playSfx(sfxTabId, 0.45f, next == 1 ? 1.06f : 0.96f);
        updateShelfChips();
        rebuildCarousel();
        Toast.makeText(this, next == 1 ? "Layout: Vertical Carousel" : "Layout: Horizontal Carousel", Toast.LENGTH_SHORT).show();
    }

    private void placeHeroRow(boolean inVerticalRightPane) {
        if (heroRow == null || contentCol == null) return;
        ViewGroup desiredParent = (inVerticalRightPane && !isPortrait && verticalHeroSlot != null)
            ? verticalHeroSlot : contentCol;
        if (heroRow.getParent() == desiredParent) return;
        if (heroRow.getParent() instanceof ViewGroup) {
            ((ViewGroup) heroRow.getParent()).removeView(heroRow);
        }
        if (desiredParent == verticalHeroSlot) {
            heroRow.setOrientation(LinearLayout.VERTICAL);
            heroRow.setGravity(Gravity.START);
            heroRow.setPadding(0, 0, 0, 0);
            if (heroLeft != null) {
                heroLeft.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            if (heroTitleSlot != null) {
                LinearLayout.LayoutParams slotLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                slotLp.bottomMargin = dp(2);
                heroTitleSlot.setLayoutParams(slotLp);
                heroTitleSlot.setMinimumHeight(dp(isCompact ? 46 : 66));
            }
            if (heroTitleView != null) {
                heroTitleView.setMaxLines(2);
            }
            if (playBtnView != null) {
                LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                playLp.topMargin = dp(isCompact ? 14 : 20);
                playLp.leftMargin = 0;
                playBtnView.setLayoutParams(playLp);
            }
            verticalHeroSlot.addView(heroRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            heroRow.setOrientation(isPortrait ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            heroRow.setGravity(isPortrait ? Gravity.START : Gravity.CENTER_VERTICAL);
            heroRow.setPadding(dp(8), dp(2), dp(8), dp(2));
            if (heroLeft != null) {
                heroLeft.setLayoutParams(isPortrait
                    ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            if (heroTitleSlot != null) {
                LinearLayout.LayoutParams slotLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(isCompact ? 46 : 66));
                slotLp.bottomMargin = dp(2);
                heroTitleSlot.setLayoutParams(slotLp);
                heroTitleSlot.setMinimumHeight(0);
            }
            if (heroTitleView != null) {
                heroTitleView.setMaxLines(1);
            }
            if (playBtnView != null) {
                LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (isPortrait) {
                    playLp.topMargin = dp(12);
                    playLp.leftMargin = 0;
                } else {
                    playLp.topMargin = 0;
                    playLp.leftMargin = dp(isCompact ? 14 : 24);
                }
                playBtnView.setLayoutParams(playLp);
            }
            int insertIdx = (carouselBotSpacer != null) ? contentCol.indexOfChild(carouselBotSpacer) : -1;
            if (insertIdx >= 0) {
                contentCol.addView(heroRow, insertIdx, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            } else {
                contentCol.addView(heroRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }
    }

    private void showFilterPickerDialog() {
        final List<String> keys = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        keys.add("");
        labels.add("All Games");

        keys.add(CollectionManager.FILTER_SMART_PLAYING);
        labels.add("Smart: Playing");
        keys.add(CollectionManager.FILTER_SMART_BACKLOG);
        labels.add("Smart: Backlog");
        keys.add(CollectionManager.FILTER_SMART_COMPLETED);
        labels.add("Smart: Completed / 100%");
        keys.add(CollectionManager.FILTER_SMART_NEVER);
        labels.add("Smart: Never Played");
        keys.add(CollectionManager.FILTER_SMART_UPDATES);
        labels.add("Smart: Updates Available");

        for (String col : CollectionManager.getCollections(this)) {
            keys.add(CollectionManager.COL_FILTER_PREFIX + col);
            labels.add("Collection: #" + col);
        }
        for (String tag : availablePlatformTags) {
            keys.add(tag);
            labels.add("Platform: " + tag);
        }

        String cur = DeXAutoService.getPlatformFilter(this);
        int checked = Math.max(0, keys.indexOf(cur != null ? cur : ""));
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Filter Library")
            .setSingleChoiceItems(labels.toArray(new String[0]), checked, (d, which) -> {
                d.dismiss();
                String pick = keys.get(which);
                DeXAutoService.setPlatformFilter(this, pick);
                selectedIndex = 0;
                rebuildFilteredLists();
                rebuildCarousel();
                playSfx(sfxTabId, 0.45f, 0.98f);
                Toast.makeText(this, "Filter: " + CollectionManager.formatFilterLabel(pick), Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void cyclePlatformFilter() {
        showFilterPickerDialog();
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
                sel ? currentAccentColor : Color.parseColor("#FF364252"),
                2, 0, 0));
        }
    }

    private FrameLayout buildQuickMenu() {
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(Color.parseColor("#2E06090E"));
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
                renderMenuScreen(-1);
                syncOverlayBackdropBlur();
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
        if (!DeXAutoService.isShowPerfStats(this)) drawerTempView.setVisibility(View.GONE);
        drawerBatView = makeDrawerStatPill("--%");
        drawerPadView = makeDrawerStatPill("TOUCH MODE");
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        stLp.rightMargin = dp(6);
        teleStrip.addView(drawerTempView, stLp);
        LinearLayout.LayoutParams stLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        stLp2.rightMargin = dp(6);
        teleStrip.addView(drawerBatView, stLp2);
        teleStrip.addView(drawerPadView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f));
        menuCard.addView(teleStrip);

        View divider = new View(this);
        divider.setBackgroundColor(COL_STEAM_HAIRLINE);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divLp.bottomMargin = dp(isCompact ? 8 : 12);
        menuCard.addView(divider, divLp);

        // ScrollView for organized root menu & submenus with sliding focus pill
        menuScroll = new ScrollView(this);
        menuScroll.setVerticalScrollBarEnabled(false);
        menuScroll.setVerticalFadingEdgeEnabled(true);
        menuScroll.setFadingEdgeLength(dp(22));
        menuScroll.setFocusable(false);
        menuListWrap = new FrameLayout(this);
        menuListWrap.setClipChildren(false);
        menuFocusPill = new View(this);
        menuFocusPill.setBackground(roundBg(COL_TEXT, 8, 0, 0));
        menuFocusPill.setVisibility(View.GONE);
        menuListWrap.addView(menuFocusPill, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        menuListCol = new LinearLayout(this);
        menuListCol.setOrientation(LinearLayout.VERTICAL);
        menuListWrap.addView(menuListCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        menuScroll.addView(menuListWrap, new FrameLayout.LayoutParams(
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

    private boolean hasManifestPermission(String perm) {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_PERMISSIONS);
            if (pi != null && pi.requestedPermissions != null) {
                for (String p : pi.requestedPermissions) {
                    if (perm.equals(p)) return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private Boolean cachedDexBuild = null;

    private boolean isDexBuild() {
        if (cachedDexBuild != null) return cachedDexBuild.booleanValue();
        boolean hasSvc = false;
        try {
            hasSvc = (getPackageManager().getServiceInfo(new ComponentName(this, DeXAutoService.class), 0) != null);
        } catch (Throwable ignored) {}
        cachedDexBuild = Boolean.valueOf(hasSvc);
        return hasSvc;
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
        boolean hasUpdate = (availableUpdateTag != null && !availableUpdateTag.isEmpty());
        String updateBadge = hasUpdate ? ("NEW " + availableUpdateTag) : verLabel;
        int xmbTheme = Math.max(0, Math.min(LiveBackdropView.THEME_NAMES.length - 1, DeXAutoService.getXmbTheme(this)));
        boolean dynAccent = DeXAutoService.isDynamicAccent(this);
        boolean heroLogos = DeXAutoService.isHeroLogosEnabled(this);
        int brightPct = getBrightnessPct();
        String brightBadge = (brightPct < 0) ? "< AUTO >" : ("< " + brightPct + "% >");
        int volPct = getVolumePct();
        String volBadge = "< " + volPct + "% >";
        int sortMode = Math.max(0, Math.min(2, DeXAutoService.getSortMode(this)));
        String pFilter = DeXAutoService.getPlatformFilter(this);
        String filterBadge = (pFilter == null || pFilter.isEmpty()) ? "ALL" : pFilter;
        int romFolderCount = DeXAutoService.getRomFolders(this).size();

        switch (menuScreen) {
            case MENU_ROOT:
                if (menuTitleView != null) menuTitleView.setText("QUICK ACCESS");
                menuEntries.add(new MenuEntry("sub_display", "Display & Wallpaper", bgMode != 2, bgLabel, "STATIC"));
                boolean dexBuild = isDexBuild();
                menuEntries.add(new MenuEntry("sub_audio", "Audio & Controls", dexBuild ? (audioMode == 1) : (volPct > 0), dexBuild ? "HDMI" : ("VOL " + volPct + "%"), dexBuild ? "PHONE" : ("VOL " + volPct + "%")));
                menuEntries.add(new MenuEntry("sub_library", "Library & Artwork", false, gameEntries.size() + " GAMES", gameEntries.size() + " GAMES"));
                menuEntries.add(new MenuEntry("sub_system", "System & Updates", true, updateBadge, updateBadge));
                menuEntries.add(new MenuEntry("android_settings", "Android Settings", false, "OPEN", "OPEN"));
                if (isExternalDisplay()) {
                    menuEntries.add(new MenuEntry("exit_desktop", "Exit to Desktop", false, "EXIT", "EXIT"));
                }
                break;

            case MENU_DISPLAY:
                if (menuTitleView != null) menuTitleView.setText("DISPLAY & WALLPAPER");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("bg_mode", "Wallpaper Mode", bgMode != 2, bgLabel, "STATIC"));
                menuEntries.add(new MenuEntry("live_wp", "Live Wallpapers", wpIsVideo, "VIDEO", "XMB"));
                menuEntries.add(new MenuEntry("import_wp", "Import Local .mp4", false, "PICK", "PICK"));
                if (!wpIsVideo) {
                    menuEntries.add(new MenuEntry("xmb_theme", "XMB Wave Theme", xmbTheme != 0, LiveBackdropView.THEME_NAMES[xmbTheme].toUpperCase(Locale.US), "NOIR"));
                }
                menuEntries.add(new MenuEntry("dyn_accent", "Dynamic Accent", dynAccent, "ON", "OFF"));
                menuEntries.add(new MenuEntry("hero_logos", "Carousel Clear Logos", heroLogos, "ON", "OFF"));
                boolean prevVid = DeXAutoService.isPreviewVideosEnabled(this);
                menuEntries.add(new MenuEntry("preview_vid", "Preview Trailers", prevVid, "ON", "OFF"));
                boolean bootAnim = DeXAutoService.isBootAnimEnabled(this);
                menuEntries.add(new MenuEntry("boot_anim", "Boot Animation", bootAnim, "ON", "OFF"));
                boolean isVertMode = DeXAutoService.getLibraryLayout(this) == 1;
                menuEntries.add(new MenuEntry("lib_layout", "Library Layout", isVertMode, "VERTICAL", "CAROUSEL"));
                boolean perfStats = DeXAutoService.isShowPerfStats(this);
                menuEntries.add(new MenuEntry("perf_stats", "Temp & Power Stats", perfStats, "ON", "OFF"));
                menuEntries.add(new MenuEntry("bright_slider", "Screen Brightness", brightPct >= 0, brightBadge, brightBadge));
                if (isDexBuild()) {
                    menuEntries.add(new MenuEntry("disp_mode", "Display Mode", isFullscreenRequested, "FULL", "WIN"));
                    menuEntries.add(new MenuEntry("auto_hdmi", "Auto-Launch on HDMI", autoHdmi, "ON", "OFF"));
                    menuEntries.add(new MenuEntry("auto_fs", "Auto-Fullscreen Games", autoFs, "ON", "OFF"));
                }
                break;

            case MENU_AUDIO:
                if (menuTitleView != null) menuTitleView.setText("AUDIO & CONTROLS");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("vol_slider", "Media Volume", volPct > 0, volBadge, volBadge));
                if (isDexBuild() && hasManifestPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS)) {
                    menuEntries.add(new MenuEntry("audio_out", "Audio Output", audioMode == 1, "HDMI", "PHONE"));
                }
                menuEntries.add(new MenuEntry("ui_sfx", "UI Sounds", uiSfx, "ON", "MUTED"));
                int sfxPack = Math.max(0, Math.min(SoundPackManager.PACK_NAMES.length - 1, DeXAutoService.getSoundPack(this)));
                menuEntries.add(new MenuEntry("sfx_pack", "UI Sound Pack", sfxPack != 0,
                    SoundPackManager.PACK_NAMES[sfxPack].toUpperCase(Locale.US), "MINIMAL"));
                menuEntries.add(new MenuEntry("glyph_mode", "Controller Glyphs", glyphMode != 0, glyphLabel, glyphLabel));
                int mapPreset = ControllerMapper.getPreset(this);
                menuEntries.add(new MenuEntry("ctrl_remap", "Controller Remapping", mapPreset != 0,
                    ControllerMapper.getPresetLabel(mapPreset), "DEFAULT"));
                break;

            case MENU_LIBRARY:
                if (menuTitleView != null) menuTitleView.setText("LIBRARY & ARTWORK");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("search_lib", "Search Library", false, "FIND", "FIND"));
                menuEntries.add(new MenuEntry("sort_mode", "Sort Order", sortMode != 0, SORT_LABELS[sortMode], SORT_LABELS[0]));
                menuEntries.add(new MenuEntry("platform_filter", "Filter & Collections", !filterBadge.equals("ALL"), CollectionManager.formatFilterLabel(pFilter), "ALL"));
                int colCnt = CollectionManager.getCollections(this).size();
                menuEntries.add(new MenuEntry("manage_cols", "Manage Collections", colCnt > 0, colCnt + " LIST", "NEW"));
                menuEntries.add(new MenuEntry("rom_folders", "ROM Folders", romFolderCount > 0, romFolderCount + " DIR", "AUTO"));
                menuEntries.add(new MenuEntry("peanuts_setup", "Peanuts Native Games", peanutsGameCount > 0,
                    peanutsGameCount + " GAMES", "SETUP"));
                menuEntries.add(new MenuEntry("scrape_all", "Scrape Missing Art & Trailers", ArtworkScraper.isRunning(), "BUSY", "AUTO"));
                menuEntries.add(new MenuEntry("sgdb_key", "SteamGridDB Key", hasKey, "SET", "NONE"));
                boolean hasSs = ScreenScraperClient.isConfigured(this);
                menuEntries.add(new MenuEntry("ss_setup", "ScreenScraper Account", hasSs, "SET", "NONE"));
                boolean hasRa = RetroAchievementsClient.isConfigured(this);
                menuEntries.add(new MenuEntry("ra_setup", "RetroAchievements", hasRa, "SET", "NONE"));
                menuEntries.add(new MenuEntry("unhide_all", "Unhide All Apps (" + hiddenCount + ")", hiddenCount > 0, "RESTORE", "NONE"));
                menuEntries.add(new MenuEntry("refresh_lib", "Refresh Library", false, "SYNC", "SYNC"));
                break;

            case MENU_SYSTEM:
                if (menuTitleView != null) menuTitleView.setText("SYSTEM & UPDATES");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("check_update", "Check for Updates", hasUpdate, updateBadge, updateBadge));
                int extUpdCnt = ExternalUpdateChecker.countAvailableUpdates(this);
                menuEntries.add(new MenuEntry("check_ext_updates", "Check App Updates", extUpdCnt > 0,
                    extUpdCnt > 0 ? (extUpdCnt + " NEW") : "SYNC", "SYNC"));
                menuEntries.add(new MenuEntry("lib_stats", "Library Stats & Recap", false, "VIEW", "VIEW"));
                boolean gActive = GuestModeManager.isActive(this);
                menuEntries.add(new MenuEntry("guest_mode", "Kids / Guest Mode", gActive, "LOCKED", GuestModeManager.hasPin(this) ? "OFF" : "SETUP"));
                menuEntries.add(new MenuEntry("export_backup", "Export Backup", false, "SAVE", "SAVE"));
                menuEntries.add(new MenuEntry("restore_backup", "Restore Backup", BackupManager.inspectBackup(this).exists, "LOAD", "NONE"));
                if (isDexBuild()) {
                    menuEntries.add(new MenuEntry("auto_svc", "Auto-Launch Service", svcOn, "ACTIVE", "SETUP"));
                }
                menuEntries.add(new MenuEntry("restart_app", "Restart DreamDeck", false, "RELOAD", "RELOAD"));
                menuEntries.add(new MenuEntry("android_settings", "Android Settings", false, "OPEN", "OPEN"));
                break;
        }
    }

    private void renderMenuScreen() {
        renderMenuScreen(0);
    }

    private void renderMenuScreen(int slideDir) {
        if (menuListCol == null) return;
        if (menuOverlay != null) {
            menuOverlay.setBackgroundColor(Color.parseColor(
                menuScreen == MENU_DISPLAY ? "#1006090E" : "#2E06090E"));
        }
        buildMenuEntries();
        if (menuIndex >= menuEntries.size()) menuIndex = 0;
        if (menuIndex < 0) menuIndex = 0;

        menuListCol.removeAllViews();
        menuRows.clear();
        menuLabels.clear();
        menuBadges.clear();
        if (menuFocusPill != null) menuFocusPill.setVisibility(View.GONE);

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
        updateMenuVisuals(true);
        if (menuScroll != null) {
            menuScroll.post(() -> menuScroll.scrollTo(0, 0));
        }
        if (slideDir != 0 && menuListWrap != null) {
            menuListWrap.animate().cancel();
            menuListWrap.setTranslationX(slideDir * dp(28));
            menuListWrap.setAlpha(0f);
            menuListWrap.animate().translationX(0f).alpha(1f)
                .setDuration(190L).setInterpolator(new DecelerateInterpolator(2.2f)).start();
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
        updateMenuVisuals(false);
    }

    private void updateMenuVisuals(boolean snapPill) {
        buildMenuEntries();
        if (menuRows.size() != menuEntries.size()) {
            renderMenuScreen(0);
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
                ? null
                : roundBg(Color.parseColor("#7A182230"), 8, Color.parseColor("#22FFFFFF"), 1));
            stylePill(badge, me.active, me.pillOn, me.pillOff, sel);
        }
        if (menuIndex >= 0 && menuIndex < menuRows.size()) {
            animateFocusPill(menuFocusPill, menuRows.get(menuIndex), snapPill);
        } else if (menuFocusPill != null) {
            menuFocusPill.setVisibility(View.GONE);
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
        } else if (GuestModeManager.isActive(this)) {
            showGuestPinUnlockDialog();
        } else {
            menuOpen = true;
            menuScreen = MENU_ROOT;
            menuIndex = 0;
            menuRootIndex = 0;
            updateTelemetry();
            renderMenuScreen(0);
            syncOverlayBackdropBlur();
            playSfx(sfxMenuOpenId, 0.52f, 1.0f);
            menuOverlay.animate().cancel();
            menuCard.animate().cancel();
            menuOverlay.setAlpha(0f);
            menuCard.setTranslationX(dp(48));
            menuOverlay.setVisibility(View.VISIBLE);
            menuOverlay.animate().alpha(1f).setDuration(190).start();
            menuCard.animate().translationX(0f).setDuration(230)
                .setInterpolator(new DecelerateInterpolator(2.2f)).start();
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
        syncOverlayBackdropBlur();
        if (menuOverlay == null) return;
        menuOverlay.animate().cancel();
        menuCard.animate().cancel();
        if (playSound && menuOverlay.getVisibility() == View.VISIBLE) {
            menuCard.animate().translationX(dp(44)).setDuration(150L)
                .setInterpolator(new DecelerateInterpolator()).start();
            menuOverlay.animate().alpha(0f).setDuration(150L)
                .withEndAction(() -> {
                    if (!menuOpen && menuOverlay != null) menuOverlay.setVisibility(View.GONE);
                }).start();
        } else {
            menuOverlay.setVisibility(View.GONE);
        }
    }

    private void navigateMenuBack() {
        if (menuScreen != MENU_ROOT) {
            menuScreen = MENU_ROOT;
            menuIndex = menuRootIndex;
            playSfx(sfxMenuBackId, 0.45f, 1.0f);
            renderMenuScreen(-1);
            syncOverlayBackdropBlur();
        } else {
            closeQuickMenu();
        }
    }

    private void openSubMenu(int screen, int rootIdx) {
        menuRootIndex = rootIdx;
        menuScreen = screen;
        menuIndex = 0;
        playSfx(sfxTabId, 0.45f, 1.04f);
        renderMenuScreen(1);
        syncOverlayBackdropBlur();
    }

    private void executeMenuItem(int idx) {
        if (idx < 0 || idx >= menuEntries.size()) return;
        String id = menuEntries.get(idx).id;

        if ("back".equals(id)) { navigateMenuBack(); return; }
        if ("sub_display".equals(id)) { openSubMenu(MENU_DISPLAY, idx); return; }
        if ("sub_audio".equals(id)) { openSubMenu(MENU_AUDIO, idx); return; }
        if ("sub_library".equals(id)) { openSubMenu(MENU_LIBRARY, idx); return; }
        if ("sub_system".equals(id)) { openSubMenu(MENU_SYSTEM, idx); return; }

        switch (id) {
            case "peanuts_setup":
                closeQuickMenu();
                showPeanutsSetupDialog();
                break;
            case "check_ext_updates":
                closeQuickMenu(false);
                Toast.makeText(this, "Checking installed recomps & emulators...", Toast.LENGTH_SHORT).show();
                ExternalUpdateChecker.checkAllInstalledAsync(this, true, (checked, updates) -> {
                    refreshCurrentHeroMeta();
                    if (checked == 0) {
                        Toast.makeText(this, "No tracked recomps or emulators installed", Toast.LENGTH_SHORT).show();
                    } else if (updates == 0) {
                        Toast.makeText(this,
                            "All " + checked + " tracked app" + (checked == 1 ? " is" : "s are") + " up to date",
                            Toast.LENGTH_SHORT).show();
                    } else {
                        showAppUpdatesDialog();
                    }
                });
                break;
            case "lib_stats":
                closeQuickMenu(false);
                openStatsOverlay();
                break;
            case "guest_mode":
                closeQuickMenu(false);
                showGuestModeDialog();
                break;
            case "lib_layout":
                toggleLibraryLayout();
                renderMenuScreen();
                break;
            case "sfx_pack": {
                int nextPack = (DeXAutoService.getSoundPack(this) + 1) % SoundPackManager.PACK_NAMES.length;
                DeXAutoService.setSoundPack(this, nextPack);
                reloadSoundPack();
                ui.postDelayed(() -> playSfx(sfxScrollId, 0.55f, 1.0f), 140L);
                Toast.makeText(this, "Sound Pack: " + SoundPackManager.PACK_NAMES[nextPack], Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "search_lib":
                closeQuickMenu(false);
                openSearchOverlay();
                break;
            case "manage_cols":
                closeQuickMenu(false);
                showCollectionsManagerDialog();
                break;
            case "ra_setup":
                closeQuickMenu(false);
                showRetroAchievementsDialog();
                break;
            case "preview_vid": {
                boolean next = !DeXAutoService.isPreviewVideosEnabled(this);
                DeXAutoService.setPreviewVideosEnabled(this, next);
                if (!next) stopPreviewVideo();
                Toast.makeText(this, next ? "Preview Trailers: ON" : "Preview Trailers: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "perf_stats": {
                boolean next = !DeXAutoService.isShowPerfStats(this);
                DeXAutoService.setShowPerfStats(this, next);
                updateTelemetry();
                Toast.makeText(this, next ? "Temp & Power Stats: ON" : "Temp & Power Stats: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "ctrl_remap":
                closeQuickMenu(false);
                showControllerRemapDialog();
                break;
            case "ss_setup":
                closeQuickMenu(false);
                showScreenScraperDialog();
                break;
            case "import_wp":
                closeQuickMenu(false);
                openLocalWallpaperPicker();
                break;
            case "xmb_theme": {
                int next = (DeXAutoService.getXmbTheme(this) + 1) % LiveBackdropView.THEME_NAMES.length;
                DeXAutoService.setXmbTheme(this, next);
                if (liveBackdrop != null) {
                    liveBackdrop.setThemePreset(next);
                    if (next == LiveBackdropView.THEME_AUTO) {
                        liveBackdrop.setAccentColor(currentAccentColor);
                    }
                }
                Toast.makeText(this, "XMB Wave Theme: " + LiveBackdropView.THEME_NAMES[next], Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "dyn_accent": {
                boolean next = !DeXAutoService.isDynamicAccent(this);
                DeXAutoService.setDynamicAccent(this, next);
                if (!next) {
                    applyAccentColor(COL_STEAM_BLUE);
                } else {
                    AppEntry cur = getSelectedEntry();
                    if (cur != null) updateDynamicAccentFor(cur);
                }
                Toast.makeText(this, next ? "Dynamic Accent: ON" : "Dynamic Accent: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "hero_logos": {
                boolean next = !DeXAutoService.isHeroLogosEnabled(this);
                DeXAutoService.setHeroLogosEnabled(this, next);
                lastHeroLogoKey = null;
                rebuildCarousel();
                AppEntry cur = getSelectedEntry();
                if (cur != null) updateHeroLogo(cur);
                Toast.makeText(this, next ? "Carousel Clear Logos: ON" : "Classic Box Art: ON", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "boot_anim": {
                boolean next = !DeXAutoService.isBootAnimEnabled(this);
                DeXAutoService.setBootAnimEnabled(this, next);
                Toast.makeText(this, next ? "Boot Animation: ON" : "Boot Animation: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "bright_slider":
                stepBrightness(1);
                updateMenuVisuals();
                break;
            case "vol_slider":
                stepVolume(1);
                updateMenuVisuals();
                break;
            case "sort_mode":
                cycleSortMode();
                updateMenuVisuals();
                break;
            case "platform_filter":
                cyclePlatformFilter();
                updateMenuVisuals();
                break;
            case "rom_folders":
                closeQuickMenu();
                showRomFoldersDialog();
                break;
            case "export_backup":
                exportBackupAction();
                updateMenuVisuals();
                break;
            case "restore_backup":
                closeQuickMenu();
                showRestoreBackupDialog();
                break;
            case "live_wp":
                wpReturnToMenu = true;
                wpReturnScreen = menuScreen;
                wpReturnIndex = menuIndex;
                wpReturnRootIndex = menuRootIndex;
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
                Toast.makeText(this, "Scraping missing artwork & trailers...", Toast.LENGTH_SHORT).show();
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
        restartLauncher(false);
    }

    private void restartLauncher(boolean skipBootAnim) {
        try {
            if (liveBackdrop != null) liveBackdrop.setRunning(false);
            if (videoBackdrop != null) videoBackdrop.releasePlayer();
            Intent intent = new Intent(this, getClass());
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            if (skipBootAnim) {
                intent.putExtra(EXTRA_SKIP_BOOT, true);
            }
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

    // --- v5.0 Controls, Overrides, ROM Folders, Backup & Import ---

    private int getVolumePct() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return 0;
            int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            return Math.round(cur * 100f / max);
        } catch (Throwable t) {
            return 0;
        }
    }

    private void stepVolume(int dir) {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            int step = Math.max(1, Math.round(max * 0.05f));
            int next = Math.max(0, Math.min(max, cur + dir * step));
            am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0);
            playSfx(sfxScrollId, 0.35f, dir > 0 ? 1.05f : 0.94f);
        } catch (Throwable ignored) {}
    }

    private int getBrightnessPct() {
        return DeXAutoService.getSavedBrightness(this);
    }

    private void stepBrightness(int dir) {
        int cur = DeXAutoService.getSavedBrightness(this);
        int next;
        if (cur < 0) {
            next = dir > 0 ? 55 : 45;
        } else {
            next = cur + dir * 5;
            if (next < 10) next = -1; // Drop below 10% back to AUTO
            else if (next > 100) next = 100;
        }
        DeXAutoService.setSavedBrightness(this, next);
        applySavedBrightness();
        playSfx(sfxScrollId, 0.35f, dir > 0 ? 1.05f : 0.94f);
    }

    private void applySavedBrightness() {
        try {
            int pct = DeXAutoService.getSavedBrightness(this);
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = (pct < 0)
                ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                : Math.max(0.05f, Math.min(1.0f, pct / 100f));
            getWindow().setAttributes(lp);
        } catch (Throwable ignored) {}
    }

    private void maybeCheckUpdatesQuietly() {
        final String curVer = getAppVersionName();
        long now = System.currentTimeMillis();
        long last = DeXAutoService.getLastUpdateCheckMs(this);
        if (now - last < UPDATE_CHECK_INTERVAL_MS) {
            String cached = DeXAutoService.getCachedUpdateTag(this);
            if (cached != null && !cached.isEmpty() && AppUpdater.isNewerVersion(cached, curVer)) {
                availableUpdateTag = cached;
                updateControllerGlyphs();
            } else {
                availableUpdateTag = null;
            }
            return;
        }
        pool.execute(() -> {
            try {
                AppUpdater.ReleaseInfo info = AppUpdater.fetchLatestRelease(isDexBuild());
                DeXAutoService.setLastUpdateCheckMs(MainActivity.this, System.currentTimeMillis());
                final boolean newer = AppUpdater.isNewerVersion(info.version, curVer);
                DeXAutoService.setCachedUpdateTag(MainActivity.this, newer ? info.tag : "");
                ui.post(() -> {
                    availableUpdateTag = newer ? info.tag : null;
                    updateControllerGlyphs();
                    if (menuOpen) updateMenuVisuals();
                });
            } catch (Throwable ignored) {}
        });
    }

    private void openAppInfo(String pkg) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, "Cannot open App Info", Toast.LENGTH_SHORT).show();
        }
    }

    private void uninstallApp(String pkg) {
        try {
            Intent intent = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            needsResortOnResume = true;
        } catch (Throwable t) {
            Toast.makeText(this, "Cannot uninstall " + pkg, Toast.LENGTH_SHORT).show();
        }
    }

    private EditText makeDialogInput(String hint, String initialText) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(hint);
        input.setTextColor(COL_TEXT);
        input.setHintTextColor(Color.parseColor("#FF8A98A8"));
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        input.setPadding(dp(14), dp(11), dp(14), dp(11));
        input.setBackground(roundBg(Color.parseColor("#FF141B24"), 8, COL_STEAM_HAIRLINE, 1));
        if (initialText != null) {
            input.setText(initialText);
            input.setSelection(initialText.length());
        }
        return input;
    }

    private FrameLayout wrapDialogInput(EditText input) {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(dp(18), dp(12), dp(18), dp(4));
        wrap.addView(input, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    private void showEditTitleDialog(final AppEntry entry) {
        final EditText input = makeDialogInput("Blank resets to default",
            DeXAutoService.getCustomTitle(this, entry.pkg));
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Edit Display Title")
            .setMessage("Customize label for " + entry.title + ". Leave blank to reset.")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Save", (d, w) -> {
                DeXAutoService.setCustomTitle(this, entry.pkg, input.getText().toString());
                scanLibraryAsync();
                Toast.makeText(this, "Title updated", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showEditTagDialog(final AppEntry entry) {
        final EditText input = makeDialogInput("e.g. DOLPHIN, PEANUTS NATIVE, RECOMP",
            DeXAutoService.getCustomTag(this, entry.pkg));
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Edit Platform Tag")
            .setMessage("Current badge: " + entry.tag + ". Leave blank to reset.")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Save", (d, w) -> {
                DeXAutoService.setCustomTag(this, entry.pkg, input.getText().toString());
                scanLibraryAsync();
                Toast.makeText(this, "Tag updated", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void openRomFolderPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            startActivityForResult(intent, REQ_PICK_ROM_FOLDER);
        } catch (Throwable t) {
            Toast.makeText(this, "No folder browser available: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showRomFoldersDialog() {
        Set<String> custom = DeXAutoService.getRomFolders(this);
        if (custom.isEmpty()) {
            openRomFolderPicker();
            return;
        }
        final List<String> storedList = new ArrayList<>(custom);
        Collections.sort(storedList);
        String[] labels = new String[storedList.size()];
        for (int i = 0; i < storedList.size(); i++) {
            labels[i] = RomScanner.formatFolderLabel(storedList.get(i));
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Dolphin ROM Folders (tap to remove)")
            .setItems(labels, (d, which) -> {
                final String target = storedList.get(which);
                final String label = labels[which];
                new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Remove ROM Folder?")
                    .setMessage(label)
                    .setPositiveButton("Remove", (d2, w2) -> {
                        DeXAutoService.removeRomFolder(this, target);
                        Toast.makeText(this, "Removed: " + label, Toast.LENGTH_SHORT).show();
                        scanLibraryAsync();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            })
            .setPositiveButton("Browse Folder...", (d, w) -> openRomFolderPicker())
            .setNeutralButton("Clear All", (d, w) -> {
                DeXAutoService.clearRomFolders(this);
                Toast.makeText(this, "Cleared custom ROM folders", Toast.LENGTH_SHORT).show();
                scanLibraryAsync();
            })
            .setNegativeButton("Close", null)
            .show();
    }

    private void exportBackupAction() {
        try {
            String msg = BackupManager.exportBackup(this);
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Backup failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showRestoreBackupDialog() {
        BackupManager.BackupInfo info = BackupManager.inspectBackup(this);
        if (!info.exists) {
            Toast.makeText(this, "No backup found at " + info.path, Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Restore Backup")
            .setMessage("Found " + info.entryCount + " saved settings from " + info.exportedAt + " at:\n" + info.path + "\n\nRestore now?")
            .setPositiveButton("Restore", (d, w) -> {
                try {
                    int n = BackupManager.importBackup(this);
                    Toast.makeText(this, "Restored " + n + " settings!", Toast.LENGTH_SHORT).show();
                    applySavedBrightness();
                    if (liveBackdrop != null) liveBackdrop.setThemePreset(DeXAutoService.getXmbTheme(this));
                    applyBackdropMode();
                    detectController();
                    updateControllerGlyphs();
                    scanLibraryAsync();
                } catch (Throwable t) {
                    Toast.makeText(this, "Restore failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void openLocalWallpaperPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("video/mp4");
            startActivityForResult(intent, REQ_IMPORT_WP);
        } catch (Throwable t) {
            try {
                Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
                fallback.setType("video/*");
                startActivityForResult(fallback, REQ_IMPORT_WP);
            } catch (Throwable t2) {
                Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_ROM_FOLDER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri treeUri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Throwable ignored) {}
            String uriStr = treeUri.toString();
            DeXAutoService.addRomFolder(this, uriStr);
            Toast.makeText(this, "Added ROM folder: " + RomScanner.formatFolderLabel(uriStr), Toast.LENGTH_SHORT).show();
            autoScrapeQueued = false;
            scanLibraryAsync();
            return;
        }
        if (requestCode == REQ_IMPORT_ART && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            final String pkg = pendingArtPkg;
            final String slot = pendingArtSlot;
            if (pkg != null && slot != null) {
                Toast.makeText(this, "Importing custom artwork...", Toast.LENGTH_SHORT).show();
                pool.execute(() -> {
                    try {
                        InputStream is = getContentResolver().openInputStream(uri);
                        final boolean ok = ArtworkScraper.importLocalImage(MainActivity.this, pkg, slot, is);
                        final ArtworkScraper.MediaPaths refreshed = ArtworkScraper.resolveMedia(pkg);
                        ui.post(() -> {
                            if (ok) {
                                coverCache.evictAll();
                                bgCache.evictAll();
                                updateMediaForPkg(pkg, refreshed);
                                lastBgKey = null;
                                AppEntry cur = getSelectedEntry();
                                if (cur != null) updateHeroBackground(cur, 0, true);
                                Toast.makeText(MainActivity.this, "Custom artwork applied!", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(MainActivity.this, "Failed to import image", Toast.LENGTH_SHORT).show();
                            }
                        });
                    } catch (final Throwable t) {
                        ui.post(() -> Toast.makeText(MainActivity.this,
                            "Import failed: " + t.getMessage(), Toast.LENGTH_SHORT).show());
                    }
                });
            }
            return;
        }
        if (requestCode == REQ_IMPORT_WP && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            Toast.makeText(this, "Importing local video wallpaper...", Toast.LENGTH_SHORT).show();
            pool.execute(() -> {
                try {
                    InputStream is = getContentResolver().openInputStream(uri);
                    LiveWallpaperFeed.importLocalWallpaper(MainActivity.this, is);
                    DeXAutoService.setWallpaperType(MainActivity.this, "video");
                    DeXAutoService.setWallpaperId(MainActivity.this, "local_import");
                    DeXAutoService.setWallpaperTitle(MainActivity.this, "Custom Video Loop");
                    DeXAutoService.setBackdropMode(MainActivity.this, 0);
                    ui.post(() -> {
                        Toast.makeText(MainActivity.this, "Wallpaper imported — restarting...", Toast.LENGTH_SHORT).show();
                        restartLauncher(true);
                    });
                } catch (final Throwable t) {
                    ui.post(() -> Toast.makeText(MainActivity.this,
                        "Import failed: " + t.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        }
    }

    private int tagColorFor(String tag, int fallback) {
        if (tag == null) return fallback;
        String u = tag.toUpperCase(Locale.US);
        if (u.contains("DOLPHIN") || u.contains("WII") || u.contains("GC")) return Color.parseColor("#38BDF8");
        if (u.contains("PEANUTS")) return Color.parseColor("#34D399");
        if (u.contains("RECOMP")) return Color.parseColor("#FBBF24");
        if (u.contains("ANDROID")) return Color.parseColor("#4ADE80");
        if (u.contains("EMULATOR")) return Color.parseColor("#60A5FA");
        return fallback;
    }

    private void checkForUpdatesAsync() {
        Toast.makeText(this, "Checking GitHub for updates...", Toast.LENGTH_SHORT).show();
        final String curVer = getAppVersionName();
        pool.execute(() -> {
            try {
                final AppUpdater.ReleaseInfo info = AppUpdater.fetchLatestRelease(isDexBuild());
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
        if (!hasManifestPermission(android.Manifest.permission.REQUEST_INSTALL_PACKAGES)) {
            Toast.makeText(this, "Opening " + info.apkName + " in browser...", Toast.LENGTH_LONG).show();
            openUrlInBrowser(info.apkUrl);
            return;
        }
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
        final EditText input = makeDialogInput("Paste SteamGridDB API key (blank to clear)",
            ArtworkScraper.getApiKey(this));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("SteamGridDB API Key")
            .setMessage("Free key from steamgriddb.com/profile/preferences/api unlocks custom grids, heroes & logos. Without a key, zero-key Steam CDN fallback runs automatically.")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Save & Scrape", (d, w) -> {
                ArtworkScraper.setApiKey(this, input.getText().toString());
                Toast.makeText(this,
                    ArtworkScraper.hasApiKey(this) ? "SteamGridDB key saved! Scraping..." : "Key cleared (using Steam CDN fallback)",
                    Toast.LENGTH_SHORT).show();
                if (detailOpen) refreshDetailScraperStatus();
                triggerAutoScrape(true);
            })
            .setNeutralButton("Open API Page", (d, w) -> openUrlInBrowser("https://www.steamgriddb.com/profile/preferences/api"))
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void openUrlInBrowser(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ActivityOptions opts = ActivityOptions.makeBasic();
            Display d = getDisplay();
            if (d != null) {
                opts.setLaunchDisplayId(d.getDisplayId());
            }
            startActivity(intent, opts.toBundle());
        } catch (Throwable t) {
            Toast.makeText(this, "Could not open browser: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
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
        if (connectedPadDeviceId >= 0) {
            try {
                InputDevice dev = InputDevice.getDevice(connectedPadDeviceId);
                if (dev != null) readGamepadBattery(dev);
            } catch (Throwable ignored) {}
            if (padPill != null && connectedPadName != null && !isNarrow) {
                padPill.setText(formatPadPillLabel(connectedPadName));
            }
            if (drawerPadView != null) {
                drawerPadView.setText(connectedPadName != null ? formatPadPillLabel(connectedPadName) : "TOUCH MODE");
            }
        }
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

        boolean showPerfStats = DeXAutoService.isShowPerfStats(this);
        boolean showHeaderTemp = !isNarrow && showPerfStats;
        if (tempPillSpacer != null) {
            tempPillSpacer.setVisibility(showHeaderTemp ? View.VISIBLE : View.GONE);
        }
        if (tempPill != null) {
            tempPill.setVisibility(showHeaderTemp ? View.VISIBLE : View.GONE);
        }
        if (drawerTempView != null) {
            drawerTempView.setVisibility(showPerfStats ? View.VISIBLE : View.GONE);
        }

        if (showPerfStats) {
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
        }

        double watts = 0.0;
        boolean hasWatts = false;
        if (showPerfStats) {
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
        }

        String batText;
        String batShort;
        if (plugged && level >= 99 && (!showPerfStats || Math.abs(watts) < 0.2)) {
            batText = String.format(Locale.US, "%s %d%% AC", BOLT, level);
            batShort = batText;
        } else if (showPerfStats && hasWatts) {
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
                String cTitle = DeXAutoService.getCustomTitle(this, def.pkg);
                String cTag = DeXAutoService.getCustomTag(this, def.pkg);
                String fTitle = !cTitle.isEmpty() ? cTitle : def.title;
                String fTag = !cTag.isEmpty() ? cTag : def.tag;
                int fTagCol = !cTag.isEmpty() ? tagColorFor(fTag, def.tagColor) : def.tagColor;
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(def.pkg, true);
                games.add(new AppEntry(def.pkg, fTitle, fTag, fTagCol, i, true, media));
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
                String cTitle = DeXAutoService.getCustomTitle(this, pkg);
                String cTag = DeXAutoService.getCustomTag(this, pkg);
                if (!cTitle.isEmpty()) label = cTitle;
                if (!cTag.isEmpty()) {
                    tag = cTag;
                    tagCol = tagColorFor(tag, tagCol);
                }
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(pkg, true);
                extraGames.add(new AppEntry(pkg, label, tag, tagCol, 1000, true, media));
                seenGames.add(pkg);
            }
            Collections.sort(extraGames, (a, b) -> a.title.compareToIgnoreCase(b.title));
            games.addAll(extraGames);

            // Direct multi-emulator ROM entries (no wrapper APKs needed)
            List<RomScanner.RomEntry> roms = RomScanner.scanAllRoms(this);
            Set<String> existingWrapperNormTitles = new HashSet<>();
            for (AppEntry g : games) {
                if (g.pkg != null && g.pkg.startsWith("com.bubline.") && !g.pkg.equals("com.bubline.mkwdeluxex")) {
                    String n = PeanutsManager.normalizeTitleForDedup(g.title);
                    if (!n.isEmpty()) existingWrapperNormTitles.add(n);
                }
            }
            for (RomScanner.RomEntry rom : roms) {
                if (seenGames.contains(rom.id)) continue;
                String rTitle = rom.title;
                String rTag = rom.tag;
                String cTitle = DeXAutoService.getCustomTitle(this, rom.id);
                String cTag = DeXAutoService.getCustomTag(this, rom.id);
                if (!cTitle.isEmpty()) rTitle = cTitle;
                if (!cTag.isEmpty()) rTag = cTag;
                int rCol = tagColorFor(rTag, rom.accentColor);
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(rom.id, false);
                games.add(new AppEntry(rom.id, rTitle, rTag, rCol, 1500, true, rom.romPath, rom.emulatorPkg, media));
                seenGames.add(rom.id);
            }

            // Direct Peanuts Native games (.nutshell Frontend folder, .nup files & manual Title IDs)
            List<RomScanner.RomEntry> peanutsGames = PeanutsManager.scanPeanutsGames(this);
            final int pCount = peanutsGames.size();
            for (RomScanner.RomEntry pg : peanutsGames) {
                if (seenGames.contains(pg.id)) continue;
                // Deduplicate against any existing com.bubline.* wrapper APK while migrating
                String normPg = PeanutsManager.normalizeTitleForDedup(pg.title);
                if (!normPg.isEmpty() && existingWrapperNormTitles.contains(normPg)) continue;
                String pTitle = pg.title;
                String pTag = pg.tag;
                String cTitle = DeXAutoService.getCustomTitle(this, pg.id);
                String cTag = DeXAutoService.getCustomTag(this, pg.id);
                if (!cTitle.isEmpty()) pTitle = cTitle;
                if (!cTag.isEmpty()) pTag = cTag;
                int pCol = tagColorFor(pTag, pg.accentColor);
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(pg.id, false);
                games.add(new AppEntry(pg.id, pTitle, pTag, pCol, 1400, true, pg.romPath, pg.emulatorPkg, media));
                seenGames.add(pg.id);
            }

            List<AppEntry> all = new ArrayList<>();
            for (Map.Entry<String, ResolveInfo> e : byPkg.entrySet()) {
                String pkg = e.getKey();
                if (seenGames.contains(pkg)) continue;
                String label = safeLabel(pm, e.getValue(), pkg);
                if (pkg.equals("dev.nxnative.android.peanuts")) label = "Peanuts Native";
                else if (pkg.equals("dev.nxnative.android")) label = "Banana Native";
                else if (pkg.equals("org.dolphinemu.dolphinemu")) label = "Dolphin Emulator";
                // Skip WaveLauncher stretched icon dumps for non-game apps; custom art in BubLauncher still works
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(pkg, false);
                boolean isEmu = isEmulatorOrEngine(pkg);
                String tag = (pkg.equals("dev.nxnative.android.peanuts") || pkg.equals("dev.nxnative.android")) ? "RECOMP ENGINE"
                    : (isEmu ? "EMULATOR" : "APP");
                int tagCol = isEmu ? Color.parseColor("#60A5FA") : Color.parseColor("#64748B");
                String cTitle = DeXAutoService.getCustomTitle(this, pkg);
                String cTag = DeXAutoService.getCustomTag(this, pkg);
                if (!cTitle.isEmpty()) label = cTitle;
                if (!cTag.isEmpty()) {
                    tag = cTag;
                    tagCol = tagColorFor(tag, tagCol);
                }
                all.add(new AppEntry(pkg, label, tag, tagCol, 2000, false, media));
            }
            Collections.sort(all, (a, b) -> a.title.compareToIgnoreCase(b.title));

            ui.post(() -> {
                peanutsGameCount = pCount;
                rawGames.clear();
                rawGames.addAll(games);
                rawAllApps.clear();
                rawAllApps.addAll(all);
                rebuildFilteredLists();
                if (selectedIndex >= activeList().size()) selectedIndex = 0;
                needsReloadOnStart = false;
                rebuildCarousel();
                if (detailOpen && detailEntry != null) {
                    String wantPkg = detailEntry.pkg;
                    boolean isHidden = DeXAutoService.getHiddenApps(this).contains(wantPkg);
                    AppEntry refreshed = null;
                    if (!isHidden) {
                        for (AppEntry e : rawGames) {
                            if (wantPkg.equals(e.pkg)) { refreshed = e; break; }
                        }
                        if (refreshed == null) {
                            for (AppEntry e : rawAllApps) {
                                if (wantPkg.equals(e.pkg)) { refreshed = e; break; }
                            }
                        }
                    }
                    if (refreshed != null) {
                        openGameDetails(refreshed);
                    } else {
                        closeGameDetails();
                    }
                }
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
        int sortMode = DeXAutoService.getSortMode(this);

        TreeSet<String> tagSet = new TreeSet<>();
        List<AppEntry> visibleGames = new ArrayList<>();
        for (AppEntry e : rawGames) {
            if (!hidden.contains(e.pkg) && GuestModeManager.isAllowed(this, e.pkg, true)) {
                visibleGames.add(e);
                if (e.tag != null && !e.tag.isEmpty()) tagSet.add(e.tag);
            }
        }
        availablePlatformTags.clear();
        availablePlatformTags.addAll(tagSet);

        String filter = DeXAutoService.getPlatformFilter(this);
        boolean isSpecialFilter = (filter != null) && (filter.startsWith("SMART:") || filter.startsWith(CollectionManager.COL_FILTER_PREFIX));
        if (filter != null && !filter.isEmpty() && !isSpecialFilter && !availablePlatformTags.contains(filter)) {
            filter = "";
            DeXAutoService.setPlatformFilter(this, "");
        }

        gameEntries.clear();
        for (AppEntry e : visibleGames) {
            if (filter == null || filter.isEmpty()) {
                gameEntries.add(e);
            } else if (CollectionManager.FILTER_SMART_PLAYING.equals(filter)) {
                if (CollectionManager.getPlayStatus(this, e.pkg) == CollectionManager.STATUS_PLAYING) gameEntries.add(e);
            } else if (CollectionManager.FILTER_SMART_BACKLOG.equals(filter)) {
                if (CollectionManager.getPlayStatus(this, e.pkg) == CollectionManager.STATUS_BACKLOG) gameEntries.add(e);
            } else if (CollectionManager.FILTER_SMART_COMPLETED.equals(filter)) {
                int st = CollectionManager.getPlayStatus(this, e.pkg);
                if (st == CollectionManager.STATUS_COMPLETED || st == CollectionManager.STATUS_HUNDRED) gameEntries.add(e);
            } else if (CollectionManager.FILTER_SMART_NEVER.equals(filter)) {
                if (DeXAutoService.getPlayCount(this, e.pkg) == 0 && DeXAutoService.getTotalPlayMs(this, e.pkg) == 0L) gameEntries.add(e);
            } else if (CollectionManager.FILTER_SMART_UPDATES.equals(filter)) {
                String tracked = ExternalUpdateChecker.resolveTrackedPackage(this, e.pkg, e.emulatorPkg);
                ExternalUpdateChecker.Status ust = (tracked != null) ? ExternalUpdateChecker.getStatus(this, tracked) : null;
                if (ust != null && ust.checked && ust.updateAvailable) gameEntries.add(e);
            } else if (filter.startsWith(CollectionManager.COL_FILTER_PREFIX)) {
                String colName = filter.substring(CollectionManager.COL_FILTER_PREFIX.length());
                if (CollectionManager.isInCollection(this, colName, e.pkg)) gameEntries.add(e);
            } else if (filter.equals(e.tag)) {
                gameEntries.add(e);
            }
        }
        if (gameEntries.isEmpty() && !visibleGames.isEmpty() && (filter == null || filter.isEmpty())) {
            gameEntries.addAll(visibleGames);
        }
        sortEntries(gameEntries, sortMode);

        allAppEntries.clear();
        for (AppEntry e : rawAllApps) {
            if (!hidden.contains(e.pkg) && GuestModeManager.isAllowed(this, e.pkg, false)) allAppEntries.add(e);
        }
        if (sortMode == 2) {
            Collections.sort(allAppEntries, (a, b) -> a.title.compareToIgnoreCase(b.title));
        } else if (sortMode == 1) {
            sortEntries(allAppEntries, 1);
        } else {
            Collections.sort(allAppEntries, (a, b) -> a.title.compareToIgnoreCase(b.title));
        }

        favoriteEntries.clear();
        Set<String> seenFav = new HashSet<>();
        for (AppEntry e : visibleGames) {
            if (favs.contains(e.pkg) && seenFav.add(e.pkg)) favoriteEntries.add(e);
        }
        for (AppEntry e : allAppEntries) {
            if (favs.contains(e.pkg) && seenFav.add(e.pkg)) favoriteEntries.add(e);
        }
        sortEntries(favoriteEntries, sortMode);
        if (activeTab == TAB_FAVORITES && !hasFavorites()) {
            activeTab = TAB_GAMES;
            selectedIndex = 0;
        }
        updateTabVisuals();
    }

    private void sortEntries(List<AppEntry> list, final int sortMode) {
        Collections.sort(list, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                if (sortMode == 2) {
                    return a.title.compareToIgnoreCase(b.title);
                }
                if (sortMode == 1) {
                    long ta = DeXAutoService.getTotalPlayMs(MainActivity.this, a.pkg);
                    long tb = DeXAutoService.getTotalPlayMs(MainActivity.this, b.pkg);
                    if (ta != tb) return Long.compare(tb, ta);
                    int ca = DeXAutoService.getPlayCount(MainActivity.this, a.pkg);
                    int cb = DeXAutoService.getPlayCount(MainActivity.this, b.pkg);
                    if (ca != cb) return Integer.compare(cb, ca);
                    return a.title.compareToIgnoreCase(b.title);
                }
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
                targets.add(new ArtworkScraper.ScrapeTarget(
                    e.pkg, e.title, RomScanner.guessScreenScraperSystemId(e.tag, e.romPath), e.tag));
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
            if (verticalStage != null) verticalStage.setVisibility(View.GONE);
            if (carouselWrap != null) carouselWrap.setVisibility(View.VISIBLE);
            if (carouselTopSpacer != null) carouselTopSpacer.setVisibility(View.VISIBLE);
            if (carouselBotSpacer != null) carouselBotSpacer.setVisibility(View.VISIBLE);
            placeHeroRow(false);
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

        final boolean isVerticalMode = (DeXAutoService.getLibraryLayout(this) == 1)
            && (verticalStage != null && verticalScroll != null && verticalCol != null);
        if (carouselWrap != null) carouselWrap.setVisibility(isVerticalMode ? View.GONE : View.VISIBLE);
        if (dotsRow != null) dotsRow.setVisibility(isVerticalMode ? View.GONE : View.VISIBLE);
        if (carouselTopSpacer != null) carouselTopSpacer.setVisibility(isVerticalMode ? View.GONE : View.VISIBLE);
        if (carouselBotSpacer != null) carouselBotSpacer.setVisibility(isVerticalMode ? View.GONE : View.VISIBLE);
        if (verticalStage != null) {
            verticalStage.setVisibility(isVerticalMode ? View.VISIBLE : View.GONE);
            if (isVerticalMode) verticalCol.removeAllViews();
        }
        placeHeroRow(isVerticalMode);

        // Balanced 4:5 console glass card proportions on APPS tab (instead of skinny 2:3 game posters)
        int ch = dp(activeTab == TAB_ALL_APPS ? Math.round(cardHDp * 0.82f) : cardHDp);
        int gap = dp(cardGapDp);
        int rad = dp(CARD_RADIUS_DP);
        int vGap = dp(isCompact ? 14 : 22);

        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            final AppEntry entry = list.get(i);
            final boolean useFloatingLogo = DeXAutoService.isHeroLogosEnabled(this)
                && entry.isGame && entry.media.logo != null && activeTab != TAB_ALL_APPS;
            final boolean isWide = isVerticalMode
                ? (!useFloatingLogo && activeTab != TAB_ALL_APPS)
                : (!useFloatingLogo && (activeTab == TAB_GAMES && i == 0));
            int cw;
            int itemH;
            if (isVerticalMode) {
                if (useFloatingLogo) {
                    cw = dp(isPortrait ? 210 : (isCompact ? 205 : 295));
                    itemH = dp(isPortrait ? 82 : (isCompact ? 76 : 112));
                } else if (activeTab == TAB_ALL_APPS) {
                    cw = dp(isPortrait ? 180 : (isCompact ? 175 : 245));
                    itemH = dp(isPortrait ? 88 : (isCompact ? 84 : 120));
                } else {
                    cw = dp(isPortrait ? 205 : (isCompact ? 195 : 280));
                    itemH = dp(isPortrait ? 102 : (isCompact ? 96 : 142));
                }
            } else {
                cw = useFloatingLogo
                    ? dp(isCompact ? 185 : 270)
                    : dp(isWide ? wideCardWDp : cardWDp);
                itemH = ch;
            }

            FrameLayout card = new FrameLayout(this);
            card.setFocusable(false);
            if (useFloatingLogo) {
                card.setTag("logo_card");
                card.setBackground(null);
                card.setClipChildren(false);
                card.setClipToOutline(false);
                card.setOutlineProvider(null);
                card.setElevation(0f);
            } else {
                card.setClipChildren(true);
                card.setClipToOutline(true);
                card.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), rad);
                    }
                });
                card.setBackground(roundBg(Color.parseColor("#11192B"), CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));
            }

            if (useFloatingLogo) {
                View logoAura = new View(this);
                logoAura.setTag("logo_aura");
                logoAura.setAlpha(0f);
                int auraSz = dp(isCompact ? 175 : 260);
                FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(auraSz, auraSz);
                alp.gravity = Gravity.CENTER;
                card.addView(logoAura, alp);
            }

            ImageView coverIv = new ImageView(this);
            coverIv.setTag("cover");
            coverIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (useFloatingLogo) coverIv.setVisibility(View.GONE);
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
            int logoPadX = dp(useFloatingLogo ? (isCompact ? 8 : 14) : (isCompact ? 10 : 18));
            int logoPadY = dp(useFloatingLogo ? (isCompact ? 8 : 14) : (isCompact ? 12 : 24));
            logoIv.setPadding(logoPadX, logoPadY, logoPadX, logoPadY);
            logoIv.setVisibility(useFloatingLogo ? View.VISIBLE : View.GONE);
            card.addView(logoIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            FrameLayout fallbackBox = new FrameLayout(this);
            fallbackBox.setTag("fallback");
            if (useFloatingLogo) fallbackBox.setVisibility(View.GONE);
            fallbackBox.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] { Color.parseColor("#18243C"), Color.parseColor("#0D1524") }
            ));

            // Soft centered radial spotlight behind the icon badge
            View iconGlow = new View(this);
            iconGlow.setTag("icon_glow");
            int glowSz = dp(isVerticalMode ? (isCompact ? 74 : 110) : (isCompact ? 110 : 180));
            FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(glowSz, glowSz);
            glp.gravity = Gravity.CENTER;
            glp.bottomMargin = dp(isVerticalMode ? (isCompact ? 8 : 12) : (isCompact ? 10 : 16));
            fallbackBox.addView(iconGlow, glp);

            // Crisp uniform squircle glass frame around launcher icons
            int badgeRadDp = isVerticalMode ? (isCompact ? 10 : 14) : (isCompact ? 14 : 20);
            final int badgeRad = dp(badgeRadDp);
            int badgeSz = dp(isVerticalMode ? (isCompact ? 42 : 62) : (isCompact ? 62 : 98));
            FrameLayout iconFrame = new FrameLayout(this);
            iconFrame.setTag("icon_frame");
            iconFrame.setBackground(roundBg(Color.parseColor("#2AFFFFFF"), badgeRadDp, Color.parseColor("#38FFFFFF"), 1));
            iconFrame.setElevation(dp(8));
            iconFrame.setClipToOutline(true);
            iconFrame.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), badgeRad);
                }
            });
            ImageView iconIv = new ImageView(this);
            iconIv.setTag("icon");
            iconIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int icoPad = dp(isVerticalMode ? (isCompact ? 4 : 6) : (isCompact ? 7 : 10));
            iconIv.setPadding(icoPad, icoPad, icoPad, icoPad);
            iconFrame.addView(iconIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            FrameLayout.LayoutParams icoLp = new FrameLayout.LayoutParams(badgeSz, badgeSz);
            icoLp.gravity = Gravity.CENTER;
            icoLp.bottomMargin = dp(isVerticalMode ? (isCompact ? 10 : 14) : (isCompact ? 10 : 16));
            fallbackBox.addView(iconFrame, icoLp);

            TextView fbTitle = new TextView(this);
            fbTitle.setText(entry.title);
            fbTitle.setTextColor(COL_TEXT);
            fbTitle.setTypeface(Typeface.DEFAULT_BOLD);
            fbTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, isVerticalMode ? (isCompact ? 9.5f : 11.5f) : (isCompact ? 10 : 13));
            fbTitle.setGravity(Gravity.CENTER);
            fbTitle.setMaxLines(isVerticalMode ? 1 : 2);
            fbTitle.setEllipsize(TextUtils.TruncateAt.END);
            fbTitle.setPadding(dp(8), dp(isVerticalMode ? 10 : 16), dp(8), dp(isVerticalMode ? 6 : 10));
            fbTitle.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { Color.TRANSPARENT, Color.parseColor("#E6060A12") }
            ));
            FrameLayout.LayoutParams fbtLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            fbtLp.gravity = Gravity.BOTTOM;
            fallbackBox.addView(fbTitle, fbtLp);
            card.addView(fallbackBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            if (!useFloatingLogo && isWide && DeXAutoService.getLastPlayedMs(this, entry.pkg) > 0L) {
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
            if (useFloatingLogo) borderOverlay.setVisibility(View.GONE);
            card.addView(borderOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            if (isVerticalMode) {
                LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(cw, itemH);
                vlp.gravity = Gravity.CENTER_HORIZONTAL;
                if (i < list.size() - 1) vlp.bottomMargin = vGap;
                verticalCol.addView(card, vlp);
            } else {
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(cw, ch);
                clp.rightMargin = (i < list.size() - 1) ? gap : dp(isCompact ? 32 : 64);
                carouselRow.addView(card, clp);
            }
            cardViews.add(card);

            card.setOnClickListener(v -> {
                if (selectedIndex == idx) {
                    launchEntry(entry, (activeTab == TAB_GAMES) || entry.isGame);
                } else {
                    int dir = (idx > selectedIndex) ? 1 : -1;
                    selectedIndex = idx;
                    playSfx(sfxScrollId, 0.55f, dir > 0 ? 1.04f : 0.95f);
                    updateSelection(true, false, dir, false);
                }
            });

            loadCardArtAsync(entry, isWide, coverIv, logoIv, shadeV, iconIv, fallbackBox);
        }

        rebuildDots(isVerticalMode ? 0 : list.size());
        if (selectedIndex >= list.size()) selectedIndex = list.size() - 1;
        if (selectedIndex < 0) selectedIndex = 0;
        if (isVerticalMode) {
            verticalScroll.post(() -> {
                int vpH = verticalScroll.getHeight();
                int firstH = (!cardViews.isEmpty() && cardViews.get(0).getHeight() > 0)
                    ? cardViews.get(0).getHeight()
                    : dp(isCompact ? 84 : 120);
                verticalItemStride = firstH + vGap;
                int padY = Math.max(dp(24), (vpH - firstH) / 2);
                verticalCol.setPadding(dp(18), padY, dp(22), padY);
                verticalScroll.post(() -> updateSelection(false, false, 0, false));
            });
        } else {
            carouselScroll.post(() -> updateSelection(false, false, 0, false));
        }
    }

    private void loadCardArtAsync(final AppEntry entry, final boolean isWide,
                                  final ImageView coverIv, final ImageView logoIv,
                                  final View shadeV, final ImageView iconIv,
                                  final View fallbackBox) {
        pool.execute(() -> {
            ArtworkScraper.MediaPaths m = entry.media;
            boolean isLogoCard = false;
            try {
                Object parent = coverIv.getParent();
                if (parent instanceof View) {
                    isLogoCard = "logo_card".equals(((View) parent).getTag());
                }
            } catch (Throwable ignored) {}

            if (isLogoCard && m.logo != null) {
                String lk = "cardlogo:" + m.logo;
                Bitmap logoBmp = coverCache.get(lk);
                if (logoBmp == null) {
                    Bitmap raw = decodeSampled(m.logo, 640, 320, true);
                    logoBmp = trimTransparentPadding(raw);
                    if (logoBmp != null) coverCache.put(lk, logoBmp);
                }
                final Bitmap fLogoOnly = logoBmp;
                if (fLogoOnly != null) {
                    ui.post(() -> {
                        if (needsReloadOnStart) return;
                        coverIv.setVisibility(View.GONE);
                        shadeV.setVisibility(View.GONE);
                        fallbackBox.setVisibility(View.GONE);
                        logoIv.setImageBitmap(fLogoOnly);
                        logoIv.setVisibility(View.VISIBLE);
                    });
                    return;
                }
            }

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
                    final int brandCol;
                    Integer cachedBrand = accentCache.get("icon:" + entry.pkg);
                    if (cachedBrand != null) {
                        brandCol = cachedBrand;
                    } else {
                        Bitmap tiny = drawableToSmallBitmap(icon, 48);
                        brandCol = (tiny != null) ? extractAccentColor(tiny) : COL_STEAM_BLUE;
                        if (tiny != null) tiny.recycle();
                        accentCache.put("icon:" + entry.pkg, brandCol);
                    }
                    final int topBg = blendColor(Color.parseColor("#0B1018"), brandCol, 0.34f);
                    final int botBg = blendColor(Color.parseColor("#090D14"), brandCol, 0.14f);
                    final View iconGlow = fallbackBox.findViewWithTag("icon_glow");
                    ui.post(() -> {
                        if (needsReloadOnStart) return;
                        shadeV.setVisibility(View.GONE);
                        logoIv.setVisibility(View.GONE);
                        fallbackBox.setBackground(new GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            new int[] { topBg, botBg }
                        ));
                        if (iconGlow != null) {
                            GradientDrawable radial = new GradientDrawable();
                            radial.setGradientType(GradientDrawable.RADIAL_GRADIENT);
                            int glowPx = (iconGlow.getLayoutParams() != null && iconGlow.getLayoutParams().width > 0)
                                ? iconGlow.getLayoutParams().width
                                : dp(isCompact ? 110 : 180);
                            radial.setGradientRadius(glowPx * 0.5f);
                            radial.setColors(new int[] {
                                Color.argb(95, Color.red(brandCol), Color.green(brandCol), Color.blue(brandCol)),
                                Color.TRANSPARENT
                            });
                            iconGlow.setBackground(radial);
                        }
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
        boolean isVertNow = (DeXAutoService.getLibraryLayout(this) == 1)
            && (verticalStage != null && verticalStage.getVisibility() == View.VISIBLE);

        // Depth-of-field spring lift on cards (and pure floating aura for Clear Logo cards)
        for (int i = 0; i < cardViews.size(); i++) {
            FrameLayout card = cardViews.get(i);
            boolean isLogoCard = "logo_card".equals(card.getTag());
            View border = card.findViewWithTag("border");
            View logoAura = card.findViewWithTag("logo_aura");
            int dist = Math.abs(i - selectedIndex);
            boolean sel = (dist == 0);
            float tScale;
            float tTransX;
            float tTransY;
            float tAlpha;
            if (isVertNow) {
                tScale = isLogoCard
                    ? (sel ? 1.18f : (dist == 1 ? 0.82f : 0.66f))
                    : (sel ? 1.08f : (dist == 1 ? 0.90f : 0.80f));
                tAlpha = isLogoCard
                    ? (sel ? 1.0f : (dist == 1 ? 0.54f : 0.28f))
                    : (sel ? 1.0f : (dist == 1 ? 0.68f : 0.42f));
                tTransX = sel ? dp(isCompact ? 10 : 18) : (dist == 1 ? 0f : -dp(isCompact ? 6 : 10));
                tTransY = 0f;
            } else {
                tScale = isLogoCard
                    ? (sel ? 1.16f : (dist == 1 ? 0.86f : 0.76f))
                    : (sel ? 1.09f : (dist == 1 ? 0.97f : 0.93f));
                tTransX = 0f;
                tTransY = isLogoCard
                    ? (sel ? -dp(isCompact ? 6 : 10) : 0f)
                    : (sel ? -dp(liftDp) : (dist == 1 ? 0f : dp(sinkDp)));
                tAlpha = isLogoCard
                    ? (sel ? 1.0f : (dist == 1 ? 0.62f : 0.42f))
                    : (sel ? 1.0f : (dist == 1 ? 0.84f : 0.66f));
            }

            card.animate().cancel();
            if (smooth) {
                card.animate()
                    .scaleX(tScale)
                    .scaleY(tScale)
                    .translationX(tTransX)
                    .translationY(tTransY)
                    .alpha(tAlpha)
                    .setDuration(cardDur)
                    .setInterpolator((sel && !fast) ? new OvershootInterpolator(1.25f) : new DecelerateInterpolator(1.8f))
                    .start();
            } else {
                card.setScaleX(tScale);
                card.setScaleY(tScale);
                card.setTranslationX(tTransX);
                card.setTranslationY(tTransY);
                card.setAlpha(tAlpha);
            }
            if (isLogoCard) {
                card.setElevation(0f);
                if (logoAura != null) {
                    if (sel) {
                        GradientDrawable radial = new GradientDrawable();
                        radial.setGradientType(GradientDrawable.RADIAL_GRADIENT);
                        radial.setGradientRadius(dp(isCompact ? 85 : 130));
                        radial.setColors(new int[] {
                            Color.argb(78, Color.red(currentAccentColor), Color.green(currentAccentColor), Color.blue(currentAccentColor)),
                            Color.TRANSPARENT
                        });
                        logoAura.setBackground(radial);
                    }
                    logoAura.animate().cancel();
                    if (smooth) logoAura.animate().alpha(sel ? 1f : 0f).setDuration(cardDur).start();
                    else logoAura.setAlpha(sel ? 1f : 0f);
                }
            } else {
                card.setElevation(sel ? dp(22) : (dist == 1 ? dp(6) : dp(2)));
                if (border != null) {
                    border.setBackground(sel
                        ? roundBg(Color.TRANSPARENT, CARD_RADIUS_DP, COL_TEXT, isCompact ? 2 : 3)
                        : roundBg(Color.TRANSPARENT, CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));
                }
            }
        }

        // Custom smooth scroll (Horizontal OR Vertical Carousel)
        final FrameLayout target = cardViews.get(selectedIndex);
        if (isVertNow) {
            int scrollH = verticalScroll.getHeight();
            if (scrollH > 0) {
                int maxScroll = Math.max(0, verticalCol.getHeight() - scrollH);
                int destY = target.getTop() - (scrollH - target.getHeight()) / 2;
                if (destY < 0) destY = 0;
                if (destY > maxScroll) destY = maxScroll;
                if (scrollAnim != null) scrollAnim.cancel();
                if (smooth) {
                    int startY = verticalScroll.getScrollY();
                    long sDur = wrapped ? 310L : (fast ? 125L : 230L);
                    scrollAnim = ValueAnimator.ofInt(startY, destY);
                    scrollAnim.setDuration(sDur);
                    scrollAnim.setInterpolator(new DecelerateInterpolator(2.2f));
                    scrollAnim.addUpdateListener(a -> verticalScroll.scrollTo(0, (Integer) a.getAnimatedValue()));
                    scrollAnim.start();
                } else {
                    verticalScroll.scrollTo(0, destY);
                }
            }
        } else {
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
        }

        if (shelfCountView != null) {
            shelfCountView.setText((selectedIndex + 1) + " / " + list.size());
        }

        // Directional slide-fade on hero detail block
        heroTagView.setText(cur.tag);
        heroTagView.setTextColor(cur.tagColor);
        heroTitleView.setText(cur.title);
        updateHeroSubStatus(cur);
        updateHeroLogo(cur);
        updateDynamicAccentFor(cur);
        if (smooth && !fast && dir != 0 && heroLeft != null) {
            heroLeft.animate().cancel();
            if (isVertNow) {
                heroLeft.setTranslationX(0f);
                heroLeft.setTranslationY(dir * dp(16));
            } else {
                heroLeft.setTranslationY(0f);
                heroLeft.setTranslationX(dir * dp(20));
            }
            heroLeft.setAlpha(0.25f);
            heroLeft.animate()
                .translationX(0f)
                .translationY(0f)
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
            heroLeft.setTranslationY(0f);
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
        schedulePreviewVideo(entry);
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
                if (DeXAutoService.isDynamicAccent(MainActivity.this)) {
                    int c = extractAccentColor(bmp);
                    accentCache.put("art:" + entry.pkg, c);
                }
                ui.post(() -> {
                    if (!needsReloadOnStart && path.equals(lastBgKey)) {
                        crossFadeBg(bmp, dir);
                        if (DeXAutoService.isDynamicAccent(MainActivity.this)) {
                            Integer ac = accentCache.get("art:" + entry.pkg);
                            if (ac != null) applyAccentColor(ac);
                        }
                    }
                });
            }
        });
    }

    private void updateHeroLogo(final AppEntry entry) {
        if (heroLogoView == null || heroTitleView == null) return;
        // Clear logos now live directly in the carousel; hero always displays crisp game title text
        lastHeroLogoKey = null;
        heroLogoView.setVisibility(View.GONE);
        heroTitleView.setVisibility(View.VISIBLE);
    }

    private Bitmap trimTransparentPadding(Bitmap src) {
        if (src == null) return null;
        try {
            int w = src.getWidth();
            int h = src.getHeight();
            if (w <= 4 || h <= 4) return src;
            int[] pixels = new int[w * h];
            src.getPixels(pixels, 0, w, 0, 0, w, h);

            int minX = w, minY = h, maxX = -1, maxY = -1;
            for (int y = 0; y < h; y++) {
                int row = y * w;
                for (int x = 0; x < w; x++) {
                    if (Color.alpha(pixels[row + x]) > 12) {
                        if (x < minX) minX = x;
                        if (x > maxX) maxX = x;
                        if (y < minY) minY = y;
                        if (y > maxY) maxY = y;
                    }
                }
            }
            if (maxX < minX || maxY < minY) return src;
            // Small safety margin so anti-aliased edges stay crisp
            minX = Math.max(0, minX - 2);
            minY = Math.max(0, minY - 2);
            maxX = Math.min(w - 1, maxX + 2);
            maxY = Math.min(h - 1, maxY + 2);
            int nw = maxX - minX + 1;
            int nh = maxY - minY + 1;
            if (nw >= w - 4 && nh >= h - 4) return src;
            Bitmap trimmed = Bitmap.createBitmap(src, minX, minY, nw, nh);
            if (trimmed != src) src.recycle();
            return trimmed;
        } catch (Throwable t) {
            return src;
        }
    }

    private void updateDynamicAccentFor(final AppEntry entry) {
        if (!DeXAutoService.isDynamicAccent(this)) {
            applyAccentColor(COL_STEAM_BLUE);
            return;
        }
        Integer ac = accentCache.get("art:" + entry.pkg);
        if (ac == null) ac = accentCache.get("icon:" + entry.pkg);
        if (ac != null) {
            applyAccentColor(ac);
            return;
        }
        final String artPath = (entry.media.portraitGrid != null) ? entry.media.portraitGrid
            : ((entry.media.wideGrid != null) ? entry.media.wideGrid : entry.media.heroBg);
        if (artPath != null) {
            pool.execute(() -> {
                Bitmap b = decodeSampled(artPath, 160, 160, false);
                if (b != null) {
                    final int col = extractAccentColor(b);
                    b.recycle();
                    accentCache.put("art:" + entry.pkg, col);
                    ui.post(() -> {
                        AppEntry cur = getSelectedEntry();
                        if (cur != null && cur.pkg.equals(entry.pkg) && DeXAutoService.isDynamicAccent(MainActivity.this)) {
                            applyAccentColor(col);
                        }
                    });
                }
            });
        } else {
            applyAccentColor(entry.tagColor != 0 ? entry.tagColor : COL_STEAM_BLUE);
        }
    }

    private void applyAccentColor(int targetColor) {
        if (accentColorAnim != null) accentColorAnim.cancel();
        if (targetColor == currentAccentColor) {
            applyAccentColorImmediate(targetColor);
            return;
        }
        final int startColor = currentAccentColor;
        final ArgbEvaluator eval = new ArgbEvaluator();
        accentColorAnim = ValueAnimator.ofFloat(0f, 1f);
        accentColorAnim.setDuration(300L);
        accentColorAnim.setInterpolator(new DecelerateInterpolator(1.6f));
        accentColorAnim.addUpdateListener(a -> {
            int c = (Integer) eval.evaluate((Float) a.getAnimatedValue(), startColor, targetColor);
            applyAccentColorImmediate(c);
        });
        accentColorAnim.start();
    }

    private void applyAccentColorImmediate(int color) {
        currentAccentColor = color;
        if (ambientGlowOrb != null) {
            ambientGlowOrb.setBackground(makeGlowOrb(color));
        }
        if (topAccentBar != null) {
            int fade = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color));
            topAccentBar.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] { fade, color, fade }
            ));
        }
        if (liveBackdrop != null) {
            liveBackdrop.setAccentColor(color);
        }
        if (tabIndicator != null) {
            tabIndicator.setBackground(roundBg(color, 2, 0, 0));
        }
        updateTabVisuals();
        updateDots();
    }

    private Bitmap drawableToSmallBitmap(Drawable d, int size) {
        if (d == null) return null;
        try {
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            d.setBounds(0, 0, size, size);
            d.draw(c);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    private int extractAccentColor(Bitmap bmp) {
        if (bmp == null) return COL_STEAM_BLUE;
        try {
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            if (w <= 0 || h <= 0) return COL_STEAM_BLUE;
            float[] hsv = new float[3];
            float bestScore = -1f;
            int bestCol = COL_STEAM_BLUE;
            int grid = 12;
            for (int gy = 0; gy < grid; gy++) {
                int y = Math.min(h - 1, (gy * h) / grid + h / (grid * 2));
                for (int gx = 0; gx < grid; gx++) {
                    int x = Math.min(w - 1, (gx * w) / grid + w / (grid * 2));
                    int p = bmp.getPixel(x, y);
                    if (Color.alpha(p) < 128) continue;
                    Color.colorToHSV(p, hsv);
                    float sat = hsv[1];
                    float val = hsv[2];
                    if (sat < 0.22f || val < 0.20f || val > 0.96f) continue;
                    float score = sat * val * (1f - Math.abs(val - 0.65f) * 0.5f);
                    if (score > bestScore) {
                        bestScore = score;
                        bestCol = p;
                    }
                }
            }
            if (bestScore < 0f) return COL_STEAM_BLUE;
            Color.colorToHSV(bestCol, hsv);
            hsv[1] = Math.max(0.45f, Math.min(0.85f, hsv[1]));
            hsv[2] = Math.max(0.68f, Math.min(0.95f, hsv[2]));
            return Color.HSVToColor(hsv);
        } catch (Throwable t) {
            return COL_STEAM_BLUE;
        }
    }

    private int blendColor(int c1, int c2, float ratio) {
        float inv = 1f - ratio;
        int r = Math.round(Color.red(c1) * inv + Color.red(c2) * ratio);
        int g = Math.round(Color.green(c1) * inv + Color.green(c2) * ratio);
        int b = Math.round(Color.blue(c1) * inv + Color.blue(c2) * ratio);
        return Color.rgb(r, g, b);
    }

    private void crossFadeBg(Bitmap bmp, int dir) {
        bgToggle = !bgToggle;
        ImageView in = bgToggle ? bgViewA : bgViewB;
        ImageView out = bgToggle ? bgViewB : bgViewA;
        in.animate().cancel();
        out.animate().cancel();
        in.setImageBitmap(bmp);
        in.setAlpha(0f);
        in.animate()
            .alpha(0.72f)
            .setDuration(340)
            .setInterpolator(new DecelerateInterpolator(1.6f))
            .start();
        out.animate().alpha(0f).setDuration(240).start();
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
            launchEntry(e, (activeTab == TAB_GAMES) || e.isGame);
        }
    }

    private void launchEntry(AppEntry e, boolean autoFullscreen) {
        if (e == null) return;
        stopPreviewVideo();
        GameMetadata.LaunchSettings ls = GameMetadata.getLaunchSettings(this, e.pkg);
        boolean effFs = (ls.fullscreen == 1) ? true : ((ls.fullscreen == 0) ? false : autoFullscreen);
        applyPerGameOverrides(ls);

        if (e.romPath != null && e.emulatorPkg != null) {
            try {
                Intent intent = RomScanner.buildLaunchIntent(this, e.emulatorPkg, e.romPath, e.tag);
                playSfx(sfxLaunchId, 0.68f, 1.0f);
                DeXAutoService.recordGameLaunched(this, e.pkg);
                needsResortOnResume = true;
                ActivityOptions opts = ActivityOptions.makeBasic();
                Display d = getDisplay();
                if (d != null) {
                    opts.setLaunchDisplayId(d.getDisplayId());
                    if (effFs && d.getDisplayId() != Display.DEFAULT_DISPLAY) {
                        DeXAutoService.armGameFullscreen(e.emulatorPkg, d.getDisplayId());
                    }
                }
                playLaunchZoomEffect();
                startActivity(intent, opts.toBundle());
            } catch (Throwable t) {
                restorePerGameOverrides();
                Toast.makeText(this, e.tag + " launch error: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
            return;
        }
        launchPackage(e.pkg, effFs);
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
            playLaunchZoomEffect();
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

        TextView importBtn = new TextView(this);
        importBtn.setText("IMPORT .MP4");
        importBtn.setTextColor(COL_STEAM_ICE);
        importBtn.setTypeface(Typeface.DEFAULT_BOLD);
        importBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 11.5f);
        importBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        importBtn.setBackground(roundBg(Color.parseColor("#FF182434"), 4, COL_STEAM_BLUE, 1));
        importBtn.setFocusable(false);
        importBtn.setFocusableInTouchMode(false);
        importBtn.setDefaultFocusHighlightEnabled(false);
        importBtn.setOnClickListener(v -> openLocalWallpaperPicker());
        LinearLayout.LayoutParams ibLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ibLp.rightMargin = dp(8);
        hdr.addView(importBtn, ibLp);

        TextView closeBtn = new TextView(this);
        closeBtn.setText("CLOSE");
        closeBtn.setTextColor(COL_TEXT);
        closeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 11.5f);
        closeBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        closeBtn.setBackground(roundBg(Color.parseColor("#FF1F2A38"), 4, COL_STEAM_HAIRLINE, 1));
        closeBtn.setFocusable(false);
        closeBtn.setFocusableInTouchMode(false);
        closeBtn.setDefaultFocusHighlightEnabled(false);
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
                    + "   L1 / R1: Category   " + BULLET + "   Circle: Back"
                : "D-Pad: Browse   " + BULLET + "   A: Download & Apply   " + BULLET
                    + "   LB / RB: Category   " + BULLET + "   B: Back");
        }
        playSfx(sfxMenuOpenId, 0.52f, 1.0f);
        wpOverlay.setAlpha(0f);
        wpOverlay.setVisibility(View.VISIBLE);
        syncOverlayBackdropBlur();
        wpOverlay.animate().alpha(1f).setDuration(180).start();
        fetchWallpaperCategory(wpCatIndex);
    }

    private void closeWallpaperPicker() {
        closeWallpaperPicker(true);
    }

    private void closeWallpaperPicker(boolean returnToPrevMenu) {
        if (wpDownloading) {
            wpCancelFlag.set(true);
            wpDownloading = false;
        }
        if (wpOpen) {
            playSfx(sfxMenuBackId, 0.48f, 1.0f);
        }
        boolean reopenMenu = returnToPrevMenu && wpReturnToMenu;
        wpReturnToMenu = false;
        wpOpen = false;
        wpFetchGen++;
        if (wpProgressWrap != null) wpProgressWrap.setVisibility(View.GONE);
        if (wpOverlay != null) wpOverlay.setVisibility(View.GONE);
        if (wpThumbCache != null) wpThumbCache.evictAll();
        if (reopenMenu && menuOverlay != null) {
            menuOpen = true;
            menuScreen = wpReturnScreen;
            menuRootIndex = wpReturnRootIndex;
            menuIndex = wpReturnIndex;
            updateTelemetry();
            renderMenuScreen(-1);
            menuOverlay.setAlpha(1f);
            menuCard.setTranslationX(0f);
            menuOverlay.setVisibility(View.VISIBLE);
        }
        syncOverlayBackdropBlur();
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
                    if ((wpOpen || artOpen) && url.equals(iv.getTag())) {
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
            closeWallpaperPicker(false);
            restartLauncher(true);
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
                    closeWallpaperPicker(false);
                    restartLauncher(true);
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

    private void fastJump(int dir) {
        List<AppEntry> list = activeList();
        int n = list.size();
        if (n <= 1) return;
        int sortMode = DeXAutoService.getSortMode(this);
        int target;
        if (sortMode == 2 || activeTab == TAB_ALL_APPS) {
            char curCh = list.get(selectedIndex).title.isEmpty() ? ' '
                : Character.toUpperCase(list.get(selectedIndex).title.charAt(0));
            target = selectedIndex;
            int step = dir > 0 ? 1 : -1;
            for (int i = 1; i <= n; i++) {
                int idx = (selectedIndex + step * i + n) % n;
                char ch = list.get(idx).title.isEmpty() ? ' '
                    : Character.toUpperCase(list.get(idx).title.charAt(0));
                if (ch != curCh) {
                    target = idx;
                    break;
                }
            }
            if (target == selectedIndex) {
                target = (selectedIndex + dir * 5 + n) % n;
            }
        } else {
            target = (selectedIndex + dir * 5 + n) % n;
        }
        selectedIndex = target;
        playSfx(sfxTabId, 0.44f, dir > 0 ? 1.06f : 0.94f);
        updateSelection(true, true, dir, false);
    }

    private void adjustFocusedMenuSlider(int dir) {
        if (menuIndex < 0 || menuIndex >= menuEntries.size()) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastSliderStepMs < 110L) return;
        lastSliderStepMs = now;
        String id = menuEntries.get(menuIndex).id;
        if ("vol_slider".equals(id)) {
            stepVolume(dir);
            updateMenuVisuals();
        } else if ("bright_slider".equals(id)) {
            stepBrightness(dir);
            updateMenuVisuals();
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int rawKc = event.getKeyCode();
        int action = event.getAction();
        int kc = ControllerMapper.translateKeyCode(this, rawKc);

        if (activeBootSplash != null) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_BUTTON_B
                    || kc == KeyEvent.KEYCODE_ENTER || kc == KeyEvent.KEYCODE_DPAD_CENTER
                    || kc == KeyEvent.KEYCODE_BUTTON_START) {
                    activeBootSplash.dismissFast();
                }
            }
            return true;
        }

        if (artOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) closeArtPicker();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_L1 && event.getRepeatCount() == 0) {
                    if (artEntry != null) loadArtSlot((artSlotIdx + 2) % 3);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_R1 && event.getRepeatCount() == 0) {
                    if (artEntry != null) loadArtSlot((artSlotIdx + 1) % 3);
                    return true;
                }
            }
            return super.dispatchKeyEvent(event);
        }

        if (mediaOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) closeMediaViewer();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_BUTTON_L1) {
                    if (event.getRepeatCount() == 0) stepMediaViewer(-1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_RIGHT || kc == KeyEvent.KEYCODE_BUTTON_R1) {
                    if (event.getRepeatCount() == 0) stepMediaViewer(1);
                    return true;
                }
            }
            return true;
        }
        if (statsOpen) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                && (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE)) {
                closeStatsOverlay();
                return true;
            }
            return super.dispatchKeyEvent(event);
        }
        if (searchOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) closeSearchOverlay();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN && !searchResults.isEmpty()) {
                    searchFocusIdx = Math.min(searchResults.size() - 1, searchFocusIdx + 1);
                    updateSearchFocusVisuals();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_UP && !searchResults.isEmpty()) {
                    searchFocusIdx = Math.max(0, searchFocusIdx - 1);
                    updateSearchFocusVisuals();
                    return true;
                }
                if ((kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_ENTER) && !searchResults.isEmpty() && event.getRepeatCount() == 0) {
                    AppEntry pick = searchResults.get(Math.max(0, Math.min(searchFocusIdx, searchResults.size() - 1)));
                    closeSearchOverlay();
                    launchEntry(pick, pick.isGame);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_X && !searchResults.isEmpty() && event.getRepeatCount() == 0) {
                    AppEntry pick = searchResults.get(Math.max(0, Math.min(searchFocusIdx, searchResults.size() - 1)));
                    closeSearchOverlay();
                    openGameDetails(pick);
                    return true;
                }
            }
            return super.dispatchKeyEvent(event);
        }
        if (detailOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) {
                        if (detailLaunchSubmenu) {
                            detailLaunchSubmenu = false;
                            detailFocusIdx = 0;
                            playSfx(sfxMenuBackId, 0.45f, 1.0f);
                            renderDetailOptions();
                            updateDetailOptionFocus(true);
                            slideDetailOptionsWrap(-1);
                        } else {
                            closeGameDetails();
                        }
                    }
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_UP) {
                    stepDetailFocus(-1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN) {
                    stepDetailFocus(1);
                    return true;
                }
                if (detailLaunchSubmenu && detailFocusIdx >= 0
                    && (kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                    adjustDetailLaunchOption(detailFocusIdx, kc == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                    return true;
                }
                if ((kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER)
                    && event.getRepeatCount() == 0) {
                    executeDetailOption(detailFocusIdx);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_SELECT && event.getRepeatCount() == 0 && detailEntry != null) {
                    boolean added = DeXAutoService.toggleFavorite(this, detailEntry.pkg);
                    refreshDetailFavButton();
                    renderDetailOptions();
                    Toast.makeText(this, added ? "Pinned to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
                    rebuildFilteredLists();
                    rebuildCarousel();
                    return true;
                }
            }
            return true;
        }

        // Hold-Select shortcut for Game Details (short-press still toggles Favorite)
        if (!wpOpen && !menuOpen && kc == KeyEvent.KEYCODE_BUTTON_SELECT
            && ControllerMapper.isHoldSelectDetails(this)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                selectDown = true;
                selectHoldFired = false;
                ui.removeCallbacks(selectHoldRunnable);
                ui.postDelayed(selectHoldRunnable, 480L);
                return true;
            } else if (action == KeyEvent.ACTION_UP) {
                ui.removeCallbacks(selectHoldRunnable);
                boolean wasFired = selectHoldFired;
                selectDown = false;
                selectHoldFired = false;
                if (!wasFired) toggleFavoriteSelected();
                return true;
            }
            return true;
        }

        boolean isVertLayout = DeXAutoService.getLibraryLayout(this) == 1;
        if (!wpOpen && !menuOpen) {
            int dir = 0;
            if (!isVertLayout && (kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                dir = (kc == KeyEvent.KEYCODE_DPAD_RIGHT) ? 1 : -1;
            } else if (isVertLayout && (kc == KeyEvent.KEYCODE_DPAD_UP || kc == KeyEvent.KEYCODE_DPAD_DOWN)) {
                dir = (kc == KeyEvent.KEYCODE_DPAD_DOWN) ? 1 : -1;
            }
            if (dir != 0) {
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
                if (kc == KeyEvent.KEYCODE_DPAD_LEFT) { adjustFocusedMenuSlider(-1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_RIGHT) { adjustFocusedMenuSlider(1); return true; }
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
            if (kc == KeyEvent.KEYCODE_BUTTON_L2) {
                if (event.getRepeatCount() == 0) fastJump(-1);
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_R2) {
                if (event.getRepeatCount() == 0) fastJump(1);
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER) {
                if (event.getRepeatCount() == 0) launchSelected();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_X) {
                if (event.getRepeatCount() == 0) {
                    if (hasExternalDisplayConnected()) toggleAudioOutput();
                    else openGameDetails(getSelectedEntry());
                }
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
            if (kc == KeyEvent.KEYCODE_SEARCH || kc == KeyEvent.KEYCODE_BUTTON_THUMBL) {
                if (event.getRepeatCount() == 0) openSearchOverlay();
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
            if (mediaOpen || statsOpen || searchOpen) {
                return true;
            }
            if (detailOpen) {
                if (hy < -0.50f || ly < -0.50f) { stepDetailFocus(-1); return true; }
                if (hy > 0.50f || ly > 0.50f) { stepDetailFocus(1); return true; }
                if (detailLaunchSubmenu && detailFocusIdx >= 0) {
                    long now = SystemClock.uptimeMillis();
                    if (now - lastDetailNavMs >= 160L) {
                        if (hx < -0.50f || lx < -0.50f) {
                            lastDetailNavMs = now;
                            adjustDetailLaunchOption(detailFocusIdx, -1);
                        } else if (hx > 0.50f || lx > 0.50f) {
                            lastDetailNavMs = now;
                            adjustDetailLaunchOption(detailFocusIdx, 1);
                        }
                    }
                }
                return true;
            }
            if (menuOpen) {
                if (hy < -0.50f || ly < -0.50f) { stepMenu(-1); return true; }
                if (hy > 0.50f || ly > 0.50f) { stepMenu(1); return true; }
                if (hx < -0.50f || lx < -0.50f) { adjustFocusedMenuSlider(-1); return true; }
                if (hx > 0.50f || lx > 0.50f) { adjustFocusedMenuSlider(1); return true; }
                return true;
            }

            float lt = Math.max(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE));
            float rt = Math.max(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS));
            if (lt > 0.55f && !l2Held) {
                l2Held = true;
                fastJump(-1);
                return true;
            } else if (lt < 0.25f) {
                l2Held = false;
            }
            if (rt > 0.55f && !r2Held) {
                r2Held = true;
                fastJump(1);
                return true;
            } else if (rt < 0.25f) {
                r2Held = false;
            }

            int newDir = 0;
            if (DeXAutoService.getLibraryLayout(this) == 1) {
                if (hy < -0.50f || ly < -0.50f) newDir = -1;
                else if (hy > 0.50f || ly > 0.50f) newDir = 1;
            } else {
                if (hx < -0.50f || lx < -0.50f) newDir = -1;
                else if (hx > 0.50f || lx > 0.50f) newDir = 1;
            }

            if (newDir != stickHoldDir) {
                stickHoldDir = newDir;
                if (newDir != 0) startHoldScroll(newDir);
                else stopHoldScroll();
            }
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    // =========================================================================
    // v6.0 — Preview Trailers, Per-Game Overrides, Game Details,
    //        Manual Artwork Picker, ScreenScraper Setup & Controller Remapping
    // =========================================================================

    private void schedulePreviewVideo(final AppEntry entry) {
        stopPreviewVideo();
        if (entry == null || !DeXAutoService.isPreviewVideosEnabled(this)) return;
        if (menuOpen || wpOpen || detailOpen || artOpen || activeBootSplash != null) return;
        final String vPath = ArtworkScraper.resolveVideo(entry.pkg);
        if (vPath == null) return;
        pendingPreviewRunnable = () -> {
            if (previewVideoView == null || menuOpen || wpOpen || detailOpen || artOpen) return;
            AppEntry cur = getSelectedEntry();
            if (cur == null || !entry.pkg.equals(cur.pkg)) return;
            activePreviewPath = vPath;
            previewVideoView.setVideoPath(vPath);
            previewVideoView.setVisibility(View.VISIBLE);
            previewVideoView.setAlpha(0f);
            previewVideoView.setPlaying(true);
            previewVideoView.animate().alpha(0.82f).setDuration(420L).start();
        };
        ui.postDelayed(pendingPreviewRunnable, 5000L);
    }

    private void stopPreviewVideo() {
        if (pendingPreviewRunnable != null) {
            ui.removeCallbacks(pendingPreviewRunnable);
            pendingPreviewRunnable = null;
        }
        if (previewVideoView != null) {
            previewVideoView.animate().cancel();
            previewVideoView.setAlpha(0f);
            previewVideoView.setPlaying(false);
            previewVideoView.releasePlayer();
            previewVideoView.setVisibility(View.GONE);
        }
        activePreviewPath = null;
    }

    private void applyPerGameOverrides(GameMetadata.LaunchSettings ls) {
        if (ls == null || !ls.hasAnyOverride()) return;
        if (ls.audio != -1 && isDexBuild() && hasManifestPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS)) {
            savedGlobalAudio = readAudioMode();
            restoreAudioOnResume = true;
            try {
                Settings.Global.putInt(getContentResolver(), KEY_EXT_AUDIO, ls.audio);
            } catch (Throwable ignored) {}
        }
        if (ls.glyphs != -1) {
            savedGlobalGlyph = DeXAutoService.getGlyphMode(this);
            restoreGlyphOnResume = true;
            DeXAutoService.setGlyphMode(this, ls.glyphs);
        }
        if (ls.brightness != -1) {
            savedGlobalBrightness = DeXAutoService.getSavedBrightness(this);
            restoreBrightnessOnResume = true;
            DeXAutoService.setSavedBrightness(this, ls.brightness);
            applySavedBrightness();
        }
    }

    private void restorePerGameOverrides() {
        if (restoreAudioOnResume) {
            restoreAudioOnResume = false;
            try {
                Settings.Global.putInt(getContentResolver(), KEY_EXT_AUDIO, savedGlobalAudio);
            } catch (Throwable ignored) {}
        }
        if (restoreGlyphOnResume) {
            restoreGlyphOnResume = false;
            DeXAutoService.setGlyphMode(this, savedGlobalGlyph);
            detectController();
            updateControllerGlyphs();
        }
        if (restoreBrightnessOnResume) {
            restoreBrightnessOnResume = false;
            DeXAutoService.setSavedBrightness(this, savedGlobalBrightness);
            applySavedBrightness();
        }
    }

    // --- Game Details / Rich Metadata Overlay ---

    private FrameLayout buildGameDetailsOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#9905080E"));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setDefaultFocusHighlightEnabled(false);
        overlay.setOnClickListener(v -> closeGameDetails());

        LinearLayout card = new LinearLayout(this);
        detailCard = card;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setFocusable(false);
        card.setDefaultFocusHighlightEnabled(false);
        card.setBackground(roundBg(Color.parseColor("#DC0E1520"), 16, Color.parseColor("#38FFFFFF"), 1));
        card.setElevation(dp(24));
        int pad = dp(isCompact ? 14 : 24);
        card.setPadding(pad, pad, pad, pad);

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
            isCompact ? ViewGroup.LayoutParams.MATCH_PARENT : dp(880),
            ViewGroup.LayoutParams.MATCH_PARENT);
        clp.gravity = Gravity.CENTER;
        int m = dp(isCompact ? 10 : 24);
        clp.setMargins(m, m, m, m);
        overlay.addView(card, clp);

        // Cinematic hero-banner header container (cover + blended backdrop + full-width action row in portrait)
        final int hdrRad = dp(12);
        final LinearLayout headerContent = new LinearLayout(this);
        FrameLayout headerBox = new FrameLayout(this) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                measureChildWithMargins(headerContent, widthMeasureSpec, 0, heightMeasureSpec, 0);
                int w = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY
                    ? MeasureSpec.getSize(widthMeasureSpec) : headerContent.getMeasuredWidth();
                int h = headerContent.getMeasuredHeight();
                int exactW = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
                int exactH = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
                for (int i = 0; i < getChildCount(); i++) {
                    View c = getChildAt(i);
                    if (c != headerContent && c.getVisibility() != View.GONE) {
                        c.measure(exactW, exactH);
                    }
                }
                setMeasuredDimension(w, h);
            }
        };
        headerBox.setBackground(roundBg(Color.parseColor("#FF121A26"), 12, Color.parseColor("#28FFFFFF"), 1));
        headerBox.setClipToOutline(true);
        headerBox.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), hdrRad);
            }
        });
        card.addView(headerBox, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        detailHeroBannerIv = new ImageView(this);
        detailHeroBannerIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        detailHeroBannerIv.setAlpha(0.42f);
        detailHeroBannerIv.setVisibility(View.GONE);
        headerBox.addView(detailHeroBannerIv, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View hdrScrim = new View(this);
        hdrScrim.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { Color.parseColor("#38101721"), Color.parseColor("#E80E1520") }
        ));
        headerBox.addView(hdrScrim, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        headerContent.setOrientation(LinearLayout.VERTICAL);
        int hPad = dp(isCompact ? 12 : 16);
        headerContent.setPadding(hPad, hPad, hPad, hPad);
        headerBox.addView(headerContent, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Top header row: Cover thumbnail + info + close
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.TOP);
        headerContent.addView(top, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        detailCoverIv = new ImageView(this);
        detailCoverIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        detailCoverIv.setBackground(roundBg(Color.parseColor("#FF182230"), 8, Color.parseColor("#33FFFFFF"), 1));
        detailCoverIv.setClipToOutline(true);
        top.addView(detailCoverIv, new LinearLayout.LayoutParams(
            dp(isCompact ? 86 : 128), dp(isCompact ? 124 : 182)));

        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        icLp.leftMargin = dp(isCompact ? 12 : 20);
        top.addView(infoCol, icLp);

        detailTitleTv = new TextView(this);
        detailTitleTv.setTextColor(COL_TEXT);
        detailTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailTitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 18 : 25);
        detailTitleTv.setMaxLines(2);
        detailTitleTv.setEllipsize(TextUtils.TruncateAt.END);
        detailTitleTv.setShadowLayer(10f, 0f, 2f, Color.parseColor("#CC000000"));
        infoCol.addView(detailTitleTv);

        detailMetaTv = new TextView(this);
        detailMetaTv.setTextColor(COL_STEAM_ICE);
        detailMetaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 11 : 13);
        detailMetaTv.setPadding(0, dp(4), 0, 0);
        infoCol.addView(detailMetaTv);

        detailPlaytimeTv = new TextView(this);
        detailPlaytimeTv.setTextColor(Color.parseColor("#CBD5E1"));
        detailPlaytimeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12);
        detailPlaytimeTv.setPadding(0, dp(4), 0, dp(8));
        infoCol.addView(detailPlaytimeTv);

        // Action pills row (full-width below cover in portrait so nothing ever clips!)
        HorizontalScrollView actionsScroll = new HorizontalScrollView(this);
        actionsScroll.setHorizontalScrollBarEnabled(false);
        actionsScroll.setFocusable(false);
        actionsScroll.setDefaultFocusHighlightEnabled(false);
        if (isPortrait) {
            LinearLayout.LayoutParams asLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            asLp.topMargin = dp(12);
            headerContent.addView(actionsScroll, asLp);
        } else {
            infoCol.addView(actionsScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actionsScroll.addView(actions, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        detailPlayBtn = makeDetailActionBtn(PLAY + "  PLAY", COL_GREEN, v -> {
            AppEntry e = detailEntry;
            closeGameDetails();
            if (e != null) launchEntry(e, (activeTab == TAB_GAMES) || e.isGame);
        });
        attachPressFeedback(detailPlayBtn);
        actions.addView(detailPlayBtn);

        detailFavBtn = makeDetailActionBtn("FAVORITE", Color.parseColor("#AA1E2B3C"), v -> {
            if (detailEntry == null) return;
            boolean added = DeXAutoService.toggleFavorite(this, detailEntry.pkg);
            refreshDetailFavButton();
            renderDetailOptions();
            Toast.makeText(this, added ? "Pinned to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
            rebuildFilteredLists();
            rebuildCarousel();
        });
        attachPressFeedback(detailFavBtn);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.leftMargin = dp(isCompact ? 6 : 8);
        actions.addView(detailFavBtn, flp);

        detailArtBtn = makeDetailActionBtn("ARTWORK", Color.parseColor("#AA1E2B3C"), v -> {
            AppEntry e = detailEntry;
            closeGameDetails();
            if (e != null) openArtPicker(e, 0);
        });
        attachPressFeedback(detailArtBtn);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.leftMargin = dp(isCompact ? 6 : 8);
        actions.addView(detailArtBtn, alp);

        detailScrapeBtn = makeDetailActionBtn("SCRAPE", Color.parseColor("#AA1E2B3C"), v -> {
            if (detailEntry != null) scrapeSingleGameFromDetails(detailEntry);
        });
        attachPressFeedback(detailScrapeBtn);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = dp(isCompact ? 6 : 8);
        actions.addView(detailScrapeBtn, slp);

        detailUpdateBtn = makeDetailActionBtn("UPDATE", Color.parseColor("#FFB45309"), v -> {
            if (detailEntry != null) handleGameUpdateAction(detailEntry);
        });
        attachPressFeedback(detailUpdateBtn);
        detailUpdateBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.leftMargin = dp(isCompact ? 6 : 8);
        actions.addView(detailUpdateBtn, ulp);

        TextView closeX = new TextView(this);
        closeX.setText("X");
        closeX.setTextColor(Color.parseColor("#CBD5E1"));
        closeX.setTypeface(Typeface.DEFAULT_BOLD);
        closeX.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        closeX.setPadding(dp(10), dp(4), dp(4), dp(4));
        closeX.setFocusable(false);
        closeX.setDefaultFocusHighlightEnabled(false);
        closeX.setOnClickListener(v -> closeGameDetails());
        top.addView(closeX);

        // Scrollable synopsis + screenshot + metadata sources + all per-game options
        detailScroll = new ScrollView(this);
        detailScroll.setVerticalScrollBarEnabled(false);
        detailScroll.setVerticalFadingEdgeEnabled(true);
        detailScroll.setFadingEdgeLength(dp(22));
        detailScroll.setFocusable(false);
        detailScroll.setDefaultFocusHighlightEnabled(false);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svLp.topMargin = dp(12);
        card.addView(detailScroll, svLp);

        LinearLayout bodyCol = new LinearLayout(this);
        bodyCol.setOrientation(LinearLayout.VERTICAL);
        detailScroll.addView(bodyCol);

        detailDescTv = new TextView(this);
        detailDescTv.setTextColor(Color.parseColor("#DCE3EC"));
        detailDescTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 12 : 14);
        detailDescTv.setLineSpacing(dp(2), 1.15f);
        bodyCol.addView(detailDescTv);

        detailShotsScroll = new HorizontalScrollView(this);
        detailShotsScroll.setHorizontalScrollBarEnabled(false);
        detailShotsScroll.setFocusable(false);
        detailShotsScroll.setDefaultFocusHighlightEnabled(false);
        LinearLayout.LayoutParams shotLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shotLp.topMargin = dp(12);
        bodyCol.addView(detailShotsScroll, shotLp);

        detailShotsRow = new LinearLayout(this);
        detailShotsRow.setOrientation(LinearLayout.HORIZONTAL);
        detailShotsRow.setGravity(Gravity.CENTER_VERTICAL);
        detailShotsScroll.addView(detailShotsRow);

        // RetroAchievements Card (visible only for retro ROM platforms)
        detailRaBox = new LinearLayout(this);
        detailRaBox.setOrientation(LinearLayout.VERTICAL);
        detailRaBox.setBackground(roundBg(Color.parseColor("#FF1B1911"), 8, Color.parseColor("#88FACC15"), 1));
        int raPad = dp(isCompact ? 10 : 14);
        detailRaBox.setPadding(raPad, dp(isCompact ? 8 : 10), raPad, dp(isCompact ? 8 : 10));
        LinearLayout.LayoutParams raLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        raLp.topMargin = dp(12);
        detailRaBox.setVisibility(View.GONE);
        bodyCol.addView(detailRaBox, raLp);

        LinearLayout raTop = new LinearLayout(this);
        raTop.setOrientation(LinearLayout.HORIZONTAL);
        raTop.setGravity(Gravity.CENTER_VERTICAL);
        detailRaBox.addView(raTop);

        detailRaTitleTv = new TextView(this);
        detailRaTitleTv.setText("RETROACHIEVEMENTS");
        detailRaTitleTv.setTextColor(Color.parseColor("#FFFACC15"));
        detailRaTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailRaTitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 11.5f);
        detailRaTitleTv.setLetterSpacing(0.08f);
        raTop.addView(detailRaTitleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        detailRaStatsTv = new TextView(this);
        detailRaStatsTv.setTextColor(COL_TEXT);
        detailRaStatsTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailRaStatsTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 11.5f);
        raTop.addView(detailRaStatsTv);

        detailRaSetupBtn = makeDetailActionBtn("SETUP", COL_STEAM_BLUE, v -> showRetroAchievementsDialog());
        detailRaSetupBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 10.5f);
        detailRaSetupBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams rbs = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rbs.leftMargin = dp(8);
        detailRaSetupBtn.setVisibility(View.GONE);
        raTop.addView(detailRaSetupBtn, rbs);

        LinearLayout raBar = new LinearLayout(this);
        raBar.setOrientation(LinearLayout.HORIZONTAL);
        raBar.setBackground(roundBg(Color.parseColor("#FF2E2A1C"), 4, 0, 0));
        LinearLayout.LayoutParams rblp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        rblp.topMargin = dp(6);
        detailRaBox.addView(raBar, rblp);
        detailRaBarFill = new View(this);
        detailRaBarFill.setBackground(roundBg(Color.parseColor("#FFFACC15"), 4, 0, 0));
        detailRaBarEmpty = new View(this);
        raBar.addView(detailRaBarFill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0f));
        raBar.addView(detailRaBarEmpty, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        detailRaNextTv = new TextView(this);
        detailRaNextTv.setTextColor(Color.parseColor("#DCE3EC"));
        detailRaNextTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 12);
        detailRaNextTv.setPadding(0, dp(6), 0, 0);
        detailRaBox.addView(detailRaNextTv);

        // Metadata Sources Status Bar (live health checks + one-tap Setup/Edit)
        LinearLayout srcBox = new LinearLayout(this);
        detailSrcBox = srcBox;
        srcBox.setOrientation(LinearLayout.VERTICAL);
        srcBox.setBackground(roundBg(Color.parseColor("#FF141D29"), 8, COL_STEAM_HAIRLINE, 1));
        int srcPadH = dp(isCompact ? 10 : 14);
        int srcPadV = dp(isCompact ? 6 : 8);
        srcBox.setPadding(srcPadH, srcPadV, srcPadH, srcPadV);
        LinearLayout.LayoutParams srcLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srcLp.topMargin = dp(12);
        bodyCol.addView(srcBox, srcLp);

        LinearLayout sgdbRow = new LinearLayout(this);
        sgdbRow.setOrientation(LinearLayout.HORIZONTAL);
        sgdbRow.setGravity(Gravity.CENTER_VERTICAL);
        srcBox.addView(sgdbRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView sgdbLbl = new TextView(this);
        sgdbLbl.setText("SteamGridDB");
        sgdbLbl.setTextColor(COL_TEXT);
        sgdbLbl.setTypeface(Typeface.DEFAULT_BOLD);
        sgdbLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 12);
        sgdbRow.addView(sgdbLbl, new LinearLayout.LayoutParams(
            dp(isCompact ? 92 : 112), ViewGroup.LayoutParams.WRAP_CONTENT));

        detailSgdbStatusTv = new TextView(this);
        detailSgdbStatusTv.setTextColor(COL_MUTED);
        detailSgdbStatusTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailSgdbStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 11.5f);
        detailSgdbStatusTv.setSingleLine(true);
        detailSgdbStatusTv.setEllipsize(TextUtils.TruncateAt.END);
        sgdbRow.addView(detailSgdbStatusTv, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        detailSgdbBtn = makeDetailActionBtn("SETUP", COL_STEAM_BLUE, v -> showApiKeyDialog());
        detailSgdbBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 10.5f);
        detailSgdbBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams sgBtnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sgBtnLp.leftMargin = dp(8);
        sgdbRow.addView(detailSgdbBtn, sgBtnLp);

        View srcDiv = new View(this);
        srcDiv.setBackgroundColor(COL_STEAM_HAIRLINE);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 1);
        divLp.topMargin = dp(isCompact ? 5 : 6);
        divLp.bottomMargin = dp(isCompact ? 5 : 6);
        srcBox.addView(srcDiv, divLp);

        LinearLayout ssRow = new LinearLayout(this);
        ssRow.setOrientation(LinearLayout.HORIZONTAL);
        ssRow.setGravity(Gravity.CENTER_VERTICAL);
        srcBox.addView(ssRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView ssLbl = new TextView(this);
        ssLbl.setText("ScreenScraper");
        ssLbl.setTextColor(COL_TEXT);
        ssLbl.setTypeface(Typeface.DEFAULT_BOLD);
        ssLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 12);
        ssRow.addView(ssLbl, new LinearLayout.LayoutParams(
            dp(isCompact ? 92 : 112), ViewGroup.LayoutParams.WRAP_CONTENT));

        detailSsStatusTv = new TextView(this);
        detailSsStatusTv.setTextColor(COL_MUTED);
        detailSsStatusTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailSsStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 11.5f);
        detailSsStatusTv.setSingleLine(true);
        detailSsStatusTv.setEllipsize(TextUtils.TruncateAt.END);
        ssRow.addView(detailSsStatusTv, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        detailSsBtn = makeDetailActionBtn("SETUP", COL_STEAM_BLUE, v -> showScreenScraperDialog());
        detailSsBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 10.5f);
        detailSsBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams ssBtnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ssBtnLp.leftMargin = dp(8);
        ssRow.addView(detailSsBtn, ssBtnLp);

        detailOptionsHdr = new TextView(this);
        detailOptionsHdr.setText("GAME SETTINGS");
        detailOptionsHdr.setTextColor(COL_MUTED);
        detailOptionsHdr.setTypeface(Typeface.DEFAULT_BOLD);
        detailOptionsHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 10.5f);
        detailOptionsHdr.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams ohLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ohLp.topMargin = dp(14);
        ohLp.bottomMargin = dp(6);
        bodyCol.addView(detailOptionsHdr, ohLp);

        detailOptionsWrap = new FrameLayout(this);
        detailOptionsWrap.setClipChildren(false);
        detailFocusPill = new View(this);
        detailFocusPill.setBackground(roundBg(COL_TEXT, 8, 0, 0));
        detailFocusPill.setVisibility(View.GONE);
        detailOptionsWrap.addView(detailFocusPill, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));

        detailOptionsCol = new LinearLayout(this);
        detailOptionsCol.setOrientation(LinearLayout.VERTICAL);
        detailOptionsWrap.addView(detailOptionsCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bodyCol.addView(detailOptionsWrap, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        detailFooterTv = new TextView(this);
        detailFooterTv.setTextColor(COL_MUTED);
        detailFooterTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailFooterTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 10.5f);
        detailFooterTv.setSingleLine(true);
        detailFooterTv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dfLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dfLp.topMargin = dp(8);
        card.addView(detailFooterTv, dfLp);

        return overlay;
    }

    private TextView makeDetailActionBtn(String label, int bg, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(COL_TEXT);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 11.5f);
        tv.setLetterSpacing(isCompact ? 0.04f : 0.08f);
        tv.setPadding(dp(isCompact ? 8 : 14), dp(isCompact ? 7 : 9), dp(isCompact ? 8 : 14), dp(isCompact ? 7 : 9));
        tv.setBackground(roundBg(bg, 6, COL_STEAM_HAIRLINE, 1));
        tv.setFocusable(false);
        tv.setDefaultFocusHighlightEnabled(false);
        tv.setOnClickListener(click);
        return tv;
    }

    private void refreshDetailFavButton() {
        if (detailFavBtn == null || detailEntry == null) return;
        boolean fav = DeXAutoService.isFavorite(this, detailEntry.pkg);
        detailFavBtn.setText(fav ? "★ PINNED" : "☆ FAVORITE");
        detailFavBtn.setBackground(roundBg(fav ? COL_STEAM_BLUE : Color.parseColor("#FF243244"), 6, COL_STEAM_HAIRLINE, 1));
    }

    private void refreshDetailScrapeButton() {
        if (detailScrapeBtn == null) return;
        boolean busyHere = detailScraping && detailEntry != null && detailEntry.pkg.equals(detailScrapingPkg);
        detailScrapeBtn.setText(busyHere ? "SCRAPING..." : "SCRAPE");
        detailScrapeBtn.setBackground(roundBg(busyHere ? COL_STEAM_BLUE : Color.parseColor("#FF243244"), 6, COL_STEAM_HAIRLINE, 1));
        if (detailOpen) renderDetailOptions();
    }

    private void addDetailCategoryHeader(String title, boolean isFirst) {
        if (detailOptionsCol == null) return;
        TextView hdr = new TextView(this);
        hdr.setText(title);
        hdr.setTextColor(Color.parseColor("#FF8BA3BF"));
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 10.5f);
        hdr.setLetterSpacing(0.12f);
        hdr.setFocusable(false);
        hdr.setDefaultFocusHighlightEnabled(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(isFirst ? 2 : 12);
        lp.bottomMargin = dp(5);
        detailOptionsCol.addView(hdr, lp);
    }

    private void addDetailOptionRow(MenuEntry me) {
        final int idx = detailOptions.size();
        detailOptions.add(me);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(isCompact ? 9 : 11), dp(10), dp(isCompact ? 9 : 11));
        row.setFocusable(false);
        row.setDefaultFocusHighlightEnabled(false);
        row.setOnClickListener(v -> {
            detailFocusIdx = idx;
            executeDetailOption(idx);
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
        detailOptionsCol.addView(row, rlp);

        detailOptionRows.add(row);
        detailOptionLabels.add(lbl);
        detailOptionBadges.add(badge);
    }

    private void updateDetailFooterText() {
        if (detailFooterTv == null) return;
        if (detailLaunchSubmenu) {
            detailFooterTv.setText(isPlayStationPad
                ? "D-Pad: Select / Adjust  " + BULLET + "  Cross: Toggle  " + BULLET + "  Circle: Back"
                : "D-Pad: Select / Adjust  " + BULLET + "  A: Toggle  " + BULLET + "  B: Back");
        } else {
            detailFooterTv.setText(isPlayStationPad
                ? "D-Pad: Select  " + BULLET + "  Cross: Confirm  " + BULLET + "  Select: Fav  " + BULLET + "  Circle: Close"
                : "D-Pad: Select  " + BULLET + "  A: Confirm  " + BULLET + "  Select: Fav  " + BULLET + "  B: Close");
        }
    }

    private void renderDetailOptions() {
        if (detailOptionsCol == null || detailEntry == null) return;
        final AppEntry entry = detailEntry;
        detailOptions.clear();
        detailOptionRows.clear();
        detailOptionLabels.clear();
        detailOptionBadges.clear();
        detailOptionsCol.removeAllViews();

        if (GuestModeManager.isActive(this)) {
            if (detailOptionsCol != null) detailOptionsCol.setVisibility(View.GONE);
            if (detailOptionsHdr != null) detailOptionsHdr.setVisibility(View.GONE);
            if (detailSrcBox != null) detailSrcBox.setVisibility(View.GONE);
            return;
        }
        if (detailOptionsCol != null) detailOptionsCol.setVisibility(View.VISIBLE);
        if (detailOptionsHdr != null) detailOptionsHdr.setVisibility(View.VISIBLE);
        if (detailSrcBox != null) detailSrcBox.setVisibility(View.VISIBLE);

        if (detailLaunchSubmenu) {
            if (detailOptionsHdr != null) {
                detailOptionsHdr.setText("LAUNCH SETTINGS");
                detailOptionsHdr.setTextColor(COL_STEAM_ICE);
            }
            GameMetadata.LaunchSettings ls = GameMetadata.getLaunchSettings(this, entry.pkg);
            String fsLbl = (ls.fullscreen == -1) ? "GLOBAL" : (ls.fullscreen == 1 ? "FULLSCREEN" : "WINDOWED");
            String auLbl = (ls.audio == -1) ? "GLOBAL" : (ls.audio == 1 ? "HDMI" : "PHONE");
            String glLbl = (ls.glyphs == -1) ? "GLOBAL" : (ls.glyphs == 0 ? "AUTO" : (ls.glyphs == 1 ? "S9 / XBOX" : "PS"));
            String brLbl = (ls.brightness == -1) ? "GLOBAL" : ("< " + ls.brightness + "% >");

            addDetailOptionRow(new MenuEntry("launch_back", "< Back to Game Settings", false, "BACK", "BACK"));
            addDetailOptionRow(new MenuEntry("launch_fs", "Fullscreen Mode", ls.fullscreen != -1, fsLbl, "GLOBAL"));
            if (isDexBuild() || ls.audio != -1) {
                addDetailOptionRow(new MenuEntry("launch_audio", "Audio Output", ls.audio != -1, auLbl, "GLOBAL"));
            }
            addDetailOptionRow(new MenuEntry("launch_glyphs", "Controller Glyphs", ls.glyphs != -1, glLbl, "GLOBAL"));
            addDetailOptionRow(new MenuEntry("launch_bright", "Screen Brightness", ls.brightness != -1, brLbl, "GLOBAL"));
            addDetailOptionRow(new MenuEntry("launch_reset", "Reset to Global Defaults", ls.hasAnyOverride(), "RESET", "GLOBAL"));
        } else {
            if (detailOptionsHdr != null) {
                detailOptionsHdr.setText("GAME SETTINGS");
                detailOptionsHdr.setTextColor(COL_MUTED);
            }

            // Category 1: Library & Organization
            addDetailCategoryHeader("LIBRARY & ORGANIZATION", true);
            boolean isFav = DeXAutoService.isFavorite(this, entry.pkg);
            addDetailOptionRow(new MenuEntry("fav", "Favorite: " + entry.title, isFav, "PINNED", "PIN"));
            int playSt = CollectionManager.getPlayStatus(this, entry.pkg);
            String playStLbl = CollectionManager.getStatusLabel(playSt);
            addDetailOptionRow(new MenuEntry("play_status", "Play Status", playSt != 0,
                playStLbl.isEmpty() ? "NONE" : playStLbl, "SET"));
            List<String> inCols = CollectionManager.getCollectionsForPkg(this, entry.pkg);
            addDetailOptionRow(new MenuEntry("collections", "Collections", !inCols.isEmpty(),
                inCols.isEmpty() ? "ADD" : (inCols.size() + " LIST"), "ADD"));
            if (entry.romPath == null) {
                addDetailOptionRow(new MenuEntry("toggle_category",
                    entry.isGame ? "Move to Apps" : "Categorize as Game",
                    entry.isGame, "GAME", "APP"));
            }

            // Category 2: Artwork & Metadata
            addDetailCategoryHeader("ARTWORK & METADATA", false);
            addDetailOptionRow(new MenuEntry("art_picker", "Choose Artwork", false, "PICK", "PICK"));
            addDetailOptionRow(new MenuEntry("scrape_one", "Scrape Artwork & Metadata",
                detailScraping || ArtworkScraper.isRunning(), "BUSY", "AUTO"));
            boolean hasVid = ArtworkScraper.resolveVideo(entry.pkg) != null;
            boolean busyVid = detailScrapingTrailer && entry.pkg.equals(detailScrapingTrailerPkg);
            addDetailOptionRow(new MenuEntry("scrape_trailer", "Scrape Trailer",
                busyVid || hasVid,
                busyVid ? "BUSY" : "CACHED",
                "FETCH"));
            addDetailOptionRow(new MenuEntry("edit_title", "Edit Display Title",
                !DeXAutoService.getCustomTitle(this, entry.pkg).isEmpty(), "CUSTOM", "EDIT"));
            addDetailOptionRow(new MenuEntry("edit_tag", "Edit Platform Tag",
                !DeXAutoService.getCustomTag(this, entry.pkg).isEmpty(), entry.tag, entry.tag));

            // Category 3: Launch & Updates
            addDetailCategoryHeader("LAUNCH & UPDATES", false);
            GameMetadata.LaunchSettings ls = GameMetadata.getLaunchSettings(this, entry.pkg);
            addDetailOptionRow(new MenuEntry("launch_cfg", "Launch Settings", ls.hasAnyOverride(), "CUSTOM", "GLOBAL"));

            String extTracked = ExternalUpdateChecker.resolveTrackedPackage(this, entry.pkg, entry.emulatorPkg);
            ExternalUpdateChecker.Status extSt = (extTracked != null)
                ? ExternalUpdateChecker.getStatus(this, extTracked) : null;
            if (extSt != null && extSt.checked && extSt.updateAvailable) {
                boolean extPlay = isPlayStoreManaged(extTracked);
                addDetailOptionRow(new MenuEntry("ext_update",
                    extPlay ? ("Update in Play Store: " + extSt.displayName) : ("Update " + extSt.displayName),
                    true,
                    extPlay ? "PLAY STORE" : extSt.latestVersion,
                    extPlay ? "PLAY STORE" : extSt.latestVersion));
            } else if (entry.romPath == null && isPlayStoreManaged(entry.pkg)) {
                addDetailOptionRow(new MenuEntry("open_play_store", "Update in Play Store", false, "PLAY STORE", "PLAY STORE"));
            }
            if (entry.romPath == null) {
                boolean hasCustomRepo = !ExternalUpdateChecker.getCustomRepo(this, entry.pkg).isEmpty();
                addDetailOptionRow(new MenuEntry("set_ext_repo", "Update Source (GitHub)", hasCustomRepo, "CUSTOM", "AUTO"));
            }

            // Category 4: App Management
            addDetailCategoryHeader("APP MANAGEMENT", false);
            if (entry.romPath == null) {
                addDetailOptionRow(new MenuEntry("app_info", "App Info", false, "OPEN", "OPEN"));
                addDetailOptionRow(new MenuEntry("uninstall_app", "Uninstall App", false, "REMOVE", "REMOVE"));
            }
            addDetailOptionRow(new MenuEntry("hide_app", "Hide: " + entry.title, false, "HIDE", "HIDE"));
        }

        if (detailFocusIdx >= detailOptions.size()) detailFocusIdx = detailOptions.size() - 1;
        if (detailFocusIdx < -1) detailFocusIdx = -1;
        updateDetailFooterText();
        updateDetailOptionFocus(false);
    }

    private void adjustDetailLaunchOption(int idx, int dir) {
        final AppEntry cur = detailEntry;
        if (cur == null || idx < 0 || idx >= detailOptions.size()) return;
        String id = detailOptions.get(idx).id;
        final GameMetadata.LaunchSettings ls = GameMetadata.getLaunchSettings(this, cur.pkg);
        if ("launch_fs".equals(id)) {
            int[] seq = { -1, 1, 0 };
            int pos = 0;
            for (int i = 0; i < seq.length; i++) if (seq[i] == ls.fullscreen) { pos = i; break; }
            ls.fullscreen = seq[(pos + (dir >= 0 ? 1 : seq.length - 1)) % seq.length];
        } else if ("launch_audio".equals(id)) {
            int[] seq = { -1, 1, 0 };
            int pos = 0;
            for (int i = 0; i < seq.length; i++) if (seq[i] == ls.audio) { pos = i; break; }
            ls.audio = seq[(pos + (dir >= 0 ? 1 : seq.length - 1)) % seq.length];
        } else if ("launch_glyphs".equals(id)) {
            int[] seq = { -1, 0, 1, 2 };
            int pos = 0;
            for (int i = 0; i < seq.length; i++) if (seq[i] == ls.glyphs) { pos = i; break; }
            ls.glyphs = seq[(pos + (dir >= 0 ? 1 : seq.length - 1)) % seq.length];
        } else if ("launch_bright".equals(id)) {
            int[] seq = { -1, 20, 30, 40, 50, 60, 70, 80, 90, 100 };
            int pos = 0;
            int bestDiff = Integer.MAX_VALUE;
            for (int i = 0; i < seq.length; i++) {
                int diff = Math.abs(seq[i] - ls.brightness);
                if (diff < bestDiff) { bestDiff = diff; pos = i; }
            }
            ls.brightness = seq[(pos + (dir >= 0 ? 1 : seq.length - 1)) % seq.length];
        } else {
            return;
        }
        GameMetadata.setLaunchSettings(this, cur.pkg, ls);
        playSfx(sfxScrollId, 0.38f, dir >= 0 ? 1.04f : 0.96f);
        renderDetailOptions();
    }

    private void slideDetailOptionsWrap(int dir) {
        if (detailOptionsWrap == null || dir == 0) return;
        detailOptionsWrap.animate().cancel();
        detailOptionsWrap.setTranslationX(dir * dp(24));
        detailOptionsWrap.setAlpha(0f);
        detailOptionsWrap.animate().translationX(0f).alpha(1f)
            .setDuration(180L).setInterpolator(new DecelerateInterpolator(2.2f)).start();
    }

    private void updateDetailOptionFocus(boolean scrollToFocus) {
        if (detailPlayBtn != null) {
            detailPlayBtn.setBackground(roundBg(COL_GREEN, 6,
                detailFocusIdx == -1 ? COL_TEXT : COL_STEAM_HAIRLINE,
                detailFocusIdx == -1 ? 2 : 1));
        }
        for (int i = 0; i < detailOptionRows.size(); i++) {
            boolean sel = (i == detailFocusIdx);
            MenuEntry me = detailOptions.get(i);
            LinearLayout row = detailOptionRows.get(i);
            TextView lbl = detailOptionLabels.get(i);
            TextView badge = detailOptionBadges.get(i);
            lbl.setTextColor(sel ? COL_BG_DARK : Color.parseColor("#DCE3EC"));
            row.setBackground(sel
                ? null
                : roundBg(Color.parseColor("#7A182230"), 8, Color.parseColor("#22FFFFFF"), 1));
            stylePill(badge, me.active, me.pillOn, me.pillOff, sel);
        }
        if (detailFocusIdx >= 0 && detailFocusIdx < detailOptionRows.size()) {
            animateFocusPill(detailFocusPill, detailOptionRows.get(detailFocusIdx), !scrollToFocus);
        } else if (detailFocusPill != null) {
            detailFocusPill.setVisibility(View.GONE);
        }
        if (scrollToFocus && detailScroll != null) {
            if (detailFocusIdx < 0) {
                detailScroll.post(() -> detailScroll.smoothScrollTo(0, 0));
            } else if (detailFocusIdx < detailOptionRows.size() && detailOptionsWrap != null) {
                final View row = detailOptionRows.get(detailFocusIdx);
                detailScroll.post(() -> {
                    int rowTop = detailOptionsWrap.getTop() + row.getTop();
                    int targetY = rowTop - Math.max(0, (detailScroll.getHeight() - row.getHeight()) / 2);
                    detailScroll.smoothScrollTo(0, Math.max(0, targetY));
                });
            }
        }
    }

    private void stepDetailFocus(int dir) {
        long now = SystemClock.uptimeMillis();
        if (now - lastDetailNavMs < 110L) return;
        lastDetailNavMs = now;
        int maxIdx = detailOptions.size() - 1;
        int next = detailFocusIdx + dir;
        if (next < -1) next = maxIdx;
        if (next > maxIdx) next = -1;
        if (next != detailFocusIdx) {
            detailFocusIdx = next;
            playSfx(sfxScrollId, 0.38f, 1.0f);
            updateDetailOptionFocus(true);
        }
    }

    private void executeDetailOption(int idx) {
        final AppEntry cur = detailEntry;
        if (cur == null) return;
        if (idx == -1) {
            closeGameDetails();
            launchEntry(cur, (activeTab == TAB_GAMES) || cur.isGame);
            return;
        }
        if (idx < 0 || idx >= detailOptions.size()) return;
        String id = detailOptions.get(idx).id;
        switch (id) {
            case "fav": {
                boolean added = DeXAutoService.toggleFavorite(this, cur.pkg);
                refreshDetailFavButton();
                renderDetailOptions();
                Toast.makeText(this, added ? "Pinned to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
                rebuildFilteredLists();
                rebuildCarousel();
                break;
            }
            case "play_status": {
                int next = CollectionManager.cyclePlayStatus(this, cur.pkg);
                String lbl = CollectionManager.getStatusLabel(next);
                Toast.makeText(this, lbl.isEmpty() ? "Status cleared" : ("Status: " + lbl), Toast.LENGTH_SHORT).show();
                openGameDetails(cur);
                break;
            }
            case "collections":
                showAssignCollectionsDialog(cur);
                break;
            case "toggle_category": {
                boolean makeGame = !cur.isGame;
                DeXAutoService.setManualCategory(this, cur.pkg, makeGame);
                Toast.makeText(this,
                    cur.title + (makeGame ? " moved to GAMES" : " moved to APPS"),
                    Toast.LENGTH_SHORT).show();
                closeGameDetails();
                scanLibraryAsync();
                break;
            }
            case "launch_cfg":
                detailLaunchSubmenu = true;
                detailFocusIdx = 1;
                playSfx(sfxTabId, 0.45f, 1.05f);
                renderDetailOptions();
                updateDetailOptionFocus(true);
                slideDetailOptionsWrap(1);
                break;
            case "launch_back":
                detailLaunchSubmenu = false;
                detailFocusIdx = 0;
                playSfx(sfxMenuBackId, 0.45f, 1.0f);
                renderDetailOptions();
                updateDetailOptionFocus(true);
                slideDetailOptionsWrap(-1);
                break;
            case "launch_fs":
            case "launch_audio":
            case "launch_glyphs":
            case "launch_bright":
                adjustDetailLaunchOption(idx, 1);
                break;
            case "launch_reset":
                GameMetadata.clearLaunchSettings(this, cur.pkg);
                playSfx(sfxTabId, 0.45f, 0.96f);
                Toast.makeText(this, "Reset to global defaults", Toast.LENGTH_SHORT).show();
                renderDetailOptions();
                break;
            case "art_picker":
                closeGameDetails();
                openArtPicker(cur, 0);
                break;
            case "scrape_one":
                scrapeSingleGameFromDetails(cur);
                renderDetailOptions();
                break;
            case "scrape_trailer":
                scrapeSingleTrailerFromDetails(cur);
                break;
            case "edit_title":
                showEditTitleDialog(cur);
                break;
            case "edit_tag":
                showEditTagDialog(cur);
                break;
            case "ext_update":
                handleGameUpdateAction(cur);
                break;
            case "open_play_store":
                openPlayStorePage(cur.pkg);
                break;
            case "set_ext_repo":
                showCustomRepoDialog(cur);
                break;
            case "app_info":
                if (cur.romPath == null) {
                    closeGameDetails();
                    openAppInfo(cur.pkg);
                }
                break;
            case "uninstall_app":
                if (cur.romPath == null) {
                    closeGameDetails();
                    uninstallApp(cur.pkg);
                }
                break;
            case "hide_app":
                DeXAutoService.hideApp(this, cur.pkg);
                Toast.makeText(this, "Hidden: " + cur.title, Toast.LENGTH_SHORT).show();
                closeGameDetails();
                rebuildFilteredLists();
                rebuildCarousel();
                break;
        }
    }

    private void applyDetailStatusRow(TextView statusTv, TextView btn, int status, String authErrLabel) {
        if (statusTv == null || btn == null) return;
        if (status == ArtworkScraper.STATUS_OK) {
            statusTv.setText(BULLET + " Working");
            statusTv.setTextColor(COL_GREEN);
            btn.setText("EDIT");
            btn.setBackground(roundBg(Color.parseColor("#FF243244"), 6, COL_STEAM_HAIRLINE, 1));
        } else if (status == ArtworkScraper.STATUS_AUTH_ERR) {
            statusTv.setText(BULLET + " " + authErrLabel);
            statusTv.setTextColor(Color.parseColor("#FFF87171"));
            btn.setText("SETUP");
            btn.setBackground(roundBg(COL_STEAM_BLUE, 6, COL_STEAM_HAIRLINE, 1));
        } else if (status == ArtworkScraper.STATUS_OFFLINE) {
            statusTv.setText(BULLET + " Offline");
            statusTv.setTextColor(COL_AMBER);
            btn.setText("EDIT");
            btn.setBackground(roundBg(Color.parseColor("#FF243244"), 6, COL_STEAM_HAIRLINE, 1));
        } else if (status == ArtworkScraper.STATUS_CHECKING) {
            statusTv.setText(BULLET + " Checking...");
            statusTv.setTextColor(COL_STEAM_ICE);
            btn.setText("EDIT");
            btn.setBackground(roundBg(Color.parseColor("#FF243244"), 6, COL_STEAM_HAIRLINE, 1));
        } else {
            statusTv.setText(BULLET + " Not Set");
            statusTv.setTextColor(COL_MUTED);
            btn.setText("SETUP");
            btn.setBackground(roundBg(COL_STEAM_BLUE, 6, COL_STEAM_HAIRLINE, 1));
        }
    }

    private void refreshDetailScraperStatus() {
        int sgCached = ArtworkScraper.getCachedKeyStatus(this);
        applyDetailStatusRow(detailSgdbStatusTv, detailSgdbBtn, sgCached, "Invalid Key");
        if (ArtworkScraper.hasApiKey(this)) {
            ArtworkScraper.verifyApiKeyAsync(this, st -> {
                if (detailOpen) applyDetailStatusRow(detailSgdbStatusTv, detailSgdbBtn, st, "Invalid Key");
            });
        }

        int ssCached = ScreenScraperClient.getCachedStatus(this);
        applyDetailStatusRow(detailSsStatusTv, detailSsBtn, ssCached, "Auth Error");
        if (ScreenScraperClient.isConfigured(this)) {
            ScreenScraperClient.verifyCredentialsAsync(this, st -> {
                if (detailOpen) applyDetailStatusRow(detailSsStatusTv, detailSsBtn, st, "Auth Error");
            });
        }
    }

    private void scrapeSingleGameFromDetails(final AppEntry e) {
        if (e == null || detailScraping) return;
        final String targetPkg = e.pkg;
        final String targetTitle = e.title;
        detailScraping = true;
        detailScrapingPkg = targetPkg;
        refreshDetailScrapeButton();

        attemptedOpenDescPkgs.remove(targetPkg);
        List<ArtworkScraper.ScrapeTarget> oneTarget = new ArrayList<>();
        oneTarget.add(new ArtworkScraper.ScrapeTarget(
            targetPkg, targetTitle, RomScanner.guessScreenScraperSystemId(e.tag, e.romPath), e.tag));

        ArtworkScraper.scrapeTargetsAsync(this, oneTarget, true, new ArtworkScraper.ScrapeCallback() {
            @Override
            public void onGameUpdated(String pkg, ArtworkScraper.MediaPaths paths) {
                updateMediaForPkg(pkg, paths);
            }

            @Override
            public void onComplete(int updatedCount, int totalChecked) {
                detailScraping = false;
                detailScrapingPkg = null;
                refreshDetailScrapeButton();
                if (totalChecked == 0) {
                    Toast.makeText(MainActivity.this, "Auto-scrape skipped for " + targetTitle, Toast.LENGTH_SHORT).show();
                } else if (updatedCount > 0) {
                    Toast.makeText(MainActivity.this, "Updated artwork & metadata for " + targetTitle, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(MainActivity.this, "No new metadata found for " + targetTitle, Toast.LENGTH_SHORT).show();
                }
                if (detailOpen && detailEntry != null && targetPkg.equals(detailEntry.pkg)) {
                    openGameDetails(detailEntry);
                }
            }
        });
    }

    private void scrapeSingleTrailerFromDetails(final AppEntry e) {
        if (e == null || detailScrapingTrailer) return;
        final String targetPkg = e.pkg;
        final String targetTitle = e.title;
        detailScrapingTrailer = true;
        detailScrapingTrailerPkg = targetPkg;
        renderDetailOptions();
        Toast.makeText(this, "Searching for " + targetTitle + " trailer...", Toast.LENGTH_SHORT).show();

        ArtworkScraper.ScrapeTarget target = new ArtworkScraper.ScrapeTarget(
            targetPkg, targetTitle, RomScanner.guessScreenScraperSystemId(e.tag, e.romPath), e.tag);
        ArtworkScraper.scrapeTrailerAsync(this, target, (found, detail) -> {
            detailScrapingTrailer = false;
            detailScrapingTrailerPkg = null;
            Toast.makeText(MainActivity.this,
                found ? ("Trailer saved (" + detail + ")") : detail,
                found ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
            if (detailOpen && detailEntry != null && targetPkg.equals(detailEntry.pkg)) {
                openGameDetails(detailEntry);
            } else if (detailOpen) {
                renderDetailOptions();
            }
        });
    }

    private boolean isPlayStoreManaged(String pkg) {
        if (pkg == null || pkg.isEmpty() || pkg.startsWith("rom_")) return false;
        ExternalUpdateChecker.StoreInfo si = ExternalUpdateChecker.getStoreInfo(this, pkg);
        return si != null && si.isPlayStore;
    }

    private void handleGameUpdateAction(AppEntry entry) {
        if (entry == null) return;
        String extTracked = ExternalUpdateChecker.resolveTrackedPackage(this, entry.pkg, entry.emulatorPkg);
        ExternalUpdateChecker.Status extSt = (extTracked != null)
            ? ExternalUpdateChecker.getStatus(this, extTracked) : null;
        String targetPkg = (extTracked != null) ? extTracked : entry.pkg;
        if (isPlayStoreManaged(targetPkg)) {
            openPlayStorePage(targetPkg);
            return;
        }
        if (extTracked != null && extSt != null && extSt.checked && extSt.updateAvailable) {
            startExternalInPlaceUpdate(extTracked, extSt);
            return;
        }
        if (extSt != null && extSt.releaseUrl != null && !extSt.releaseUrl.isEmpty()) {
            openUrlInBrowser(extSt.releaseUrl);
            return;
        }
        if (entry.romPath == null) {
            openPlayStorePage(entry.pkg);
        }
    }

    private void startExternalInPlaceUpdate(final String targetPkg, final ExternalUpdateChecker.Status extSt) {
        if (!hasManifestPermission(android.Manifest.permission.REQUEST_INSTALL_PACKAGES)) {
            Toast.makeText(this, "Opening " + extSt.displayName + " release in browser...", Toast.LENGTH_LONG).show();
            openUrlInBrowser(extSt.releaseUrl);
            return;
        }
        if (!getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, "Allow 'Install unknown apps' for DreamDeck, then retry", Toast.LENGTH_LONG).show();
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Throwable ignored) {}
            return;
        }
        Toast.makeText(this, "Checking " + extSt.displayName + " APK...", Toast.LENGTH_SHORT).show();
        ExternalUpdateChecker.resolveApkAssetsAsync(this, targetPkg, (assets, fallbackUrl) -> {
            final String relUrl = (fallbackUrl != null && !fallbackUrl.isEmpty()) ? fallbackUrl : extSt.releaseUrl;
            if (assets == null || assets.isEmpty()) {
                Toast.makeText(this, "No direct APK in release — opening release page", Toast.LENGTH_LONG).show();
                if (relUrl != null && !relUrl.isEmpty()) openUrlInBrowser(relUrl);
                return;
            }
            if (assets.size() == 1 || assets.get(0).score > assets.get(1).score) {
                downloadAndInstallExternalApk(targetPkg, extSt.displayName, extSt.latestVersion, assets.get(0), relUrl);
                return;
            }
            String[] labels = new String[assets.size()];
            for (int i = 0; i < assets.size(); i++) {
                ExternalUpdateChecker.ApkAsset a = assets.get(i);
                labels[i] = (a.size > 0L)
                    ? String.format(Locale.US, "%s  (%.1f MB)", a.name, a.size / (1024f * 1024f))
                    : a.name;
            }
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Choose APK — " + extSt.displayName + " " + extSt.latestVersion)
                .setItems(labels, (d, which) ->
                    downloadAndInstallExternalApk(targetPkg, extSt.displayName, extSt.latestVersion, assets.get(which), relUrl))
                .setNeutralButton("Open Release Page", (d, w) -> {
                    if (relUrl != null && !relUrl.isEmpty()) openUrlInBrowser(relUrl);
                })
                .setNegativeButton("Cancel", null)
                .show();
        });
    }

    private void downloadAndInstallExternalApk(final String targetPkg, final String displayName,
                                               final String version, final ExternalUpdateChecker.ApkAsset asset,
                                               final String releaseUrl) {
        final TextView progTv = new TextView(this);
        progTv.setTextColor(COL_TEXT);
        progTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        progTv.setPadding(dp(20), dp(16), dp(20), dp(16));
        progTv.setText("Downloading " + asset.name + "...");

        final AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Updating " + displayName + " (" + version + ")")
            .setView(progTv)
            .setCancelable(false)
            .show();

        pool.execute(() -> {
            try {
                AppUpdater.downloadAndInstallApk(MainActivity.this, targetPkg, displayName,
                    asset.url, asset.size, (done, total) -> ui.post(() -> {
                        if (total > 0L) {
                            int pct = Math.round(done * 100f / total);
                            progTv.setText(String.format(Locale.US,
                                "Downloading %s... %d%% (%.1f / %.1f MB)",
                                asset.name, pct, done / (1024f * 1024f), total / (1024f * 1024f)));
                        } else {
                            progTv.setText(String.format(Locale.US,
                                "Downloading %s... %.1f MB", asset.name, done / (1024f * 1024f)));
                        }
                    }));
                ui.post(() -> {
                    try { dlg.dismiss(); } catch (Throwable ignored) {}
                    Toast.makeText(MainActivity.this, "Ready — tap Update when prompted", Toast.LENGTH_SHORT).show();
                });
            } catch (final Throwable t) {
                ui.post(() -> {
                    try { dlg.dismiss(); } catch (Throwable ignored) {}
                    new AlertDialog.Builder(MainActivity.this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Update failed — " + displayName)
                        .setMessage(String.valueOf(t.getMessage()))
                        .setPositiveButton("Open Release Page", (d, w) -> {
                            if (releaseUrl != null && !releaseUrl.isEmpty()) openUrlInBrowser(releaseUrl);
                        })
                        .setNegativeButton("Close", null)
                        .show();
                });
            }
        });
    }

    private void openGameDetails(AppEntry entry) {
        if (entry == null || detailOverlay == null) return;
        boolean alreadyOpen = detailOpen && detailOverlay.getVisibility() == View.VISIBLE;
        stopPreviewVideo();
        detailEntry = entry;
        detailOpen = true;
        if (!alreadyOpen) {
            detailLaunchSubmenu = false;
            detailFocusIdx = -1;
        }

        detailTitleTv.setText(entry.title);
        boolean gLocked = GuestModeManager.isActive(this);
        if (detailFavBtn != null) detailFavBtn.setVisibility(gLocked ? View.GONE : View.VISIBLE);
        if (detailArtBtn != null) detailArtBtn.setVisibility(gLocked ? View.GONE : View.VISIBLE);
        if (detailScrapeBtn != null) detailScrapeBtn.setVisibility(gLocked ? View.GONE : View.VISIBLE);
        refreshDetailFavButton();
        refreshDetailScrapeButton();
        if (!gLocked) refreshDetailScraperStatus();
        updateDetailFooterText();

        if (detailHeroBannerIv != null) {
            String bannerPath = (entry.media.heroBg != null) ? entry.media.heroBg
                : ((entry.media.wideGrid != null) ? entry.media.wideGrid : entry.media.portraitGrid);
            if (bannerPath != null) {
                final String bPkg = entry.pkg;
                pool.execute(() -> {
                    Bitmap b = decodeSampled(bannerPath, 960, 420, false);
                    ui.post(() -> {
                        if (!detailOpen || detailEntry == null || !bPkg.equals(detailEntry.pkg)) return;
                        if (b != null) {
                            detailHeroBannerIv.setImageBitmap(b);
                            detailHeroBannerIv.setVisibility(View.VISIBLE);
                        } else {
                            detailHeroBannerIv.setVisibility(View.GONE);
                        }
                    });
                });
            } else {
                detailHeroBannerIv.setImageDrawable(null);
                detailHeroBannerIv.setVisibility(View.GONE);
            }
        }

        GameMetadata meta = GameMetadata.load(entry.pkg);
        StringBuilder mb = new StringBuilder(entry.tag);
        int pStat = CollectionManager.getPlayStatus(this, entry.pkg);
        String pStatLbl = CollectionManager.getStatusLabel(pStat);
        if (!pStatLbl.isEmpty()) mb.append("  ").append(BULLET).append("  ").append(pStatLbl);
        if (!meta.releaseYear.isEmpty()) mb.append("  ").append(BULLET).append("  ").append(meta.releaseYear);
        if (!meta.genre.isEmpty()) mb.append("  ").append(BULLET).append("  ").append(meta.genre);
        if (!meta.developer.isEmpty()) mb.append("  ").append(BULLET).append("  ").append(meta.developer);
        if (!meta.players.isEmpty()) mb.append("  ").append(BULLET).append("  ").append(meta.players).append("P");
        if (meta.rating >= 0) mb.append("  ").append(BULLET).append("  ").append(meta.rating).append("/100");
        detailMetaTv.setText(mb.toString());

        long playedMs = DeXAutoService.getTotalPlayMs(this, entry.pkg);
        long lastMs = DeXAutoService.getLastPlayedMs(this, entry.pkg);
        String pt = (playedMs > 0) ? (Math.max(1L, playedMs / 60_000L) + " min played") : "Not played yet";
        if (lastMs > 0) {
            pt = "Last played " + formatRelativeTime(lastMs) + "  " + BULLET + "  " + pt;
        }
        String extTracked = ExternalUpdateChecker.resolveTrackedPackage(this, entry.pkg, entry.emulatorPkg);
        ExternalUpdateChecker.Status extSt = (extTracked != null)
            ? ExternalUpdateChecker.getStatus(this, extTracked) : null;
        if (extSt != null && extSt.checked && extSt.updateAvailable) {
            SpannableStringBuilder sb = new SpannableStringBuilder(pt);
            String prefix = extTracked.equals(entry.pkg)
                ? ("v" + extSt.installedVersion)
                : (extSt.displayName + " v" + extSt.installedVersion);
            sb.append("  ").append(BULLET).append("  ").append(prefix).append(" \u00B7 ");
            int start = sb.length();
            sb.append("Update available (").append(extSt.latestVersion).append(")");
            sb.setSpan(new ForegroundColorSpan(COL_AMBER), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            detailPlaytimeTv.setText(sb);
        } else {
            detailPlaytimeTv.setText(pt);
        }
        if (detailUpdateBtn != null) {
            if (gLocked) {
                detailUpdateBtn.setVisibility(View.GONE);
            } else if (extSt != null && extSt.checked && extSt.updateAvailable) {
                boolean extPlay = isPlayStoreManaged(extTracked);
                detailUpdateBtn.setText(extPlay ? "PLAY STORE" : ("UPDATE " + extSt.latestVersion));
                detailUpdateBtn.setBackground(roundBg(Color.parseColor("#FFB45309"), 6, COL_STEAM_HAIRLINE, 1));
                detailUpdateBtn.setVisibility(View.VISIBLE);
            } else if (entry.romPath == null && isPlayStoreManaged(entry.pkg)) {
                detailUpdateBtn.setText("PLAY STORE");
                detailUpdateBtn.setBackground(roundBg(Color.parseColor("#FF1B3A5C"), 6, COL_STEAM_HAIRLINE, 1));
                detailUpdateBtn.setVisibility(View.VISIBLE);
            } else {
                detailUpdateBtn.setVisibility(View.GONE);
            }
        }

        if (!meta.description.isEmpty()) {
            detailDescTv.setText(meta.description);
        } else if (!attemptedOpenDescPkgs.contains(entry.pkg)) {
            attemptedOpenDescPkgs.add(entry.pkg);
            detailDescTv.setText("Fetching game description...");
            final String descPkg = entry.pkg;
            OpenMetadataScraper.fetchAndSaveAsync(this, entry.pkg, entry.title, entry.tag, false, (updated, freshMeta) -> {
                if (!detailOpen || detailEntry == null || !descPkg.equals(detailEntry.pkg)) return;
                if (updated && freshMeta != null && !freshMeta.description.isEmpty()) {
                    openGameDetails(detailEntry);
                } else {
                    detailDescTv.setText("No description found automatically. Tap SCRAPE above to retry, or set up ScreenScraper below for retro ROMs.");
                }
            });
        } else {
            detailDescTv.setText("No description found automatically. Tap SCRAPE above to retry, or set up ScreenScraper below for retro ROMs.");
        }

        // Cover art fallback chain: portraitGrid -> wideGrid -> logo (FIT_CENTER) -> heroBg -> app icon
        if (entry.media.portraitGrid != null) {
            detailCoverIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            detailCoverIv.setPadding(0, 0, 0, 0);
            detailCoverIv.setImageBitmap(decodeSampled(entry.media.portraitGrid, 360, 540, false));
        } else if (entry.media.wideGrid != null) {
            detailCoverIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            detailCoverIv.setPadding(0, 0, 0, 0);
            detailCoverIv.setImageBitmap(decodeSampled(entry.media.wideGrid, 540, 360, false));
        } else if (entry.media.logo != null) {
            detailCoverIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            detailCoverIv.setPadding(dp(8), dp(8), dp(8), dp(8));
            Bitmap rawLogo = decodeSampled(entry.media.logo, 420, 420, false);
            detailCoverIv.setImageBitmap(rawLogo != null ? trimTransparentPadding(rawLogo) : null);
        } else if (entry.media.heroBg != null) {
            detailCoverIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            detailCoverIv.setPadding(0, 0, 0, 0);
            detailCoverIv.setImageBitmap(decodeSampled(entry.media.heroBg, 540, 360, false));
        } else {
            try {
                Drawable ic = getPackageManager().getApplicationIcon(entry.pkg);
                detailCoverIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                detailCoverIv.setPadding(dp(16), dp(16), dp(16), dp(16));
                detailCoverIv.setImageDrawable(ic);
            } catch (Throwable ignored) {
                detailCoverIv.setImageDrawable(null);
            }
        }

        // Multi-screenshot & trailer gallery strip
        if (detailShotsRow != null && detailShotsScroll != null) {
            detailShotsRow.removeAllViews();
            final List<String> shots = ArtworkScraper.resolveScreenshots(entry.pkg);
            final String vidPath = ArtworkScraper.resolveVideo(entry.pkg);
            final List<String> gItems = new ArrayList<>();
            final List<Boolean> gIsVid = new ArrayList<>();
            if (vidPath != null) {
                gItems.add(vidPath);
                gIsVid.add(Boolean.TRUE);
            }
            for (String sp : shots) {
                gItems.add(sp);
                gIsVid.add(Boolean.FALSE);
            }
            if (gItems.isEmpty()) {
                detailShotsScroll.setVisibility(View.GONE);
            } else {
                detailShotsScroll.setVisibility(View.VISIBLE);
                int thW = dp(isCompact ? 156 : 220);
                int thH = dp(isCompact ? 92 : 128);
                for (int gi = 0; gi < gItems.size(); gi++) {
                    final int fIdx = gi;
                    final boolean isVid = gIsVid.get(gi);
                    final String itemPath = gItems.get(gi);
                    FrameLayout thumb = new FrameLayout(this);
                    thumb.setBackground(roundBg(Color.parseColor("#FF182230"), 8, COL_STEAM_HAIRLINE, 1));
                    thumb.setClipToOutline(true);
                    thumb.setFocusable(false);
                    thumb.setDefaultFocusHighlightEnabled(false);
                    if (isVid) {
                        TextView tv = new TextView(this);
                        tv.setText(PLAY + "\nTRAILER");
                        tv.setGravity(Gravity.CENTER);
                        tv.setTextColor(COL_TEXT);
                        tv.setTypeface(Typeface.DEFAULT_BOLD);
                        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 11 : 13);
                        thumb.setBackground(roundBg(Color.parseColor("#FF1B3A5C"), 8, COL_STEAM_BLUE, 1));
                        thumb.addView(tv, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    } else {
                        ImageView iv = new ImageView(this);
                        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        iv.setImageBitmap(decodeSampled(itemPath, 480, 270, false));
                        thumb.addView(iv, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    }
                    thumb.setOnClickListener(v -> {
                        mediaItems.clear();
                        mediaItems.addAll(gItems);
                        mediaIsVideo.clear();
                        mediaIsVideo.addAll(gIsVid);
                        openMediaViewer(fIdx, entry.title);
                    });
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(thW, thH);
                    if (gi < gItems.size() - 1) tlp.rightMargin = dp(8);
                    detailShotsRow.addView(thumb, tlp);
                }
            }
        }

        // RetroAchievements card (for retro ROMs)
        if (detailRaBox != null) {
            if (!GuestModeManager.isActive(this) && RetroAchievementsClient.isRetroCandidate(entry.tag, entry.romPath)) {
                detailRaBox.setVisibility(View.VISIBLE);
                if (!RetroAchievementsClient.isConfigured(this)) {
                    detailRaStatsTv.setText("Not Connected");
                    detailRaStatsTv.setTextColor(COL_MUTED);
                    detailRaSetupBtn.setVisibility(View.VISIBLE);
                    detailRaNextTv.setText("Connect your free RetroAchievements account to track earned trophies & progress.");
                    ((LinearLayout.LayoutParams) detailRaBarFill.getLayoutParams()).weight = 0f;
                    ((LinearLayout.LayoutParams) detailRaBarEmpty.getLayoutParams()).weight = 1f;
                    detailRaBarFill.requestLayout();
                } else {
                    detailRaSetupBtn.setVisibility(View.GONE);
                    detailRaStatsTv.setText("Loading...");
                    detailRaStatsTv.setTextColor(COL_STEAM_ICE);
                    detailRaNextTv.setText("Checking RetroAchievements...");
                    final String raPkg = entry.pkg;
                    RetroAchievementsClient.fetchProgressAsync(this, entry.pkg, entry.title, entry.tag, entry.romPath, (prog, err) -> {
                        if (!detailOpen || detailEntry == null || !raPkg.equals(detailEntry.pkg)) return;
                        if (prog == null) {
                            detailRaStatsTv.setText(err != null ? err : "Unavailable");
                            detailRaStatsTv.setTextColor(COL_MUTED);
                            detailRaNextTv.setText("Tap RetroAchievements in Library & Artwork to check settings.");
                            return;
                        }
                        detailRaStatsTv.setText(prog.earned + " / " + prog.total + " (" + prog.completionPct + "%)");
                        detailRaStatsTv.setTextColor(Color.parseColor("#FFFACC15"));
                        float frac = (prog.total > 0) ? (prog.earned / (float) prog.total) : 0f;
                        ((LinearLayout.LayoutParams) detailRaBarFill.getLayoutParams()).weight = frac;
                        ((LinearLayout.LayoutParams) detailRaBarEmpty.getLayoutParams()).weight = Math.max(0f, 1f - frac);
                        detailRaBarFill.requestLayout();
                        if (prog.nextTitle != null && !prog.nextTitle.isEmpty()) {
                            detailRaNextTv.setText("Next: " + prog.nextTitle + " (" + prog.nextPoints + " pts) — " + prog.nextDesc);
                        } else if (prog.total > 0 && prog.earned >= prog.total) {
                            detailRaNextTv.setText("Mastered! All achievements unlocked (" + prog.pointsEarned + " pts).");
                        } else {
                            detailRaNextTv.setText(prog.pointsEarned + " / " + prog.pointsTotal + " pts earned");
                        }
                    });
                }
            } else {
                detailRaBox.setVisibility(View.GONE);
            }
        }

        renderDetailOptions();
        syncOverlayBackdropBlur();

        if (!alreadyOpen) {
            if (detailScroll != null) detailScroll.post(() -> detailScroll.scrollTo(0, 0));
            playSfx(sfxMenuOpenId, 0.48f, 1.0f);
            detailOverlay.animate().cancel();
            detailOverlay.setAlpha(0f);
            detailOverlay.setVisibility(View.VISIBLE);
            detailOverlay.animate().alpha(1f).setDuration(190L).start();
            if (detailCard != null) {
                detailCard.animate().cancel();
                detailCard.setScaleX(0.94f);
                detailCard.setScaleY(0.94f);
                detailCard.setTranslationY(dp(18));
                detailCard.setAlpha(0f);
                detailCard.animate().scaleX(1f).scaleY(1f).translationY(0f).alpha(1f)
                    .setDuration(210L).setInterpolator(new DecelerateInterpolator(2.2f)).start();
            }
        }
    }

    private void closeGameDetails() {
        if (!detailOpen) return;
        detailOpen = false;
        detailLaunchSubmenu = false;
        syncOverlayBackdropBlur();
        playSfx(sfxMenuBackId, 0.45f, 1.0f);
        if (detailOverlay != null) {
            detailOverlay.animate().cancel();
            if (detailCard != null) {
                detailCard.animate().cancel();
                detailCard.animate().scaleX(0.96f).scaleY(0.96f).translationY(dp(10))
                    .setDuration(140L).setInterpolator(new DecelerateInterpolator()).start();
            }
            detailOverlay.animate().alpha(0f).setDuration(140L)
                .withEndAction(() -> {
                    if (!detailOpen && detailOverlay != null) detailOverlay.setVisibility(View.GONE);
                }).start();
        }
    }

    private String formatRelativeTime(long tsMs) {
        long diff = Math.max(0L, System.currentTimeMillis() - tsMs);
        long mins = diff / 60_000L;
        if (mins < 2) return "just now";
        if (mins < 60) return mins + "m ago";
        long hrs = mins / 60L;
        if (hrs < 24) return hrs + "h ago";
        return (hrs / 24L) + "d ago";
    }

    // --- Manual Artwork Picker Overlay (SteamGridDB / ScreenScraper / Steam / Local Image) ---

    private FrameLayout buildArtPickerOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#EE06090F"));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setDefaultFocusHighlightEnabled(false);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(isCompact ? 16 : 32);
        col.setPadding(p, dp(isCompact ? 14 : 24), p, dp(isCompact ? 12 : 20));
        overlay.addView(col, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(hdr, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        artTitleTv = new TextView(this);
        artTitleTv.setText("CHOOSE ARTWORK");
        artTitleTv.setTextColor(COL_TEXT);
        artTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        artTitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 15 : 20);
        artTitleTv.setLetterSpacing(0.10f);
        hdr.addView(artTitleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView queryBtn = makeDetailActionBtn("EDIT QUERY", Color.parseColor("#FF243244"), v -> {
            if (artEntry == null) return;
            final EditText input = makeDialogInput("Custom search title",
                artCustomQuery != null ? artCustomQuery : artEntry.title);
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Custom Artwork Search")
                .setMessage("Search SteamGridDB, ScreenScraper & Steam with a custom title.")
                .setView(wrapDialogInput(input))
                .setPositiveButton("Search", (d, w) -> {
                    String q = input.getText().toString().trim();
                    artCustomQuery = q.isEmpty() ? null : q;
                    artTitleTv.setText("ARTWORK — " + (artCustomQuery != null ? artCustomQuery : artEntry.title).toUpperCase(Locale.US));
                    loadArtSlot(artSlotIdx);
                })
                .setNeutralButton("Reset", (d, w) -> {
                    artCustomQuery = null;
                    artTitleTv.setText("ARTWORK — " + artEntry.title.toUpperCase(Locale.US));
                    loadArtSlot(artSlotIdx);
                })
                .setNegativeButton("Cancel", null)
                .show();
        });
        LinearLayout.LayoutParams qblp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qblp.rightMargin = dp(8);
        hdr.addView(queryBtn, qblp);

        TextView localBtn = makeDetailActionBtn("IMPORT IMAGE", Color.parseColor("#FF243244"), v -> {
            if (artEntry == null) return;
            pendingArtPkg = artEntry.pkg;
            pendingArtSlot = artSlot;
            try {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                startActivityForResult(intent, REQ_IMPORT_ART);
            } catch (Throwable t) {
                Toast.makeText(this, "Image picker unavailable", Toast.LENGTH_SHORT).show();
            }
        });
        hdr.addView(localBtn);

        TextView closeBtn = makeDetailActionBtn("BACK", Color.parseColor("#FF1C2532"), v -> closeArtPicker());
        LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cblp.leftMargin = dp(10);
        hdr.addView(closeBtn, cblp);

        // Slot tabs
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(12);
        col.addView(tabs, tlp);

        String[] tabNames = { "PORTRAIT GRID", "HERO BACKDROP", "CLEAR LOGO" };
        artSlotChips = new TextView[tabNames.length];
        for (int i = 0; i < tabNames.length; i++) {
            final int idx = i;
            TextView chip = makeDetailActionBtn(tabNames[i], Color.parseColor("#FF1C2532"), v -> loadArtSlot(idx));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) clp.leftMargin = dp(8);
            tabs.addView(chip, clp);
            artSlotChips[i] = chip;
        }

        artStatusTv = new TextView(this);
        artStatusTv.setTextColor(COL_MUTED);
        artStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 11 : 12.5f);
        artStatusTv.setPadding(0, dp(10), 0, dp(8));
        col.addView(artStatusTv);

        artScroll = new ScrollView(this);
        artScroll.setVerticalScrollBarEnabled(false);
        col.addView(artScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        artGridCol = new LinearLayout(this);
        artGridCol.setOrientation(LinearLayout.VERTICAL);
        artScroll.addView(artGridCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return overlay;
    }

    private void openArtPicker(AppEntry entry, int slotIdx) {
        if (entry == null || artOverlay == null) return;
        stopPreviewVideo();
        artEntry = entry;
        artCustomQuery = null;
        artOpen = true;
        artTitleTv.setText("ARTWORK — " + entry.title.toUpperCase(Locale.US));
        playSfx(sfxMenuOpenId, 0.48f, 1.0f);
        artOverlay.setAlpha(0f);
        artOverlay.setVisibility(View.VISIBLE);
        syncOverlayBackdropBlur();
        artOverlay.animate().alpha(1f).setDuration(180L).start();
        loadArtSlot(slotIdx);
    }

    private void closeArtPicker() {
        if (!artOpen) return;
        artOpen = false;
        artFetchGen++;
        syncOverlayBackdropBlur();
        playSfx(sfxMenuBackId, 0.45f, 1.0f);
        if (artOverlay != null) artOverlay.setVisibility(View.GONE);
    }

    private void loadArtSlot(int slotIdx) {
        if (artEntry == null) return;
        artSlotIdx = Math.max(0, Math.min(2, slotIdx));
        artSlot = (artSlotIdx == 0) ? "grid_portrait" : (artSlotIdx == 1 ? "hero" : "logo");
        for (int i = 0; i < artSlotChips.length; i++) {
            artSlotChips[i].setBackground(roundBg(
                i == artSlotIdx ? COL_STEAM_BLUE : Color.parseColor("#FF1C2532"),
                6, COL_STEAM_HAIRLINE, 1));
        }
        artGridCol.removeAllViews();
        artCandidates.clear();
        artStatusTv.setText("Searching artwork sources...");
        final int gen = ++artFetchGen;
        int ssId = RomScanner.guessScreenScraperSystemId(artEntry.tag, artEntry.romPath);
        String searchTerm = (artCustomQuery != null && !artCustomQuery.isEmpty()) ? artCustomQuery : artEntry.title;
        ArtworkScraper.fetchCandidatesAsync(this, artEntry.pkg, searchTerm, ssId, artSlot, results -> {
            if (!artOpen || gen != artFetchGen) return;
            artCandidates.addAll(results);
            if (results.isEmpty()) {
                artStatusTv.setText("No matches found. Add a SteamGridDB key or ScreenScraper account, or tap IMPORT IMAGE.");
                return;
            }
            artStatusTv.setText(results.size() + " option" + (results.size() == 1 ? "" : "s") + " found — tap one to apply immediately.");
            renderArtCandidates();
        });
    }

    private void renderArtCandidates() {
        artGridCol.removeAllViews();
        int cols = isPortrait ? 2 : 3;
        int thumbH = dp(artSlotIdx == 0 ? (isCompact ? 170 : 230) : (isCompact ? 105 : 145));
        int gap = dp(10);
        LinearLayout row = null;
        for (int i = 0; i < artCandidates.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = gap;
                artGridCol.addView(row, rlp);
            }
            final ArtworkScraper.ArtCandidate c = artCandidates.get(i);
            FrameLayout card = new FrameLayout(this);
            card.setBackground(roundBg(Color.parseColor("#FF161F2C"), 8, COL_STEAM_HAIRLINE, 1));
            card.setClipToOutline(true);
            card.setFocusable(false);
            card.setDefaultFocusHighlightEnabled(false);

            ImageView iv = new ImageView(this);
            iv.setScaleType(artSlotIdx == 2 ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
            if (artSlotIdx == 2) iv.setPadding(dp(10), dp(10), dp(10), dp(26));
            card.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, thumbH));
            loadWallpaperThumbAsync(c.thumbUrl, iv);

            TextView lbl = new TextView(this);
            lbl.setText(c.label);
            lbl.setTextColor(COL_TEXT);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            lbl.setPadding(dp(8), dp(4), dp(8), dp(4));
            lbl.setBackgroundColor(Color.parseColor("#BB06090F"));
            FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.gravity = Gravity.BOTTOM;
            card.addView(lbl, llp);

            card.setOnClickListener(v -> {
                if (artEntry == null) return;
                Toast.makeText(this, "Downloading selected artwork...", Toast.LENGTH_SHORT).show();
                final String targetPkg = artEntry.pkg;
                final String targetSlot = artSlot;
                ArtworkScraper.downloadCandidateAsync(this, targetPkg, targetSlot, c.url, (ok, refreshed) -> {
                    if (ok) {
                        coverCache.evictAll();
                        bgCache.evictAll();
                        updateMediaForPkg(targetPkg, refreshed);
                        lastBgKey = null;
                        AppEntry cur = getSelectedEntry();
                        if (cur != null) updateHeroBackground(cur, 0, true);
                        Toast.makeText(MainActivity.this, "Artwork updated!", Toast.LENGTH_SHORT).show();
                        closeArtPicker();
                    } else {
                        Toast.makeText(MainActivity.this, "Download failed", Toast.LENGTH_SHORT).show();
                    }
                });
            });

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, thumbH, 1f);
            if (i % cols != cols - 1) clp.rightMargin = gap;
            row.addView(card, clp);
        }
        int rem = artCandidates.size() % cols;
        if (row != null && rem != 0) {
            for (int k = rem; k < cols; k++) {
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, dp(1), 1f);
                if (k != cols - 1) sp.rightMargin = gap;
                row.addView(new View(this), sp);
            }
        }
    }

    // --- ScreenScraper.fr Setup Dialog ---

    private void showScreenScraperDialog() {
        final ScreenScraperClient.Credentials c = ScreenScraperClient.getCredentials(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(18), dp(12), dp(18), dp(4));

        final EditText userEt = makeDialogInput("ScreenScraper Username", c.user);
        final EditText passEt = makeDialogInput("ScreenScraper Password", c.pass);
        passEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        final EditText devIdEt = makeDialogInput("Developer ID (optional)", c.devId);
        final EditText devPassEt = makeDialogInput("Developer Password (optional)", c.devPass);
        devPassEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        col.addView(userEt, lp);
        col.addView(passEt, lp);
        col.addView(devIdEt, lp);
        col.addView(devPassEt, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("ScreenScraper.fr Account")
            .setMessage("Unlocks retro box art, clear logos, descriptions, ratings & preview snap trailers for ROMs.")
            .setView(col)
            .setPositiveButton("Save", (d, w) -> {
                ScreenScraperClient.setCredentials(this,
                    userEt.getText().toString(),
                    passEt.getText().toString(),
                    devIdEt.getText().toString(),
                    devPassEt.getText().toString());
                Toast.makeText(this,
                    ScreenScraperClient.isConfigured(this) ? "ScreenScraper saved!" : "ScreenScraper cleared",
                    Toast.LENGTH_SHORT).show();
                if (detailOpen) refreshDetailScraperStatus();
            })
            .setNeutralButton("Open Sign-Up Page", (d, w) -> openUrlInBrowser("https://www.screenscraper.fr/"))
            .setNegativeButton("Cancel", null)
            .show();
    }

    // --- Controller Remapping Dialog (with live button capture) ---

    private void showControllerRemapDialog() {
        int preset = ControllerMapper.getPreset(this);
        boolean holdSel = ControllerMapper.isHoldSelectDetails(this);
        String[] items = new String[ControllerMapper.ACTIONS.length + 3];
        items[0] = "Layout Preset:  " + ControllerMapper.getPresetLabel(preset) + " (tap to cycle)";
        items[1] = "Hold Select -> Game Details:  " + (holdSel ? "ON" : "OFF");
        for (int i = 0; i < ControllerMapper.ACTIONS.length; i++) {
            String act = ControllerMapper.ACTIONS[i];
            int kc = ControllerMapper.getBoundKey(this, act);
            items[i + 2] = ControllerMapper.ACTION_LABELS[i] + ":  " + ControllerMapper.keyLabel(kc, isPlayStationPad);
        }
        items[items.length - 1] = "Reset to Defaults";

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Controller Remapping")
            .setItems(items, (d, which) -> {
                if (which == 0) {
                    int next = (preset == ControllerMapper.PRESET_DEFAULT)
                        ? ControllerMapper.PRESET_NINTENDO : ControllerMapper.PRESET_DEFAULT;
                    ControllerMapper.setPreset(this, next);
                    Toast.makeText(this, "Layout: " + ControllerMapper.getPresetLabel(next), Toast.LENGTH_SHORT).show();
                    showControllerRemapDialog();
                } else if (which == 1) {
                    ControllerMapper.setHoldSelectDetails(this, !holdSel);
                    showControllerRemapDialog();
                } else if (which == items.length - 1) {
                    ControllerMapper.resetDefaults(this);
                    Toast.makeText(this, "Controller map reset", Toast.LENGTH_SHORT).show();
                    showControllerRemapDialog();
                } else {
                    int actIdx = which - 2;
                    promptCaptureButton(ControllerMapper.ACTIONS[actIdx], ControllerMapper.ACTION_LABELS[actIdx]);
                }
            })
            .setNegativeButton("Done", null)
            .show();
    }

    private void promptCaptureButton(final String action, final String label) {
        final AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Remap: " + label)
            .setMessage("Press any gamepad button to bind...")
            .setNegativeButton("Cancel", (d, w) -> showControllerRemapDialog())
            .create();
        dlg.setOnKeyListener((dialog, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() != 0) return false;
            if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
                dialog.dismiss();
                showControllerRemapDialog();
                return true;
            }
            if (KeyEvent.isGamepadButton(keyCode)) {
                ControllerMapper.setCustomBinding(MainActivity.this, action, keyCode);
                Toast.makeText(MainActivity.this,
                    label + " -> " + ControllerMapper.keyLabel(keyCode, isPlayStationPad),
                    Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                showControllerRemapDialog();
                return true;
            }
            return false;
        });
        dlg.show();
    }

    // --- Hero Update Status & Peanuts Native Direct Management (v6.1) ---

    private void refreshCurrentHeroMeta() {
        AppEntry cur = getSelectedEntry();
        if (cur != null) {
            updateHeroSubStatus(cur);
        }
        if (menuOpen) {
            updateMenuVisuals();
        }
    }

    private void updateHeroSubStatus(AppEntry cur) {
        if (heroSubView == null || cur == null) return;
        String base = formatGameMeta(cur.pkg);
        String trackedPkg = ExternalUpdateChecker.resolveTrackedPackage(this, cur.pkg, cur.emulatorPkg);
        if (trackedPkg != null) {
            ExternalUpdateChecker.Status st = ExternalUpdateChecker.getStatus(this, trackedPkg);
            if (st != null && st.checked && st.updateAvailable) {
                SpannableStringBuilder sb = new SpannableStringBuilder(base);
                String verPrefix = trackedPkg.equals(cur.pkg)
                    ? ("v" + st.installedVersion)
                    : (st.displayName + " v" + st.installedVersion);
                sb.append("  ").append(BULLET).append("  ").append(verPrefix).append(" \u00B7 ");
                int s = sb.length();
                sb.append("Update available (").append(st.latestVersion).append(")");
                sb.setSpan(new ForegroundColorSpan(COL_AMBER), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new StyleSpan(Typeface.BOLD), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                heroSubView.setText(sb);
                return;
            }
        }
        heroSubView.setText(base);
    }

    private void openPlayStorePage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        try {
            Intent market = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg));
            market.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(market);
        } catch (Throwable t) {
            openUrlInBrowser("https://play.google.com/store/apps/details?id=" + pkg);
        }
    }

    private void showCustomRepoDialog(final AppEntry entry) {
        final EditText input = makeDialogInput("owner/repo (blank uses default)",
            ExternalUpdateChecker.getCustomRepo(this, entry.pkg));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Update Source — " + entry.title)
            .setMessage("Attach a GitHub repository (owner/repo) to track releases automatically. Leave blank to reset.")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Save & Check", (d, w) -> {
                ExternalUpdateChecker.setCustomRepo(this, entry.pkg, input.getText().toString());
                ExternalUpdateChecker.checkAllInstalledAsync(this, true, (chk, upd) -> {
                    refreshCurrentHeroMeta();
                    if (detailOpen) renderDetailOptions();
                });
                if (detailOpen) renderDetailOptions();
                Toast.makeText(this, "Update source saved", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showPeanutsSetupDialog() {
        final List<PeanutsManager.ManualGame> manuals = PeanutsManager.getManualGames(this);
        List<String> itemsList = new ArrayList<>();
        itemsList.add("+ Add Peanuts Game (Title ID)");
        itemsList.add("Open ROM Folders (Add .nutshell Folder)");
        for (PeanutsManager.ManualGame mg : manuals) {
            itemsList.add("Remove: " + mg.title + " [" + mg.titleId + "]");
        }
        final String[] items = itemsList.toArray(new String[0]);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Peanuts Native Games")
            .setMessage("Tip: In Peanuts Native, go to Settings -> Frontend -> Frontend folder and pick /sdcard/ROMs/Peanuts (or any ROM folder). Games sync automatically with no wrapper APKs needed.")
            .setItems(items, (d, which) -> {
                if (which == 0) {
                    showAddPeanutsGameDialog();
                } else if (which == 1) {
                    showRomFoldersDialog();
                } else {
                    int idx = which - 2;
                    if (idx >= 0 && idx < manuals.size()) {
                        PeanutsManager.ManualGame mg = manuals.get(idx);
                        PeanutsManager.removeManualGame(this, mg.titleId);
                        Toast.makeText(this, "Removed " + mg.title, Toast.LENGTH_SHORT).show();
                        scanLibraryAsync();
                    }
                }
            })
            .setNegativeButton("Done", null)
            .show();
    }

    private void showAddPeanutsGameDialog() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(18), dp(12), dp(18), dp(4));

        final EditText titleEt = makeDialogInput("Game Title (e.g. Tears of the Kingdom)", "");
        final EditText tidEt = makeDialogInput("16-hex Title ID (e.g. 0100F2C0115B6000)", "");
        tidEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        col.addView(titleEt, lp);
        col.addView(tidEt, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Add Peanuts Native Game")
            .setMessage("Creates a direct launchable tile using Peanuts Native's official Launch intent.")
            .setView(col)
            .setPositiveButton("Add", (d, w) -> {
                String t = titleEt.getText().toString().trim();
                String tid = tidEt.getText().toString().trim();
                if (t.isEmpty() || !PeanutsManager.isValidTitleId(tid)) {
                    Toast.makeText(this, "Enter a title and valid 16-hex Title ID", Toast.LENGTH_LONG).show();
                    return;
                }
                PeanutsManager.addManualGame(this, t, tid);
                Toast.makeText(this, "Added " + t + "!", Toast.LENGTH_SHORT).show();
                autoScrapeQueued = false;
                scanLibraryAsync();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    // =========================================================================
    // DreamDeck v7.0: Fullscreen Media Viewer, Search, Stats, Collections,
    // RetroAchievements, Kids/Guest Mode & One-Tap Update All Batch Flow
    // =========================================================================

    private FrameLayout buildMediaViewerOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#F505080E"));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setDefaultFocusHighlightEnabled(false);

        mediaIv = new ImageView(this);
        mediaIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mediaIv.setVisibility(View.GONE);
        overlay.addView(mediaIv, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mediaVideo = new VideoView(this);
        mediaVideo.setVisibility(View.GONE);
        FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        vlp.gravity = Gravity.CENTER;
        overlay.addView(mediaVideo, vlp);

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(dp(isCompact ? 14 : 28), dp(isCompact ? 12 : 20), dp(isCompact ? 14 : 28), dp(12));
        hdr.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { Color.parseColor("#CC05080E"), Color.TRANSPARENT }));

        mediaTitleTv = new TextView(this);
        mediaTitleTv.setTextColor(COL_TEXT);
        mediaTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        mediaTitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 14 : 18);
        mediaTitleTv.setSingleLine(true);
        mediaTitleTv.setEllipsize(TextUtils.TruncateAt.END);
        hdr.addView(mediaTitleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        mediaCounterTv = new TextView(this);
        mediaCounterTv.setTextColor(COL_STEAM_ICE);
        mediaCounterTv.setTypeface(Typeface.DEFAULT_BOLD);
        mediaCounterTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 11 : 13);
        mediaCounterTv.setPadding(0, 0, dp(12), 0);
        hdr.addView(mediaCounterTv);

        TextView prevBtn = makeDetailActionBtn("< PREV", Color.parseColor("#FF243244"), v -> stepMediaViewer(-1));
        hdr.addView(prevBtn);

        TextView nextBtn = makeDetailActionBtn("NEXT >", Color.parseColor("#FF243244"), v -> stepMediaViewer(1));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.leftMargin = dp(8);
        hdr.addView(nextBtn, nlp);

        TextView closeBtn = makeDetailActionBtn("CLOSE", Color.parseColor("#FF1C2532"), v -> closeMediaViewer());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dp(8);
        hdr.addView(closeBtn, clp);

        overlay.addView(hdr, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        return overlay;
    }

    private void openMediaViewer(int index, String title) {
        if (mediaOverlay == null || mediaItems.isEmpty()) return;
        stopPreviewVideo();
        mediaOpen = true;
        mediaIndex = Math.max(0, Math.min(index, mediaItems.size() - 1));
        mediaTitleTv.setText(title != null ? title : "Media");
        playSfx(sfxMenuOpenId, 0.48f, 1.0f);
        mediaOverlay.setVisibility(View.VISIBLE);
        syncOverlayBackdropBlur();
        showCurrentMediaItem();
    }

    private void showCurrentMediaItem() {
        if (mediaItems.isEmpty()) return;
        mediaCounterTv.setText((mediaIndex + 1) + " / " + mediaItems.size());
        String path = mediaItems.get(mediaIndex);
        boolean isVid = (mediaIndex < mediaIsVideo.size()) && Boolean.TRUE.equals(mediaIsVideo.get(mediaIndex));
        if (isVid) {
            mediaIv.setVisibility(View.GONE);
            mediaIv.setImageDrawable(null);
            mediaVideo.setVisibility(View.VISIBLE);
            try {
                mediaVideo.stopPlayback();
                mediaVideo.setVideoPath(path);
                mediaVideo.setOnPreparedListener(mp -> {
                    mp.setLooping(true);
                    mediaVideo.start();
                });
                mediaVideo.setOnErrorListener((mp, w, e) -> {
                    Toast.makeText(this, "Could not play trailer", Toast.LENGTH_SHORT).show();
                    return true;
                });
            } catch (Throwable ignored) {}
        } else {
            try { mediaVideo.stopPlayback(); } catch (Throwable ignored) {}
            mediaVideo.setVisibility(View.GONE);
            mediaIv.setVisibility(View.VISIBLE);
            mediaIv.setImageBitmap(decodeSampled(path, 1920, 1080, false));
        }
    }

    private void stepMediaViewer(int dir) {
        if (mediaItems.size() <= 1) return;
        mediaIndex = (mediaIndex + dir + mediaItems.size()) % mediaItems.size();
        playSfx(sfxScrollId, 0.42f, dir > 0 ? 1.04f : 0.96f);
        showCurrentMediaItem();
    }

    private void closeMediaViewer() {
        if (!mediaOpen) return;
        mediaOpen = false;
        try { if (mediaVideo != null) mediaVideo.stopPlayback(); } catch (Throwable ignored) {}
        if (mediaOverlay != null) mediaOverlay.setVisibility(View.GONE);
        syncOverlayBackdropBlur();
        playSfx(sfxMenuBackId, 0.45f, 1.0f);
    }

    // --- Instant Search Overlay ---

    private FrameLayout buildSearchOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#B006090F"));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setDefaultFocusHighlightEnabled(false);

        LinearLayout col = new LinearLayout(this);
        searchCard = col;
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(isCompact ? 14 : 28);
        col.setPadding(p, dp(isCompact ? 12 : 22), p, dp(isCompact ? 12 : 18));
        overlay.addView(col, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(top, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        searchInputEt = makeDialogInput("Search games, apps, platforms, collections...", "");
        searchInputEt.setSingleLine(true);
        searchInputEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (searchOpen) refreshSearchResults();
            }
        });
        top.addView(searchInputEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = makeDetailActionBtn("CLOSE", Color.parseColor("#FF1C2532"), v -> closeSearchOverlay());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = dp(10);
        top.addView(closeBtn, clp);

        HorizontalScrollView alphaScroll = new HorizontalScrollView(this);
        alphaScroll.setHorizontalScrollBarEnabled(false);
        alphaScroll.setFocusable(false);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = dp(10);
        alp.bottomMargin = dp(8);
        col.addView(alphaScroll, alp);

        searchAlphaRow = new LinearLayout(this);
        searchAlphaRow.setOrientation(LinearLayout.HORIZONTAL);
        alphaScroll.addView(searchAlphaRow);

        String[] letters = new String[27];
        letters[0] = "ALL";
        for (int i = 0; i < 26; i++) letters[i + 1] = String.valueOf((char) ('A' + i));
        for (final String l : letters) {
            TextView chip = makeShelfChip(l);
            chip.setTag(l);
            chip.setOnClickListener(v -> {
                searchLetterFilter = "ALL".equals(l) ? "" : l;
                updateAlphaChipVisuals();
                refreshSearchResults();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(6);
            searchAlphaRow.addView(chip, lp);
        }

        searchScroll = new ScrollView(this);
        searchScroll.setVerticalScrollBarEnabled(false);
        col.addView(searchScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        searchResultsCol = new LinearLayout(this);
        searchResultsCol.setOrientation(LinearLayout.VERTICAL);
        searchScroll.addView(searchResultsCol);

        TextView hint = new TextView(this);
        hint.setText("Tap or press A to launch  " + BULLET + "  X for Game Menu  " + BULLET + "  B to close");
        hint.setTextColor(COL_MUTED);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 11);
        hint.setPadding(0, dp(8), 0, 0);
        col.addView(hint);

        return overlay;
    }

    private void updateAlphaChipVisuals() {
        if (searchAlphaRow == null) return;
        for (int i = 0; i < searchAlphaRow.getChildCount(); i++) {
            View v = searchAlphaRow.getChildAt(i);
            if (!(v instanceof TextView)) continue;
            TextView tv = (TextView) v;
            String tag = String.valueOf(tv.getTag());
            boolean active = ("ALL".equals(tag) && searchLetterFilter.isEmpty()) || tag.equals(searchLetterFilter);
            tv.setTextColor(active ? COL_BG_DARK : COL_STEAM_ICE);
            tv.setBackground(roundBg(active ? COL_TEXT : Color.parseColor("#B8141E2B"), 4, active ? COL_TEXT : COL_STEAM_HAIRLINE, 1));
        }
    }

    private void openSearchOverlay() {
        if (searchOverlay == null) return;
        stopPreviewVideo();
        searchOpen = true;
        searchLetterFilter = "";
        searchFocusIdx = 0;
        if (searchInputEt != null) searchInputEt.setText("");
        updateAlphaChipVisuals();
        refreshSearchResults();
        playSfx(sfxMenuOpenId, 0.48f, 1.0f);
        syncOverlayBackdropBlur();
        searchOverlay.animate().cancel();
        searchOverlay.setAlpha(0f);
        searchOverlay.setVisibility(View.VISIBLE);
        searchOverlay.animate().alpha(1f).setDuration(180L).start();
        if (searchCard != null) {
            searchCard.animate().cancel();
            searchCard.setTranslationY(dp(14));
            searchCard.animate().translationY(0f).setDuration(180L)
                .setInterpolator(new DecelerateInterpolator(2.2f)).start();
        }
    }

    private void closeSearchOverlay() {
        if (!searchOpen) return;
        searchOpen = false;
        syncOverlayBackdropBlur();
        if (searchOverlay != null) {
            searchOverlay.animate().cancel();
            searchOverlay.animate().alpha(0f).setDuration(130L)
                .withEndAction(() -> {
                    if (!searchOpen && searchOverlay != null) searchOverlay.setVisibility(View.GONE);
                }).start();
        }
        try {
            android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && searchInputEt != null) imm.hideSoftInputFromWindow(searchInputEt.getWindowToken(), 0);
        } catch (Throwable ignored) {}
        playSfx(sfxMenuBackId, 0.45f, 1.0f);
    }

    private void refreshSearchResults() {
        if (searchResultsCol == null) return;
        searchResults.clear();
        searchResultRows.clear();
        searchResultsCol.removeAllViews();

        String q = (searchInputEt != null) ? searchInputEt.getText().toString().trim().toLowerCase(Locale.US) : "";
        Set<String> hidden = DeXAutoService.getHiddenApps(this);
        Set<String> seen = new HashSet<>();

        List<AppEntry> poolList = new ArrayList<>(rawGames);
        if (!GuestModeManager.isActive(this)) poolList.addAll(rawAllApps);

        for (AppEntry e : poolList) {
            if (hidden.contains(e.pkg) || !seen.add(e.pkg)) continue;
            if (!GuestModeManager.isAllowed(this, e.pkg, e.isGame)) continue;
            if (!searchLetterFilter.isEmpty()) {
                if (e.title == null || !e.title.toUpperCase(Locale.US).startsWith(searchLetterFilter)) continue;
            }
            if (!q.isEmpty()) {
                String hay = (e.title + " " + e.tag).toLowerCase(Locale.US);
                boolean hit = hay.contains(q);
                if (!hit) {
                    for (String col : CollectionManager.getCollectionsForPkg(this, e.pkg)) {
                        if (col.toLowerCase(Locale.US).contains(q)) { hit = true; break; }
                    }
                }
                if (!hit) continue;
            }
            searchResults.add(e);
        }
        Collections.sort(searchResults, (a, b) -> a.title.compareToIgnoreCase(b.title));
        if (searchFocusIdx >= searchResults.size()) searchFocusIdx = Math.max(0, searchResults.size() - 1);

        if (searchResults.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No matching games or apps.");
            empty.setTextColor(COL_MUTED);
            empty.setPadding(dp(8), dp(20), dp(8), dp(20));
            searchResultsCol.addView(empty);
            return;
        }

        for (int i = 0; i < searchResults.size(); i++) {
            final int idx = i;
            final AppEntry e = searchResults.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(isCompact ? 9 : 11), dp(12), dp(isCompact ? 9 : 11));
            row.setFocusable(false);
            row.setDefaultFocusHighlightEnabled(false);
            row.setOnClickListener(v -> {
                closeSearchOverlay();
                launchEntry(e, e.isGame);
            });
            row.setOnLongClickListener(v -> {
                closeSearchOverlay();
                openGameDetails(e);
                return true;
            });

            TextView titleTv = new TextView(this);
            titleTv.setText(e.title);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 12 : 14);
            titleTv.setSingleLine(true);
            titleTv.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(titleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tagTv = new TextView(this);
            tagTv.setText(e.tag);
            tagTv.setTypeface(Typeface.DEFAULT_BOLD);
            tagTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 11);
            tagTv.setTextColor(e.tagColor);
            row.addView(tagTv);

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(6);
            searchResultsCol.addView(row, rlp);
            searchResultRows.add(row);
        }
        updateSearchFocusVisuals();
    }

    private void updateSearchFocusVisuals() {
        for (int i = 0; i < searchResultRows.size(); i++) {
            boolean sel = (i == searchFocusIdx);
            LinearLayout row = searchResultRows.get(i);
            row.setBackground(sel
                ? roundBg(COL_TEXT, 6, 0, 0)
                : roundBg(Color.parseColor("#FF1C2532"), 6, Color.parseColor("#FF2A3544"), 1));
            if (row.getChildCount() > 0 && row.getChildAt(0) instanceof TextView) {
                ((TextView) row.getChildAt(0)).setTextColor(sel ? COL_BG_DARK : Color.parseColor("#DCE3EC"));
            }
        }
        if (searchScroll != null && searchFocusIdx >= 0 && searchFocusIdx < searchResultRows.size()) {
            final View row = searchResultRows.get(searchFocusIdx);
            searchScroll.post(() -> {
                int y = row.getTop() - Math.max(0, (searchScroll.getHeight() - row.getHeight()) / 2);
                searchScroll.smoothScrollTo(0, Math.max(0, y));
            });
        }
    }

    // --- Playtime & Gaming Recap Dashboard Overlay ---

    private FrameLayout buildStatsOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.parseColor("#B006090F"));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setDefaultFocusHighlightEnabled(false);

        LinearLayout col = new LinearLayout(this);
        statsCard = col;
        col.setOrientation(LinearLayout.VERTICAL);
        int p = dp(isCompact ? 14 : 30);
        col.setPadding(p, dp(isCompact ? 12 : 24), p, dp(isCompact ? 12 : 20));
        overlay.addView(col, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(this);
        t.setText("LIBRARY STATS & RECAP");
        t.setTextColor(COL_TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 15 : 22);
        t.setLetterSpacing(0.10f);
        hdr.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(makeDetailActionBtn("CLOSE", Color.parseColor("#FF1C2532"), v -> closeStatsOverlay()));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = dp(12);
        col.addView(hdr, hlp);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        statsBodyCol = new LinearLayout(this);
        statsBodyCol.setOrientation(LinearLayout.VERTICAL);
        sv.addView(statsBodyCol);
        col.addView(sv, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return overlay;
    }

    private void openStatsOverlay() {
        if (statsOverlay == null || statsBodyCol == null) return;
        stopPreviewVideo();
        statsOpen = true;
        List<StatsDashboardHelper.Item> items = new ArrayList<>();
        Set<String> hidden = DeXAutoService.getHiddenApps(this);
        for (AppEntry e : rawGames) {
            if (!hidden.contains(e.pkg)) items.add(new StatsDashboardHelper.Item(e.pkg, e.title, e.tag));
        }
        StatsDashboardHelper.Summary s = StatsDashboardHelper.compute(this, items);
        StatsDashboardHelper.populateView(this, statsBodyCol, s, currentAccentColor, isCompact);
        playSfx(sfxMenuOpenId, 0.48f, 1.0f);
        syncOverlayBackdropBlur();
        statsOverlay.animate().cancel();
        statsOverlay.setAlpha(0f);
        statsOverlay.setVisibility(View.VISIBLE);
        statsOverlay.animate().alpha(1f).setDuration(180L).start();
        if (statsCard != null) {
            statsCard.animate().cancel();
            statsCard.setTranslationY(dp(14));
            statsCard.animate().translationY(0f).setDuration(180L)
                .setInterpolator(new DecelerateInterpolator(2.2f)).start();
        }
    }

    private void closeStatsOverlay() {
        if (!statsOpen) return;
        statsOpen = false;
        syncOverlayBackdropBlur();
        if (statsOverlay != null) {
            statsOverlay.animate().cancel();
            statsOverlay.animate().alpha(0f).setDuration(130L)
                .withEndAction(() -> {
                    if (!statsOpen && statsOverlay != null) statsOverlay.setVisibility(View.GONE);
                }).start();
        }
        playSfx(sfxMenuBackId, 0.45f, 1.0f);
    }

    // --- Custom Collections Dialogs ---

    private void showCollectionsManagerDialog() {
        final List<String> cols = CollectionManager.getCollections(this);
        List<String> items = new ArrayList<>();
        items.add("+ New Collection");
        for (String c : cols) {
            int cnt = CollectionManager.getMembers(this, c).size();
            items.add("Delete: " + c + " (" + cnt + ")");
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Manage Collections")
            .setItems(items.toArray(new String[0]), (d, which) -> {
                if (which == 0) {
                    showCreateCollectionDialog(null);
                } else {
                    String name = cols.get(which - 1);
                    CollectionManager.deleteCollection(this, name);
                    Toast.makeText(this, "Deleted collection: " + name, Toast.LENGTH_SHORT).show();
                    rebuildFilteredLists();
                    rebuildCarousel();
                }
            })
            .setNegativeButton("Done", null)
            .show();
    }

    private void showCreateCollectionDialog(final AppEntry autoAddEntry) {
        final EditText input = makeDialogInput("e.g. Zelda, Couch Co-Op, Quick Sessions", "");
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("New Collection")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Create", (d, w) -> {
                String nm = input.getText().toString().trim();
                if (!CollectionManager.createCollection(this, nm)) {
                    Toast.makeText(this, "Collection name invalid or already exists", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (autoAddEntry != null) {
                    CollectionManager.toggleMember(this, nm, autoAddEntry.pkg);
                    if (detailOpen) renderDetailOptions();
                }
                Toast.makeText(this, "Created #" + nm, Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showAssignCollectionsDialog(final AppEntry entry) {
        final List<String> cols = CollectionManager.getCollections(this);
        if (cols.isEmpty()) {
            showCreateCollectionDialog(entry);
            return;
        }
        final boolean[] checked = new boolean[cols.size()];
        for (int i = 0; i < cols.size(); i++) {
            checked[i] = CollectionManager.isInCollection(this, cols.get(i), entry.pkg);
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Collections — " + entry.title)
            .setMultiChoiceItems(cols.toArray(new String[0]), checked, (d, which, isChecked) -> {
                CollectionManager.toggleMember(this, cols.get(which), entry.pkg);
            })
            .setNeutralButton("+ New", (d, w) -> showCreateCollectionDialog(entry))
            .setPositiveButton("Done", (d, w) -> {
                if (detailOpen) renderDetailOptions();
                rebuildFilteredLists();
                rebuildCarousel();
            })
            .show();
    }

    // --- RetroAchievements Setup Dialog ---

    private void showRetroAchievementsDialog() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(18), dp(12), dp(18), dp(4));

        final EditText userEt = makeDialogInput("RetroAchievements Username", RetroAchievementsClient.getUser(this));
        final EditText keyEt = makeDialogInput("Web API Key (blank to clear)", RetroAchievementsClient.getApiKey(this));
        keyEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        col.addView(userEt, lp);
        col.addView(keyEt, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("RetroAchievements")
            .setMessage("Free API shows earned trophies, completion %, and your next achievement inside the Game Menu for retro ROMs.")
            .setView(col)
            .setPositiveButton("Save", (d, w) -> {
                RetroAchievementsClient.setCredentials(this, userEt.getText().toString(), keyEt.getText().toString());
                Toast.makeText(this,
                    RetroAchievementsClient.isConfigured(this) ? "RetroAchievements saved!" : "RetroAchievements cleared",
                    Toast.LENGTH_SHORT).show();
                if (detailOpen && detailEntry != null) openGameDetails(detailEntry);
            })
            .setNeutralButton("Open RA Settings", (d, w) -> openUrlInBrowser("https://retroachievements.org/settings"))
            .setNegativeButton("Cancel", null)
            .show();
    }

    // --- Kids / Guest Lock Mode Dialogs ---

    private void showGuestModeDialog() {
        boolean hasPin = GuestModeManager.hasPin(this);
        boolean active = GuestModeManager.isActive(this);
        String[] items = {
            active ? "Disable Guest Mode" : "Enable Guest Mode",
            hasPin ? "Change 4-Digit PIN" : "Set 4-Digit PIN",
            "Choose Approved Games (" + GuestModeManager.getApprovedPkgs(this).size() + ")"
        };
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Kids / Guest Mode")
            .setMessage("Locks Quick Access, Settings, Uninstall, Hide, and unapproved apps behind a 4-digit PIN.")
            .setItems(items, (d, which) -> {
                if (which == 0) {
                    if (!hasPin) {
                        showGuestSetPinDialog(true);
                    } else {
                        GuestModeManager.setActive(this, !active);
                        rebuildFilteredLists();
                        rebuildCarousel();
                        updateControllerGlyphs();
                        Toast.makeText(this, !active ? "Guest Mode ENABLED" : "Guest Mode disabled", Toast.LENGTH_SHORT).show();
                    }
                } else if (which == 1) {
                    showGuestSetPinDialog(false);
                } else {
                    showGuestWhitelistDialog();
                }
            })
            .setNegativeButton("Close", null)
            .show();
    }

    private void showGuestSetPinDialog(final boolean enableAfter) {
        final EditText input = makeDialogInput("Enter 4-digit PIN", "");
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Set Guest Mode PIN")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Save PIN", (d, w) -> {
                String pin = input.getText().toString().trim();
                if (pin.length() < 4) {
                    Toast.makeText(this, "PIN must be at least 4 digits", Toast.LENGTH_SHORT).show();
                    return;
                }
                GuestModeManager.setPin(this, pin);
                if (enableAfter) {
                    GuestModeManager.setActive(this, true);
                    rebuildFilteredLists();
                    rebuildCarousel();
                    updateControllerGlyphs();
                    Toast.makeText(this, "Guest Mode ENABLED", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Guest PIN saved", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showGuestPinUnlockDialog() {
        final EditText input = makeDialogInput("4-digit PIN", "");
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Guest Mode Locked")
            .setMessage("Enter PIN to unlock Quick Access and full library.")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Unlock", (d, w) -> {
                if (GuestModeManager.verifyPin(this, input.getText().toString())) {
                    GuestModeManager.setActive(this, false);
                    rebuildFilteredLists();
                    rebuildCarousel();
                    updateControllerGlyphs();
                    Toast.makeText(this, "Guest Mode unlocked!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showGuestWhitelistDialog() {
        final List<AppEntry> all = new ArrayList<>(rawGames);
        Collections.sort(all, (a, b) -> a.title.compareToIgnoreCase(b.title));
        if (all.isEmpty()) return;
        final Set<String> approved = GuestModeManager.getApprovedPkgs(this);
        String[] names = new String[all.size()];
        boolean[] checked = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) {
            names[i] = all.get(i).title;
            checked[i] = approved.contains(all.get(i).pkg);
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Approved Games (Guest Mode)")
            .setMultiChoiceItems(names, checked, (d, which, isChecked) -> {
                String pkg = all.get(which).pkg;
                if (isChecked) approved.add(pkg);
                else approved.remove(pkg);
            })
            .setNeutralButton("Clear (All Games)", (d, w) -> {
                GuestModeManager.setApprovedPkgs(this, new HashSet<>());
                rebuildFilteredLists();
                rebuildCarousel();
            })
            .setPositiveButton("Save", (d, w) -> {
                GuestModeManager.setApprovedPkgs(this, approved);
                rebuildFilteredLists();
                rebuildCarousel();
                Toast.makeText(this, "Saved " + approved.size() + " approved games", Toast.LENGTH_SHORT).show();
            })
            .show();
    }

    // --- One-Tap "Update All" Batch Dialog ---

    private void showAppUpdatesDialog() {
        final List<ExternalUpdateChecker.Status> list = ExternalUpdateChecker.getUpdatesList(this);
        if (list.isEmpty()) {
            Toast.makeText(this, "All tracked apps are up to date!", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            ExternalUpdateChecker.Status st = list.get(i);
            boolean isPlay = isPlayStoreManaged(st.pkg);
            items[i] = st.displayName + ":  v" + st.installedVersion + " -> " + st.latestVersion
                + (isPlay ? "  [Play Store]" : "");
        }
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("App Updates (" + list.size() + ")")
            .setItems(items, (d, which) -> {
                ExternalUpdateChecker.Status st = list.get(which);
                if (isPlayStoreManaged(st.pkg)) openPlayStorePage(st.pkg);
                else startExternalInPlaceUpdate(st.pkg, st);
            })
            .setPositiveButton("Update All", (d, w) -> {
                pendingBatchUpdates.clear();
                for (ExternalUpdateChecker.Status st : list) {
                    if (!isPlayStoreManaged(st.pkg)) pendingBatchUpdates.add(st);
                }
                if (pendingBatchUpdates.isEmpty()) {
                    Toast.makeText(this, "All updates are managed by Google Play", Toast.LENGTH_SHORT).show();
                } else {
                    startNextBatchUpdate();
                }
            })
            .setNeutralButton("Re-Check", (d, w) -> {
                ExternalUpdateChecker.checkAllInstalledAsync(this, true, (c, u) -> showAppUpdatesDialog());
            })
            .setNegativeButton("Close", null)
            .show();
    }

    private void startNextBatchUpdate() {
        if (pendingBatchUpdates.isEmpty()) return;
        ExternalUpdateChecker.Status next = pendingBatchUpdates.remove(0);
        startExternalInPlaceUpdate(next.pkg, next);
    }

    private void promptNextBatchUpdate() {
        if (pendingBatchUpdates.isEmpty()) return;
        final ExternalUpdateChecker.Status next = pendingBatchUpdates.get(0);
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Next Update (" + pendingBatchUpdates.size() + " remaining)")
            .setMessage("Continue updating " + next.displayName + " to " + next.latestVersion + "?")
            .setPositiveButton("Update", (d, w) -> startNextBatchUpdate())
            .setNegativeButton("Stop Batch", (d, w) -> pendingBatchUpdates.clear())
            .show();
    }
}
