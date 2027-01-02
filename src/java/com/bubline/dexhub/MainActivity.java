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

    final QuickMenuController quickMenu = new QuickMenuController(this);
    final WallpaperPickerController wpPicker = new WallpaperPickerController(this);
    final GameDetailsController gameDetails = new GameDetailsController(this);
    final ArtPickerController artPicker = new ArtPickerController(this);
    final OverlaysController overlays = new OverlaysController(this);
    final LauncherDialogs dialogs = new LauncherDialogs(this);
    final HomeCarouselController carousel = new HomeCarouselController(this);
    final InputDispatchController input = new InputDispatchController(this);
    final LibraryLaunchController library = new LibraryLaunchController(this);

    static final String KEY_EXT_AUDIO = "external_display_audio_output";
    static final int TAB_GAMES = 0;
    static final int TAB_FAVORITES = 1;
    static final int TAB_ALL_APPS = 2;
    boolean isCompact = false;
    boolean isPortrait = false;
    boolean isNarrow = false;
    int topBarHDp = 58;
    int footerHDp = 46;
    int contentPadXDp = 44;
    int cardWDp = 210;
    int wideCardWDp = 420;
    int cardHDp = 315;
    int cardGapDp = 20;
    int heroTitleSp = 34;
    int playPadXDp = 34;
    int drawerWDp = 460;
    int lastBucketKey = -1;
    final Handler ui = new Handler(Looper.getMainLooper());
    final ExecutorService pool = Executors.newFixedThreadPool(3);
    LruCache<String, Bitmap> coverCache;
    LruCache<String, Bitmap> bgCache;
    final List<AppEntry> rawGames = new ArrayList<>();
    final List<AppEntry> rawAllApps = new ArrayList<>();
    final List<AppEntry> gameEntries = new ArrayList<>();
    final List<AppEntry> favoriteEntries = new ArrayList<>();
    final List<AppEntry> allAppEntries = new ArrayList<>();
    final List<FrameLayout> cardViews = new ArrayList<>();
    final List<View> dotViews = new ArrayList<>();
    int activeTab = TAB_GAMES;
    int selectedIndex = 0;
    String lastBgKey = null;
    boolean bgToggle = false;
    boolean isFullscreenRequested = true;
    boolean fullscreenAttemptedThisStart = false;
    boolean needsReloadOnStart = false;
    boolean needsResortOnResume = false;
    boolean startupSplashShown = false;
    boolean startupChimePlayed = false;
    boolean autoScrapeQueued = false;
    InputManager inputManager;
    DisplayManager phoneDisplayManager;
    boolean phoneDisplayListenerRegistered = false;
    boolean isPlayStationPad = false;
    String connectedPadName = null;
    int holdDir = 0;
    int holdRepeatCount = 0;
    int stickHoldDir = 0;
    long lastMenuNavMs = 0;
    long lastTabMs = 0;
    FrameLayout rootLayout;
    LinearLayout mainCol;
    LiveBackdropView liveBackdrop;
    VideoWallpaperView videoBackdrop;
    FrameLayout bgStage;
    ImageView bgViewA;
    ImageView bgViewB;
    FrameLayout shellStage;
    boolean shellBlurred = false;
    ValueAnimator accentColorAnim;
    FrameLayout tabsWrap;
    View tabIndicator;
    ValueAnimator tabIndAnim;
    View scrimV;
    View scrimL;
    View ambientGlowOrb;
    View topAccentBar;
    TextView brandView;
    TextView l1Badge;
    TextView r1Badge;
    TextView tabGamesView;
    TextView tabFavView;
    View tabFavSpacer;
    TextView tabAppsView;
    TextView padPill;
    TextView guestBadge;
    int connectedPadDeviceId = -1;
    int connectedPadBatteryPct = -1;
    boolean connectedPadCharging = false;
    TextView audioPill;
    TextView tempPill;
    View tempPillSpacer;
    TextView batPill;
    TextView clockView;
    TextView shelfHeaderView;
    TextView filterPill;
    TextView sortPill;
    TextView layoutPill;
    TextView searchPill;
    LinearLayout contentCol;
    View carouselTopSpacer;
    View carouselBotSpacer;
    LinearLayout heroRow;
    FrameLayout carouselWrap;
    LinearLayout verticalStage;
    ScrollView verticalScroll;
    LinearLayout verticalCol;
    LinearLayout verticalHeroSlot;
    int verticalItemStride = 0;
    ValueAnimator kenBurnsAnim;
    TextView shelfCountView;
    LinearLayout heroLeft;
    TextView heroTagView;
    FrameLayout heroTitleSlot;
    ImageView heroLogoView;
    TextView heroTitleView;
    TextView heroSubView;
    TextView playBtnView;
    static final int REQ_IMPORT_WP = 9001;
    static final int REQ_PICK_ROM_FOLDER = 9002;
    static final int REQ_IMPORT_ART = 9003;
    static final int REQ_IMPORT_TRAILER = 9004;
    static final String EXTRA_SKIP_BOOT = "skip_boot_anim";
    VideoWallpaperView previewVideoView;
    Runnable pendingPreviewRunnable;
    String activePreviewPath = null;
    boolean restoreAudioOnResume = false;
    int savedGlobalAudio = 0;
    boolean restoreGlyphOnResume = false;
    int savedGlobalGlyph = 0;
    boolean restoreBrightnessOnResume = false;
    int savedGlobalBrightness = -1;
    boolean selectDown = false;
    boolean selectHoldFired = false;
    final Runnable selectHoldRunnable = this::handleSelectHold;
    int peanutsGameCount = 0;
    static final String[] SORT_LABELS = { "RECENT", "MOST PLAYED", "A-Z" };
    static final long UPDATE_CHECK_INTERVAL_MS = 24L * 3_600_000L;
    int currentAccentColor = LauncherUiHelpers.COL_STEAM_BLUE;
    String lastHeroLogoKey = null;
    String availableUpdateTag = null;
    long lastSliderStepMs = 0L;
    boolean l2Held = false;
    boolean r2Held = false;
    final Map<String, Integer> accentCache = new ConcurrentHashMap<>();
    final List<String> availablePlatformTags = new ArrayList<>();
    HorizontalScrollView carouselScroll;
    LinearLayout carouselRow;
    LinearLayout dotsRow;
    TextView emptyHintView;
    TextView footerMenuChip;
    TextView footerHintsView;
    ValueAnimator pulseAnim;
    ValueAnimator scrollAnim;
    float pulseFactor = 0.72f;
    Runnable pendingBgRunnable;
    SoundPool soundPool;
    int sfxScrollId;
    int sfxLaunchId;
    int sfxTabId;
    int sfxMenuOpenId;
    int sfxMenuBackId;
    int sfxMenuTickId;
    BootSplashView activeBootSplash = null;
    MediaPlayer bootSoundPlayer = null;
    boolean soundPoolReady = false;
    final SimpleDateFormat clockFmt = new SimpleDateFormat("h:mm a", Locale.US);
    final Runnable telemetryTick = new Runnable() {
        @Override
        public void run() {
            updateTelemetry();
            ui.postDelayed(this, 3000);
        }
    };
    final Runnable holdRunnable = new Runnable() {
        @Override
        public void run() {
            if (holdDir == 0 || quickMenu.menuOpen) return;
            holdRepeatCount++;
            stepSelection(holdDir, holdRepeatCount >= 2);
            long nextDelay = (holdRepeatCount <= 3) ? 135L : 72L;
            ui.postDelayed(this, nextDelay);
        }
    };
    final InputManager.InputDeviceListener inputListener = new InputManager.InputDeviceListener() {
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
    final DisplayManager.DisplayListener phoneDisplayListener = new DisplayManager.DisplayListener() {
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
    Boolean cachedDexBuild = null;

    int dp(float v) { return LauncherUiHelpers.dp(this, v); }
    GradientDrawable roundBg(int fillColor, int radiusDp, int strokeColor, int strokeDp) { return LauncherUiHelpers.roundBg(this, fillColor, radiusDp, strokeColor, strokeDp); }
    GradientDrawable makeGlowOrb(int color) { return LauncherUiHelpers.makeGlowOrb(color); }
    GradientDrawable makeSteamPlayBg() { return LauncherUiHelpers.makeSteamPlayBg(this); }
    Drawable makeDrawerBg() { return LauncherUiHelpers.makeDrawerBg(this); }
    Drawable makeActiveTabBg() { return LauncherUiHelpers.makeActiveTabBg(this); }

    void handleSelectHold() { input.handleSelectHold(); }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window win = getWindow();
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

            boolean wasMenu = quickMenu.menuOpen;
            int prevMenuScreen = quickMenu.menuScreen;
            int prevMenuIndex = quickMenu.menuIndex;
            int prevMenuRootIndex = quickMenu.menuRootIndex;
            boolean wasDetail = gameDetails.detailOpen;
            AppEntry prevDetailEntry = gameDetails.detailEntry;
            int prevDetailFocus = gameDetails.detailFocusIdx;
            boolean prevDetailLaunch = gameDetails.detailLaunchSubmenu;
            boolean wasWp = wpPicker.wpOpen;
            int prevWpCat = wpPicker.wpCatIndex;
            int prevWpFocus = wpPicker.wpFocusIndex;
            boolean prevWpRet = wpPicker.wpReturnToMenu;
            int prevWpRetScreen = wpPicker.wpReturnScreen;
            int prevWpRetIndex = wpPicker.wpReturnIndex;
            int prevWpRetRootIndex = wpPicker.wpReturnRootIndex;
        boolean wasArt = artPicker.artOpen;
        AppEntry prevArtEntry = artPicker.artEntry;
        int prevArtSlot = artPicker.artSlotIdx;
        boolean wasMedia = overlays.mediaOpen;
        int prevMediaIdx = overlays.mediaIndex;
        List<String> prevMediaItems = new ArrayList<>(overlays.mediaItems);
        List<Boolean> prevMediaIsVid = new ArrayList<>(overlays.mediaIsVideo);
        boolean wasSearch = overlays.searchOpen;
        String prevSearchQ = (overlays.searchInputEt != null) ? overlays.searchInputEt.getText().toString() : "";
        boolean wasStats = overlays.statsOpen;

        quickMenu.menuOpen = false;
        gameDetails.detailOpen = false;
        gameDetails.detailLaunchSubmenu = false;
        wpPicker.wpOpen = false;
        artPicker.artOpen = false;
        overlays.mediaOpen = false;
        overlays.searchOpen = false;
        overlays.statsOpen = false;
        if (overlays.mediaVideo != null) {
            try { overlays.mediaVideo.stopPlayback(); } catch (Throwable ignored) {}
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
                quickMenu.menuOpen = true;
                quickMenu.menuScreen = prevMenuScreen;
                quickMenu.menuIndex = prevMenuIndex;
                quickMenu.menuRootIndex = prevMenuRootIndex;
                quickMenu.renderMenuScreen();
                quickMenu.menuOverlay.setAlpha(1f);
                quickMenu.menuCard.setTranslationX(0f);
                quickMenu.menuOverlay.setVisibility(View.VISIBLE);
            } else if (wasDetail && prevDetailEntry != null) {
                gameDetails.openGameDetails(prevDetailEntry);
                if (prevDetailLaunch) {
                    gameDetails.detailLaunchSubmenu = true;
                    gameDetails.renderDetailOptions();
                }
                gameDetails.detailFocusIdx = Math.max(-1, Math.min(prevDetailFocus, gameDetails.detailOptions.size() - 1));
                gameDetails.updateDetailOptionFocus(true);
                gameDetails.detailOverlay.animate().cancel();
                gameDetails.detailOverlay.setAlpha(1f);
            } else if (wasWp) {
                wpPicker.wpOpen = true;
                wpPicker.wpReturnToMenu = prevWpRet;
                wpPicker.wpReturnScreen = prevWpRetScreen;
                wpPicker.wpReturnIndex = prevWpRetIndex;
                wpPicker.wpReturnRootIndex = prevWpRetRootIndex;
                wpPicker.wpCatIndex = prevWpCat;
                wpPicker.wpFocusIndex = prevWpFocus;
                wpPicker.updateWallpaperStatusLine();
                wpPicker.updateWallpaperCatChips();
                if (wpPicker.wpFooterView != null) {
                    wpPicker.wpFooterView.setText(isPlayStationPad
                        ? "D-Pad: Browse   " + LauncherUiHelpers.BULLET + "   Cross: Download & Apply   " + LauncherUiHelpers.BULLET
                            + "   L1 / R1: Category   " + LauncherUiHelpers.BULLET + "   Circle: Back"
                        : "D-Pad: Browse   " + LauncherUiHelpers.BULLET + "   A: Download & Apply   " + LauncherUiHelpers.BULLET
                            + "   LB / RB: Category   " + LauncherUiHelpers.BULLET + "   B: Back");
                }
                wpPicker.wpOverlay.setAlpha(1f);
                wpPicker.wpOverlay.setVisibility(View.VISIBLE);
                if (wpPicker.wpItems.isEmpty()) wpPicker.fetchWallpaperCategory(wpPicker.wpCatIndex);
                else wpPicker.renderWallpaperGrid(null);
            } else if (wasArt && prevArtEntry != null) {
                artPicker.openArtPicker(prevArtEntry, prevArtSlot);
                artPicker.artOverlay.animate().cancel();
                artPicker.artOverlay.setAlpha(1f);
            } else if (wasMedia && !prevMediaItems.isEmpty()) {
                overlays.mediaItems.clear();
                overlays.mediaItems.addAll(prevMediaItems);
                overlays.mediaIsVideo.clear();
                overlays.mediaIsVideo.addAll(prevMediaIsVid);
                overlays.openMediaViewer(prevMediaIdx, (gameDetails.detailEntry != null ? gameDetails.detailEntry.title : "Media"));
            } else if (wasSearch) {
                overlays.openSearchOverlay();
                if (overlays.searchInputEt != null) overlays.searchInputEt.setText(prevSearchQ);
            } else if (wasStats) {
                overlays.openStatsOverlay();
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
            if (gameDetails.detailOpen && gameDetails.detailEntry != null) gameDetails.openGameDetails(gameDetails.detailEntry);
        });
        if (!dialogs.pendingBatchUpdates.isEmpty() && !dialogs.batchPromptPending) {
            dialogs.batchPromptPending = true;
            ui.postDelayed(() -> {
                dialogs.batchPromptPending = false;
                if (!dialogs.pendingBatchUpdates.isEmpty()) dialogs.promptNextBatchUpdate();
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
        if (wpPicker.wpCancelFlag != null) {
            wpPicker.wpCancelFlag.set(true);
        }
        if (wpPicker.wpThumbCache != null) {
            wpPicker.wpThumbCache.evictAll();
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

    void computeLayoutMetrics() {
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

    boolean isExternalDisplay() {
        Display d = getDisplay();
        return d != null && d.getDisplayId() != Display.DEFAULT_DISPLAY;
    }

    boolean hasExternalDisplayConnected() {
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

    boolean hasUsbDualSenseDevice() { return input.hasUsbDualSenseDevice(); }

    void detectController() { input.detectController(); }

    void readGamepadBattery(InputDevice dev) { input.readGamepadBattery(dev); }

    String formatPadPillLabel(String name) { return input.formatPadPillLabel(name); }

    void updateControllerGlyphs() { input.updateControllerGlyphs(); }

    void initSounds() {
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            soundPool = new SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attrs)
                .build();
            int[] ids = SoundPackManager.loadIntoSoundPool(this, soundPool, DeXAutoService.getSoundPack(this));
            sfxScrollId = ids[0];
            sfxLaunchId = ids[1];
            sfxTabId = ids[2];
            sfxMenuOpenId = ids[3];
            sfxMenuBackId = ids[4];
            sfxMenuTickId = ids[5];
            soundPoolReady = true;
        } catch (Throwable t) {
            android.util.Log.w("BublineDexHub", "initSounds failed: " + t);
            soundPoolReady = false;
        }
    }

    void reloadSoundPack() {
        soundPoolReady = false;
        if (soundPool != null) {
            try { soundPool.release(); } catch (Throwable ignored) {}
            soundPool = null;
        }
        initSounds();
    }

    void playSfx(int soundId, float volume, float rate) {
        if (soundPool == null || !soundPoolReady || soundId == 0) return;
        if (!DeXAutoService.isUiSoundsEnabled(this)) return;
        try {
            soundPool.play(soundId, volume, volume, 1, 0, rate);
        } catch (Throwable ignored) {}
    }

    void playBootSound() {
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

    void releaseBootSound() {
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

    void resetMainReveal() {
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

    void applyBootReveal(float t) {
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

    void releaseBootIntro() {
        releaseBootSound();
        if (activeBootSplash != null) {
            activeBootSplash.cancelSilently();
            if (rootLayout != null) rootLayout.removeView(activeBootSplash);
            activeBootSplash = null;
        }
        resetMainReveal();
    }

    void showStartupSplash() {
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

    void releaseBitmapsForBackground() { carousel.releaseBitmapsForBackground(); }

    void reloadVisibleBitmaps() { carousel.reloadVisibleBitmaps(); }

    void requestDeXFullscreen(boolean enter) {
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

    void hideSystemBars() {
        try {
            WindowInsetsController ctrl = getWindow().getInsetsController();
            if (ctrl != null) {
                ctrl.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                ctrl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } catch (Throwable ignored) {}
    }

    void startPulseAnimator() {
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
                    border.setBackground(roundBg(Color.TRANSPARENT, LauncherUiHelpers.CARD_RADIUS_DP, c, isCompact ? 2 : 3));
                }
            }
        });
        pulseAnim.start();
    }

    void stopPulseAnimator() {
        if (pulseAnim != null) {
            pulseAnim.cancel();
            pulseAnim = null;
        }
    }

    void syncOverlayBackdropBlur() {
        if (shellStage == null) return;
        boolean anyOpen = quickMenu.menuOpen || wpPicker.wpOpen || gameDetails.detailOpen || artPicker.artOpen || overlays.mediaOpen || overlays.searchOpen || overlays.statsOpen;
        boolean wantBlur = anyOpen && !(quickMenu.menuOpen && quickMenu.menuScreen == quickMenu.MENU_DISPLAY) && !wpPicker.wpOpen;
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

    void animateFocusPill(final View pill, final View row, final boolean snap) {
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

    void moveTabIndicator(boolean snap) {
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

    void attachPressFeedback(final View v) {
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

    void playLaunchZoomEffect() {
        if (shellStage == null) return;
        shellStage.animate().cancel();
        shellStage.animate().scaleX(1.04f).scaleY(1.04f).alpha(0.35f)
            .setDuration(180L).setInterpolator(new DecelerateInterpolator(1.8f)).start();
    }

    TextView makeBumperBadge(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(LauncherUiHelpers.COL_MUTED);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9 : 10);
        tv.setPadding(dp(isCompact ? 5 : 7), dp(isCompact ? 2 : 3), dp(isCompact ? 5 : 7), dp(isCompact ? 2 : 3));
        tv.setBackground(roundBg(Color.parseColor("#8C121B28"), 6, Color.parseColor("#2AFFFFFF"), 1));
        return tv;
    }

    void buildUi() {
        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(LauncherUiHelpers.COL_BG_DARK);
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
        ambientGlowOrb.setBackground(makeGlowOrb(LauncherUiHelpers.COL_STEAM_BLUE));
        ambientGlowOrb.setAlpha(0.22f);
        FrameLayout.LayoutParams orbLp = new FrameLayout.LayoutParams(
            dp(isCompact ? 560 : 980), dp(isCompact ? 340 : 580));
        orbLp.gravity = Gravity.CENTER;
        shellStage.addView(ambientGlowOrb, orbLp);

        topAccentBar = new View(this);
        topAccentBar.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            new int[] { Color.TRANSPARENT, LauncherUiHelpers.COL_STEAM_BLUE, Color.TRANSPARENT }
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
        brandView.setTextColor(LauncherUiHelpers.COL_TEXT);
        brandView.setTypeface(Typeface.DEFAULT_BOLD);
        brandView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 12.5f);
        brandView.setLetterSpacing(isNarrow ? 0.10f : 0.14f);
        brandView.setPadding(dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6), dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6));
        brandView.setBackground(roundBg(LauncherUiHelpers.COL_STEAM_BLUE, 6, Color.parseColor("#44FFFFFF"), 1));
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
        guestBadge.setTextColor(LauncherUiHelpers.COL_AMBER);
        guestBadge.setBackground(roundBg(Color.parseColor("#B82A2112"), 6, Color.parseColor("#99FBBF24"), 1));
        guestBadge.setVisibility(GuestModeManager.isActive(this) ? View.VISIBLE : View.GONE);
        topBar.addView(guestBadge);
        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));

        padPill = makeTelemetryPill("GAMEPAD");
        padPill.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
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
        tempPill = makeTelemetryPill("--.-" + LauncherUiHelpers.DEG + "C");
        if (isNarrow || !initPerfStats) tempPill.setVisibility(View.GONE);
        topBar.addView(tempPill);

        if (!isNarrow) topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));
        batPill = makeTelemetryPill("--%");
        if (isNarrow) batPill.setVisibility(View.GONE);
        topBar.addView(batPill);

        topBar.addView(new View(this), new LinearLayout.LayoutParams(dp(isCompact ? 8 : 14), 1));
        clockView = new TextView(this);
        clockView.setTextColor(LauncherUiHelpers.COL_TEXT);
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
        shelfHeaderView.setTextColor(LauncherUiHelpers.COL_MUTED);
        shelfHeaderView.setTypeface(Typeface.DEFAULT_BOLD);
        shelfHeaderView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12);
        shelfHeaderView.setLetterSpacing(0.14f);
        shelfHeaderRow.addView(shelfHeaderView, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        searchPill = makeShelfChip("SEARCH");
        searchPill.setOnClickListener(v -> overlays.openSearchOverlay());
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
        filterPill.setOnClickListener(v -> dialogs.showFilterPickerDialog());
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
        emptyHintView.setTextColor(LauncherUiHelpers.COL_MUTED);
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
        heroTagView.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
        heroTagView.setTypeface(Typeface.DEFAULT_BOLD);
        heroTagView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9 : 10.5f);
        heroTagView.setLetterSpacing(0.12f);
        heroTagView.setPadding(dp(isCompact ? 8 : 10), dp(isCompact ? 2 : 4), dp(isCompact ? 8 : 10), dp(isCompact ? 2 : 4));
        heroTagView.setBackground(roundBg(Color.parseColor("#FF232C37"), 4, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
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
        heroTitleView.setTextColor(LauncherUiHelpers.COL_TEXT);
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
        heroTitleView.setOnClickListener(v -> gameDetails.openGameDetails(getSelectedEntry()));

        heroSubView = new TextView(this);
        heroSubView.setText("Scanning installed library...");
        heroSubView.setTextColor(LauncherUiHelpers.COL_MUTED);
        heroSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 13);
        heroSubView.setMaxLines(isPortrait ? 2 : 1);
        heroSubView.setEllipsize(TextUtils.TruncateAt.END);
        heroSubView.setPadding(dp(1), dp(isCompact ? 2 : 4), 0, 0);
        heroLeft.addView(heroSubView, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        playBtnView = new TextView(this);
        playBtnView.setText(LauncherUiHelpers.PLAY + "  PLAY");
        playBtnView.setTextColor(LauncherUiHelpers.COL_TEXT);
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
        footerMenuChip.setTextColor(LauncherUiHelpers.COL_TEXT);
        footerMenuChip.setTypeface(Typeface.DEFAULT_BOLD);
        footerMenuChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10 : 12);
        footerMenuChip.setLetterSpacing(0.06f);
        footerMenuChip.setPadding(dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6), dp(isCompact ? 8 : 12), dp(isCompact ? 4 : 6));
        footerMenuChip.setBackground(roundBg(Color.parseColor("#8C121B28"), 6, Color.parseColor("#2AFFFFFF"), 1));
        attachPressFeedback(footerMenuChip);
        footerMenuChip.setOnClickListener(v -> quickMenu.toggleQuickMenu());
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
        quickMenu.menuOverlay = quickMenu.buildQuickMenu();
        quickMenu.menuOverlay.setVisibility(View.GONE);
        rootLayout.addView(quickMenu.menuOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- LIVE WALLPAPER PICKER OVERLAY ---
        wpPicker.wpOverlay = wpPicker.buildWallpaperPickerOverlay();
        wpPicker.wpOverlay.setVisibility(View.GONE);
        rootLayout.addView(wpPicker.wpOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- GAME DETAILS OVERLAY ---
        gameDetails.detailOverlay = gameDetails.buildGameDetailsOverlay();
        gameDetails.detailOverlay.setVisibility(View.GONE);
        rootLayout.addView(gameDetails.detailOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- MANUAL ARTWORK PICKER OVERLAY ---
        artPicker.artOverlay = artPicker.buildArtPickerOverlay();
        artPicker.artOverlay.setVisibility(View.GONE);
        rootLayout.addView(artPicker.artOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- FULLSCREEN MEDIA VIEWER OVERLAY ---
        overlays.mediaOverlay = overlays.buildMediaViewerOverlay();
        overlays.mediaOverlay.setVisibility(View.GONE);
        rootLayout.addView(overlays.mediaOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- INSTANT SEARCH OVERLAY ---
        overlays.searchOverlay = overlays.buildSearchOverlay();
        overlays.searchOverlay.setVisibility(View.GONE);
        rootLayout.addView(overlays.searchOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // --- LIBRARY STATS & RECAP OVERLAY ---
        overlays.statsOverlay = overlays.buildStatsOverlay();
        overlays.statsOverlay.setVisibility(View.GONE);
        rootLayout.addView(overlays.statsOverlay, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(rootLayout);
        applyBackdropMode();
        updateTabVisuals();
        startKenBurnsIfActive();
    }

    void startKenBurnsIfActive() { carousel.startKenBurnsIfActive(); }

    void stopKenBurns() { carousel.stopKenBurns(); }

    void applyBackdropMode() { carousel.applyBackdropMode(); }

    boolean hasFavorites() {
        return !favoriteEntries.isEmpty();
    }

    TextView makeTabPill(String label, final int tabId) {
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
                playSfx(sfxTabId, 0.48f, 1.0f);
                updateTabVisuals();
                rebuildCarousel();
            }
        });
        tv.setFocusable(false);
        tv.setFocusableInTouchMode(false);
        tv.setDefaultFocusHighlightEnabled(false);
        return tv;
    }

    TextView makeTelemetryPill(String initial) {
        TextView tv = new TextView(this);
        tv.setText(initial);
        tv.setTextColor(LauncherUiHelpers.COL_TEXT);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 11.5f);
        tv.setPadding(dp(isCompact ? 7 : 11), dp(isCompact ? 3 : 5), dp(isCompact ? 7 : 11), dp(isCompact ? 3 : 5));
        tv.setBackground(roundBg(Color.parseColor("#8C121B28"), 6, Color.parseColor("#2AFFFFFF"), 1));
        return tv;
    }

    void updateTabVisuals() {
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

        tabGamesView.setTextColor(activeTab == TAB_GAMES ? LauncherUiHelpers.COL_TEXT : LauncherUiHelpers.COL_MUTED);
        tabGamesView.setBackground(activeTab == TAB_GAMES ? makeActiveTabBg() : null);

        tabFavView.setTextColor(activeTab == TAB_FAVORITES ? LauncherUiHelpers.COL_TEXT : LauncherUiHelpers.COL_MUTED);
        tabFavView.setBackground(activeTab == TAB_FAVORITES ? makeActiveTabBg() : null);

        tabAppsView.setTextColor(activeTab == TAB_ALL_APPS ? LauncherUiHelpers.COL_TEXT : LauncherUiHelpers.COL_MUTED);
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

    TextView makeShelfChip(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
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

    void updateShelfChips() {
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
                filterPill.setTextColor(active ? LauncherUiHelpers.COL_TEXT : LauncherUiHelpers.COL_STEAM_ICE);
                filterPill.setBackground(roundBg(
                    active ? currentAccentColor : Color.parseColor("#B8141E2B"),
                    4, active ? currentAccentColor : LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
            }
        }
    }

    void cycleSortMode() {
        int next = (DeXAutoService.getSortMode(this) + 1) % 3;
        DeXAutoService.setSortMode(this, next);
        selectedIndex = 0;
        rebuildFilteredLists();
        rebuildCarousel();
        playSfx(sfxTabId, 0.45f, 1.04f);
        Toast.makeText(this, "Sort: " + SORT_LABELS[next], Toast.LENGTH_SHORT).show();
    }

    void toggleLibraryLayout() {
        int next = (DeXAutoService.getLibraryLayout(this) == 0) ? 1 : 0;
        DeXAutoService.setLibraryLayout(this, next);
        playSfx(sfxTabId, 0.45f, next == 1 ? 1.06f : 0.96f);
        updateShelfChips();
        rebuildCarousel();
        Toast.makeText(this, next == 1 ? "Layout: Vertical Carousel" : "Layout: Horizontal Carousel", Toast.LENGTH_SHORT).show();
    }

    void placeHeroRow(boolean inVerticalRightPane) { carousel.placeHeroRow(inVerticalRightPane); }

    void cyclePlatformFilter() {
        dialogs.showFilterPickerDialog();
    }

    void rebuildDots(int count) { carousel.rebuildDots(count); }

    void updateDots() { carousel.updateDots(); }

    boolean hasManifestPermission(String perm) {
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

    boolean isDexBuild() {
        if (cachedDexBuild != null) return cachedDexBuild.booleanValue();
        boolean hasSvc = false;
        try {
            hasSvc = (getPackageManager().getServiceInfo(new ComponentName(this, DeXAutoService.class), 0) != null);
        } catch (Throwable ignored) {}
        cachedDexBuild = Boolean.valueOf(hasSvc);
        return hasSvc;
    }

    String getAppVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null && pi.versionName != null) return pi.versionName;
        } catch (Throwable ignored) {}
        return "4.2";
    }

    void restartLauncher() {
        restartLauncher(false);
    }

    void restartLauncher(boolean skipBootAnim) {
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

    int getVolumePct() {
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

    void stepVolume(int dir) {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            int max = Math.max(1, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
            int cur = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            int step = Math.max(1, Math.round(max * 0.05f));
            int next = Math.max(0, Math.min(max, cur + dir * step));
            am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0);
            playSfx(sfxMenuTickId, 0.38f, dir > 0 ? 1.05f : 0.94f);
        } catch (Throwable ignored) {}
    }

    int getBrightnessPct() {
        return DeXAutoService.getSavedBrightness(this);
    }

    void stepBrightness(int dir) {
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
        playSfx(sfxMenuTickId, 0.38f, dir > 0 ? 1.05f : 0.94f);
    }

    void applySavedBrightness() {
        try {
            int pct = DeXAutoService.getSavedBrightness(this);
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = (pct < 0)
                ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                : Math.max(0.05f, Math.min(1.0f, pct / 100f));
            getWindow().setAttributes(lp);
        } catch (Throwable ignored) {}
    }

    void maybeCheckUpdatesQuietly() {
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
                    if (quickMenu.menuOpen) quickMenu.updateMenuVisuals();
                });
            } catch (Throwable ignored) {}
        });
    }

    void openAppInfo(String pkg) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(this, "Cannot open App Info", Toast.LENGTH_SHORT).show();
        }
    }

    void uninstallApp(String pkg) {
        try {
            Intent intent = new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            needsResortOnResume = true;
        } catch (Throwable t) {
            Toast.makeText(this, "Cannot uninstall " + pkg, Toast.LENGTH_SHORT).show();
        }
    }

    void openRomFolderPicker() {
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

    void exportBackupAction() {
        try {
            String msg = BackupManager.exportBackup(this);
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Backup failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    void openLocalTrailerPicker(String pkg) {
        gameDetails.pendingTrailerPkg = pkg;
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("video/mp4");
            startActivityForResult(intent, REQ_IMPORT_TRAILER);
        } catch (Throwable t) {
            try {
                Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
                fallback.setType("video/*");
                startActivityForResult(fallback, REQ_IMPORT_TRAILER);
            } catch (Throwable t2) {
                Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
            }
        }
    }

    void openLocalWallpaperPicker() {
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
            final String pkg = artPicker.pendingArtPkg;
            final String slot = artPicker.pendingArtSlot;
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
        if (requestCode == REQ_IMPORT_TRAILER && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            final String pkg = gameDetails.pendingTrailerPkg;
            if (pkg != null) {
                Toast.makeText(this, "Importing local trailer...", Toast.LENGTH_SHORT).show();
                pool.execute(() -> {
                    try {
                        InputStream is = getContentResolver().openInputStream(uri);
                        final boolean ok = ArtworkScraper.importLocalVideo(MainActivity.this, pkg, is);
                        ui.post(() -> {
                            if (ok) {
                                stopPreviewVideo();
                                activePreviewPath = null;
                                Toast.makeText(MainActivity.this, "Local trailer imported!", Toast.LENGTH_SHORT).show();
                                if (gameDetails.detailOpen && gameDetails.detailEntry != null && pkg.equals(gameDetails.detailEntry.pkg)) {
                                    gameDetails.openGameDetails(gameDetails.detailEntry);
                                } else if (gameDetails.detailOpen) {
                                    gameDetails.renderDetailOptions();
                                }
                            } else {
                                Toast.makeText(MainActivity.this, "Failed to import trailer", Toast.LENGTH_SHORT).show();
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

    void checkForUpdatesAsync() {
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

    void startInPlaceUpdate(final AppUpdater.ReleaseInfo info) {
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
        progTv.setTextColor(LauncherUiHelpers.COL_TEXT);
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

    void openUrlInBrowser(String url) {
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

    void toggleFavoriteSelected() {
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

    AppEntry getSelectedEntry() {
        List<AppEntry> list = activeList();
        if (list.isEmpty()) return null;
        int idx = Math.max(0, Math.min(selectedIndex, list.size() - 1));
        return list.get(idx);
    }

    void openAccessibilitySettings() {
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

    int readAudioMode() {
        try {
            return Settings.Global.getInt(getContentResolver(), KEY_EXT_AUDIO, 0);
        } catch (Throwable t) {
            return 0;
        }
    }

    void toggleAudioOutput() {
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

    void updateTelemetry() {
        if (connectedPadDeviceId >= 0) {
            try {
                InputDevice dev = InputDevice.getDevice(connectedPadDeviceId);
                if (dev != null) readGamepadBattery(dev);
            } catch (Throwable ignored) {}
            if (padPill != null && connectedPadName != null && !isNarrow) {
                padPill.setText(formatPadPillLabel(connectedPadName));
            }
            if (quickMenu.drawerPadView != null) {
                quickMenu.drawerPadView.setText(connectedPadName != null ? formatPadPillLabel(connectedPadName) : "TOUCH MODE");
            }
        }
        int ext = readAudioMode();
        boolean showExtAudio = hasExternalDisplayConnected();
        if (audioPill != null) {
            audioPill.setVisibility((!isNarrow && showExtAudio) ? View.VISIBLE : View.GONE);
            if (ext == 1) {
                audioPill.setText("HDMI");
                audioPill.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
                audioPill.setBackground(roundBg(Color.parseColor("#FF18202B"), 4, LauncherUiHelpers.COL_PANEL_BORDER, 1));
            } else {
                audioPill.setText("PHONE");
                audioPill.setTextColor(LauncherUiHelpers.COL_AMBER);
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
        if (quickMenu.drawerTempView != null) {
            quickMenu.drawerTempView.setVisibility(showPerfStats ? View.VISIBLE : View.GONE);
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
                tColor = LauncherUiHelpers.COL_RED;
            } else if (thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE || tempC >= 37.5f) {
                tLabel = "WARM";
                tColor = LauncherUiHelpers.COL_AMBER;
            } else {
                tLabel = "COOL";
                tColor = LauncherUiHelpers.COL_GREEN;
            }
            String tempStr = String.format(Locale.US, "%.1f%sC %s %s", tempC, LauncherUiHelpers.DEG, LauncherUiHelpers.BULLET, tLabel);
            if (tempPill != null) {
                tempPill.setText(tempStr);
                tempPill.setTextColor(tColor);
            }
            if (quickMenu.drawerTempView != null) {
                quickMenu.drawerTempView.setText(String.format(Locale.US, "%.1f%sC %s", tempC, LauncherUiHelpers.DEG, tLabel));
                quickMenu.drawerTempView.setTextColor(tColor);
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
            batText = String.format(Locale.US, "%s %d%% AC", LauncherUiHelpers.BOLT, level);
            batShort = batText;
        } else if (showPerfStats && hasWatts) {
            batText = String.format(Locale.US, "%s%d%% (%+.1fW)", charging ? (LauncherUiHelpers.BOLT + " ") : "", level, watts);
            batShort = String.format(Locale.US, "%s%d%% %+.1fW", charging ? LauncherUiHelpers.BOLT : "", level, watts);
        } else {
            batText = String.format(Locale.US, "%s%d%%", charging ? (LauncherUiHelpers.BOLT + " ") : "", level);
            batShort = batText;
        }
        if (batPill != null) {
            batPill.setText(batText);
            batPill.setTextColor(plugged ? LauncherUiHelpers.COL_GREEN : LauncherUiHelpers.COL_TEXT);
        }
        if (quickMenu.drawerBatView != null) {
            quickMenu.drawerBatView.setText(batShort);
            quickMenu.drawerBatView.setTextColor(plugged ? LauncherUiHelpers.COL_GREEN : LauncherUiHelpers.COL_TEXT);
        }

        if (clockView != null) {
            clockView.setText(clockFmt.format(new Date()));
        }
    }

    void scanLibraryAsync() { library.scanLibraryAsync(); }

    void rebuildFilteredLists() { library.rebuildFilteredLists(); }

    void sortEntries(List<AppEntry> list, final int sortMode) { library.sortEntries(list, sortMode); }

    void triggerAutoScrape(boolean showToast) { library.triggerAutoScrape(showToast); }

    void runScraper(List<ArtworkScraper.ScrapeTarget> targets, boolean forceOverwrite) { library.runScraper(targets, forceOverwrite); }

    void updateMediaForPkg(String pkg, ArtworkScraper.MediaPaths paths) { library.updateMediaForPkg(pkg, paths); }

    void evictPkgCaches(String pkg) { library.evictPkgCaches(pkg); }

    String formatGameMeta(String pkg) { return library.formatGameMeta(pkg); }

    String safeLabel(PackageManager pm, ResolveInfo ri, String fallback) { return library.safeLabel(pm, ri, fallback); }

    List<AppEntry> activeList() { return library.activeList(); }

    void rebuildCarousel() { carousel.rebuildCarousel(); }

    void loadCardArtAsync(final AppEntry entry, final boolean isWide, final ImageView coverIv, final ImageView logoIv, final View shadeV, final ImageView iconIv, final View fallbackBox) { carousel.loadCardArtAsync(entry, isWide, coverIv, logoIv, shadeV, iconIv, fallbackBox); }

    void updateSelection(boolean smooth, boolean fast, int dir, boolean wrapped) { carousel.updateSelection(smooth, fast, dir, wrapped); }

    void updateHeroBackground(final AppEntry entry, final int dir, boolean immediate) { carousel.updateHeroBackground(entry, dir, immediate); }

    void applyHeroBackgroundNow(final AppEntry entry, final int dir) { carousel.applyHeroBackgroundNow(entry, dir); }

    void updateHeroLogo(final AppEntry entry) { carousel.updateHeroLogo(entry); }

    void updateDynamicAccentFor(final AppEntry entry) { carousel.updateDynamicAccentFor(entry); }

    void applyAccentColor(int targetColor) { carousel.applyAccentColor(targetColor); }

    void applyAccentColorImmediate(int color) { carousel.applyAccentColorImmediate(color); }

    void crossFadeBg(Bitmap bmp, int dir) { carousel.crossFadeBg(bmp, dir); }

    void launchSelected() { library.launchSelected(); }

    void launchEntry(AppEntry e, boolean autoFullscreen) { library.launchEntry(e, autoFullscreen); }

    void launchPackage(String pkg, boolean autoFullscreen) { library.launchPackage(pkg, autoFullscreen); }

    void startHoldScroll(int dir) { input.startHoldScroll(dir); }

    void stopHoldScroll() { input.stopHoldScroll(); }

    void stepSelection(int delta, boolean fast) { input.stepSelection(delta, fast); }

    void switchTab(int delta) { input.switchTab(delta); }

    void fastJump(int dir) { input.fastJump(dir); }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) { return input.dispatchKeyEvent(event); }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) { return input.dispatchGenericMotionEvent(event); }
    boolean superDispatchKeyEvent(KeyEvent event) { return super.dispatchKeyEvent(event); }
    boolean superDispatchGenericMotionEvent(MotionEvent event) { return super.dispatchGenericMotionEvent(event); }

    void schedulePreviewVideo(final AppEntry entry) { carousel.schedulePreviewVideo(entry); }

    void stopPreviewVideo() { carousel.stopPreviewVideo(); }

    void applyPerGameOverrides(GameMetadata.LaunchSettings ls) { library.applyPerGameOverrides(ls); }

    void restorePerGameOverrides() { library.restorePerGameOverrides(); }

    boolean isPlayStoreManaged(String pkg) { return library.isPlayStoreManaged(pkg); }

    void refreshCurrentHeroMeta() { carousel.refreshCurrentHeroMeta(); }

    void updateHeroSubStatus(AppEntry cur) { carousel.updateHeroSubStatus(cur); }

    void openPlayStorePage(String pkg) { library.openPlayStorePage(pkg); }

}
