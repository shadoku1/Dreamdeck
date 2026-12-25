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

class ArtPickerController {
    final MainActivity a;

    ArtPickerController(MainActivity a) {
        this.a = a;
    }

    FrameLayout artOverlay;
    boolean artOpen = false;
    AppEntry artEntry = null;
    String artSlot = "grid_portrait";
    int artSlotIdx = 0;
    int artFetchGen = 0;
    String pendingArtPkg = null;
    String pendingArtSlot = null;
    String artCustomQuery = null;
    TextView artTitleTv;
    TextView artStatusTv;
    ScrollView artScroll;
    LinearLayout artGridCol;
    TextView[] artSlotChips;
    final List<ArtworkScraper.ArtCandidate> artCandidates = new ArrayList<>();

    FrameLayout buildArtPickerOverlay() {
        FrameLayout overlay = new FrameLayout(a);
        overlay.setBackgroundColor(Color.parseColor("#EE06090F"));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setDefaultFocusHighlightEnabled(false);

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = a.dp(a.isCompact ? 16 : 32);
        col.setPadding(p, a.dp(a.isCompact ? 14 : 24), p, a.dp(a.isCompact ? 12 : 20));
        overlay.addView(col, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout hdr = new LinearLayout(a);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(hdr, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        artTitleTv = new TextView(a);
        artTitleTv.setText("CHOOSE ARTWORK");
        artTitleTv.setTextColor(LauncherUiHelpers.COL_TEXT);
        artTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        artTitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 15 : 20);
        artTitleTv.setLetterSpacing(0.10f);
        hdr.addView(artTitleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView queryBtn = a.gameDetails.makeDetailActionBtn("EDIT QUERY", Color.parseColor("#FF243244"), v -> {
            if (artEntry == null) return;
            final EditText input = a.dialogs.makeDialogInput("Custom search title",
                artCustomQuery != null ? artCustomQuery : artEntry.title);
            new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Custom Artwork Search")
                .setMessage("Search SteamGridDB, ScreenScraper & Steam with a custom title.")
                .setView(a.dialogs.wrapDialogInput(input))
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
        qblp.rightMargin = a.dp(8);
        hdr.addView(queryBtn, qblp);

        TextView localBtn = a.gameDetails.makeDetailActionBtn("IMPORT IMAGE", Color.parseColor("#FF243244"), v -> {
            if (artEntry == null) return;
            pendingArtPkg = artEntry.pkg;
            pendingArtSlot = artSlot;
            try {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                a.startActivityForResult(intent, a.REQ_IMPORT_ART);
            } catch (Throwable t) {
                Toast.makeText(a, "Image picker unavailable", Toast.LENGTH_SHORT).show();
            }
        });
        hdr.addView(localBtn);

        TextView closeBtn = a.gameDetails.makeDetailActionBtn("BACK", Color.parseColor("#FF1C2532"), v -> closeArtPicker());
        LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cblp.leftMargin = a.dp(10);
        hdr.addView(closeBtn, cblp);

        // Slot tabs
        LinearLayout tabs = new LinearLayout(a);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = a.dp(12);
        col.addView(tabs, tlp);

        String[] tabNames = { "PORTRAIT GRID", "HERO BACKDROP", "CLEAR LOGO" };
        artSlotChips = new TextView[tabNames.length];
        for (int i = 0; i < tabNames.length; i++) {
            final int idx = i;
            TextView chip = a.gameDetails.makeDetailActionBtn(tabNames[i], Color.parseColor("#FF1C2532"), v -> loadArtSlot(idx));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) clp.leftMargin = a.dp(8);
            tabs.addView(chip, clp);
            artSlotChips[i] = chip;
        }

        artStatusTv = new TextView(a);
        artStatusTv.setTextColor(LauncherUiHelpers.COL_MUTED);
        artStatusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 11 : 12.5f);
        artStatusTv.setPadding(0, a.dp(10), 0, a.dp(8));
        col.addView(artStatusTv);

        artScroll = new ScrollView(a);
        artScroll.setVerticalScrollBarEnabled(false);
        col.addView(artScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        artGridCol = new LinearLayout(a);
        artGridCol.setOrientation(LinearLayout.VERTICAL);
        artScroll.addView(artGridCol, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return overlay;
    }

    void openArtPicker(AppEntry entry, int slotIdx) {
        if (entry == null || artOverlay == null) return;
        a.stopPreviewVideo();
        artEntry = entry;
        artCustomQuery = null;
        artOpen = true;
        artTitleTv.setText("ARTWORK — " + entry.title.toUpperCase(Locale.US));
        a.playSfx(a.sfxMenuOpenId, 0.48f, 1.0f);
        artOverlay.setAlpha(0f);
        artOverlay.setVisibility(View.VISIBLE);
        a.syncOverlayBackdropBlur();
        artOverlay.animate().alpha(1f).setDuration(180L).start();
        loadArtSlot(slotIdx);
    }

    void closeArtPicker() {
        if (!artOpen) return;
        artOpen = false;
        artFetchGen++;
        a.syncOverlayBackdropBlur();
        a.playSfx(a.sfxMenuBackId, 0.45f, 1.0f);
        if (artOverlay != null) artOverlay.setVisibility(View.GONE);
    }

    void loadArtSlot(int slotIdx) {
        if (artEntry == null) return;
        artSlotIdx = Math.max(0, Math.min(2, slotIdx));
        artSlot = (artSlotIdx == 0) ? "grid_portrait" : (artSlotIdx == 1 ? "hero" : "logo");
        for (int i = 0; i < artSlotChips.length; i++) {
            artSlotChips[i].setBackground(a.roundBg(
                i == artSlotIdx ? LauncherUiHelpers.COL_STEAM_BLUE : Color.parseColor("#FF1C2532"),
                6, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        }
        artGridCol.removeAllViews();
        artCandidates.clear();
        artStatusTv.setText("Searching artwork sources...");
        final int gen = ++artFetchGen;
        int ssId = RomScanner.guessScreenScraperSystemId(artEntry.tag, artEntry.romPath);
        String searchTerm = (artCustomQuery != null && !artCustomQuery.isEmpty()) ? artCustomQuery : artEntry.title;
        ArtworkScraper.fetchCandidatesAsync(a, artEntry.pkg, searchTerm, ssId, artSlot, results -> {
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

    void renderArtCandidates() {
        artGridCol.removeAllViews();
        int cols = a.isPortrait ? 2 : 3;
        int thumbH = a.dp(artSlotIdx == 0 ? (a.isCompact ? 170 : 230) : (a.isCompact ? 105 : 145));
        int gap = a.dp(10);
        LinearLayout row = null;
        for (int i = 0; i < artCandidates.size(); i++) {
            if (i % cols == 0) {
                row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = gap;
                artGridCol.addView(row, rlp);
            }
            final ArtworkScraper.ArtCandidate c = artCandidates.get(i);
            FrameLayout card = new FrameLayout(a);
            card.setBackground(a.roundBg(Color.parseColor("#FF161F2C"), 8, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
            card.setClipToOutline(true);
            card.setFocusable(false);
            card.setDefaultFocusHighlightEnabled(false);

            ImageView iv = new ImageView(a);
            iv.setScaleType(artSlotIdx == 2 ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
            if (artSlotIdx == 2) iv.setPadding(a.dp(10), a.dp(10), a.dp(10), a.dp(26));
            card.addView(iv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, thumbH));
            a.wpPicker.loadWallpaperThumbAsync(c.thumbUrl, iv);

            TextView lbl = new TextView(a);
            lbl.setText(c.label);
            lbl.setTextColor(LauncherUiHelpers.COL_TEXT);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
            lbl.setSingleLine(true);
            lbl.setEllipsize(TextUtils.TruncateAt.END);
            lbl.setPadding(a.dp(8), a.dp(4), a.dp(8), a.dp(4));
            lbl.setBackgroundColor(Color.parseColor("#BB06090F"));
            FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.gravity = Gravity.BOTTOM;
            card.addView(lbl, llp);

            card.setOnClickListener(v -> {
                if (artEntry == null) return;
                Toast.makeText(a, "Downloading selected artwork...", Toast.LENGTH_SHORT).show();
                final String targetPkg = artEntry.pkg;
                final String targetSlot = artSlot;
                ArtworkScraper.downloadCandidateAsync(a, targetPkg, targetSlot, c.url, (ok, refreshed) -> {
                    if (ok) {
                        a.coverCache.evictAll();
                        a.bgCache.evictAll();
                        a.updateMediaForPkg(targetPkg, refreshed);
                        a.lastBgKey = null;
                        AppEntry cur = a.getSelectedEntry();
                        if (cur != null) a.updateHeroBackground(cur, 0, true);
                        Toast.makeText(a, "Artwork updated!", Toast.LENGTH_SHORT).show();
                        closeArtPicker();
                    } else {
                        Toast.makeText(a, "Download failed", Toast.LENGTH_SHORT).show();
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
                LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0, a.dp(1), 1f);
                if (k != cols - 1) sp.rightMargin = gap;
                row.addView(new View(a), sp);
            }
        }
    }

}
