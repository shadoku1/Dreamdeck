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

    void handleSelectHold() {
        if (selectDown && !selectHoldFired && !quickMenu.menuOpen && !wpPicker.wpOpen && !gameDetails.detailOpen && !artPicker.artOpen) {
            selectHoldFired = true;
            gameDetails.openGameDetails(getSelectedEntry());
        }
    }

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

    boolean hasUsbDualSenseDevice() {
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

    void detectController() {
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

    void readGamepadBattery(InputDevice dev) {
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

    String formatPadPillLabel(String name) {
        if (name == null) return "TOUCH MODE";
        if (connectedPadBatteryPct > 0) {
            return "GAMEPAD: " + name + " (" + (connectedPadCharging ? LauncherUiHelpers.BOLT : "") + connectedPadBatteryPct + "%)";
        }
        return "GAMEPAD: " + name;
    }

    void updateControllerGlyphs() {
        if (padPill != null) {
            if (connectedPadName != null && !isNarrow) {
                padPill.setText(formatPadPillLabel(connectedPadName));
                padPill.setVisibility(View.VISIBLE);
            } else {
                padPill.setVisibility(View.GONE);
            }
        }
        if (quickMenu.drawerPadView != null) {
            quickMenu.drawerPadView.setText(connectedPadName != null ? formatPadPillLabel(connectedPadName) : "TOUCH MODE");
        }
        if (guestBadge != null) {
            guestBadge.setVisibility(GuestModeManager.isActive(this) ? View.VISIBLE : View.GONE);
        }
        if (l1Badge != null) l1Badge.setText(isPlayStationPad ? "L1" : "LB");
        if (r1Badge != null) r1Badge.setText(isPlayStationPad ? "R1" : "RB");

        if (footerMenuChip != null) {
            String base = isPlayStationPad ? "[Triangle]  MENU" : "[Y]  MENU";
            if (availableUpdateTag != null && !availableUpdateTag.isEmpty()) {
                footerMenuChip.setText(base + "  " + LauncherUiHelpers.BULLET + "  UPDATE");
                footerMenuChip.setBackground(roundBg(Color.parseColor("#FF1C2D42"), 4, LauncherUiHelpers.COL_STEAM_BLUE, 1));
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
                    ? "Cross: Play   " + LauncherUiHelpers.BULLET + "   " + xHint + "   " + LauncherUiHelpers.BULLET + "   Triangle: Menu"
                    : "A: Play   " + LauncherUiHelpers.BULLET + "   " + xHint + "   " + LauncherUiHelpers.BULLET + "   Y: Menu");
            } else if (isCompact) {
                footerHintsView.setText(isPlayStationPad
                    ? "D-Pad: Browse  " + LauncherUiHelpers.BULLET + "  Cross: Play  " + LauncherUiHelpers.BULLET + "  " + xHint + "  " + LauncherUiHelpers.BULLET + "  Select: Fav  " + LauncherUiHelpers.BULLET + "  Triangle: Menu"
                    : "D-Pad: Browse  " + LauncherUiHelpers.BULLET + "  A: Play  " + LauncherUiHelpers.BULLET + "  " + xHint + "  " + LauncherUiHelpers.BULLET + "  Select: Fav  " + LauncherUiHelpers.BULLET + "  Y: Menu");
            } else {
                footerHintsView.setText(isPlayStationPad
                    ? "D-Pad / Stick: Browse   " + LauncherUiHelpers.BULLET + "   Cross: Play   " + LauncherUiHelpers.BULLET
                        + "   " + xHint + "   " + LauncherUiHelpers.BULLET + "   L2/R2: Jump   " + LauncherUiHelpers.BULLET
                        + "   L1 / R1: Tabs   " + LauncherUiHelpers.BULLET + "   Triangle: Menu"
                    : "D-Pad / Stick: Browse   " + LauncherUiHelpers.BULLET + "   A: Play   " + LauncherUiHelpers.BULLET
                        + "   " + xHint + "   " + LauncherUiHelpers.BULLET + "   LT/RT: Jump   " + LauncherUiHelpers.BULLET
                        + "   LB / RB: Tabs   " + LauncherUiHelpers.BULLET + "   Y: Menu");
            }
        }
        if (quickMenu.drawerFooterView != null) {
            quickMenu.drawerFooterView.setText(isPlayStationPad
                ? "Up/Down: Select  " + LauncherUiHelpers.BULLET + "  Left/Right: Adjust  " + LauncherUiHelpers.BULLET + "  Cross: OK  " + LauncherUiHelpers.BULLET + "  Circle: Back"
                : "Up/Down: Select  " + LauncherUiHelpers.BULLET + "  Left/Right: Adjust  " + LauncherUiHelpers.BULLET + "  A: OK  " + LauncherUiHelpers.BULLET + "  B: Back");
        }
        if (gameDetails.detailFooterTv != null) {
            gameDetails.detailFooterTv.setText(isPlayStationPad
                ? "D-Pad: Select  " + LauncherUiHelpers.BULLET + "  Cross: Confirm  " + LauncherUiHelpers.BULLET + "  Select: Fav  " + LauncherUiHelpers.BULLET + "  Circle: Close"
                : "D-Pad: Select  " + LauncherUiHelpers.BULLET + "  A: Confirm  " + LauncherUiHelpers.BULLET + "  Select: Fav  " + LauncherUiHelpers.BULLET + "  B: Close");
        }
    }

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

    void releaseBitmapsForBackground() {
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

    void reloadVisibleBitmaps() {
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

    void startKenBurnsIfActive() {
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

    void stopKenBurns() {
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

    void applyBackdropMode() {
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

    void placeHeroRow(boolean inVerticalRightPane) {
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

    void cyclePlatformFilter() {
        dialogs.showFilterPickerDialog();
    }

    void rebuildDots(int count) {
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

    void updateDots() {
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

    void scanLibraryAsync() {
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

            for (int i = 0; i < LauncherUiHelpers.CURATED_GAMES.length; i++) {
                LauncherUiHelpers.CuratedDef def = LauncherUiHelpers.CURATED_GAMES[i];
                if (manualApps.contains(def.pkg)) continue;
                if (pm.getLaunchIntentForPackage(def.pkg) == null) continue;
                String cTitle = DeXAutoService.getCustomTitle(this, def.pkg);
                String cTag = DeXAutoService.getCustomTag(this, def.pkg);
                String fTitle = !cTitle.isEmpty() ? cTitle : def.title;
                String fTag = !cTag.isEmpty() ? cTag : def.tag;
                int fTagCol = !cTag.isEmpty() ? LauncherUiHelpers.tagColorFor(fTag, def.tagColor) : def.tagColor;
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
                    || pkg.startsWith("com.bubline.")) && !LauncherUiHelpers.isEmulatorOrEngine(pkg);
                if (!forcedGame && (forcedApp || !autoGame)) continue;
                String label = safeLabel(pm, e.getValue(), pkg);
                if (pkg.equals("dev.nxnative.android.peanuts")) label = "Peanuts Native";
                else if (pkg.equals("org.dolphinemu.dolphinemu")) label = "Dolphin Emulator";
                String tag = pkg.startsWith("com.bubline.") ? "PEANUTS NATIVE"
                    : (forcedGame ? "GAME" : "ANDROID GAME");
                int tagCol = pkg.startsWith("com.bubline.") ? LauncherUiHelpers.COL_STEAM_BLUE : LauncherUiHelpers.COL_GREEN;
                String cTitle = DeXAutoService.getCustomTitle(this, pkg);
                String cTag = DeXAutoService.getCustomTag(this, pkg);
                if (!cTitle.isEmpty()) label = cTitle;
                if (!cTag.isEmpty()) {
                    tag = cTag;
                    tagCol = LauncherUiHelpers.tagColorFor(tag, tagCol);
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
                int rCol = LauncherUiHelpers.tagColorFor(rTag, rom.accentColor);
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
                int pCol = LauncherUiHelpers.tagColorFor(pTag, pg.accentColor);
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
                boolean isEmu = LauncherUiHelpers.isEmulatorOrEngine(pkg);
                String tag = (pkg.equals("dev.nxnative.android.peanuts") || pkg.equals("dev.nxnative.android")) ? "RECOMP ENGINE"
                    : (isEmu ? "EMULATOR" : "APP");
                int tagCol = isEmu ? Color.parseColor("#60A5FA") : Color.parseColor("#64748B");
                String cTitle = DeXAutoService.getCustomTitle(this, pkg);
                String cTag = DeXAutoService.getCustomTag(this, pkg);
                if (!cTitle.isEmpty()) label = cTitle;
                if (!cTag.isEmpty()) {
                    tag = cTag;
                    tagCol = LauncherUiHelpers.tagColorFor(tag, tagCol);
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
                if (gameDetails.detailOpen && gameDetails.detailEntry != null) {
                    String wantPkg = gameDetails.detailEntry.pkg;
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
                        gameDetails.openGameDetails(refreshed);
                    } else {
                        gameDetails.closeGameDetails();
                    }
                }
                if (!autoScrapeQueued) {
                    autoScrapeQueued = true;
                    triggerAutoScrape(false);
                }
            });
        });
    }

    void rebuildFilteredLists() {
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

    void sortEntries(List<AppEntry> list, final int sortMode) {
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

    void triggerAutoScrape(boolean showToast) {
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

    void runScraper(List<ArtworkScraper.ScrapeTarget> targets, boolean forceOverwrite) {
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

    void updateMediaForPkg(String pkg, ArtworkScraper.MediaPaths paths) {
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

    void evictPkgCaches(String pkg) {
        Map<String, Bitmap> cSnap = coverCache.snapshot();
        for (String k : cSnap.keySet()) {
            if (k.contains(pkg)) coverCache.remove(k);
        }
        Map<String, Bitmap> bSnap = bgCache.snapshot();
        for (String k : bSnap.keySet()) {
            if (k.contains(pkg)) bgCache.remove(k);
        }
    }

    String formatGameMeta(String pkg) {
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
        return "Last played " + when + "   " + LauncherUiHelpers.BULLET + "   " + playStr;
    }

    String safeLabel(PackageManager pm, ResolveInfo ri, String fallback) {
        try {
            CharSequence cs = ri.loadLabel(pm);
            if (cs != null && cs.length() > 0) return cs.toString().trim();
        } catch (Throwable ignored) {}
        return fallback;
    }

    List<AppEntry> activeList() {
        if (activeTab == TAB_GAMES) return gameEntries;
        if (activeTab == TAB_FAVORITES) return favoriteEntries;
        return allAppEntries;
    }

    void rebuildCarousel() {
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
        int rad = dp(LauncherUiHelpers.CARD_RADIUS_DP);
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
                card.setBackground(roundBg(Color.parseColor("#11192B"), LauncherUiHelpers.CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));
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
            fbTitle.setTextColor(LauncherUiHelpers.COL_TEXT);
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
                lpBadge.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
                lpBadge.setTypeface(Typeface.DEFAULT_BOLD);
                lpBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 8 : 9.5f);
                lpBadge.setLetterSpacing(0.10f);
                lpBadge.setPadding(dp(8), dp(3), dp(8), dp(3));
                lpBadge.setBackground(roundBg(Color.parseColor("#CC0B1016"), 4, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
                FrameLayout.LayoutParams lbp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lbp.gravity = Gravity.TOP | Gravity.START;
                lbp.leftMargin = dp(10);
                lbp.topMargin = dp(10);
                card.addView(lpBadge, lbp);
            }

            View borderOverlay = new View(this);
            borderOverlay.setTag("border");
            borderOverlay.setBackground(roundBg(Color.TRANSPARENT, LauncherUiHelpers.CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));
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
                    playSfx(sfxScrollId, 0.54f, dir > 0 ? 1.03f : 0.97f);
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

    void loadCardArtAsync(final AppEntry entry, final boolean isWide,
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
                    Bitmap raw = LauncherUiHelpers.decodeSampled(m.logo, 640, 320, true);
                    logoBmp = LauncherUiHelpers.trimTransparentPadding(raw);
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
                    bgCard = LauncherUiHelpers.decodeSampled(bgSource, reqW, reqH, false);
                    if (bgCard != null) coverCache.put(k, bgCard);
                }
            }
            if (!hasDedicatedGrid && m.logo != null) {
                String lk = "logo:" + m.logo;
                logoBmp = coverCache.get(lk);
                if (logoBmp == null) {
                    logoBmp = LauncherUiHelpers.decodeSampled(m.logo, isWide ? 460 : 360, isWide ? 240 : 260, true);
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
                    onlyLogo = LauncherUiHelpers.decodeSampled(m.logo, 360, 260, true);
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
                        Bitmap tiny = LauncherUiHelpers.drawableToSmallBitmap(icon, 48);
                        brandCol = (tiny != null) ? LauncherUiHelpers.extractAccentColor(tiny) : LauncherUiHelpers.COL_STEAM_BLUE;
                        if (tiny != null) tiny.recycle();
                        accentCache.put("icon:" + entry.pkg, brandCol);
                    }
                    final int topBg = LauncherUiHelpers.blendColor(Color.parseColor("#0B1018"), brandCol, 0.34f);
                    final int botBg = LauncherUiHelpers.blendColor(Color.parseColor("#090D14"), brandCol, 0.14f);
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

    void updateSelection(boolean smooth, boolean fast, int dir, boolean wrapped) {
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
                        ? roundBg(Color.TRANSPARENT, LauncherUiHelpers.CARD_RADIUS_DP, LauncherUiHelpers.COL_TEXT, isCompact ? 2 : 3)
                        : roundBg(Color.TRANSPARENT, LauncherUiHelpers.CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));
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

    void updateHeroBackground(final AppEntry entry, final int dir, boolean immediate) {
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

    void applyHeroBackgroundNow(final AppEntry entry, final int dir) {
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
            final Bitmap bmp = LauncherUiHelpers.decodeSampled(path, 1280, 720, false);
            if (bmp != null) {
                bgCache.put(path, bmp);
                if (DeXAutoService.isDynamicAccent(MainActivity.this)) {
                    int c = LauncherUiHelpers.extractAccentColor(bmp);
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

    void updateHeroLogo(final AppEntry entry) {
        if (heroLogoView == null || heroTitleView == null) return;
        // Clear logos now live directly in the carousel; hero always displays crisp game title text
        lastHeroLogoKey = null;
        heroLogoView.setVisibility(View.GONE);
        heroTitleView.setVisibility(View.VISIBLE);
    }

    void updateDynamicAccentFor(final AppEntry entry) {
        if (!DeXAutoService.isDynamicAccent(this)) {
            applyAccentColor(LauncherUiHelpers.COL_STEAM_BLUE);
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
                Bitmap b = LauncherUiHelpers.decodeSampled(artPath, 160, 160, false);
                if (b != null) {
                    final int col = LauncherUiHelpers.extractAccentColor(b);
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
            applyAccentColor(entry.tagColor != 0 ? entry.tagColor : LauncherUiHelpers.COL_STEAM_BLUE);
        }
    }

    void applyAccentColor(int targetColor) {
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

    void applyAccentColorImmediate(int color) {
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

    void crossFadeBg(Bitmap bmp, int dir) {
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

    void launchSelected() {
        AppEntry e = getSelectedEntry();
        if (e != null) {
            launchEntry(e, (activeTab == TAB_GAMES) || e.isGame);
        }
    }

    void launchEntry(AppEntry e, boolean autoFullscreen) {
        if (e == null) return;
        stopPreviewVideo();
        GameMetadata.LaunchSettings ls = GameMetadata.getLaunchSettings(this, e.pkg);
        boolean effFs = (ls.fullscreen == 1) ? true : ((ls.fullscreen == 0) ? false : autoFullscreen);
        applyPerGameOverrides(ls);

        if (e.romPath != null && e.emulatorPkg != null) {
            try {
                Intent intent = RomScanner.buildLaunchIntent(this, e.emulatorPkg, e.romPath, e.tag);
                playSfx(sfxLaunchId, 0.64f, 1.0f);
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

    void launchPackage(String pkg, boolean autoFullscreen) {
        try {
            PackageManager pm = getPackageManager();
            Intent intent = pm.getLaunchIntentForPackage(pkg);
            if (intent == null) {
                Toast.makeText(this, "Cannot launch " + pkg, Toast.LENGTH_SHORT).show();
                return;
            }
            playSfx(sfxLaunchId, 0.64f, 1.0f);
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

    void startHoldScroll(int dir) {
        if (dir == 0) return;
        stopHoldScroll();
        holdDir = dir;
        holdRepeatCount = 0;
        stepSelection(dir, false);
        ui.postDelayed(holdRunnable, 300L);
    }

    void stopHoldScroll() {
        ui.removeCallbacks(holdRunnable);
        holdDir = 0;
        holdRepeatCount = 0;
    }

    void stepSelection(int delta, boolean fast) {
        List<AppEntry> list = activeList();
        int count = list.size();
        if (count <= 1) return;
        int next = (selectedIndex + delta + count) % count;
        boolean wrapped = Math.abs(next - selectedIndex) > 1;
        selectedIndex = next;
        float vol = fast ? 0.42f : 0.56f;
        float rate = wrapped ? (delta > 0 ? 1.05f : 0.94f) : (delta > 0 ? 1.03f : 0.97f);
        playSfx(sfxScrollId, vol, rate);
        updateSelection(true, fast, delta > 0 ? 1 : -1, wrapped);
    }

    void switchTab(int delta) {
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
        playSfx(sfxTabId, 0.48f, 1.0f);
        updateTabVisuals();
        rebuildCarousel();
    }

    void fastJump(int dir) {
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
        playSfx(sfxTabId, 0.42f, dir > 0 ? 1.05f : 0.95f);
        updateSelection(true, true, dir, false);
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

        if (artPicker.artOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) artPicker.closeArtPicker();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_L1 && event.getRepeatCount() == 0) {
                    if (artPicker.artEntry != null) artPicker.loadArtSlot((artPicker.artSlotIdx + 2) % 3);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_R1 && event.getRepeatCount() == 0) {
                    if (artPicker.artEntry != null) artPicker.loadArtSlot((artPicker.artSlotIdx + 1) % 3);
                    return true;
                }
            }
            return super.dispatchKeyEvent(event);
        }

        if (overlays.mediaOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) overlays.closeMediaViewer();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_BUTTON_L1) {
                    if (event.getRepeatCount() == 0) overlays.stepMediaViewer(-1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_RIGHT || kc == KeyEvent.KEYCODE_BUTTON_R1) {
                    if (event.getRepeatCount() == 0) overlays.stepMediaViewer(1);
                    return true;
                }
            }
            return true;
        }
        if (overlays.statsOpen) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                && (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE)) {
                overlays.closeStatsOverlay();
                return true;
            }
            return super.dispatchKeyEvent(event);
        }
        if (overlays.searchOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) overlays.closeSearchOverlay();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN && !overlays.searchResults.isEmpty()) {
                    overlays.searchFocusIdx = Math.min(overlays.searchResults.size() - 1, overlays.searchFocusIdx + 1);
                    overlays.updateSearchFocusVisuals();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_UP && !overlays.searchResults.isEmpty()) {
                    overlays.searchFocusIdx = Math.max(0, overlays.searchFocusIdx - 1);
                    overlays.updateSearchFocusVisuals();
                    return true;
                }
                if ((kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_ENTER) && !overlays.searchResults.isEmpty() && event.getRepeatCount() == 0) {
                    AppEntry pick = overlays.searchResults.get(Math.max(0, Math.min(overlays.searchFocusIdx, overlays.searchResults.size() - 1)));
                    overlays.closeSearchOverlay();
                    launchEntry(pick, pick.isGame);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_X && !overlays.searchResults.isEmpty() && event.getRepeatCount() == 0) {
                    AppEntry pick = overlays.searchResults.get(Math.max(0, Math.min(overlays.searchFocusIdx, overlays.searchResults.size() - 1)));
                    overlays.closeSearchOverlay();
                    gameDetails.openGameDetails(pick);
                    return true;
                }
            }
            return super.dispatchKeyEvent(event);
        }
        if (gameDetails.detailOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) {
                        if (gameDetails.detailLaunchSubmenu) {
                            gameDetails.detailLaunchSubmenu = false;
                            gameDetails.detailFocusIdx = 0;
                            playSfx(sfxMenuBackId, 0.44f, 1.0f);
                            gameDetails.renderDetailOptions();
                            gameDetails.updateDetailOptionFocus(true);
                            gameDetails.slideDetailOptionsWrap(-1);
                        } else {
                            gameDetails.closeGameDetails();
                        }
                    }
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_UP) {
                    gameDetails.stepDetailFocus(-1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN) {
                    gameDetails.stepDetailFocus(1);
                    return true;
                }
                if (gameDetails.detailLaunchSubmenu && gameDetails.detailFocusIdx >= 0
                    && (kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                    gameDetails.adjustDetailLaunchOption(gameDetails.detailFocusIdx, kc == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                    return true;
                }
                if ((kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER)
                    && event.getRepeatCount() == 0) {
                    gameDetails.executeDetailOption(gameDetails.detailFocusIdx);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_SELECT && event.getRepeatCount() == 0 && gameDetails.detailEntry != null) {
                    boolean added = DeXAutoService.toggleFavorite(this, gameDetails.detailEntry.pkg);
                    gameDetails.refreshDetailFavButton();
                    gameDetails.renderDetailOptions();
                    Toast.makeText(this, added ? "Pinned to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
                    rebuildFilteredLists();
                    rebuildCarousel();
                    return true;
                }
            }
            return true;
        }

        // Hold-Select shortcut for Game Details (short-press still toggles Favorite)
        if (!wpPicker.wpOpen && !quickMenu.menuOpen && kc == KeyEvent.KEYCODE_BUTTON_SELECT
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
        if (!wpPicker.wpOpen && !quickMenu.menuOpen) {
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

        if (wpPicker.wpOpen) {
            if (action == KeyEvent.ACTION_UP) return true;
        }
        if (quickMenu.menuOpen) {
            if (action == KeyEvent.ACTION_UP) return true;
        }

        if (action == KeyEvent.ACTION_DOWN) {
            if (wpPicker.wpOpen) {
                if (kc == KeyEvent.KEYCODE_DPAD_LEFT) { wpPicker.stepWallpaperFocus(-1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_RIGHT) { wpPicker.stepWallpaperFocus(1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_UP) { wpPicker.stepWallpaperFocus(-wpPicker.wpCols); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN) { wpPicker.stepWallpaperFocus(wpPicker.wpCols); return true; }
                if (kc == KeyEvent.KEYCODE_BUTTON_L1) {
                    if (event.getRepeatCount() == 0) wpPicker.switchWallpaperCategory(-1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_R1) {
                    if (event.getRepeatCount() == 0) wpPicker.switchWallpaperCategory(1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER) {
                    if (event.getRepeatCount() == 0 && wpPicker.wpFocusIndex >= 0 && wpPicker.wpFocusIndex < wpPicker.wpItems.size()) {
                        wpPicker.selectWallpaperItem(wpPicker.wpItems.get(wpPicker.wpFocusIndex));
                    }
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK
                    || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) wpPicker.closeWallpaperPicker();
                    return true;
                }
                return true;
            }
            if (quickMenu.menuOpen) {
                if (kc == KeyEvent.KEYCODE_DPAD_UP) { quickMenu.stepMenu(-1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN) { quickMenu.stepMenu(1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_LEFT) { quickMenu.adjustFocusedMenuSlider(-1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_RIGHT) { quickMenu.adjustFocusedMenuSlider(1); return true; }
                if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER) {
                    if (event.getRepeatCount() == 0) quickMenu.executeMenuItem(quickMenu.menuIndex);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK
                    || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) quickMenu.navigateMenuBack();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_Y || kc == KeyEvent.KEYCODE_MENU) {
                    if (event.getRepeatCount() == 0) quickMenu.closeQuickMenu();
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
                    else gameDetails.openGameDetails(getSelectedEntry());
                }
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_SELECT) {
                if (event.getRepeatCount() == 0) toggleFavoriteSelected();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_Y || kc == KeyEvent.KEYCODE_MENU || kc == KeyEvent.KEYCODE_BUTTON_START) {
                if (event.getRepeatCount() == 0) quickMenu.toggleQuickMenu();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_SEARCH || kc == KeyEvent.KEYCODE_BUTTON_THUMBL) {
                if (event.getRepeatCount() == 0) overlays.openSearchOverlay();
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

            if (wpPicker.wpOpen) {
                if (hx < -0.50f || lx < -0.50f) { wpPicker.stepWallpaperFocus(-1); return true; }
                if (hx > 0.50f || lx > 0.50f) { wpPicker.stepWallpaperFocus(1); return true; }
                if (hy < -0.50f || ly < -0.50f) { wpPicker.stepWallpaperFocus(-wpPicker.wpCols); return true; }
                if (hy > 0.50f || ly > 0.50f) { wpPicker.stepWallpaperFocus(wpPicker.wpCols); return true; }
                return true;
            }
            if (overlays.mediaOpen || overlays.statsOpen || overlays.searchOpen) {
                return true;
            }
            if (gameDetails.detailOpen) {
                if (hy < -0.50f || ly < -0.50f) { gameDetails.stepDetailFocus(-1); return true; }
                if (hy > 0.50f || ly > 0.50f) { gameDetails.stepDetailFocus(1); return true; }
                if (gameDetails.detailLaunchSubmenu && gameDetails.detailFocusIdx >= 0) {
                    long now = SystemClock.uptimeMillis();
                    if (now - gameDetails.lastDetailNavMs >= 160L) {
                        if (hx < -0.50f || lx < -0.50f) {
                            gameDetails.lastDetailNavMs = now;
                            gameDetails.adjustDetailLaunchOption(gameDetails.detailFocusIdx, -1);
                        } else if (hx > 0.50f || lx > 0.50f) {
                            gameDetails.lastDetailNavMs = now;
                            gameDetails.adjustDetailLaunchOption(gameDetails.detailFocusIdx, 1);
                        }
                    }
                }
                return true;
            }
            if (quickMenu.menuOpen) {
                if (hy < -0.50f || ly < -0.50f) { quickMenu.stepMenu(-1); return true; }
                if (hy > 0.50f || ly > 0.50f) { quickMenu.stepMenu(1); return true; }
                if (hx < -0.50f || lx < -0.50f) { quickMenu.adjustFocusedMenuSlider(-1); return true; }
                if (hx > 0.50f || lx > 0.50f) { quickMenu.adjustFocusedMenuSlider(1); return true; }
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

    void schedulePreviewVideo(final AppEntry entry) {
        stopPreviewVideo();
        if (entry == null || !DeXAutoService.isPreviewVideosEnabled(this)) return;
        if (quickMenu.menuOpen || wpPicker.wpOpen || gameDetails.detailOpen || artPicker.artOpen || activeBootSplash != null) return;
        final String vPath = ArtworkScraper.resolveVideo(entry.pkg);
        if (vPath == null) return;
        pendingPreviewRunnable = () -> {
            if (previewVideoView == null || quickMenu.menuOpen || wpPicker.wpOpen || gameDetails.detailOpen || artPicker.artOpen) return;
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

    void stopPreviewVideo() {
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

    void applyPerGameOverrides(GameMetadata.LaunchSettings ls) {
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

    void restorePerGameOverrides() {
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

    boolean isPlayStoreManaged(String pkg) {
        if (pkg == null || pkg.isEmpty() || pkg.startsWith("rom_")) return false;
        ExternalUpdateChecker.StoreInfo si = ExternalUpdateChecker.getStoreInfo(this, pkg);
        return si != null && si.isPlayStore;
    }

    void refreshCurrentHeroMeta() {
        AppEntry cur = getSelectedEntry();
        if (cur != null) {
            updateHeroSubStatus(cur);
        }
        if (quickMenu.menuOpen) {
            quickMenu.updateMenuVisuals();
        }
    }

    void updateHeroSubStatus(AppEntry cur) {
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
                sb.append("  ").append(LauncherUiHelpers.BULLET).append("  ").append(verPrefix).append(" \u00B7 ");
                int s = sb.length();
                sb.append("Update available (").append(st.latestVersion).append(")");
                sb.setSpan(new ForegroundColorSpan(LauncherUiHelpers.COL_AMBER), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new StyleSpan(Typeface.BOLD), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                heroSubView.setText(sb);
                return;
            }
        }
        heroSubView.setText(base);
    }

    void openPlayStorePage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        try {
            Intent market = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg));
            market.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(market);
        } catch (Throwable t) {
            openUrlInBrowser("https://play.google.com/store/apps/details?id=" + pkg);
        }
    }

}
