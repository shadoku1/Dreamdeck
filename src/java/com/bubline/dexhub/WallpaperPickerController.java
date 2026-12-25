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

class WallpaperPickerController {
    final MainActivity a;

    WallpaperPickerController(MainActivity a) {
        this.a = a;
    }

    FrameLayout wpOverlay;
    LinearLayout wpCatRow;
    ScrollView wpScroll;
    LinearLayout wpGridCol;
    TextView wpStatusView;
    View wpProgressWrap;
    View wpProgressFill;
    TextView wpProgressText;
    TextView wpFooterView;
    boolean wpOpen = false;
    boolean wpReturnToMenu = false;
    int wpReturnScreen = QuickMenuController.MENU_DISPLAY;
    int wpReturnIndex = 0;
    int wpReturnRootIndex = 0;
    int wpCatIndex = 0;
    int wpFocusIndex = 0;
    int wpCols = 3;
    int wpFetchGen = 0;
    boolean wpDownloading = false;
    AtomicBoolean wpCancelFlag = new AtomicBoolean(false);
    final List<LiveWallpaperFeed.WallpaperItem> wpItems = new ArrayList<>();
    final List<FrameLayout> wpCardViews = new ArrayList<>();
    final List<TextView> wpCatChips = new ArrayList<>();
    LruCache<String, Bitmap> wpThumbCache;

    void initThumbCache() {
        wpThumbCache = new LruCache<String, Bitmap>(16 * 1024 * 1024) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    void evictThumbCache() {
        if (wpThumbCache != null) wpThumbCache.evictAll();
    }

    FrameLayout buildWallpaperPickerOverlay() {
        wpCols = a.isCompact ? 2 : 3;
        if (wpThumbCache == null) {
            wpThumbCache = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };
        }

        FrameLayout overlay = new FrameLayout(a);
        overlay.setBackgroundColor(Color.parseColor("#EC0A0E14"));
        overlay.setClickable(true);
        overlay.setFocusable(false);

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(a.dp(a.isCompact ? 18 : 42), a.dp(a.isCompact ? 14 : 26), a.dp(a.isCompact ? 18 : 42), a.dp(a.isCompact ? 12 : 18));
        overlay.addView(col, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Header
        LinearLayout hdr = new LinearLayout(a);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(hdr, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout titleCol = new LinearLayout(a);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView titleTv = new TextView(a);
        titleTv.setText("LIVE WALLPAPERS");
        titleTv.setTextColor(LauncherUiHelpers.COL_TEXT);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 16 : 22);
        titleTv.setLetterSpacing(0.12f);
        titleCol.addView(titleTv);

        wpStatusView = new TextView(a);
        wpStatusView.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
        wpStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10 : 12);
        wpStatusView.setPadding(0, a.dp(2), 0, 0);
        titleCol.addView(wpStatusView);
        hdr.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView importBtn = new TextView(a);
        importBtn.setText("IMPORT .MP4");
        importBtn.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
        importBtn.setTypeface(Typeface.DEFAULT_BOLD);
        importBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10 : 11.5f);
        importBtn.setPadding(a.dp(12), a.dp(6), a.dp(12), a.dp(6));
        importBtn.setBackground(a.roundBg(Color.parseColor("#FF182434"), 4, LauncherUiHelpers.COL_STEAM_BLUE, 1));
        importBtn.setFocusable(false);
        importBtn.setFocusableInTouchMode(false);
        importBtn.setDefaultFocusHighlightEnabled(false);
        importBtn.setOnClickListener(v -> a.openLocalWallpaperPicker());
        LinearLayout.LayoutParams ibLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ibLp.rightMargin = a.dp(8);
        hdr.addView(importBtn, ibLp);

        TextView closeBtn = new TextView(a);
        closeBtn.setText("CLOSE");
        closeBtn.setTextColor(LauncherUiHelpers.COL_TEXT);
        closeBtn.setTypeface(Typeface.DEFAULT_BOLD);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10 : 11.5f);
        closeBtn.setPadding(a.dp(12), a.dp(6), a.dp(12), a.dp(6));
        closeBtn.setBackground(a.roundBg(Color.parseColor("#FF1F2A38"), 4, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        closeBtn.setFocusable(false);
        closeBtn.setFocusableInTouchMode(false);
        closeBtn.setDefaultFocusHighlightEnabled(false);
        closeBtn.setOnClickListener(v -> closeWallpaperPicker());
        hdr.addView(closeBtn);

        // Category strip (LB / RB)
        HorizontalScrollView catScroll = new HorizontalScrollView(a);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.setFocusable(false);
        wpCatRow = new LinearLayout(a);
        wpCatRow.setOrientation(LinearLayout.HORIZONTAL);
        wpCatRow.setGravity(Gravity.CENTER_VERTICAL);
        wpCatRow.setPadding(0, a.dp(a.isCompact ? 8 : 14), 0, a.dp(a.isCompact ? 8 : 12));
        catScroll.addView(wpCatRow);
        col.addView(catScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        wpCatChips.clear();
        for (int i = 0; i < LiveWallpaperFeed.CATEGORIES.length; i++) {
            final int ci = i;
            TextView chip = new TextView(a);
            chip.setText(LiveWallpaperFeed.CATEGORIES[i].toUpperCase(Locale.US));
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10 : 11.5f);
            chip.setLetterSpacing(0.08f);
            chip.setPadding(a.dp(a.isCompact ? 10 : 14), a.dp(a.isCompact ? 5 : 7), a.dp(a.isCompact ? 10 : 14), a.dp(a.isCompact ? 5 : 7));
            chip.setOnClickListener(v -> {
                if (wpCatIndex != ci) {
                    wpCatIndex = ci;
                    wpFocusIndex = 0;
                    a.playSfx(a.sfxTabId, 0.48f, 1.0f);
                    updateWallpaperCatChips();
                    fetchWallpaperCategory(ci);
                }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = a.dp(8);
            wpCatRow.addView(chip, clp);
            wpCatChips.add(chip);
        }

        // Download progress banner
        LinearLayout progBox = new LinearLayout(a);
        progBox.setOrientation(LinearLayout.VERTICAL);
        progBox.setPadding(a.dp(12), a.dp(8), a.dp(12), a.dp(10));
        progBox.setBackground(a.roundBg(Color.parseColor("#FF16202C"), 6, LauncherUiHelpers.COL_STEAM_BLUE, 1));
        wpProgressText = new TextView(a);
        wpProgressText.setTextColor(LauncherUiHelpers.COL_TEXT);
        wpProgressText.setTypeface(Typeface.DEFAULT_BOLD);
        wpProgressText.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10.5f : 12);
        progBox.addView(wpProgressText);

        FrameLayout track = new FrameLayout(a);
        track.setBackground(a.roundBg(Color.parseColor("#FF253242"), 3, 0, 0));
        wpProgressFill = new View(a);
        wpProgressFill.setBackground(a.roundBg(LauncherUiHelpers.COL_STEAM_BLUE, 3, 0, 0));
        wpProgressFill.setPivotX(0f);
        wpProgressFill.setScaleX(0.02f);
        track.addView(wpProgressFill, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, a.dp(5)));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, a.dp(5));
        tlp.topMargin = a.dp(6);
        progBox.addView(track, tlp);

        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pblp.bottomMargin = a.dp(10);
        progBox.setVisibility(View.GONE);
        wpProgressWrap = progBox;
        col.addView(progBox, pblp);

        // Scrollable card grid
        wpScroll = new ScrollView(a);
        wpScroll.setVerticalScrollBarEnabled(false);
        wpScroll.setFocusable(false);
        wpGridCol = new LinearLayout(a);
        wpGridCol.setOrientation(LinearLayout.VERTICAL);
        wpScroll.addView(wpGridCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(wpScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Footer hints
        wpFooterView = new TextView(a);
        wpFooterView.setTextColor(LauncherUiHelpers.COL_MUTED);
        wpFooterView.setTypeface(Typeface.DEFAULT_BOLD);
        wpFooterView.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 11.5f);
        wpFooterView.setGravity(Gravity.CENTER);
        wpFooterView.setPadding(0, a.dp(8), 0, 0);
        col.addView(wpFooterView);

        return overlay;
    }

    void openWallpaperPicker() {
        a.stopHoldScroll();
        wpOpen = true;
        wpFocusIndex = 0;
        wpDownloading = false;
        wpCancelFlag = new AtomicBoolean(false);
        wpProgressWrap.setVisibility(View.GONE);
        updateWallpaperStatusLine();
        updateWallpaperCatChips();
        if (wpFooterView != null) {
            wpFooterView.setText(a.isPlayStationPad
                ? "D-Pad: Browse   " + LauncherUiHelpers.BULLET + "   Cross: Download & Apply   " + LauncherUiHelpers.BULLET
                    + "   L1 / R1: Category   " + LauncherUiHelpers.BULLET + "   Circle: Back"
                : "D-Pad: Browse   " + LauncherUiHelpers.BULLET + "   A: Download & Apply   " + LauncherUiHelpers.BULLET
                    + "   LB / RB: Category   " + LauncherUiHelpers.BULLET + "   B: Back");
        }
        a.playSfx(a.sfxMenuOpenId, 0.46f, 1.0f);
        wpOverlay.setAlpha(0f);
        wpOverlay.setVisibility(View.VISIBLE);
        a.syncOverlayBackdropBlur();
        wpOverlay.animate().alpha(1f).setDuration(180).start();
        fetchWallpaperCategory(wpCatIndex);
    }

    void closeWallpaperPicker() {
        closeWallpaperPicker(true);
    }

    void closeWallpaperPicker(boolean returnToPrevMenu) {
        if (wpDownloading) {
            wpCancelFlag.set(true);
            wpDownloading = false;
        }
        if (wpOpen) {
            a.playSfx(a.sfxMenuBackId, 0.44f, 1.0f);
        }
        boolean reopenMenu = returnToPrevMenu && wpReturnToMenu;
        wpReturnToMenu = false;
        wpOpen = false;
        wpFetchGen++;
        if (wpProgressWrap != null) wpProgressWrap.setVisibility(View.GONE);
        if (wpOverlay != null) wpOverlay.setVisibility(View.GONE);
        if (wpThumbCache != null) wpThumbCache.evictAll();
        if (reopenMenu && a.quickMenu.menuOverlay != null) {
            a.quickMenu.menuOpen = true;
            a.quickMenu.menuScreen = wpReturnScreen;
            a.quickMenu.menuRootIndex = wpReturnRootIndex;
            a.quickMenu.menuIndex = wpReturnIndex;
            a.updateTelemetry();
            a.quickMenu.renderMenuScreen(-1);
            a.quickMenu.menuOverlay.setAlpha(1f);
            a.quickMenu.menuCard.setTranslationX(0f);
            a.quickMenu.menuOverlay.setVisibility(View.VISIBLE);
        }
        a.syncOverlayBackdropBlur();
    }

    void updateWallpaperStatusLine() {
        if (wpStatusView == null) return;
        boolean hasVid = "video".equals(DeXAutoService.getWallpaperType(a))
            && LiveWallpaperFeed.hasCachedWallpaper(a);
        if (hasVid) {
            File f = LiveWallpaperFeed.getActiveWallpaperFile(a);
            String mb = String.format(Locale.US, "%.1f MB", f.length() / (1024f * 1024f));
            wpStatusView.setText("Active Offline Video: " + DeXAutoService.getWallpaperTitle(a)
                + "  (" + mb + " " + LauncherUiHelpers.BULLET + " 1 file max cached)");
        } else {
            wpStatusView.setText("Active: PS3 XMB Wave Noir (Built-in GPU Shader " + LauncherUiHelpers.BULLET + " 1 video max cached when picked)");
        }
    }

    void updateWallpaperCatChips() {
        for (int i = 0; i < wpCatChips.size(); i++) {
            boolean sel = (i == wpCatIndex);
            TextView c = wpCatChips.get(i);
            c.setTextColor(sel ? LauncherUiHelpers.COL_TEXT : LauncherUiHelpers.COL_MUTED);
            c.setBackground(sel
                ? a.roundBg(LauncherUiHelpers.COL_STEAM_BLUE, 4, 0, 0)
                : a.roundBg(Color.parseColor("#FF1A2330"), 4, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        }
    }

    void fetchWallpaperCategory(final int catIdx) {
        final int gen = ++wpFetchGen;
        wpItems.clear();
        wpItems.add(LiveWallpaperFeed.WallpaperItem.builtInXmb());
        renderWallpaperGrid("Loading " + LiveWallpaperFeed.CATEGORIES[catIdx] + " live wallpapers...");

        final String slug = LiveWallpaperFeed.CATEGORY_SLUGS[catIdx];
        a.pool.execute(() -> {
            final List<LiveWallpaperFeed.WallpaperItem> fetched = LiveWallpaperFeed.fetchCategory(slug);
            a.ui.post(() -> {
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

    void renderWallpaperGrid(String noticeText) {
        wpGridCol.removeAllViews();
        wpCardViews.clear();

        if (noticeText != null && wpItems.size() <= 1) {
            TextView note = new TextView(a);
            note.setText(noticeText);
            note.setTextColor(LauncherUiHelpers.COL_MUTED);
            note.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 11 : 13);
            note.setPadding(a.dp(4), a.dp(4), a.dp(4), a.dp(10));
            wpGridCol.addView(note);
        }

        String activeType = DeXAutoService.getWallpaperType(a);
        String activeId = DeXAutoService.getWallpaperId(a);
        boolean activeVidExists = LiveWallpaperFeed.hasCachedWallpaper(a);

        LinearLayout row = null;
        int gapDp = a.isCompact ? 10 : 14;
        int thumbHDp = a.isCompact ? 92 : 146;

        for (int i = 0; i < wpItems.size(); i++) {
            if (i % wpCols == 0) {
                row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = a.dp(gapDp);
                wpGridCol.addView(row, rlp);
            }
            final int idx = i;
            final LiveWallpaperFeed.WallpaperItem item = wpItems.get(i);
            boolean isActive = item.isBuiltIn
                ? (!"video".equals(activeType) || !activeVidExists)
                : ("video".equals(activeType) && activeVidExists && item.id.equals(activeId));

            FrameLayout card = new FrameLayout(a);
            card.setClipToOutline(true);
            card.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), a.dp(8));
                }
            });
            card.setBackground(a.roundBg(Color.parseColor("#FF141B24"), 8, 0, 0));

            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (item.isBuiltIn) {
                iv.setBackground(new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[] { Color.parseColor("#FF050608"), Color.parseColor("#FF1C2026"), Color.parseColor("#FF08090C") }
                ));
            }
            card.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, a.dp(thumbHDp)));

            if (item.isBuiltIn) {
                TextView builtLbl = new TextView(a);
                builtLbl.setText("BUILT-IN SHADER\nPS3 XMB NOIR");
                builtLbl.setTextColor(Color.parseColor("#E2E8F0"));
                builtLbl.setTypeface(Typeface.DEFAULT_BOLD);
                builtLbl.setGravity(Gravity.CENTER);
                builtLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10 : 12.5f);
                builtLbl.setLetterSpacing(0.10f);
                card.addView(builtLbl, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, a.dp(thumbHDp)));
            } else {
                loadWallpaperThumbAsync(item.thumbUrl, iv);
            }

            View shade = new View(a);
            shade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { Color.TRANSPARENT, Color.parseColor("#E606090D") }
            ));
            FrameLayout.LayoutParams shLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, a.dp(52));
            shLp.gravity = Gravity.BOTTOM;
            card.addView(shade, shLp);

            TextView nameTv = new TextView(a);
            nameTv.setText(item.title);
            nameTv.setTextColor(LauncherUiHelpers.COL_TEXT);
            nameTv.setTypeface(Typeface.DEFAULT_BOLD);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 10 : 12);
            nameTv.setSingleLine(true);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            nameTv.setPadding(a.dp(10), 0, a.dp(10), a.dp(8));
            FrameLayout.LayoutParams nLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nLp.gravity = Gravity.BOTTOM;
            card.addView(nameTv, nLp);

            if (isActive) {
                TextView badge = new TextView(a);
                badge.setText("ACTIVE");
                badge.setTextColor(LauncherUiHelpers.COL_TEXT);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
                badge.setLetterSpacing(0.10f);
                badge.setPadding(a.dp(7), a.dp(3), a.dp(7), a.dp(3));
                badge.setBackground(a.roundBg(LauncherUiHelpers.COL_GREEN, 4, 0, 0));
                FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                bLp.gravity = Gravity.TOP | Gravity.END;
                bLp.topMargin = a.dp(8);
                bLp.rightMargin = a.dp(8);
                card.addView(badge, bLp);
            }

            View border = new View(a);
            border.setTag("wp_border");
            card.addView(border, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, a.dp(thumbHDp)));

            card.setOnClickListener(v -> {
                wpFocusIndex = idx;
                updateWallpaperFocus();
                selectWallpaperItem(item);
            });

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, a.dp(thumbHDp), 1f);
            if (i % wpCols != wpCols - 1) clp.rightMargin = a.dp(gapDp);
            row.addView(card, clp);
            wpCardViews.add(card);
        }

        int rem = wpItems.size() % wpCols;
        if (row != null && rem != 0) {
            for (int k = rem; k < wpCols; k++) {
                LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, a.dp(1), 1f);
                if (k != wpCols - 1) spLp.rightMargin = a.dp(gapDp);
                row.addView(new View(a), spLp);
            }
        }
        updateWallpaperFocus();
    }

    void loadWallpaperThumbAsync(final String url, final ImageView iv) {
        if (url == null || url.isEmpty()) return;
        Bitmap cached = wpThumbCache.get(url);
        if (cached != null) {
            iv.setImageBitmap(cached);
            return;
        }
        iv.setTag(url);
        a.pool.execute(() -> {
            byte[] data = LiveWallpaperFeed.fetchBytes(url, 800_000);
            if (data == null || data.length == 0) return;
            Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (bmp != null) {
                wpThumbCache.put(url, bmp);
                a.ui.post(() -> {
                    if ((wpOpen || a.artPicker.artOpen) && url.equals(iv.getTag())) {
                        iv.setImageBitmap(bmp);
                    }
                });
            }
        });
    }

    void updateWallpaperFocus() {
        if (wpCardViews.isEmpty()) return;
        wpFocusIndex = Math.max(0, Math.min(wpFocusIndex, wpCardViews.size() - 1));
        for (int i = 0; i < wpCardViews.size(); i++) {
            FrameLayout c = wpCardViews.get(i);
            View border = c.findViewWithTag("wp_border");
            boolean sel = (i == wpFocusIndex);
            c.setAlpha(sel ? 1.0f : 0.78f);
            c.setElevation(sel ? a.dp(10) : a.dp(1));
            if (border != null) {
                border.setBackground(sel
                    ? a.roundBg(Color.TRANSPARENT, 8, LauncherUiHelpers.COL_TEXT, a.isCompact ? 2 : 3)
                    : a.roundBg(Color.TRANSPARENT, 8, Color.parseColor("#FF2A3544"), 1));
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

    void stepWallpaperFocus(int delta) {
        long now = SystemClock.uptimeMillis();
        if (now - a.lastMenuNavMs < 110) return;
        a.lastMenuNavMs = now;
        int n = wpCardViews.size();
        if (n == 0) return;
        int next = Math.max(0, Math.min(n - 1, wpFocusIndex + delta));
        if (next != wpFocusIndex) {
            wpFocusIndex = next;
            a.playSfx(a.sfxMenuTickId, 0.44f, delta > 0 ? 0.98f : 1.03f);
            updateWallpaperFocus();
        }
    }

    void switchWallpaperCategory(int delta) {
        long now = SystemClock.uptimeMillis();
        if (now - a.lastTabMs < 180) return;
        a.lastTabMs = now;
        int count = LiveWallpaperFeed.CATEGORIES.length;
        wpCatIndex = (wpCatIndex + delta + count) % count;
        wpFocusIndex = 0;
        a.playSfx(a.sfxTabId, 0.48f, 1.0f);
        updateWallpaperCatChips();
        fetchWallpaperCategory(wpCatIndex);
    }

    void selectWallpaperItem(final LiveWallpaperFeed.WallpaperItem item) {
        if (item == null || wpDownloading) return;
        if (item.isBuiltIn) {
            if (a.videoBackdrop != null) a.videoBackdrop.releasePlayer();
            LiveWallpaperFeed.clearCachedWallpaper(a);
            DeXAutoService.setWallpaperType(a, "shader");
            DeXAutoService.setWallpaperId(a, "");
            DeXAutoService.setWallpaperTitle(a, "PS3 XMB Wave Noir");
            if (DeXAutoService.getBackdropMode(a) == 2) {
                DeXAutoService.setBackdropMode(a, 0);
            }
            Toast.makeText(a, "Switched to PS3 XMB Wave Noir — restarting...", Toast.LENGTH_SHORT).show();
            closeWallpaperPicker(false);
            a.restartLauncher(true);
            return;
        }

        if (a.videoBackdrop != null) a.videoBackdrop.releasePlayer();
        wpDownloading = true;
        final AtomicBoolean cancel = new AtomicBoolean(false);
        wpCancelFlag = cancel;
        wpProgressWrap.setVisibility(View.VISIBLE);
        wpProgressFill.setScaleX(0.02f);
        wpProgressText.setText("Downloading " + item.title + "...");

        a.pool.execute(() -> {
            try {
                final File saved = LiveWallpaperFeed.downloadAndCacheSingle(
                    a, item, cancel,
                    (done, total) -> a.ui.post(() -> {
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
                a.ui.post(() -> {
                    wpDownloading = false;
                    if (cancel.get()) return;
                    DeXAutoService.setWallpaperType(a, "video");
                    DeXAutoService.setWallpaperId(a, item.id);
                    DeXAutoService.setWallpaperTitle(a, item.title);
                    if (DeXAutoService.getBackdropMode(a) == 2) {
                        DeXAutoService.setBackdropMode(a, 0);
                    }
                    Toast.makeText(a,
                        String.format(Locale.US, "Cached %s (%.1f MB) — restarting...",
                            item.title, saved.length() / (1024f * 1024f)),
                        Toast.LENGTH_SHORT).show();
                    closeWallpaperPicker(false);
                    a.restartLauncher(true);
                });
            } catch (InterruptedException ignored) {
                a.ui.post(() -> {
                    wpDownloading = false;
                    if (wpProgressWrap != null) wpProgressWrap.setVisibility(View.GONE);
                });
            } catch (final Throwable t) {
                a.ui.post(() -> {
                    wpDownloading = false;
                    if (wpProgressWrap != null) wpProgressWrap.setVisibility(View.GONE);
                    Toast.makeText(a, "Wallpaper download failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

}
