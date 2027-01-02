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

class GameDetailsController {
    final MainActivity a;

    GameDetailsController(MainActivity a) {
        this.a = a;
    }

    LinearLayout detailCard;
    ImageView detailHeroBannerIv;
    FrameLayout detailOptionsWrap;
    View detailFocusPill;
    FrameLayout detailOverlay;
    boolean detailOpen = false;
    AppEntry detailEntry = null;
    ImageView detailCoverIv;
    HorizontalScrollView detailShotsScroll;
    LinearLayout detailShotsRow;
    LinearLayout detailRaBox;
    TextView detailRaTitleTv;
    TextView detailRaStatsTv;
    View detailRaBarFill;
    View detailRaBarEmpty;
    TextView detailRaNextTv;
    TextView detailRaSetupBtn;
    LinearLayout detailSrcBox;
    TextView detailTitleTv;
    TextView detailMetaTv;
    TextView detailPlaytimeTv;
    TextView detailDescTv;
    TextView detailFavBtn;
    TextView detailPlayBtn;
    TextView detailArtBtn;
    TextView detailScrapeBtn;
    TextView detailUpdateBtn;
    TextView detailSgdbStatusTv;
    TextView detailSgdbBtn;
    TextView detailSsStatusTv;
    TextView detailSsBtn;
    ScrollView detailScroll;
    TextView detailOptionsHdr;
    LinearLayout detailOptionsCol;
    TextView detailFooterTv;
    final List<MenuEntry> detailOptions = new ArrayList<>();
    final List<LinearLayout> detailOptionRows = new ArrayList<>();
    final List<TextView> detailOptionLabels = new ArrayList<>();
    final List<TextView> detailOptionBadges = new ArrayList<>();
    int detailFocusIdx = -1;
    boolean detailLaunchSubmenu = false;
    long lastDetailNavMs = 0L;
    boolean detailScraping = false;
    String detailScrapingPkg = null;
    boolean detailScrapingTrailer = false;
    String detailScrapingTrailerPkg = null;
    String pendingTrailerPkg = null;
    final Set<String> attemptedOpenDescPkgs = new HashSet<>();

    FrameLayout buildGameDetailsOverlay() {
        FrameLayout overlay = new FrameLayout(a);
        overlay.setBackgroundColor(Color.parseColor("#9905080E"));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setDefaultFocusHighlightEnabled(false);
        overlay.setOnClickListener(v -> closeGameDetails());

        LinearLayout card = new LinearLayout(a);
        detailCard = card;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setFocusable(false);
        card.setDefaultFocusHighlightEnabled(false);
        card.setBackground(a.roundBg(Color.parseColor("#DC0E1520"), 16, Color.parseColor("#38FFFFFF"), 1));
        card.setElevation(a.dp(24));
        int pad = a.dp(a.isCompact ? 14 : 24);
        card.setPadding(pad, pad, pad, pad);

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
            a.isCompact ? ViewGroup.LayoutParams.MATCH_PARENT : a.dp(880),
            ViewGroup.LayoutParams.MATCH_PARENT);
        clp.gravity = Gravity.CENTER;
        int m = a.dp(a.isCompact ? 10 : 24);
        clp.setMargins(m, m, m, m);
        overlay.addView(card, clp);

        // Cinematic hero-banner header container (cover + blended backdrop + full-width action row in portrait)
        final int hdrRad = a.dp(12);
        final LinearLayout headerContent = new LinearLayout(a);
        FrameLayout headerBox = new FrameLayout(a) {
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
        headerBox.setBackground(a.roundBg(Color.parseColor("#FF121A26"), 12, Color.parseColor("#28FFFFFF"), 1));
        headerBox.setClipToOutline(true);
        headerBox.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), hdrRad);
            }
        });
        card.addView(headerBox, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        detailHeroBannerIv = new ImageView(a);
        detailHeroBannerIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        detailHeroBannerIv.setAlpha(0.42f);
        detailHeroBannerIv.setVisibility(View.GONE);
        headerBox.addView(detailHeroBannerIv, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View hdrScrim = new View(a);
        hdrScrim.setBackground(new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { Color.parseColor("#38101721"), Color.parseColor("#E80E1520") }
        ));
        headerBox.addView(hdrScrim, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        headerContent.setOrientation(LinearLayout.VERTICAL);
        int hPad = a.dp(a.isCompact ? 12 : 16);
        headerContent.setPadding(hPad, hPad, hPad, hPad);
        headerBox.addView(headerContent, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Top header row: Cover thumbnail + info + close
        LinearLayout top = new LinearLayout(a);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.TOP);
        headerContent.addView(top, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        detailCoverIv = new ImageView(a);
        detailCoverIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        detailCoverIv.setBackground(a.roundBg(Color.parseColor("#FF182230"), 8, Color.parseColor("#33FFFFFF"), 1));
        detailCoverIv.setClipToOutline(true);
        top.addView(detailCoverIv, new LinearLayout.LayoutParams(
            a.dp(a.isCompact ? 86 : 128), a.dp(a.isCompact ? 124 : 182)));

        LinearLayout infoCol = new LinearLayout(a);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        icLp.leftMargin = a.dp(a.isCompact ? 12 : 20);
        top.addView(infoCol, icLp);

        detailTitleTv = new TextView(a);
        detailTitleTv.setTextColor(LauncherUiHelpers.COL_TEXT);
        detailTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailTitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 18 : 25);
        detailTitleTv.setMaxLines(2);
        detailTitleTv.setEllipsize(TextUtils.TruncateAt.END);
        detailTitleTv.setShadowLayer(10f, 0f, 2f, Color.parseColor("#CC000000"));
        infoCol.addView(detailTitleTv);

        detailMetaTv = new TextView(a);
        detailMetaTv.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
        detailMetaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 11 : 13);
        detailMetaTv.setPadding(0, a.dp(4), 0, 0);
        infoCol.addView(detailMetaTv);

        detailPlaytimeTv = new TextView(a);
        detailPlaytimeTv.setTextColor(Color.parseColor("#CBD5E1"));
        detailPlaytimeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10 : 12);
        detailPlaytimeTv.setPadding(0, a.dp(4), 0, a.dp(8));
        infoCol.addView(detailPlaytimeTv);

        // Action pills row (full-width below cover in portrait so nothing ever clips!)
        HorizontalScrollView actionsScroll = new HorizontalScrollView(a);
        actionsScroll.setHorizontalScrollBarEnabled(false);
        actionsScroll.setFocusable(false);
        actionsScroll.setDefaultFocusHighlightEnabled(false);
        if (a.isPortrait) {
            LinearLayout.LayoutParams asLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            asLp.topMargin = a.dp(12);
            headerContent.addView(actionsScroll, asLp);
        } else {
            infoCol.addView(actionsScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        LinearLayout actions = new LinearLayout(a);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actionsScroll.addView(actions, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        detailPlayBtn = makeDetailActionBtn(LauncherUiHelpers.PLAY + "  PLAY", LauncherUiHelpers.COL_GREEN, v -> {
            AppEntry e = detailEntry;
            closeGameDetails();
            if (e != null) a.launchEntry(e, (a.activeTab == a.TAB_GAMES) || e.isGame);
        });
        a.attachPressFeedback(detailPlayBtn);
        actions.addView(detailPlayBtn);

        detailFavBtn = makeDetailActionBtn("FAVORITE", Color.parseColor("#AA1E2B3C"), v -> {
            if (detailEntry == null) return;
            boolean added = DeXAutoService.toggleFavorite(a, detailEntry.pkg);
            refreshDetailFavButton();
            renderDetailOptions();
            Toast.makeText(a, added ? "Pinned to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
            a.rebuildFilteredLists();
            a.rebuildCarousel();
        });
        a.attachPressFeedback(detailFavBtn);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.leftMargin = a.dp(a.isCompact ? 6 : 8);
        actions.addView(detailFavBtn, flp);

        detailArtBtn = makeDetailActionBtn("ARTWORK", Color.parseColor("#AA1E2B3C"), v -> {
            AppEntry e = detailEntry;
            closeGameDetails();
            if (e != null) a.artPicker.openArtPicker(e, 0);
        });
        a.attachPressFeedback(detailArtBtn);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.leftMargin = a.dp(a.isCompact ? 6 : 8);
        actions.addView(detailArtBtn, alp);

        detailScrapeBtn = makeDetailActionBtn("SCRAPE", Color.parseColor("#AA1E2B3C"), v -> {
            if (detailEntry != null) scrapeSingleGameFromDetails(detailEntry);
        });
        a.attachPressFeedback(detailScrapeBtn);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.leftMargin = a.dp(a.isCompact ? 6 : 8);
        actions.addView(detailScrapeBtn, slp);

        detailUpdateBtn = makeDetailActionBtn("UPDATE", Color.parseColor("#FFB45309"), v -> {
            if (detailEntry != null) handleGameUpdateAction(detailEntry);
        });
        a.attachPressFeedback(detailUpdateBtn);
        detailUpdateBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ulp.leftMargin = a.dp(a.isCompact ? 6 : 8);
        actions.addView(detailUpdateBtn, ulp);

        TextView closeX = new TextView(a);
        closeX.setText("X");
        closeX.setTextColor(Color.parseColor("#CBD5E1"));
        closeX.setTypeface(Typeface.DEFAULT_BOLD);
        closeX.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        closeX.setPadding(a.dp(10), a.dp(4), a.dp(4), a.dp(4));
        closeX.setFocusable(false);
        closeX.setDefaultFocusHighlightEnabled(false);
        closeX.setOnClickListener(v -> closeGameDetails());
        top.addView(closeX);

        // Scrollable synopsis + screenshot + metadata sources + all per-game options
        detailScroll = new ScrollView(a);
        detailScroll.setVerticalScrollBarEnabled(false);
        detailScroll.setVerticalFadingEdgeEnabled(true);
        detailScroll.setFadingEdgeLength(a.dp(22));
        detailScroll.setFocusable(false);
        detailScroll.setDefaultFocusHighlightEnabled(false);
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        svLp.topMargin = a.dp(12);
        card.addView(detailScroll, svLp);

        LinearLayout bodyCol = new LinearLayout(a);
        bodyCol.setOrientation(LinearLayout.VERTICAL);
        detailScroll.addView(bodyCol);

        detailDescTv = new TextView(a);
        detailDescTv.setTextColor(Color.parseColor("#DCE3EC"));
        detailDescTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 12 : 14);
        detailDescTv.setLineSpacing(a.dp(2), 1.15f);
        bodyCol.addView(detailDescTv);

        detailShotsScroll = new HorizontalScrollView(a);
        detailShotsScroll.setHorizontalScrollBarEnabled(false);
        detailShotsScroll.setFocusable(false);
        detailShotsScroll.setDefaultFocusHighlightEnabled(false);
        LinearLayout.LayoutParams shotLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shotLp.topMargin = a.dp(12);
        bodyCol.addView(detailShotsScroll, shotLp);

        detailShotsRow = new LinearLayout(a);
        detailShotsRow.setOrientation(LinearLayout.HORIZONTAL);
        detailShotsRow.setGravity(Gravity.CENTER_VERTICAL);
        detailShotsScroll.addView(detailShotsRow);

        // RetroAchievements Card (visible only for retro ROM platforms)
        detailRaBox = new LinearLayout(a);
        detailRaBox.setOrientation(LinearLayout.VERTICAL);
        detailRaBox.setBackground(a.roundBg(Color.parseColor("#FF1B1911"), 8, Color.parseColor("#88FACC15"), 1));
        int raPad = a.dp(a.isCompact ? 10 : 14);
        detailRaBox.setPadding(raPad, a.dp(a.isCompact ? 8 : 10), raPad, a.dp(a.isCompact ? 8 : 10));
        LinearLayout.LayoutParams raLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        raLp.topMargin = a.dp(12);
        detailRaBox.setVisibility(View.GONE);
        bodyCol.addView(detailRaBox, raLp);

        LinearLayout raTop = new LinearLayout(a);
        raTop.setOrientation(LinearLayout.HORIZONTAL);
        raTop.setGravity(Gravity.CENTER_VERTICAL);
        detailRaBox.addView(raTop);

        detailRaTitleTv = new TextView(a);
        detailRaTitleTv.setText("RETROACHIEVEMENTS");
        detailRaTitleTv.setTextColor(Color.parseColor("#FFFACC15"));
        detailRaTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailRaTitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10 : 11.5f);
        detailRaTitleTv.setLetterSpacing(0.08f);
        raTop.addView(detailRaTitleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        detailRaStatsTv = new TextView(a);
        detailRaStatsTv.setTextColor(LauncherUiHelpers.COL_TEXT);
        detailRaStatsTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailRaStatsTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10 : 11.5f);
        raTop.addView(detailRaStatsTv);

        detailRaSetupBtn = makeDetailActionBtn("SETUP", LauncherUiHelpers.COL_STEAM_BLUE, v -> a.dialogs.showRetroAchievementsDialog());
        detailRaSetupBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 10.5f);
        detailRaSetupBtn.setPadding(a.dp(10), a.dp(4), a.dp(10), a.dp(4));
        LinearLayout.LayoutParams rbs = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rbs.leftMargin = a.dp(8);
        detailRaSetupBtn.setVisibility(View.GONE);
        raTop.addView(detailRaSetupBtn, rbs);

        LinearLayout raBar = new LinearLayout(a);
        raBar.setOrientation(LinearLayout.HORIZONTAL);
        raBar.setBackground(a.roundBg(Color.parseColor("#FF2E2A1C"), 4, 0, 0));
        LinearLayout.LayoutParams rblp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, a.dp(6));
        rblp.topMargin = a.dp(6);
        detailRaBox.addView(raBar, rblp);
        detailRaBarFill = new View(a);
        detailRaBarFill.setBackground(a.roundBg(Color.parseColor("#FFFACC15"), 4, 0, 0));
        detailRaBarEmpty = new View(a);
        raBar.addView(detailRaBarFill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0f));
        raBar.addView(detailRaBarEmpty, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        detailRaNextTv = new TextView(a);
        detailRaNextTv.setTextColor(Color.parseColor("#DCE3EC"));
        detailRaNextTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10.5f : 12);
        detailRaNextTv.setPadding(0, a.dp(6), 0, 0);
        detailRaBox.addView(detailRaNextTv);

        // Metadata Sources Status Bar (live health checks + one-tap Setup/Edit)
        LinearLayout srcBox = new LinearLayout(a);
        detailSrcBox = srcBox;
        srcBox.setOrientation(LinearLayout.VERTICAL);
        srcBox.setBackground(a.roundBg(Color.parseColor("#FF141D29"), 8, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        int srcPadH = a.dp(a.isCompact ? 10 : 14);
        int srcPadV = a.dp(a.isCompact ? 6 : 8);
        srcBox.setPadding(srcPadH, srcPadV, srcPadH, srcPadV);
        LinearLayout.LayoutParams srcLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srcLp.topMargin = a.dp(12);
        bodyCol.addView(srcBox, srcLp);

        LinearLayout sgdbRow = new LinearLayout(a);
        sgdbRow.setOrientation(LinearLayout.HORIZONTAL);
        sgdbRow.setGravity(Gravity.CENTER_VERTICAL);
        srcBox.addView(sgdbRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView sgdbLbl = new TextView(a);
        sgdbLbl.setText("SteamGridDB");
        sgdbLbl.setTextColor(LauncherUiHelpers.COL_TEXT);
        sgdbLbl.setTypeface(Typeface.DEFAULT_BOLD);
        sgdbLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10.5f : 12);
        sgdbRow.addView(sgdbLbl, new LinearLayout.LayoutParams(
            a.dp(a.isCompact ? 92 : 112), ViewGroup.LayoutParams.WRAP_CONTENT));

        detailSgdbStatusTv = new TextView(a);
        detailSgdbStatusTv.setTextColor(LauncherUiHelpers.COL_MUTED);
        detailSgdbStatusTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailSgdbStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10.5f : 11.5f);
        detailSgdbStatusTv.setSingleLine(true);
        detailSgdbStatusTv.setEllipsize(TextUtils.TruncateAt.END);
        sgdbRow.addView(detailSgdbStatusTv, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        detailSgdbBtn = makeDetailActionBtn("SETUP", LauncherUiHelpers.COL_STEAM_BLUE, v -> a.dialogs.showApiKeyDialog());
        detailSgdbBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 10.5f);
        detailSgdbBtn.setPadding(a.dp(10), a.dp(4), a.dp(10), a.dp(4));
        LinearLayout.LayoutParams sgBtnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sgBtnLp.leftMargin = a.dp(8);
        sgdbRow.addView(detailSgdbBtn, sgBtnLp);

        View srcDiv = new View(a);
        srcDiv.setBackgroundColor(LauncherUiHelpers.COL_STEAM_HAIRLINE);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 1);
        divLp.topMargin = a.dp(a.isCompact ? 5 : 6);
        divLp.bottomMargin = a.dp(a.isCompact ? 5 : 6);
        srcBox.addView(srcDiv, divLp);

        LinearLayout ssRow = new LinearLayout(a);
        ssRow.setOrientation(LinearLayout.HORIZONTAL);
        ssRow.setGravity(Gravity.CENTER_VERTICAL);
        srcBox.addView(ssRow, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView ssLbl = new TextView(a);
        ssLbl.setText("ScreenScraper");
        ssLbl.setTextColor(LauncherUiHelpers.COL_TEXT);
        ssLbl.setTypeface(Typeface.DEFAULT_BOLD);
        ssLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10.5f : 12);
        ssRow.addView(ssLbl, new LinearLayout.LayoutParams(
            a.dp(a.isCompact ? 92 : 112), ViewGroup.LayoutParams.WRAP_CONTENT));

        detailSsStatusTv = new TextView(a);
        detailSsStatusTv.setTextColor(LauncherUiHelpers.COL_MUTED);
        detailSsStatusTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailSsStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10.5f : 11.5f);
        detailSsStatusTv.setSingleLine(true);
        detailSsStatusTv.setEllipsize(TextUtils.TruncateAt.END);
        ssRow.addView(detailSsStatusTv, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        detailSsBtn = makeDetailActionBtn("SETUP", LauncherUiHelpers.COL_STEAM_BLUE, v -> a.dialogs.showScreenScraperDialog());
        detailSsBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 10.5f);
        detailSsBtn.setPadding(a.dp(10), a.dp(4), a.dp(10), a.dp(4));
        LinearLayout.LayoutParams ssBtnLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ssBtnLp.leftMargin = a.dp(8);
        ssRow.addView(detailSsBtn, ssBtnLp);

        detailOptionsHdr = new TextView(a);
        detailOptionsHdr.setText("GAME SETTINGS");
        detailOptionsHdr.setTextColor(LauncherUiHelpers.COL_MUTED);
        detailOptionsHdr.setTypeface(Typeface.DEFAULT_BOLD);
        detailOptionsHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 10.5f);
        detailOptionsHdr.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams ohLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ohLp.topMargin = a.dp(14);
        ohLp.bottomMargin = a.dp(6);
        bodyCol.addView(detailOptionsHdr, ohLp);

        detailOptionsWrap = new FrameLayout(a);
        detailOptionsWrap.setClipChildren(false);
        detailFocusPill = new View(a);
        detailFocusPill.setBackground(a.roundBg(LauncherUiHelpers.COL_TEXT, 8, 0, 0));
        detailFocusPill.setVisibility(View.GONE);
        detailOptionsWrap.addView(detailFocusPill, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, a.dp(42)));

        detailOptionsCol = new LinearLayout(a);
        detailOptionsCol.setOrientation(LinearLayout.VERTICAL);
        detailOptionsWrap.addView(detailOptionsCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bodyCol.addView(detailOptionsWrap, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        detailFooterTv = new TextView(a);
        detailFooterTv.setTextColor(LauncherUiHelpers.COL_MUTED);
        detailFooterTv.setTypeface(Typeface.DEFAULT_BOLD);
        detailFooterTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 10.5f);
        detailFooterTv.setSingleLine(true);
        detailFooterTv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dfLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dfLp.topMargin = a.dp(8);
        card.addView(detailFooterTv, dfLp);

        return overlay;
    }

    TextView makeDetailActionBtn(String label, int bg, View.OnClickListener click) {
        TextView tv = new TextView(a);
        tv.setText(label);
        tv.setTextColor(LauncherUiHelpers.COL_TEXT);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 11.5f);
        tv.setLetterSpacing(a.isCompact ? 0.04f : 0.08f);
        tv.setPadding(a.dp(a.isCompact ? 8 : 14), a.dp(a.isCompact ? 7 : 9), a.dp(a.isCompact ? 8 : 14), a.dp(a.isCompact ? 7 : 9));
        tv.setBackground(a.roundBg(bg, 6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        tv.setFocusable(false);
        tv.setDefaultFocusHighlightEnabled(false);
        tv.setOnClickListener(click);
        return tv;
    }

    void refreshDetailFavButton() {
        if (detailFavBtn == null || detailEntry == null) return;
        boolean fav = DeXAutoService.isFavorite(a, detailEntry.pkg);
        detailFavBtn.setText(fav ? "★ PINNED" : "☆ FAVORITE");
        detailFavBtn.setBackground(a.roundBg(fav ? LauncherUiHelpers.COL_STEAM_BLUE : Color.parseColor("#FF243244"), 6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
    }

    void refreshDetailScrapeButton() {
        if (detailScrapeBtn == null) return;
        boolean busyHere = detailScraping && detailEntry != null && detailEntry.pkg.equals(detailScrapingPkg);
        detailScrapeBtn.setText(busyHere ? "SCRAPING..." : "SCRAPE");
        detailScrapeBtn.setBackground(a.roundBg(busyHere ? LauncherUiHelpers.COL_STEAM_BLUE : Color.parseColor("#FF243244"), 6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        if (detailOpen) renderDetailOptions();
    }

    void addDetailCategoryHeader(String title, boolean isFirst) {
        if (detailOptionsCol == null) return;
        TextView hdr = new TextView(a);
        hdr.setText(title);
        hdr.setTextColor(Color.parseColor("#FF8BA3BF"));
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 10.5f);
        hdr.setLetterSpacing(0.12f);
        hdr.setFocusable(false);
        hdr.setDefaultFocusHighlightEnabled(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = a.dp(isFirst ? 2 : 12);
        lp.bottomMargin = a.dp(5);
        detailOptionsCol.addView(hdr, lp);
    }

    void addDetailOptionRow(MenuEntry me) {
        final int idx = detailOptions.size();
        detailOptions.add(me);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(a.dp(12), a.dp(a.isCompact ? 9 : 11), a.dp(10), a.dp(a.isCompact ? 9 : 11));
        row.setFocusable(false);
        row.setDefaultFocusHighlightEnabled(false);
        row.setOnClickListener(v -> {
            detailFocusIdx = idx;
            executeDetailOption(idx);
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
        detailOptionsCol.addView(row, rlp);

        detailOptionRows.add(row);
        detailOptionLabels.add(lbl);
        detailOptionBadges.add(badge);
    }

    void updateDetailFooterText() {
        if (detailFooterTv == null) return;
        if (detailLaunchSubmenu) {
            detailFooterTv.setText(a.isPlayStationPad
                ? "D-Pad: Select / Adjust  " + LauncherUiHelpers.BULLET + "  Cross: Toggle  " + LauncherUiHelpers.BULLET + "  Circle: Back"
                : "D-Pad: Select / Adjust  " + LauncherUiHelpers.BULLET + "  A: Toggle  " + LauncherUiHelpers.BULLET + "  B: Back");
        } else {
            detailFooterTv.setText(a.isPlayStationPad
                ? "D-Pad: Select  " + LauncherUiHelpers.BULLET + "  Cross: Confirm  " + LauncherUiHelpers.BULLET + "  Select: Fav  " + LauncherUiHelpers.BULLET + "  Circle: Close"
                : "D-Pad: Select  " + LauncherUiHelpers.BULLET + "  A: Confirm  " + LauncherUiHelpers.BULLET + "  Select: Fav  " + LauncherUiHelpers.BULLET + "  B: Close");
        }
    }

    void renderDetailOptions() {
        if (detailOptionsCol == null || detailEntry == null) return;
        final AppEntry entry = detailEntry;
        detailOptions.clear();
        detailOptionRows.clear();
        detailOptionLabels.clear();
        detailOptionBadges.clear();
        detailOptionsCol.removeAllViews();

        if (GuestModeManager.isActive(a)) {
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
                detailOptionsHdr.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
            }
            GameMetadata.LaunchSettings ls = GameMetadata.getLaunchSettings(a, entry.pkg);
            String fsLbl = (ls.fullscreen == -1) ? "GLOBAL" : (ls.fullscreen == 1 ? "FULLSCREEN" : "WINDOWED");
            String auLbl = (ls.audio == -1) ? "GLOBAL" : (ls.audio == 1 ? "HDMI" : "PHONE");
            String glLbl = (ls.glyphs == -1) ? "GLOBAL" : (ls.glyphs == 0 ? "AUTO" : (ls.glyphs == 1 ? "S9 / XBOX" : "PS"));
            String brLbl = (ls.brightness == -1) ? "GLOBAL" : ("< " + ls.brightness + "% >");

            addDetailOptionRow(new MenuEntry("launch_back", "< Back to Game Settings", false, "BACK", "BACK"));
            addDetailOptionRow(new MenuEntry("launch_fs", "Fullscreen Mode", ls.fullscreen != -1, fsLbl, "GLOBAL"));
            if (a.isDexBuild() || ls.audio != -1) {
                addDetailOptionRow(new MenuEntry("launch_audio", "Audio Output", ls.audio != -1, auLbl, "GLOBAL"));
            }
            addDetailOptionRow(new MenuEntry("launch_glyphs", "Controller Glyphs", ls.glyphs != -1, glLbl, "GLOBAL"));
            addDetailOptionRow(new MenuEntry("launch_bright", "Screen Brightness", ls.brightness != -1, brLbl, "GLOBAL"));
            addDetailOptionRow(new MenuEntry("launch_reset", "Reset to Global Defaults", ls.hasAnyOverride(), "RESET", "GLOBAL"));
        } else {
            if (detailOptionsHdr != null) {
                detailOptionsHdr.setText("GAME SETTINGS");
                detailOptionsHdr.setTextColor(LauncherUiHelpers.COL_MUTED);
            }

            // Category 1: Library & Organization
            addDetailCategoryHeader("LIBRARY & ORGANIZATION", true);
            boolean isFav = DeXAutoService.isFavorite(a, entry.pkg);
            addDetailOptionRow(new MenuEntry("fav", "Favorite: " + entry.title, isFav, "PINNED", "PIN"));
            int playSt = CollectionManager.getPlayStatus(a, entry.pkg);
            String playStLbl = CollectionManager.getStatusLabel(playSt);
            addDetailOptionRow(new MenuEntry("play_status", "Play Status", playSt != 0,
                playStLbl.isEmpty() ? "NONE" : playStLbl, "SET"));
            List<String> inCols = CollectionManager.getCollectionsForPkg(a, entry.pkg);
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
            addDetailOptionRow(new MenuEntry("import_trailer", "Import Local Trailer", false, "MP4", "MP4"));
            addDetailOptionRow(new MenuEntry("edit_title", "Edit Display Title",
                !DeXAutoService.getCustomTitle(a, entry.pkg).isEmpty(), "CUSTOM", "EDIT"));
            addDetailOptionRow(new MenuEntry("edit_tag", "Edit Platform Tag",
                !DeXAutoService.getCustomTag(a, entry.pkg).isEmpty(), entry.tag, entry.tag));

            // Category 3: Launch & Updates
            addDetailCategoryHeader("LAUNCH & UPDATES", false);
            GameMetadata.LaunchSettings ls = GameMetadata.getLaunchSettings(a, entry.pkg);
            addDetailOptionRow(new MenuEntry("launch_cfg", "Launch Settings", ls.hasAnyOverride(), "CUSTOM", "GLOBAL"));

            String extTracked = ExternalUpdateChecker.resolveTrackedPackage(a, entry.pkg, entry.emulatorPkg);
            ExternalUpdateChecker.Status extSt = (extTracked != null)
                ? ExternalUpdateChecker.getStatus(a, extTracked) : null;
            if (extSt != null && extSt.checked && extSt.updateAvailable) {
                boolean extPlay = a.isPlayStoreManaged(extTracked);
                addDetailOptionRow(new MenuEntry("ext_update",
                    extPlay ? ("Update in Play Store: " + extSt.displayName) : ("Update " + extSt.displayName),
                    true,
                    extPlay ? "PLAY STORE" : extSt.latestVersion,
                    extPlay ? "PLAY STORE" : extSt.latestVersion));
            } else if (entry.romPath == null && a.isPlayStoreManaged(entry.pkg)) {
                addDetailOptionRow(new MenuEntry("open_play_store", "Update in Play Store", false, "PLAY STORE", "PLAY STORE"));
            }
            if (entry.romPath == null) {
                boolean hasCustomRepo = !ExternalUpdateChecker.getCustomRepo(a, entry.pkg).isEmpty();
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

    void adjustDetailLaunchOption(int idx, int dir) {
        final AppEntry cur = detailEntry;
        if (cur == null || idx < 0 || idx >= detailOptions.size()) return;
        String id = detailOptions.get(idx).id;
        final GameMetadata.LaunchSettings ls = GameMetadata.getLaunchSettings(a, cur.pkg);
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
        GameMetadata.setLaunchSettings(a, cur.pkg, ls);
        a.playSfx(a.sfxMenuTickId, 0.42f, dir >= 0 ? 1.04f : 0.96f);
        renderDetailOptions();
    }

    void slideDetailOptionsWrap(int dir) {
        if (detailOptionsWrap == null || dir == 0) return;
        detailOptionsWrap.animate().cancel();
        detailOptionsWrap.setTranslationX(dir * a.dp(24));
        detailOptionsWrap.setAlpha(0f);
        detailOptionsWrap.animate().translationX(0f).alpha(1f)
            .setDuration(180L).setInterpolator(new DecelerateInterpolator(2.2f)).start();
    }

    void updateDetailOptionFocus(boolean scrollToFocus) {
        if (detailPlayBtn != null) {
            detailPlayBtn.setBackground(a.roundBg(LauncherUiHelpers.COL_GREEN, 6,
                detailFocusIdx == -1 ? LauncherUiHelpers.COL_TEXT : LauncherUiHelpers.COL_STEAM_HAIRLINE,
                detailFocusIdx == -1 ? 2 : 1));
        }
        for (int i = 0; i < detailOptionRows.size(); i++) {
            boolean sel = (i == detailFocusIdx);
            MenuEntry me = detailOptions.get(i);
            LinearLayout row = detailOptionRows.get(i);
            TextView lbl = detailOptionLabels.get(i);
            TextView badge = detailOptionBadges.get(i);
            lbl.setTextColor(sel ? LauncherUiHelpers.COL_BG_DARK : Color.parseColor("#DCE3EC"));
            row.setBackground(sel
                ? null
                : a.roundBg(Color.parseColor("#7A182230"), 8, Color.parseColor("#22FFFFFF"), 1));
            a.quickMenu.stylePill(badge, me.active, me.pillOn, me.pillOff, sel);
        }
        if (detailFocusIdx >= 0 && detailFocusIdx < detailOptionRows.size()) {
            a.animateFocusPill(detailFocusPill, detailOptionRows.get(detailFocusIdx), !scrollToFocus);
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

    void stepDetailFocus(int dir) {
        long now = SystemClock.uptimeMillis();
        if (now - lastDetailNavMs < 110L) return;
        lastDetailNavMs = now;
        int maxIdx = detailOptions.size() - 1;
        int next = detailFocusIdx + dir;
        if (next < -1) next = maxIdx;
        if (next > maxIdx) next = -1;
        if (next != detailFocusIdx) {
            detailFocusIdx = next;
            a.playSfx(a.sfxMenuTickId, 0.42f, 1.0f);
            updateDetailOptionFocus(true);
        }
    }

    void executeDetailOption(int idx) {
        final AppEntry cur = detailEntry;
        if (cur == null) return;
        if (idx == -1) {
            closeGameDetails();
            a.launchEntry(cur, (a.activeTab == a.TAB_GAMES) || cur.isGame);
            return;
        }
        if (idx < 0 || idx >= detailOptions.size()) return;
        String id = detailOptions.get(idx).id;
        switch (id) {
            case "fav": {
                boolean added = DeXAutoService.toggleFavorite(a, cur.pkg);
                refreshDetailFavButton();
                renderDetailOptions();
                Toast.makeText(a, added ? "Pinned to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
                a.rebuildFilteredLists();
                a.rebuildCarousel();
                break;
            }
            case "play_status": {
                int next = CollectionManager.cyclePlayStatus(a, cur.pkg);
                String lbl = CollectionManager.getStatusLabel(next);
                Toast.makeText(a, lbl.isEmpty() ? "Status cleared" : ("Status: " + lbl), Toast.LENGTH_SHORT).show();
                openGameDetails(cur);
                break;
            }
            case "collections":
                a.dialogs.showAssignCollectionsDialog(cur);
                break;
            case "toggle_category": {
                boolean makeGame = !cur.isGame;
                DeXAutoService.setManualCategory(a, cur.pkg, makeGame);
                Toast.makeText(a,
                    cur.title + (makeGame ? " moved to GAMES" : " moved to APPS"),
                    Toast.LENGTH_SHORT).show();
                closeGameDetails();
                a.scanLibraryAsync();
                break;
            }
            case "launch_cfg":
                detailLaunchSubmenu = true;
                detailFocusIdx = 1;
                a.playSfx(a.sfxTabId, 0.45f, 1.05f);
                renderDetailOptions();
                updateDetailOptionFocus(true);
                slideDetailOptionsWrap(1);
                break;
            case "launch_back":
                detailLaunchSubmenu = false;
                detailFocusIdx = 0;
                a.playSfx(a.sfxMenuBackId, 0.45f, 1.0f);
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
                GameMetadata.clearLaunchSettings(a, cur.pkg);
                a.playSfx(a.sfxTabId, 0.45f, 0.96f);
                Toast.makeText(a, "Reset to global defaults", Toast.LENGTH_SHORT).show();
                renderDetailOptions();
                break;
            case "art_picker":
                closeGameDetails();
                a.artPicker.openArtPicker(cur, 0);
                break;
            case "scrape_one":
                scrapeSingleGameFromDetails(cur);
                renderDetailOptions();
                break;
            case "scrape_trailer":
                scrapeSingleTrailerFromDetails(cur);
                break;
            case "import_trailer":
                a.openLocalTrailerPicker(cur.pkg);
                break;
            case "edit_title":
                a.dialogs.showEditTitleDialog(cur);
                break;
            case "edit_tag":
                a.dialogs.showEditTagDialog(cur);
                break;
            case "ext_update":
                handleGameUpdateAction(cur);
                break;
            case "open_play_store":
                a.openPlayStorePage(cur.pkg);
                break;
            case "set_ext_repo":
                a.dialogs.showCustomRepoDialog(cur);
                break;
            case "app_info":
                if (cur.romPath == null) {
                    closeGameDetails();
                    a.openAppInfo(cur.pkg);
                }
                break;
            case "uninstall_app":
                if (cur.romPath == null) {
                    closeGameDetails();
                    a.uninstallApp(cur.pkg);
                }
                break;
            case "hide_app":
                DeXAutoService.hideApp(a, cur.pkg);
                Toast.makeText(a, "Hidden: " + cur.title, Toast.LENGTH_SHORT).show();
                closeGameDetails();
                a.rebuildFilteredLists();
                a.rebuildCarousel();
                break;
        }
    }

    void applyDetailStatusRow(TextView statusTv, TextView btn, int status, String authErrLabel) {
        if (statusTv == null || btn == null) return;
        if (status == ArtworkScraper.STATUS_OK) {
            statusTv.setText(LauncherUiHelpers.BULLET + " Working");
            statusTv.setTextColor(LauncherUiHelpers.COL_GREEN);
            btn.setText("EDIT");
            btn.setBackground(a.roundBg(Color.parseColor("#FF243244"), 6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        } else if (status == ArtworkScraper.STATUS_AUTH_ERR) {
            statusTv.setText(LauncherUiHelpers.BULLET + " " + authErrLabel);
            statusTv.setTextColor(Color.parseColor("#FFF87171"));
            btn.setText("SETUP");
            btn.setBackground(a.roundBg(LauncherUiHelpers.COL_STEAM_BLUE, 6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        } else if (status == ArtworkScraper.STATUS_OFFLINE) {
            statusTv.setText(LauncherUiHelpers.BULLET + " Offline");
            statusTv.setTextColor(LauncherUiHelpers.COL_AMBER);
            btn.setText("EDIT");
            btn.setBackground(a.roundBg(Color.parseColor("#FF243244"), 6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        } else if (status == ArtworkScraper.STATUS_CHECKING) {
            statusTv.setText(LauncherUiHelpers.BULLET + " Checking...");
            statusTv.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
            btn.setText("EDIT");
            btn.setBackground(a.roundBg(Color.parseColor("#FF243244"), 6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        } else {
            statusTv.setText(LauncherUiHelpers.BULLET + " Not Set");
            statusTv.setTextColor(LauncherUiHelpers.COL_MUTED);
            btn.setText("SETUP");
            btn.setBackground(a.roundBg(LauncherUiHelpers.COL_STEAM_BLUE, 6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        }
    }

    void refreshDetailScraperStatus() {
        int sgCached = ArtworkScraper.getCachedKeyStatus(a);
        applyDetailStatusRow(detailSgdbStatusTv, detailSgdbBtn, sgCached, "Invalid Key");
        if (ArtworkScraper.hasApiKey(a)) {
            ArtworkScraper.verifyApiKeyAsync(a, st -> {
                if (detailOpen) applyDetailStatusRow(detailSgdbStatusTv, detailSgdbBtn, st, "Invalid Key");
            });
        }

        int ssCached = ScreenScraperClient.getCachedStatus(a);
        applyDetailStatusRow(detailSsStatusTv, detailSsBtn, ssCached, "Auth Error");
        if (ScreenScraperClient.isConfigured(a)) {
            ScreenScraperClient.verifyCredentialsAsync(a, st -> {
                if (detailOpen) applyDetailStatusRow(detailSsStatusTv, detailSsBtn, st, "Auth Error");
            });
        }
    }

    void scrapeSingleGameFromDetails(final AppEntry e) {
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

        ArtworkScraper.scrapeTargetsAsync(a, oneTarget, true, new ArtworkScraper.ScrapeCallback() {
            @Override
            public void onGameUpdated(String pkg, ArtworkScraper.MediaPaths paths) {
                a.updateMediaForPkg(pkg, paths);
            }

            @Override
            public void onComplete(int updatedCount, int totalChecked) {
                detailScraping = false;
                detailScrapingPkg = null;
                refreshDetailScrapeButton();
                if (totalChecked == 0) {
                    Toast.makeText(a, "Auto-scrape skipped for " + targetTitle, Toast.LENGTH_SHORT).show();
                } else if (updatedCount > 0) {
                    Toast.makeText(a, "Updated artwork & metadata for " + targetTitle, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(a, "No new metadata found for " + targetTitle, Toast.LENGTH_SHORT).show();
                }
                if (detailOpen && detailEntry != null && targetPkg.equals(detailEntry.pkg)) {
                    openGameDetails(detailEntry);
                }
            }
        });
    }

    void scrapeSingleTrailerFromDetails(final AppEntry e) {
        if (e == null || detailScrapingTrailer) return;
        final String targetPkg = e.pkg;
        final String targetTitle = e.title;
        detailScrapingTrailer = true;
        detailScrapingTrailerPkg = targetPkg;
        renderDetailOptions();
        Toast.makeText(a, "Searching for " + targetTitle + " trailer...", Toast.LENGTH_SHORT).show();

        ArtworkScraper.ScrapeTarget target = new ArtworkScraper.ScrapeTarget(
            targetPkg, targetTitle, RomScanner.guessScreenScraperSystemId(targetPkg, e.tag, e.romPath), e.tag);
        ArtworkScraper.scrapeTrailerAsync(a, target, (found, detail) -> {
            detailScrapingTrailer = false;
            detailScrapingTrailerPkg = null;
            Toast.makeText(a,
                found ? ("Trailer saved (" + detail + ")") : detail,
                found ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
            if (detailOpen && detailEntry != null && targetPkg.equals(detailEntry.pkg)) {
                openGameDetails(detailEntry);
            } else if (detailOpen) {
                renderDetailOptions();
            }
        });
    }

    void handleGameUpdateAction(AppEntry entry) {
        if (entry == null) return;
        String extTracked = ExternalUpdateChecker.resolveTrackedPackage(a, entry.pkg, entry.emulatorPkg);
        ExternalUpdateChecker.Status extSt = (extTracked != null)
            ? ExternalUpdateChecker.getStatus(a, extTracked) : null;
        String targetPkg = (extTracked != null) ? extTracked : entry.pkg;
        if (a.isPlayStoreManaged(targetPkg)) {
            a.openPlayStorePage(targetPkg);
            return;
        }
        if (extTracked != null && extSt != null && extSt.checked && extSt.updateAvailable) {
            startExternalInPlaceUpdate(extTracked, extSt);
            return;
        }
        if (extSt != null && extSt.releaseUrl != null && !extSt.releaseUrl.isEmpty()) {
            a.openUrlInBrowser(extSt.releaseUrl);
            return;
        }
        if (entry.romPath == null) {
            a.openPlayStorePage(entry.pkg);
        }
    }

    void startExternalInPlaceUpdate(final String targetPkg, final ExternalUpdateChecker.Status extSt) {
        if (!a.hasManifestPermission(android.Manifest.permission.REQUEST_INSTALL_PACKAGES)) {
            Toast.makeText(a, "Opening " + extSt.displayName + " release in browser...", Toast.LENGTH_LONG).show();
            a.openUrlInBrowser(extSt.releaseUrl);
            return;
        }
        if (!a.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(a, "Allow 'Install unknown apps' for DreamDeck, then retry", Toast.LENGTH_LONG).show();
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + a.getPackageName()));
                a.startActivity(i);
            } catch (Throwable ignored) {}
            return;
        }
        Toast.makeText(a, "Checking " + extSt.displayName + " APK...", Toast.LENGTH_SHORT).show();
        ExternalUpdateChecker.resolveApkAssetsAsync(a, targetPkg, (assets, fallbackUrl) -> {
            final String relUrl = (fallbackUrl != null && !fallbackUrl.isEmpty()) ? fallbackUrl : extSt.releaseUrl;
            if (assets == null || assets.isEmpty()) {
                Toast.makeText(a, "No direct APK in release — opening release page", Toast.LENGTH_LONG).show();
                if (relUrl != null && !relUrl.isEmpty()) a.openUrlInBrowser(relUrl);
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
            new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Choose APK — " + extSt.displayName + " " + extSt.latestVersion)
                .setItems(labels, (d, which) ->
                    downloadAndInstallExternalApk(targetPkg, extSt.displayName, extSt.latestVersion, assets.get(which), relUrl))
                .setNeutralButton("Open Release Page", (d, w) -> {
                    if (relUrl != null && !relUrl.isEmpty()) a.openUrlInBrowser(relUrl);
                })
                .setNegativeButton("Cancel", null)
                .show();
        });
    }

    void downloadAndInstallExternalApk(final String targetPkg, final String displayName,
                                               final String version, final ExternalUpdateChecker.ApkAsset asset,
                                               final String releaseUrl) {
        final TextView progTv = new TextView(a);
        progTv.setTextColor(LauncherUiHelpers.COL_TEXT);
        progTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        progTv.setPadding(a.dp(20), a.dp(16), a.dp(20), a.dp(16));
        progTv.setText("Downloading " + asset.name + "...");

        final AlertDialog dlg = new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Updating " + displayName + " (" + version + ")")
            .setView(progTv)
            .setCancelable(false)
            .show();

        a.pool.execute(() -> {
            try {
                AppUpdater.downloadAndInstallApk(a, targetPkg, displayName,
                    asset.url, asset.size, (done, total) -> a.ui.post(() -> {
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
                a.ui.post(() -> {
                    try { dlg.dismiss(); } catch (Throwable ignored) {}
                    Toast.makeText(a, "Ready — tap Update when prompted", Toast.LENGTH_SHORT).show();
                });
            } catch (final Throwable t) {
                a.ui.post(() -> {
                    try { dlg.dismiss(); } catch (Throwable ignored) {}
                    new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Update failed — " + displayName)
                        .setMessage(String.valueOf(t.getMessage()))
                        .setPositiveButton("Open Release Page", (d, w) -> {
                            if (releaseUrl != null && !releaseUrl.isEmpty()) a.openUrlInBrowser(releaseUrl);
                        })
                        .setNegativeButton("Close", null)
                        .show();
                });
            }
        });
    }

    void openGameDetails(AppEntry entry) {
        if (entry == null || detailOverlay == null) return;
        boolean alreadyOpen = detailOpen && detailOverlay.getVisibility() == View.VISIBLE;
        a.stopPreviewVideo();
        detailEntry = entry;
        detailOpen = true;
        if (!alreadyOpen) {
            detailLaunchSubmenu = false;
            detailFocusIdx = -1;
        }

        detailTitleTv.setText(entry.title);
        boolean gLocked = GuestModeManager.isActive(a);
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
                a.pool.execute(() -> {
                    Bitmap b = LauncherUiHelpers.decodeSampled(bannerPath, 960, 420, false);
                    a.ui.post(() -> {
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
        int pStat = CollectionManager.getPlayStatus(a, entry.pkg);
        String pStatLbl = CollectionManager.getStatusLabel(pStat);
        if (!pStatLbl.isEmpty()) mb.append("  ").append(LauncherUiHelpers.BULLET).append("  ").append(pStatLbl);
        if (!meta.releaseYear.isEmpty()) mb.append("  ").append(LauncherUiHelpers.BULLET).append("  ").append(meta.releaseYear);
        if (!meta.genre.isEmpty()) mb.append("  ").append(LauncherUiHelpers.BULLET).append("  ").append(meta.genre);
        if (!meta.developer.isEmpty()) mb.append("  ").append(LauncherUiHelpers.BULLET).append("  ").append(meta.developer);
        if (!meta.players.isEmpty()) mb.append("  ").append(LauncherUiHelpers.BULLET).append("  ").append(meta.players).append("P");
        if (meta.rating >= 0) mb.append("  ").append(LauncherUiHelpers.BULLET).append("  ").append(meta.rating).append("/100");
        detailMetaTv.setText(mb.toString());

        long playedMs = DeXAutoService.getTotalPlayMs(a, entry.pkg);
        long lastMs = DeXAutoService.getLastPlayedMs(a, entry.pkg);
        String pt = (playedMs > 0) ? (Math.max(1L, playedMs / 60_000L) + " min played") : "Not played yet";
        if (lastMs > 0) {
            pt = "Last played " + LauncherUiHelpers.formatRelativeTime(lastMs) + "  " + LauncherUiHelpers.BULLET + "  " + pt;
        }
        String extTracked = ExternalUpdateChecker.resolveTrackedPackage(a, entry.pkg, entry.emulatorPkg);
        ExternalUpdateChecker.Status extSt = (extTracked != null)
            ? ExternalUpdateChecker.getStatus(a, extTracked) : null;
        if (extSt != null && extSt.checked && extSt.updateAvailable) {
            SpannableStringBuilder sb = new SpannableStringBuilder(pt);
            String prefix = extTracked.equals(entry.pkg)
                ? ("v" + extSt.installedVersion)
                : (extSt.displayName + " v" + extSt.installedVersion);
            sb.append("  ").append(LauncherUiHelpers.BULLET).append("  ").append(prefix).append(" \u00B7 ");
            int start = sb.length();
            sb.append("Update available (").append(extSt.latestVersion).append(")");
            sb.setSpan(new ForegroundColorSpan(LauncherUiHelpers.COL_AMBER), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            detailPlaytimeTv.setText(sb);
        } else {
            detailPlaytimeTv.setText(pt);
        }
        if (detailUpdateBtn != null) {
            if (gLocked) {
                detailUpdateBtn.setVisibility(View.GONE);
            } else if (extSt != null && extSt.checked && extSt.updateAvailable) {
                boolean extPlay = a.isPlayStoreManaged(extTracked);
                detailUpdateBtn.setText(extPlay ? "PLAY STORE" : ("UPDATE " + extSt.latestVersion));
                detailUpdateBtn.setBackground(a.roundBg(Color.parseColor("#FFB45309"), 6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
                detailUpdateBtn.setVisibility(View.VISIBLE);
            } else if (entry.romPath == null && a.isPlayStoreManaged(entry.pkg)) {
                detailUpdateBtn.setText("PLAY STORE");
                detailUpdateBtn.setBackground(a.roundBg(Color.parseColor("#FF1B3A5C"), 6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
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
            OpenMetadataScraper.fetchAndSaveAsync(a, entry.pkg, entry.title, entry.tag, false, (updated, freshMeta) -> {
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
            detailCoverIv.setImageBitmap(LauncherUiHelpers.decodeSampled(entry.media.portraitGrid, 360, 540, false));
        } else if (entry.media.wideGrid != null) {
            detailCoverIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            detailCoverIv.setPadding(0, 0, 0, 0);
            detailCoverIv.setImageBitmap(LauncherUiHelpers.decodeSampled(entry.media.wideGrid, 540, 360, false));
        } else if (entry.media.logo != null) {
            detailCoverIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            detailCoverIv.setPadding(a.dp(8), a.dp(8), a.dp(8), a.dp(8));
            Bitmap rawLogo = LauncherUiHelpers.decodeSampled(entry.media.logo, 420, 420, false);
            detailCoverIv.setImageBitmap(rawLogo != null ? LauncherUiHelpers.trimTransparentPadding(rawLogo) : null);
        } else if (entry.media.heroBg != null) {
            detailCoverIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            detailCoverIv.setPadding(0, 0, 0, 0);
            detailCoverIv.setImageBitmap(LauncherUiHelpers.decodeSampled(entry.media.heroBg, 540, 360, false));
        } else {
            try {
                Drawable ic = a.getPackageManager().getApplicationIcon(entry.pkg);
                detailCoverIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                detailCoverIv.setPadding(a.dp(16), a.dp(16), a.dp(16), a.dp(16));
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
                int thW = a.dp(a.isCompact ? 156 : 220);
                int thH = a.dp(a.isCompact ? 92 : 128);
                for (int gi = 0; gi < gItems.size(); gi++) {
                    final int fIdx = gi;
                    final boolean isVid = gIsVid.get(gi);
                    final String itemPath = gItems.get(gi);
                    FrameLayout thumb = new FrameLayout(a);
                    thumb.setBackground(a.roundBg(Color.parseColor("#FF182230"), 8, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
                    thumb.setClipToOutline(true);
                    thumb.setFocusable(false);
                    thumb.setDefaultFocusHighlightEnabled(false);
                    if (isVid) {
                        TextView tv = new TextView(a);
                        tv.setText(LauncherUiHelpers.PLAY + "\nTRAILER");
                        tv.setGravity(Gravity.CENTER);
                        tv.setTextColor(LauncherUiHelpers.COL_TEXT);
                        tv.setTypeface(Typeface.DEFAULT_BOLD);
                        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 11 : 13);
                        thumb.setBackground(a.roundBg(Color.parseColor("#FF1B3A5C"), 8, LauncherUiHelpers.COL_STEAM_BLUE, 1));
                        thumb.addView(tv, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    } else {
                        ImageView iv = new ImageView(a);
                        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        iv.setImageBitmap(LauncherUiHelpers.decodeSampled(itemPath, 480, 270, false));
                        thumb.addView(iv, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    }
                    thumb.setOnClickListener(v -> {
                        a.overlays.mediaItems.clear();
                        a.overlays.mediaItems.addAll(gItems);
                        a.overlays.mediaIsVideo.clear();
                        a.overlays.mediaIsVideo.addAll(gIsVid);
                        a.overlays.openMediaViewer(fIdx, entry.title);
                    });
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(thW, thH);
                    if (gi < gItems.size() - 1) tlp.rightMargin = a.dp(8);
                    detailShotsRow.addView(thumb, tlp);
                }
            }
        }

        // RetroAchievements card (for retro ROMs)
        if (detailRaBox != null) {
            if (!GuestModeManager.isActive(a) && RetroAchievementsClient.isRetroCandidate(entry.tag, entry.romPath)) {
                detailRaBox.setVisibility(View.VISIBLE);
                if (!RetroAchievementsClient.isConfigured(a)) {
                    detailRaStatsTv.setText("Not Connected");
                    detailRaStatsTv.setTextColor(LauncherUiHelpers.COL_MUTED);
                    detailRaSetupBtn.setVisibility(View.VISIBLE);
                    detailRaNextTv.setText("Connect your free RetroAchievements account to track earned trophies & progress.");
                    ((LinearLayout.LayoutParams) detailRaBarFill.getLayoutParams()).weight = 0f;
                    ((LinearLayout.LayoutParams) detailRaBarEmpty.getLayoutParams()).weight = 1f;
                    detailRaBarFill.requestLayout();
                } else {
                    detailRaSetupBtn.setVisibility(View.GONE);
                    detailRaStatsTv.setText("Loading...");
                    detailRaStatsTv.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
                    detailRaNextTv.setText("Checking RetroAchievements...");
                    final String raPkg = entry.pkg;
                    RetroAchievementsClient.fetchProgressAsync(a, entry.pkg, entry.title, entry.tag, entry.romPath, (prog, err) -> {
                        if (!detailOpen || detailEntry == null || !raPkg.equals(detailEntry.pkg)) return;
                        if (prog == null) {
                            detailRaStatsTv.setText(err != null ? err : "Unavailable");
                            detailRaStatsTv.setTextColor(LauncherUiHelpers.COL_MUTED);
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
        a.syncOverlayBackdropBlur();

        if (!alreadyOpen) {
            if (detailScroll != null) detailScroll.post(() -> detailScroll.scrollTo(0, 0));
            a.playSfx(a.sfxMenuOpenId, 0.46f, 1.0f);
            detailOverlay.animate().cancel();
            detailOverlay.setAlpha(0f);
            detailOverlay.setVisibility(View.VISIBLE);
            detailOverlay.animate().alpha(1f).setDuration(190L).start();
            if (detailCard != null) {
                detailCard.animate().cancel();
                detailCard.setScaleX(0.94f);
                detailCard.setScaleY(0.94f);
                detailCard.setTranslationY(a.dp(18));
                detailCard.setAlpha(0f);
                detailCard.animate().scaleX(1f).scaleY(1f).translationY(0f).alpha(1f)
                    .setDuration(210L).setInterpolator(new DecelerateInterpolator(2.2f)).start();
            }
        }
    }

    void closeGameDetails() {
        if (!detailOpen) return;
        detailOpen = false;
        detailLaunchSubmenu = false;
        a.syncOverlayBackdropBlur();
        a.playSfx(a.sfxMenuBackId, 0.44f, 1.0f);
        if (detailOverlay != null) {
            detailOverlay.animate().cancel();
            if (detailCard != null) {
                detailCard.animate().cancel();
                detailCard.animate().scaleX(0.96f).scaleY(0.96f).translationY(a.dp(10))
                    .setDuration(140L).setInterpolator(new DecelerateInterpolator()).start();
            }
            detailOverlay.animate().alpha(0f).setDuration(140L)
                .withEndAction(() -> {
                    if (!detailOpen && detailOverlay != null) detailOverlay.setVisibility(View.GONE);
                }).start();
        }
    }

}
