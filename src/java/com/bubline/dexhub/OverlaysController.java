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

class OverlaysController {
    final MainActivity a;

    OverlaysController(MainActivity a) {
        this.a = a;
    }

    LinearLayout searchCard;
    LinearLayout statsCard;
    FrameLayout mediaOverlay;
    boolean mediaOpen = false;
    ImageView mediaIv;
    VideoView mediaVideo;
    TextView mediaTitleTv;
    TextView mediaCounterTv;
    final List<String> mediaItems = new ArrayList<>();
    final List<Boolean> mediaIsVideo = new ArrayList<>();
    int mediaIndex = 0;
    FrameLayout searchOverlay;
    boolean searchOpen = false;
    EditText searchInputEt;
    LinearLayout searchAlphaRow;
    ScrollView searchScroll;
    LinearLayout searchResultsCol;
    String searchLetterFilter = "";
    final List<AppEntry> searchResults = new ArrayList<>();
    final List<LinearLayout> searchResultRows = new ArrayList<>();
    int searchFocusIdx = 0;
    FrameLayout statsOverlay;
    boolean statsOpen = false;
    LinearLayout statsBodyCol;

    FrameLayout buildMediaViewerOverlay() {
        FrameLayout overlay = new FrameLayout(a);
        overlay.setBackgroundColor(Color.parseColor("#F505080E"));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setDefaultFocusHighlightEnabled(false);

        mediaIv = new ImageView(a);
        mediaIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mediaIv.setVisibility(View.GONE);
        overlay.addView(mediaIv, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mediaVideo = new VideoView(a);
        mediaVideo.setVisibility(View.GONE);
        FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        vlp.gravity = Gravity.CENTER;
        overlay.addView(mediaVideo, vlp);

        LinearLayout hdr = new LinearLayout(a);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setPadding(a.dp(a.isCompact ? 14 : 28), a.dp(a.isCompact ? 12 : 20), a.dp(a.isCompact ? 14 : 28), a.dp(12));
        hdr.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { Color.parseColor("#CC05080E"), Color.TRANSPARENT }));

        mediaTitleTv = new TextView(a);
        mediaTitleTv.setTextColor(LauncherUiHelpers.COL_TEXT);
        mediaTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        mediaTitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 14 : 18);
        mediaTitleTv.setSingleLine(true);
        mediaTitleTv.setEllipsize(TextUtils.TruncateAt.END);
        hdr.addView(mediaTitleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        mediaCounterTv = new TextView(a);
        mediaCounterTv.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
        mediaCounterTv.setTypeface(Typeface.DEFAULT_BOLD);
        mediaCounterTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 11 : 13);
        mediaCounterTv.setPadding(0, 0, a.dp(12), 0);
        hdr.addView(mediaCounterTv);

        TextView prevBtn = a.gameDetails.makeDetailActionBtn("< PREV", Color.parseColor("#FF243244"), v -> stepMediaViewer(-1));
        hdr.addView(prevBtn);

        TextView nextBtn = a.gameDetails.makeDetailActionBtn("NEXT >", Color.parseColor("#FF243244"), v -> stepMediaViewer(1));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.leftMargin = a.dp(8);
        hdr.addView(nextBtn, nlp);

        TextView closeBtn = a.gameDetails.makeDetailActionBtn("CLOSE", Color.parseColor("#FF1C2532"), v -> closeMediaViewer());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = a.dp(8);
        hdr.addView(closeBtn, clp);

        overlay.addView(hdr, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        return overlay;
    }

    void openMediaViewer(int index, String title) {
        if (mediaOverlay == null || mediaItems.isEmpty()) return;
        a.stopPreviewVideo();
        mediaOpen = true;
        mediaIndex = Math.max(0, Math.min(index, mediaItems.size() - 1));
        mediaTitleTv.setText(title != null ? title : "Media");
        a.playSfx(a.sfxMenuOpenId, 0.46f, 1.0f);
        mediaOverlay.setVisibility(View.VISIBLE);
        a.syncOverlayBackdropBlur();
        showCurrentMediaItem();
    }

    void showCurrentMediaItem() {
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
                    Toast.makeText(a, "Could not play trailer", Toast.LENGTH_SHORT).show();
                    return true;
                });
            } catch (Throwable ignored) {}
        } else {
            try { mediaVideo.stopPlayback(); } catch (Throwable ignored) {}
            mediaVideo.setVisibility(View.GONE);
            mediaIv.setVisibility(View.VISIBLE);
            mediaIv.setImageBitmap(LauncherUiHelpers.decodeSampled(path, 1920, 1080, false));
        }
    }

    void stepMediaViewer(int dir) {
        if (mediaItems.size() <= 1) return;
        mediaIndex = (mediaIndex + dir + mediaItems.size()) % mediaItems.size();
        a.playSfx(a.sfxMenuTickId, 0.44f, dir > 0 ? 1.04f : 0.96f);
        showCurrentMediaItem();
    }

    void closeMediaViewer() {
        if (!mediaOpen) return;
        mediaOpen = false;
        try { if (mediaVideo != null) mediaVideo.stopPlayback(); } catch (Throwable ignored) {}
        if (mediaOverlay != null) mediaOverlay.setVisibility(View.GONE);
        a.syncOverlayBackdropBlur();
        a.playSfx(a.sfxMenuBackId, 0.44f, 1.0f);
    }

    FrameLayout buildSearchOverlay() {
        FrameLayout overlay = new FrameLayout(a);
        overlay.setBackgroundColor(Color.parseColor("#B006090F"));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setDefaultFocusHighlightEnabled(false);

        LinearLayout col = new LinearLayout(a);
        searchCard = col;
        col.setOrientation(LinearLayout.VERTICAL);
        int p = a.dp(a.isCompact ? 14 : 28);
        col.setPadding(p, a.dp(a.isCompact ? 12 : 22), p, a.dp(a.isCompact ? 12 : 18));
        overlay.addView(col, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout top = new LinearLayout(a);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(top, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        searchInputEt = a.dialogs.makeDialogInput("Search games, apps, platforms, collections...", "");
        searchInputEt.setSingleLine(true);
        searchInputEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (searchOpen) refreshSearchResults();
            }
        });
        top.addView(searchInputEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView closeBtn = a.gameDetails.makeDetailActionBtn("CLOSE", Color.parseColor("#FF1C2532"), v -> closeSearchOverlay());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = a.dp(10);
        top.addView(closeBtn, clp);

        HorizontalScrollView alphaScroll = new HorizontalScrollView(a);
        alphaScroll.setHorizontalScrollBarEnabled(false);
        alphaScroll.setFocusable(false);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = a.dp(10);
        alp.bottomMargin = a.dp(8);
        col.addView(alphaScroll, alp);

        searchAlphaRow = new LinearLayout(a);
        searchAlphaRow.setOrientation(LinearLayout.HORIZONTAL);
        alphaScroll.addView(searchAlphaRow);

        String[] letters = new String[27];
        letters[0] = "ALL";
        for (int i = 0; i < 26; i++) letters[i + 1] = String.valueOf((char) ('A' + i));
        for (final String l : letters) {
            TextView chip = a.makeShelfChip(l);
            chip.setTag(l);
            chip.setOnClickListener(v -> {
                searchLetterFilter = "ALL".equals(l) ? "" : l;
                updateAlphaChipVisuals();
                refreshSearchResults();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = a.dp(6);
            searchAlphaRow.addView(chip, lp);
        }

        searchScroll = new ScrollView(a);
        searchScroll.setVerticalScrollBarEnabled(false);
        col.addView(searchScroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        searchResultsCol = new LinearLayout(a);
        searchResultsCol.setOrientation(LinearLayout.VERTICAL);
        searchScroll.addView(searchResultsCol);

        TextView hint = new TextView(a);
        hint.setText("Tap or press A to launch  " + LauncherUiHelpers.BULLET + "  X for Game Menu  " + LauncherUiHelpers.BULLET + "  B to close");
        hint.setTextColor(LauncherUiHelpers.COL_MUTED);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 11);
        hint.setPadding(0, a.dp(8), 0, 0);
        col.addView(hint);

        return overlay;
    }

    void updateAlphaChipVisuals() {
        if (searchAlphaRow == null) return;
        for (int i = 0; i < searchAlphaRow.getChildCount(); i++) {
            View v = searchAlphaRow.getChildAt(i);
            if (!(v instanceof TextView)) continue;
            TextView tv = (TextView) v;
            String tag = String.valueOf(tv.getTag());
            boolean active = ("ALL".equals(tag) && searchLetterFilter.isEmpty()) || tag.equals(searchLetterFilter);
            tv.setTextColor(active ? LauncherUiHelpers.COL_BG_DARK : LauncherUiHelpers.COL_STEAM_ICE);
            tv.setBackground(a.roundBg(active ? LauncherUiHelpers.COL_TEXT : Color.parseColor("#B8141E2B"), 4, active ? LauncherUiHelpers.COL_TEXT : LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        }
    }

    void openSearchOverlay() {
        if (searchOverlay == null) return;
        a.stopPreviewVideo();
        searchOpen = true;
        searchLetterFilter = "";
        searchFocusIdx = 0;
        if (searchInputEt != null) searchInputEt.setText("");
        updateAlphaChipVisuals();
        refreshSearchResults();
        a.playSfx(a.sfxMenuOpenId, 0.46f, 1.0f);
        a.syncOverlayBackdropBlur();
        searchOverlay.animate().cancel();
        searchOverlay.setAlpha(0f);
        searchOverlay.setVisibility(View.VISIBLE);
        searchOverlay.animate().alpha(1f).setDuration(180L).start();
        if (searchCard != null) {
            searchCard.animate().cancel();
            searchCard.setTranslationY(a.dp(14));
            searchCard.animate().translationY(0f).setDuration(180L)
                .setInterpolator(new DecelerateInterpolator(2.2f)).start();
        }
    }

    void closeSearchOverlay() {
        if (!searchOpen) return;
        searchOpen = false;
        a.syncOverlayBackdropBlur();
        if (searchOverlay != null) {
            searchOverlay.animate().cancel();
            searchOverlay.animate().alpha(0f).setDuration(130L)
                .withEndAction(() -> {
                    if (!searchOpen && searchOverlay != null) searchOverlay.setVisibility(View.GONE);
                }).start();
        }
        try {
            android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && searchInputEt != null) imm.hideSoftInputFromWindow(searchInputEt.getWindowToken(), 0);
        } catch (Throwable ignored) {}
        a.playSfx(a.sfxMenuBackId, 0.44f, 1.0f);
    }

    void refreshSearchResults() {
        if (searchResultsCol == null) return;
        searchResults.clear();
        searchResultRows.clear();
        searchResultsCol.removeAllViews();

        String q = (searchInputEt != null) ? searchInputEt.getText().toString().trim().toLowerCase(Locale.US) : "";
        Set<String> hidden = DeXAutoService.getHiddenApps(a);
        Set<String> seen = new HashSet<>();

        List<AppEntry> poolList = new ArrayList<>(a.rawGames);
        if (!GuestModeManager.isActive(a)) poolList.addAll(a.rawAllApps);

        for (AppEntry e : poolList) {
            if (hidden.contains(e.pkg) || !seen.add(e.pkg)) continue;
            if (!GuestModeManager.isAllowed(a, e.pkg, e.isGame)) continue;
            if (!searchLetterFilter.isEmpty()) {
                if (e.title == null || !e.title.toUpperCase(Locale.US).startsWith(searchLetterFilter)) continue;
            }
            if (!q.isEmpty()) {
                String hay = (e.title + " " + e.tag).toLowerCase(Locale.US);
                boolean hit = hay.contains(q);
                if (!hit) {
                    for (String col : CollectionManager.getCollectionsForPkg(a, e.pkg)) {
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
            TextView empty = new TextView(a);
            empty.setText("No matching games or apps.");
            empty.setTextColor(LauncherUiHelpers.COL_MUTED);
            empty.setPadding(a.dp(8), a.dp(20), a.dp(8), a.dp(20));
            searchResultsCol.addView(empty);
            return;
        }

        for (int i = 0; i < searchResults.size(); i++) {
            final int idx = i;
            final AppEntry e = searchResults.get(i);
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(a.dp(12), a.dp(a.isCompact ? 9 : 11), a.dp(12), a.dp(a.isCompact ? 9 : 11));
            row.setFocusable(false);
            row.setDefaultFocusHighlightEnabled(false);
            row.setOnClickListener(v -> {
                closeSearchOverlay();
                a.launchEntry(e, e.isGame);
            });
            row.setOnLongClickListener(v -> {
                closeSearchOverlay();
                a.gameDetails.openGameDetails(e);
                return true;
            });

            TextView titleTv = new TextView(a);
            titleTv.setText(e.title);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 12 : 14);
            titleTv.setSingleLine(true);
            titleTv.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(titleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tagTv = new TextView(a);
            tagTv.setText(e.tag);
            tagTv.setTypeface(Typeface.DEFAULT_BOLD);
            tagTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 9.5f : 11);
            tagTv.setTextColor(e.tagColor);
            row.addView(tagTv);

            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = a.dp(6);
            searchResultsCol.addView(row, rlp);
            searchResultRows.add(row);
        }
        updateSearchFocusVisuals();
    }

    void updateSearchFocusVisuals() {
        for (int i = 0; i < searchResultRows.size(); i++) {
            boolean sel = (i == searchFocusIdx);
            LinearLayout row = searchResultRows.get(i);
            row.setBackground(sel
                ? a.roundBg(LauncherUiHelpers.COL_TEXT, 6, 0, 0)
                : a.roundBg(Color.parseColor("#FF1C2532"), 6, Color.parseColor("#FF2A3544"), 1));
            if (row.getChildCount() > 0 && row.getChildAt(0) instanceof TextView) {
                ((TextView) row.getChildAt(0)).setTextColor(sel ? LauncherUiHelpers.COL_BG_DARK : Color.parseColor("#DCE3EC"));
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

    FrameLayout buildStatsOverlay() {
        FrameLayout overlay = new FrameLayout(a);
        overlay.setBackgroundColor(Color.parseColor("#B006090F"));
        overlay.setClickable(true);
        overlay.setFocusable(false);
        overlay.setDefaultFocusHighlightEnabled(false);

        LinearLayout col = new LinearLayout(a);
        statsCard = col;
        col.setOrientation(LinearLayout.VERTICAL);
        int p = a.dp(a.isCompact ? 14 : 30);
        col.setPadding(p, a.dp(a.isCompact ? 12 : 24), p, a.dp(a.isCompact ? 12 : 20));
        overlay.addView(col, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout hdr = new LinearLayout(a);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(a);
        t.setText("LIBRARY STATS & RECAP");
        t.setTextColor(LauncherUiHelpers.COL_TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 15 : 22);
        t.setLetterSpacing(0.10f);
        hdr.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(a.gameDetails.makeDetailActionBtn("CLOSE", Color.parseColor("#FF1C2532"), v -> closeStatsOverlay()));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.bottomMargin = a.dp(12);
        col.addView(hdr, hlp);

        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        statsBodyCol = new LinearLayout(a);
        statsBodyCol.setOrientation(LinearLayout.VERTICAL);
        sv.addView(statsBodyCol);
        col.addView(sv, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return overlay;
    }

    void openStatsOverlay() {
        if (statsOverlay == null || statsBodyCol == null) return;
        a.stopPreviewVideo();
        statsOpen = true;
        List<StatsDashboardHelper.Item> items = new ArrayList<>();
        Set<String> hidden = DeXAutoService.getHiddenApps(a);
        for (AppEntry e : a.rawGames) {
            if (!hidden.contains(e.pkg)) items.add(new StatsDashboardHelper.Item(e.pkg, e.title, e.tag));
        }
        StatsDashboardHelper.Summary s = StatsDashboardHelper.compute(a, items);
        StatsDashboardHelper.populateView(a, statsBodyCol, s, a.currentAccentColor, a.isCompact);
        a.playSfx(a.sfxMenuOpenId, 0.46f, 1.0f);
        a.syncOverlayBackdropBlur();
        statsOverlay.animate().cancel();
        statsOverlay.setAlpha(0f);
        statsOverlay.setVisibility(View.VISIBLE);
        statsOverlay.animate().alpha(1f).setDuration(180L).start();
        if (statsCard != null) {
            statsCard.animate().cancel();
            statsCard.setTranslationY(a.dp(14));
            statsCard.animate().translationY(0f).setDuration(180L)
                .setInterpolator(new DecelerateInterpolator(2.2f)).start();
        }
    }

    void closeStatsOverlay() {
        if (!statsOpen) return;
        statsOpen = false;
        a.syncOverlayBackdropBlur();
        if (statsOverlay != null) {
            statsOverlay.animate().cancel();
            statsOverlay.animate().alpha(0f).setDuration(130L)
                .withEndAction(() -> {
                    if (!statsOpen && statsOverlay != null) statsOverlay.setVisibility(View.GONE);
                }).start();
        }
        a.playSfx(a.sfxMenuBackId, 0.44f, 1.0f);
    }

}
