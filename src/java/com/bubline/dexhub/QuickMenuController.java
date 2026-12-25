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

class QuickMenuController {
    final MainActivity a;

    QuickMenuController(MainActivity a) {
        this.a = a;
    }

    FrameLayout menuListWrap;
    View menuFocusPill;
    FrameLayout menuOverlay;
    LinearLayout menuCard;
    TextView menuTitleView;
    TextView menuSubView;
    TextView drawerTempView;
    TextView drawerBatView;
    TextView drawerPadView;
    ScrollView menuScroll;
    LinearLayout menuListCol;
    TextView drawerFooterView;
    boolean menuOpen = false;
    int menuIndex = 0;
    int menuScreen = MENU_ROOT;
    int menuRootIndex = 0;
    static final int MENU_ROOT = 0;
    static final int MENU_DISPLAY = 2;
    static final int MENU_AUDIO = 3;
    static final int MENU_LIBRARY = 4;
    static final int MENU_SYSTEM = 5;
    final List<MenuEntry> menuEntries = new ArrayList<>();
    final List<LinearLayout> menuRows = new ArrayList<>();
    final List<TextView> menuLabels = new ArrayList<>();
    final List<TextView> menuBadges = new ArrayList<>();

    FrameLayout buildQuickMenu() {
        FrameLayout backdrop = new FrameLayout(a);
        backdrop.setBackgroundColor(Color.parseColor("#2E06090E"));
        backdrop.setFocusable(false);
        backdrop.setFocusableInTouchMode(false);
        backdrop.setOnClickListener(v -> closeQuickMenu());

        menuCard = new LinearLayout(a);
        menuCard.setOrientation(LinearLayout.VERTICAL);
        menuCard.setFocusable(false);
        menuCard.setFocusableInTouchMode(false);
        menuCard.setPadding(a.dp(a.isCompact ? 16 : 22), a.dp(a.isCompact ? 14 : 24), a.dp(a.isCompact ? 16 : 22), a.dp(a.isCompact ? 12 : 18));
        menuCard.setBackground(a.makeDrawerBg());
        menuCard.setOnClickListener(v -> {});
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(a.dp(a.drawerWDp), ViewGroup.LayoutParams.MATCH_PARENT);
        cardLp.gravity = Gravity.END;
        backdrop.addView(menuCard, cardLp);

        menuTitleView = new TextView(a);
        menuTitleView.setText("QUICK ACCESS");
        menuTitleView.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
        menuTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        menuTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 12.5f : 14);
        menuTitleView.setLetterSpacing(0.16f);
        menuTitleView.setPadding(a.dp(4), 0, a.dp(4), a.dp(2));
        menuTitleView.setOnClickListener(v -> {
            if (menuScreen != MENU_ROOT) {
                menuScreen = MENU_ROOT;
                menuIndex = menuRootIndex;
                a.playSfx(a.sfxMenuBackId, 0.45f, 1.0f);
                renderMenuScreen(-1);
                a.syncOverlayBackdropBlur();
            }
        });
        menuCard.addView(menuTitleView);

        menuSubView = new TextView(a);
        menuSubView.setText("DreamDeck   " + LauncherUiHelpers.BULLET + "   " + (a.isExternalDisplay() ? "DeX Mode" : "Handheld Mode"));
        menuSubView.setTextColor(LauncherUiHelpers.COL_MUTED);
        menuSubView.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10 : 11.5f);
        menuSubView.setPadding(a.dp(4), 0, a.dp(4), a.dp(a.isCompact ? 8 : 10));
        menuCard.addView(menuSubView);

        // Live Telemetry Strip inside Quick Access drawer
        LinearLayout teleStrip = new LinearLayout(a);
        teleStrip.setOrientation(LinearLayout.HORIZONTAL);
        teleStrip.setPadding(a.dp(2), 0, a.dp(2), a.dp(a.isCompact ? 8 : 12));
        drawerTempView = makeDrawerStatPill("--.-" + LauncherUiHelpers.DEG + "C");
        if (!DeXAutoService.isShowPerfStats(a)) drawerTempView.setVisibility(View.GONE);
        drawerBatView = makeDrawerStatPill("--%");
        drawerPadView = makeDrawerStatPill("TOUCH MODE");
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        stLp.rightMargin = a.dp(6);
        teleStrip.addView(drawerTempView, stLp);
        LinearLayout.LayoutParams stLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        stLp2.rightMargin = a.dp(6);
        teleStrip.addView(drawerBatView, stLp2);
        teleStrip.addView(drawerPadView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.5f));
        menuCard.addView(teleStrip);

        View divider = new View(a);
        divider.setBackgroundColor(LauncherUiHelpers.COL_STEAM_HAIRLINE);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, a.dp(1));
        divLp.bottomMargin = a.dp(a.isCompact ? 8 : 12);
        menuCard.addView(divider, divLp);

        // ScrollView for organized root menu & submenus with sliding focus pill
        menuScroll = new ScrollView(a);
        menuScroll.setVerticalScrollBarEnabled(false);
        menuScroll.setVerticalFadingEdgeEnabled(true);
        menuScroll.setFadingEdgeLength(a.dp(22));
        menuScroll.setFocusable(false);
        menuListWrap = new FrameLayout(a);
        menuListWrap.setClipChildren(false);
        menuFocusPill = new View(a);
        menuFocusPill.setBackground(a.roundBg(LauncherUiHelpers.COL_TEXT, 8, 0, 0));
        menuFocusPill.setVisibility(View.GONE);
        menuListWrap.addView(menuFocusPill, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, a.dp(42)));
        menuListCol = new LinearLayout(a);
        menuListCol.setOrientation(LinearLayout.VERTICAL);
        menuListWrap.addView(menuListCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        menuScroll.addView(menuListWrap, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        menuCard.addView(menuScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View footDiv = new View(a);
        footDiv.setBackgroundColor(LauncherUiHelpers.COL_STEAM_HAIRLINE);
        LinearLayout.LayoutParams fdl = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, a.dp(1));
        fdl.topMargin = a.dp(8);
        fdl.bottomMargin = a.dp(8);
        menuCard.addView(footDiv, fdl);

        drawerFooterView = new TextView(a);
        drawerFooterView.setTextColor(LauncherUiHelpers.COL_MUTED);
        drawerFooterView.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 11);
        drawerFooterView.setGravity(Gravity.CENTER);
        menuCard.addView(drawerFooterView);

        return backdrop;
    }

    void buildMenuEntries() {
        menuEntries.clear();
        AppEntry cur = a.getSelectedEntry();
        boolean isFav = (cur != null) && DeXAutoService.isFavorite(a, cur.pkg);
        int audioMode = a.readAudioMode();
        boolean autoHdmi = DeXAutoService.isAutoLaunchHdmi(a);
        boolean autoFs = DeXAutoService.isAutoFullscreen(a);
        int bgMode = DeXAutoService.getBackdropMode(a);
        String bgLabel = (bgMode == 0) ? "LIVE" : (bgMode == 1 ? "BLEND" : "STATIC");
        boolean wpIsVideo = "video".equals(DeXAutoService.getWallpaperType(a))
            && LiveWallpaperFeed.hasCachedWallpaper(a);
        boolean uiSfx = DeXAutoService.isUiSoundsEnabled(a);
        int glyphMode = DeXAutoService.getGlyphMode(a);
        String glyphLabel = (glyphMode == 1) ? "S9 / XBOX" : (glyphMode == 2 ? "PS" : "AUTO");
        boolean svcOn = DeXAutoService.isRunning();
        boolean hasKey = ArtworkScraper.hasApiKey(a);
        int hiddenCount = DeXAutoService.getHiddenApps(a).size();
        String verLabel = "v" + a.getAppVersionName();
        boolean hasUpdate = (a.availableUpdateTag != null && !a.availableUpdateTag.isEmpty());
        String updateBadge = hasUpdate ? ("NEW " + a.availableUpdateTag) : verLabel;
        int xmbTheme = Math.max(0, Math.min(LiveBackdropView.THEME_NAMES.length - 1, DeXAutoService.getXmbTheme(a)));
        boolean dynAccent = DeXAutoService.isDynamicAccent(a);
        boolean heroLogos = DeXAutoService.isHeroLogosEnabled(a);
        int brightPct = a.getBrightnessPct();
        String brightBadge = (brightPct < 0) ? "< AUTO >" : ("< " + brightPct + "% >");
        int volPct = a.getVolumePct();
        String volBadge = "< " + volPct + "% >";
        int sortMode = Math.max(0, Math.min(2, DeXAutoService.getSortMode(a)));
        String pFilter = DeXAutoService.getPlatformFilter(a);
        String filterBadge = (pFilter == null || pFilter.isEmpty()) ? "ALL" : pFilter;
        int romFolderCount = DeXAutoService.getRomFolders(a).size();

        switch (menuScreen) {
            case MENU_ROOT:
                if (menuTitleView != null) menuTitleView.setText("QUICK ACCESS");
                menuEntries.add(new MenuEntry("sub_display", "Display & Wallpaper", bgMode != 2, bgLabel, "STATIC"));
                boolean dexBuild = a.isDexBuild();
                menuEntries.add(new MenuEntry("sub_audio", "Audio & Controls", dexBuild ? (audioMode == 1) : (volPct > 0), dexBuild ? "HDMI" : ("VOL " + volPct + "%"), dexBuild ? "PHONE" : ("VOL " + volPct + "%")));
                menuEntries.add(new MenuEntry("sub_library", "Library & Artwork", false, a.gameEntries.size() + " GAMES", a.gameEntries.size() + " GAMES"));
                menuEntries.add(new MenuEntry("sub_system", "System & Updates", true, updateBadge, updateBadge));
                menuEntries.add(new MenuEntry("android_settings", "Android Settings", false, "OPEN", "OPEN"));
                if (a.isExternalDisplay()) {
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
                boolean prevVid = DeXAutoService.isPreviewVideosEnabled(a);
                menuEntries.add(new MenuEntry("preview_vid", "Preview Trailers", prevVid, "ON", "OFF"));
                boolean bootAnim = DeXAutoService.isBootAnimEnabled(a);
                menuEntries.add(new MenuEntry("boot_anim", "Boot Animation", bootAnim, "ON", "OFF"));
                boolean isVertMode = DeXAutoService.getLibraryLayout(a) == 1;
                menuEntries.add(new MenuEntry("lib_layout", "Library Layout", isVertMode, "VERTICAL", "CAROUSEL"));
                boolean perfStats = DeXAutoService.isShowPerfStats(a);
                menuEntries.add(new MenuEntry("perf_stats", "Temp & Power Stats", perfStats, "ON", "OFF"));
                menuEntries.add(new MenuEntry("bright_slider", "Screen Brightness", brightPct >= 0, brightBadge, brightBadge));
                if (a.isDexBuild()) {
                    menuEntries.add(new MenuEntry("disp_mode", "Display Mode", a.isFullscreenRequested, "FULL", "WIN"));
                    menuEntries.add(new MenuEntry("auto_hdmi", "Auto-Launch on HDMI", autoHdmi, "ON", "OFF"));
                    menuEntries.add(new MenuEntry("auto_fs", "Auto-Fullscreen Games", autoFs, "ON", "OFF"));
                }
                break;

            case MENU_AUDIO:
                if (menuTitleView != null) menuTitleView.setText("AUDIO & CONTROLS");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("vol_slider", "Media Volume", volPct > 0, volBadge, volBadge));
                if (a.isDexBuild() && a.hasManifestPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS)) {
                    menuEntries.add(new MenuEntry("audio_out", "Audio Output", audioMode == 1, "HDMI", "PHONE"));
                }
                menuEntries.add(new MenuEntry("ui_sfx", "UI Sounds", uiSfx, "ON", "MUTED"));
                int sfxPack = Math.max(0, Math.min(SoundPackManager.PACK_NAMES.length - 1, DeXAutoService.getSoundPack(a)));
                menuEntries.add(new MenuEntry("sfx_pack", "UI Sound Pack", sfxPack != 0,
                    SoundPackManager.PACK_NAMES[sfxPack].toUpperCase(Locale.US), "DREAMDECK"));
                menuEntries.add(new MenuEntry("glyph_mode", "Controller Glyphs", glyphMode != 0, glyphLabel, glyphLabel));
                int mapPreset = ControllerMapper.getPreset(a);
                menuEntries.add(new MenuEntry("ctrl_remap", "Controller Remapping", mapPreset != 0,
                    ControllerMapper.getPresetLabel(mapPreset), "DEFAULT"));
                break;

            case MENU_LIBRARY:
                if (menuTitleView != null) menuTitleView.setText("LIBRARY & ARTWORK");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("search_lib", "Search Library", false, "FIND", "FIND"));
                menuEntries.add(new MenuEntry("sort_mode", "Sort Order", sortMode != 0, a.SORT_LABELS[sortMode], a.SORT_LABELS[0]));
                menuEntries.add(new MenuEntry("platform_filter", "Filter & Collections", !filterBadge.equals("ALL"), CollectionManager.formatFilterLabel(pFilter), "ALL"));
                int colCnt = CollectionManager.getCollections(a).size();
                menuEntries.add(new MenuEntry("manage_cols", "Manage Collections", colCnt > 0, colCnt + " LIST", "NEW"));
                menuEntries.add(new MenuEntry("rom_folders", "ROM Folders", romFolderCount > 0, romFolderCount + " DIR", "AUTO"));
                menuEntries.add(new MenuEntry("peanuts_setup", "Peanuts Native Games", a.peanutsGameCount > 0,
                    a.peanutsGameCount + " GAMES", "SETUP"));
                menuEntries.add(new MenuEntry("scrape_all", "Scrape Missing Art & Trailers", ArtworkScraper.isRunning(), "BUSY", "AUTO"));
                menuEntries.add(new MenuEntry("sgdb_key", "SteamGridDB Key", hasKey, "SET", "NONE"));
                boolean hasSs = ScreenScraperClient.isConfigured(a);
                menuEntries.add(new MenuEntry("ss_setup", "ScreenScraper Account", hasSs, "SET", "NONE"));
                boolean hasRa = RetroAchievementsClient.isConfigured(a);
                menuEntries.add(new MenuEntry("ra_setup", "RetroAchievements", hasRa, "SET", "NONE"));
                menuEntries.add(new MenuEntry("unhide_all", "Unhide All Apps (" + hiddenCount + ")", hiddenCount > 0, "RESTORE", "NONE"));
                menuEntries.add(new MenuEntry("refresh_lib", "Refresh Library", false, "SYNC", "SYNC"));
                break;

            case MENU_SYSTEM:
                if (menuTitleView != null) menuTitleView.setText("SYSTEM & UPDATES");
                menuEntries.add(new MenuEntry("back", "< Back to Menu", false, "BACK", "BACK"));
                menuEntries.add(new MenuEntry("check_update", "Check for Updates", hasUpdate, updateBadge, updateBadge));
                int extUpdCnt = ExternalUpdateChecker.countAvailableUpdates(a);
                menuEntries.add(new MenuEntry("check_ext_updates", "Check App Updates", extUpdCnt > 0,
                    extUpdCnt > 0 ? (extUpdCnt + " NEW") : "SYNC", "SYNC"));
                menuEntries.add(new MenuEntry("lib_stats", "Library Stats & Recap", false, "VIEW", "VIEW"));
                boolean gActive = GuestModeManager.isActive(a);
                menuEntries.add(new MenuEntry("guest_mode", "Kids / Guest Mode", gActive, "LOCKED", GuestModeManager.hasPin(a) ? "OFF" : "SETUP"));
                menuEntries.add(new MenuEntry("export_backup", "Export Backup", false, "SAVE", "SAVE"));
                menuEntries.add(new MenuEntry("restore_backup", "Restore Backup", BackupManager.inspectBackup(a).exists, "LOAD", "NONE"));
                if (a.isDexBuild()) {
                    menuEntries.add(new MenuEntry("auto_svc", "Auto-Launch Service", svcOn, "ACTIVE", "SETUP"));
                }
                menuEntries.add(new MenuEntry("restart_app", "Restart DreamDeck", false, "RELOAD", "RELOAD"));
                menuEntries.add(new MenuEntry("android_settings", "Android Settings", false, "OPEN", "OPEN"));
                break;
        }
    }

    void renderMenuScreen() {
        renderMenuScreen(0);
    }

    void renderMenuScreen(int slideDir) {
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
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(a.dp(12), a.dp(a.isCompact ? 9 : 11), a.dp(10), a.dp(a.isCompact ? 9 : 11));
            row.setOnClickListener(v -> {
                menuIndex = idx;
                executeMenuItem(idx);
            });

            TextView lbl = new TextView(a);
            lbl.setText(me.label);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 11.5f : 13);
            lbl.setTypeface(Typeface.DEFAULT_BOLD);
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(lbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView badge = new TextView(a);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 10.5f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setLetterSpacing(0.06f);
            badge.setPadding(a.dp(10), a.dp(4), a.dp(10), a.dp(4));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.leftMargin = a.dp(8);
            row.addView(badge, bLp);

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = a.dp(a.isCompact ? 5 : 7);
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
            menuListWrap.setTranslationX(slideDir * a.dp(28));
            menuListWrap.setAlpha(0f);
            menuListWrap.animate().translationX(0f).alpha(1f)
                .setDuration(190L).setInterpolator(new DecelerateInterpolator(2.2f)).start();
        }
    }

    TextView makeDrawerStatPill(String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextColor(LauncherUiHelpers.COL_TEXT);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9 : 10.5f);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setPadding(a.dp(6), a.dp(5), a.dp(6), a.dp(5));
        tv.setBackground(a.roundBg(Color.parseColor("#FF1C2532"), 4, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        return tv;
    }

    void stylePill(TextView badge, boolean on, String onText, String offText, boolean focused) {
        badge.setText(on ? onText : offText);
        if (on) {
            badge.setTextColor(LauncherUiHelpers.COL_TEXT);
            badge.setBackground(a.roundBg(LauncherUiHelpers.COL_STEAM_BLUE, 12, 0, 0));
        } else if (focused) {
            badge.setTextColor(Color.parseColor("#DCE3EC"));
            badge.setBackground(a.roundBg(Color.parseColor("#FF1C2532"), 12, 0, 0));
        } else {
            badge.setTextColor(Color.parseColor("#94A3B8"));
            badge.setBackground(a.roundBg(Color.parseColor("#FF2C3847"), 12, 0, 0));
        }
    }

    void updateMenuVisuals() {
        updateMenuVisuals(false);
    }

    void updateMenuVisuals(boolean snapPill) {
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
            lbl.setTextColor(sel ? LauncherUiHelpers.COL_BG_DARK : Color.parseColor("#DCE3EC"));
            row.setBackground(sel
                ? null
                : a.roundBg(Color.parseColor("#7A182230"), 8, Color.parseColor("#22FFFFFF"), 1));
            stylePill(badge, me.active, me.pillOn, me.pillOff, sel);
        }
        if (menuIndex >= 0 && menuIndex < menuRows.size()) {
            a.animateFocusPill(menuFocusPill, menuRows.get(menuIndex), snapPill);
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

    void toggleQuickMenu() {
        a.stopHoldScroll();
        if (menuOpen) {
            closeQuickMenu();
        } else if (GuestModeManager.isActive(a)) {
            a.dialogs.showGuestPinUnlockDialog();
        } else {
            menuOpen = true;
            menuScreen = MENU_ROOT;
            menuIndex = 0;
            menuRootIndex = 0;
            a.updateTelemetry();
            renderMenuScreen(0);
            a.syncOverlayBackdropBlur();
            a.playSfx(a.sfxMenuOpenId, 0.48f, 1.0f);
            menuOverlay.animate().cancel();
            menuCard.animate().cancel();
            menuOverlay.setAlpha(0f);
            menuCard.setTranslationX(a.dp(48));
            menuOverlay.setVisibility(View.VISIBLE);
            menuOverlay.animate().alpha(1f).setDuration(190).start();
            menuCard.animate().translationX(0f).setDuration(230)
                .setInterpolator(new DecelerateInterpolator(2.2f)).start();
        }
    }

    void closeQuickMenu() {
        closeQuickMenu(true);
    }

    void closeQuickMenu(boolean playSound) {
        if (menuOpen && playSound) {
            a.playSfx(a.sfxMenuBackId, 0.45f, 1.0f);
        }
        menuOpen = false;
        menuScreen = MENU_ROOT;
        a.syncOverlayBackdropBlur();
        if (menuOverlay == null) return;
        menuOverlay.animate().cancel();
        menuCard.animate().cancel();
        if (playSound && menuOverlay.getVisibility() == View.VISIBLE) {
            menuCard.animate().translationX(a.dp(44)).setDuration(150L)
                .setInterpolator(new DecelerateInterpolator()).start();
            menuOverlay.animate().alpha(0f).setDuration(150L)
                .withEndAction(() -> {
                    if (!menuOpen && menuOverlay != null) menuOverlay.setVisibility(View.GONE);
                }).start();
        } else {
            menuOverlay.setVisibility(View.GONE);
        }
    }

    void navigateMenuBack() {
        if (menuScreen != MENU_ROOT) {
            menuScreen = MENU_ROOT;
            menuIndex = menuRootIndex;
            a.playSfx(a.sfxMenuBackId, 0.45f, 1.0f);
            renderMenuScreen(-1);
            a.syncOverlayBackdropBlur();
        } else {
            closeQuickMenu();
        }
    }

    void openSubMenu(int screen, int rootIdx) {
        menuRootIndex = rootIdx;
        menuScreen = screen;
        menuIndex = 0;
        a.playSfx(a.sfxTabId, 0.45f, 1.04f);
        renderMenuScreen(1);
        a.syncOverlayBackdropBlur();
    }

    void executeMenuItem(int idx) {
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
                a.dialogs.showPeanutsSetupDialog();
                break;
            case "check_ext_updates":
                closeQuickMenu(false);
                Toast.makeText(a, "Checking installed recomps & emulators...", Toast.LENGTH_SHORT).show();
                ExternalUpdateChecker.checkAllInstalledAsync(a, true, (checked, updates) -> {
                    a.refreshCurrentHeroMeta();
                    if (checked == 0) {
                        Toast.makeText(a, "No tracked recomps or emulators installed", Toast.LENGTH_SHORT).show();
                    } else if (updates == 0) {
                        Toast.makeText(a,
                            "All " + checked + " tracked app" + (checked == 1 ? " is" : "s are") + " up to date",
                            Toast.LENGTH_SHORT).show();
                    } else {
                        a.dialogs.showAppUpdatesDialog();
                    }
                });
                break;
            case "lib_stats":
                closeQuickMenu(false);
                a.overlays.openStatsOverlay();
                break;
            case "guest_mode":
                closeQuickMenu(false);
                a.dialogs.showGuestModeDialog();
                break;
            case "lib_layout":
                a.toggleLibraryLayout();
                renderMenuScreen();
                break;
            case "sfx_pack": {
                int nextPack = (DeXAutoService.getSoundPack(a) + 1) % SoundPackManager.PACK_NAMES.length;
                DeXAutoService.setSoundPack(a, nextPack);
                a.reloadSoundPack();
                a.ui.postDelayed(() -> a.playSfx(a.sfxScrollId, 0.56f, 1.0f), 140L);
                Toast.makeText(a, "Sound Pack: " + SoundPackManager.PACK_NAMES[nextPack], Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "search_lib":
                closeQuickMenu(false);
                a.overlays.openSearchOverlay();
                break;
            case "manage_cols":
                closeQuickMenu(false);
                a.dialogs.showCollectionsManagerDialog();
                break;
            case "ra_setup":
                closeQuickMenu(false);
                a.dialogs.showRetroAchievementsDialog();
                break;
            case "preview_vid": {
                boolean next = !DeXAutoService.isPreviewVideosEnabled(a);
                DeXAutoService.setPreviewVideosEnabled(a, next);
                if (!next) a.stopPreviewVideo();
                Toast.makeText(a, next ? "Preview Trailers: ON" : "Preview Trailers: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "perf_stats": {
                boolean next = !DeXAutoService.isShowPerfStats(a);
                DeXAutoService.setShowPerfStats(a, next);
                a.updateTelemetry();
                Toast.makeText(a, next ? "Temp & Power Stats: ON" : "Temp & Power Stats: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "ctrl_remap":
                closeQuickMenu(false);
                a.dialogs.showControllerRemapDialog();
                break;
            case "ss_setup":
                closeQuickMenu(false);
                a.dialogs.showScreenScraperDialog();
                break;
            case "import_wp":
                closeQuickMenu(false);
                a.openLocalWallpaperPicker();
                break;
            case "xmb_theme": {
                int next = (DeXAutoService.getXmbTheme(a) + 1) % LiveBackdropView.THEME_NAMES.length;
                DeXAutoService.setXmbTheme(a, next);
                if (a.liveBackdrop != null) {
                    a.liveBackdrop.setThemePreset(next);
                    if (next == LiveBackdropView.THEME_AUTO) {
                        a.liveBackdrop.setAccentColor(a.currentAccentColor);
                    }
                }
                Toast.makeText(a, "XMB Wave Theme: " + LiveBackdropView.THEME_NAMES[next], Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "dyn_accent": {
                boolean next = !DeXAutoService.isDynamicAccent(a);
                DeXAutoService.setDynamicAccent(a, next);
                if (!next) {
                    a.applyAccentColor(LauncherUiHelpers.COL_STEAM_BLUE);
                } else {
                    AppEntry cur = a.getSelectedEntry();
                    if (cur != null) a.updateDynamicAccentFor(cur);
                }
                Toast.makeText(a, next ? "Dynamic Accent: ON" : "Dynamic Accent: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "hero_logos": {
                boolean next = !DeXAutoService.isHeroLogosEnabled(a);
                DeXAutoService.setHeroLogosEnabled(a, next);
                a.lastHeroLogoKey = null;
                a.rebuildCarousel();
                AppEntry cur = a.getSelectedEntry();
                if (cur != null) a.updateHeroLogo(cur);
                Toast.makeText(a, next ? "Carousel Clear Logos: ON" : "Classic Box Art: ON", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "boot_anim": {
                boolean next = !DeXAutoService.isBootAnimEnabled(a);
                DeXAutoService.setBootAnimEnabled(a, next);
                Toast.makeText(a, next ? "Boot Animation: ON" : "Boot Animation: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "bright_slider":
                a.stepBrightness(1);
                updateMenuVisuals();
                break;
            case "vol_slider":
                a.stepVolume(1);
                updateMenuVisuals();
                break;
            case "sort_mode":
                a.cycleSortMode();
                updateMenuVisuals();
                break;
            case "platform_filter":
                a.cyclePlatformFilter();
                updateMenuVisuals();
                break;
            case "rom_folders":
                closeQuickMenu();
                a.dialogs.showRomFoldersDialog();
                break;
            case "export_backup":
                a.exportBackupAction();
                updateMenuVisuals();
                break;
            case "restore_backup":
                closeQuickMenu();
                a.dialogs.showRestoreBackupDialog();
                break;
            case "live_wp":
                a.wpPicker.wpReturnToMenu = true;
                a.wpPicker.wpReturnScreen = menuScreen;
                a.wpPicker.wpReturnIndex = menuIndex;
                a.wpPicker.wpReturnRootIndex = menuRootIndex;
                closeQuickMenu(false);
                a.wpPicker.openWallpaperPicker();
                break;
            case "bg_mode": {
                int next = (DeXAutoService.getBackdropMode(a) + 1) % 3;
                DeXAutoService.setBackdropMode(a, next);
                a.applyBackdropMode();
                String nm = (next == 0) ? "Live Wallpaper" : (next == 1 ? "Blended Waves + Art" : "Static Key Art");
                Toast.makeText(a, "Wallpaper Mode: " + nm, Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "disp_mode":
                if (a.isFullscreenRequested) {
                    DeXAutoService.suppressSelf(10_000L);
                }
                a.requestDeXFullscreen(!a.isFullscreenRequested);
                updateMenuVisuals();
                break;
            case "auto_hdmi": {
                boolean next = !DeXAutoService.isAutoLaunchHdmi(a);
                DeXAutoService.setAutoLaunchHdmi(a, next);
                Toast.makeText(a, next ? "Auto-Launch on HDMI: ON" : "Auto-Launch on HDMI: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "auto_fs": {
                boolean next = !DeXAutoService.isAutoFullscreen(a);
                DeXAutoService.setAutoFullscreen(a, next);
                Toast.makeText(a, next ? "Auto-Fullscreen Games: ON" : "Auto-Fullscreen Games: OFF", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "auto_svc":
                closeQuickMenu(false);
                a.openAccessibilitySettings();
                break;
            case "audio_out":
                a.toggleAudioOutput();
                updateMenuVisuals();
                break;
            case "ui_sfx": {
                boolean next = !DeXAutoService.isUiSoundsEnabled(a);
                DeXAutoService.setUiSoundsEnabled(a, next);
                if (next) a.playSfx(a.sfxMenuTickId, 0.48f, 1.05f);
                Toast.makeText(a, next ? "UI Sounds: ON" : "UI Sounds: MUTED", Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "glyph_mode": {
                int next = (DeXAutoService.getGlyphMode(a) + 1) % 3;
                DeXAutoService.setGlyphMode(a, next);
                a.detectController();
                a.updateControllerGlyphs();
                String gName = (next == 1) ? "Abxylute S9 / Xbox" : (next == 2 ? "PlayStation" : "Auto");
                Toast.makeText(a, "Controller Glyphs: " + gName, Toast.LENGTH_SHORT).show();
                updateMenuVisuals();
                break;
            }
            case "scrape_all":
                closeQuickMenu();
                Toast.makeText(a, "Scraping missing artwork & trailers...", Toast.LENGTH_SHORT).show();
                a.triggerAutoScrape(true);
                break;
            case "sgdb_key":
                closeQuickMenu();
                a.dialogs.showApiKeyDialog();
                break;
            case "unhide_all":
                DeXAutoService.unhideAllApps(a);
                Toast.makeText(a, "Restored all hidden apps", Toast.LENGTH_SHORT).show();
                a.rebuildFilteredLists();
                a.rebuildCarousel();
                updateMenuVisuals();
                break;
            case "refresh_lib":
                closeQuickMenu();
                Toast.makeText(a, "Refreshing library...", Toast.LENGTH_SHORT).show();
                a.coverCache.evictAll();
                a.bgCache.evictAll();
                a.lastBgKey = null;
                a.autoScrapeQueued = false;
                a.scanLibraryAsync();
                break;
            case "check_update":
                closeQuickMenu(false);
                a.checkForUpdatesAsync();
                break;
            case "restart_app":
                closeQuickMenu(false);
                a.restartLauncher();
                break;
            case "android_settings":
                closeQuickMenu(false);
                a.launchPackage("com.android.settings", false);
                break;
            case "exit_desktop":
                closeQuickMenu(false);
                a.finish();
                break;
        }
    }

    void stepMenu(int delta) {
        long now = SystemClock.uptimeMillis();
        if (now - a.lastMenuNavMs < 110) return;
        a.lastMenuNavMs = now;
        int count = menuRows.size();
        if (count == 0) return;
        menuIndex = (menuIndex + delta + count) % count;
        a.playSfx(a.sfxMenuTickId, 0.45f, delta > 0 ? 0.96f : 1.03f);
        updateMenuVisuals();
    }

    void adjustFocusedMenuSlider(int dir) {
        if (menuIndex < 0 || menuIndex >= menuEntries.size()) return;
        long now = SystemClock.uptimeMillis();
        if (now - a.lastSliderStepMs < 110L) return;
        a.lastSliderStepMs = now;
        String id = menuEntries.get(menuIndex).id;
        if ("vol_slider".equals(id)) {
            a.stepVolume(dir);
            updateMenuVisuals();
        } else if ("bright_slider".equals(id)) {
            a.stepBrightness(dir);
            updateMenuVisuals();
        }
    }

}
