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

/**
 * Home carousel, hero stage, backdrop, Ken Burns, clear logos, dynamic accent, dots, bitmap memory lifecycle, and hover preview video.
 */
class HomeCarouselController {
    final MainActivity a;

    HomeCarouselController(MainActivity activity) {
        this.a = activity;
    }

    void releaseBitmapsForBackground() {
        a.needsReloadOnStart = true;
        a.lastBgKey = null;
        if (a.bgViewA != null) a.bgViewA.setImageDrawable(null);
        if (a.bgViewB != null) a.bgViewB.setImageDrawable(null);
        for (FrameLayout card : a.cardViews) {
            ImageView coverIv = card.findViewWithTag("cover");
            ImageView logoIv = card.findViewWithTag("logo");
            if (coverIv != null) coverIv.setImageDrawable(null);
            if (logoIv != null) logoIv.setImageDrawable(null);
        }
        if (a.coverCache != null) a.coverCache.evictAll();
        if (a.bgCache != null) a.bgCache.evictAll();
    }

    void reloadVisibleBitmaps() {
        List<AppEntry> list = a.activeList();
        for (int i = 0; i < Math.min(list.size(), a.cardViews.size()); i++) {
            FrameLayout card = a.cardViews.get(i);
            ImageView coverIv = card.findViewWithTag("cover");
            ImageView logoIv = card.findViewWithTag("logo");
            View shadeV = card.findViewWithTag("shade");
            ImageView iconIv = card.findViewWithTag("icon");
            View fallbackBox = card.findViewWithTag("fallback");
            boolean isWide = (a.activeTab == MainActivity.TAB_GAMES && i == 0);
            if (coverIv != null && logoIv != null && shadeV != null && iconIv != null && fallbackBox != null) {
                a.loadCardArtAsync(list.get(i), isWide, coverIv, logoIv, shadeV, iconIv, fallbackBox);
            }
        }
        if (!list.isEmpty() && a.selectedIndex >= 0 && a.selectedIndex < list.size()) {
            a.updateHeroBackground(list.get(a.selectedIndex), 0, true);
        }
    }

    void startKenBurnsIfActive() {
        int mode = DeXAutoService.getBackdropMode(a);
        boolean shouldDrift = (mode != 0) && a.bgStage != null && a.bgStage.getVisibility() == View.VISIBLE;
        if (!shouldDrift) {
            a.stopKenBurns();
            return;
        }
        if (a.kenBurnsAnim != null && a.kenBurnsAnim.isRunning()) return;
        a.bgStage.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        a.kenBurnsAnim = ValueAnimator.ofFloat(0f, 1f);
        a.kenBurnsAnim.setDuration(24_000L);
        a.kenBurnsAnim.setRepeatCount(ValueAnimator.INFINITE);
        a.kenBurnsAnim.setRepeatMode(ValueAnimator.REVERSE);
        a.kenBurnsAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        final float maxShift = a.dp(8);
        a.kenBurnsAnim.addUpdateListener(anim -> {
            float t = (Float) anim.getAnimatedValue();
            float sc = 1.02f + 0.04f * t;
            float tx = (t - 0.5f) * maxShift * 2f;
            float ty = (0.5f - t) * maxShift;
            if (a.bgStage != null) {
                a.bgStage.setScaleX(sc);
                a.bgStage.setScaleY(sc);
                a.bgStage.setTranslationX(tx);
                a.bgStage.setTranslationY(ty);
            }
        });
        a.kenBurnsAnim.start();
    }

    void stopKenBurns() {
        if (a.kenBurnsAnim != null) {
            a.kenBurnsAnim.cancel();
            a.kenBurnsAnim = null;
        }
        if (a.bgStage != null) {
            a.bgStage.setLayerType(View.LAYER_TYPE_NONE, null);
            a.bgStage.setScaleX(1f);
            a.bgStage.setScaleY(1f);
            a.bgStage.setTranslationX(0f);
            a.bgStage.setTranslationY(0f);
        }
        if (a.bgViewA != null) {
            a.bgViewA.setScaleX(1f);
            a.bgViewA.setScaleY(1f);
            a.bgViewA.setTranslationX(0f);
            a.bgViewA.setTranslationY(0f);
        }
        if (a.bgViewB != null) {
            a.bgViewB.setScaleX(1f);
            a.bgViewB.setScaleY(1f);
            a.bgViewB.setTranslationX(0f);
            a.bgViewB.setTranslationY(0f);
        }
    }

    void applyBackdropMode() {
        if (a.liveBackdrop == null || a.bgViewA == null || a.bgViewB == null) return;
        int mode = DeXAutoService.getBackdropMode(a);
        boolean useVideo = "video".equals(DeXAutoService.getWallpaperType(a))
            && LiveWallpaperFeed.hasCachedWallpaper(a);
        String videoPath = useVideo ? LiveWallpaperFeed.getActiveWallpaperFile(a).getAbsolutePath() : null;

        if (mode == 0) {
            if (a.bgStage != null) a.bgStage.setVisibility(View.GONE);
            a.bgViewA.setVisibility(View.GONE);
            a.bgViewB.setVisibility(View.GONE);
            if (a.ambientGlowOrb != null) a.ambientGlowOrb.setVisibility(View.GONE);
            if (useVideo && a.videoBackdrop != null) {
                a.liveBackdrop.setRunning(false);
                a.liveBackdrop.setVisibility(View.GONE);
                a.videoBackdrop.setVisibility(View.VISIBLE);
                a.videoBackdrop.setAlpha(1.0f);
                a.videoBackdrop.setVideoPath(videoPath);
                a.videoBackdrop.setPlaying(true);
                if (a.scrimV != null) a.scrimV.setAlpha(0.55f);
                if (a.scrimL != null) a.scrimL.setAlpha(0.28f);
            } else {
                if (a.videoBackdrop != null) {
                    a.videoBackdrop.setPlaying(false);
                    a.videoBackdrop.setVisibility(View.GONE);
                }
                if (a.scrimV != null) a.scrimV.setAlpha(0.32f);
                if (a.scrimL != null) a.scrimL.setAlpha(0.0f);
                a.liveBackdrop.setVisibility(View.VISIBLE);
                a.liveBackdrop.setOpaqueBase(true);
                a.liveBackdrop.setAlpha(1.0f);
                a.liveBackdrop.setRunning(true);
            }
        } else if (mode == 1) {
            if (a.bgStage != null) a.bgStage.setVisibility(View.VISIBLE);
            a.bgViewA.setVisibility(View.VISIBLE);
            a.bgViewB.setVisibility(View.VISIBLE);
            if (a.ambientGlowOrb != null) a.ambientGlowOrb.setVisibility(View.GONE);
            if (a.scrimV != null) a.scrimV.setAlpha(1.0f);
            if (a.scrimL != null) a.scrimL.setAlpha(1.0f);
            if (useVideo && a.videoBackdrop != null) {
                a.liveBackdrop.setRunning(false);
                a.liveBackdrop.setVisibility(View.GONE);
                a.videoBackdrop.setVisibility(View.VISIBLE);
                a.videoBackdrop.setAlpha(0.62f);
                a.videoBackdrop.setVideoPath(videoPath);
                a.videoBackdrop.setPlaying(true);
            } else {
                if (a.videoBackdrop != null) {
                    a.videoBackdrop.setPlaying(false);
                    a.videoBackdrop.setVisibility(View.GONE);
                }
                a.liveBackdrop.setVisibility(View.VISIBLE);
                a.liveBackdrop.setOpaqueBase(false);
                a.liveBackdrop.setAlpha(0.76f);
                a.liveBackdrop.setRunning(true);
            }
            AppEntry cur = a.getSelectedEntry();
            if (cur != null) {
                a.lastBgKey = null;
                a.updateHeroBackground(cur, 0, true);
            }
        } else {
            if (a.bgStage != null) a.bgStage.setVisibility(View.VISIBLE);
            a.bgViewA.setVisibility(View.VISIBLE);
            a.bgViewB.setVisibility(View.VISIBLE);
            if (a.ambientGlowOrb != null) a.ambientGlowOrb.setVisibility(View.VISIBLE);
            if (a.scrimV != null) a.scrimV.setAlpha(1.0f);
            if (a.scrimL != null) a.scrimL.setAlpha(1.0f);
            a.liveBackdrop.setRunning(false);
            a.liveBackdrop.setVisibility(View.GONE);
            if (a.videoBackdrop != null) {
                a.videoBackdrop.setPlaying(false);
                a.videoBackdrop.setVisibility(View.GONE);
            }
            AppEntry cur = a.getSelectedEntry();
            if (cur != null) {
                a.lastBgKey = null;
                a.updateHeroBackground(cur, 0, true);
            }
        }
        a.startKenBurnsIfActive();
    }

    void placeHeroRow(boolean inVerticalRightPane) {
        if (a.heroRow == null || a.contentCol == null) return;
        ViewGroup desiredParent = (inVerticalRightPane && !a.isPortrait && a.verticalHeroSlot != null)
            ? a.verticalHeroSlot : a.contentCol;
        if (a.heroRow.getParent() == desiredParent) return;
        if (a.heroRow.getParent() instanceof ViewGroup) {
            ((ViewGroup) a.heroRow.getParent()).removeView(a.heroRow);
        }
        if (desiredParent == a.verticalHeroSlot) {
            a.heroRow.setOrientation(LinearLayout.VERTICAL);
            a.heroRow.setGravity(Gravity.START);
            a.heroRow.setPadding(0, 0, 0, 0);
            if (a.heroLeft != null) {
                a.heroLeft.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            if (a.heroTitleSlot != null) {
                LinearLayout.LayoutParams slotLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                slotLp.bottomMargin = a.dp(2);
                a.heroTitleSlot.setLayoutParams(slotLp);
                a.heroTitleSlot.setMinimumHeight(a.dp(a.isCompact ? 46 : 66));
            }
            if (a.heroTitleView != null) {
                a.heroTitleView.setMaxLines(2);
            }
            if (a.playBtnView != null) {
                LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                playLp.topMargin = a.dp(a.isCompact ? 14 : 20);
                playLp.leftMargin = 0;
                a.playBtnView.setLayoutParams(playLp);
            }
            a.verticalHeroSlot.addView(a.heroRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            a.heroRow.setOrientation(a.isPortrait ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            a.heroRow.setGravity(a.isPortrait ? Gravity.START : Gravity.CENTER_VERTICAL);
            a.heroRow.setPadding(a.dp(8), a.dp(2), a.dp(8), a.dp(2));
            if (a.heroLeft != null) {
                a.heroLeft.setLayoutParams(a.isPortrait
                    ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            if (a.heroTitleSlot != null) {
                LinearLayout.LayoutParams slotLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, a.dp(a.isCompact ? 46 : 66));
                slotLp.bottomMargin = a.dp(2);
                a.heroTitleSlot.setLayoutParams(slotLp);
                a.heroTitleSlot.setMinimumHeight(0);
            }
            if (a.heroTitleView != null) {
                a.heroTitleView.setMaxLines(1);
            }
            if (a.playBtnView != null) {
                LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (a.isPortrait) {
                    playLp.topMargin = a.dp(12);
                    playLp.leftMargin = 0;
                } else {
                    playLp.topMargin = 0;
                    playLp.leftMargin = a.dp(a.isCompact ? 14 : 24);
                }
                a.playBtnView.setLayoutParams(playLp);
            }
            int insertIdx = (a.carouselBotSpacer != null) ? a.contentCol.indexOfChild(a.carouselBotSpacer) : -1;
            if (insertIdx >= 0) {
                a.contentCol.addView(a.heroRow, insertIdx, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            } else {
                a.contentCol.addView(a.heroRow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }
    }

    void rebuildDots(int count) {
        a.dotsRow.removeAllViews();
        a.dotViews.clear();
        int shown = Math.min(count, 24);
        for (int i = 0; i < shown; i++) {
            View dot = new View(a);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(a.dp(6), a.dp(4));
            lp.leftMargin = a.dp(4);
            lp.rightMargin = a.dp(4);
            a.dotsRow.addView(dot, lp);
            a.dotViews.add(dot);
        }
        a.updateDots();
    }

    void updateDots() {
        if (a.dotViews.isEmpty()) return;
        int active = Math.min(a.selectedIndex, a.dotViews.size() - 1);
        for (int i = 0; i < a.dotViews.size(); i++) {
            View d = a.dotViews.get(i);
            boolean sel = (i == active);
            ViewGroup.LayoutParams lp = d.getLayoutParams();
            int targetW = a.dp(sel ? 22 : 6);
            if (lp.width != targetW) {
                lp.width = targetW;
                d.setLayoutParams(lp);
            }
            d.setBackground(a.roundBg(
                sel ? a.currentAccentColor : Color.parseColor("#FF364252"),
                2, 0, 0));
        }
    }

    void rebuildCarousel() {
        a.carouselRow.removeAllViews();
        a.cardViews.clear();
        List<AppEntry> list = a.activeList();
        if (list.isEmpty()) {
            if (a.verticalStage != null) a.verticalStage.setVisibility(View.GONE);
            if (a.carouselWrap != null) a.carouselWrap.setVisibility(View.VISIBLE);
            if (a.carouselTopSpacer != null) a.carouselTopSpacer.setVisibility(View.VISIBLE);
            if (a.carouselBotSpacer != null) a.carouselBotSpacer.setVisibility(View.VISIBLE);
            a.placeHeroRow(false);
            a.emptyHintView.setVisibility(View.VISIBLE);
            if (a.shelfCountView != null) a.shelfCountView.setText("0 / 0");
            a.heroTagView.setText(a.activeTab == MainActivity.TAB_FAVORITES ? "FAVORITES" : (a.activeTab == MainActivity.TAB_GAMES ? "HOME" : "ALL APPS"));
            a.heroTitleView.setText(a.activeTab == MainActivity.TAB_FAVORITES ? "No Favorites Pinned" : "No Items Found");
            a.heroSubView.setText(a.activeTab == MainActivity.TAB_FAVORITES
                ? "Press Select on any game or pin it in Quick Access"
                : "Open Quick Access -> Refresh Library");
            a.rebuildDots(0);
            return;
        }
        a.emptyHintView.setVisibility(View.GONE);

        final boolean isVerticalMode = (DeXAutoService.getLibraryLayout(a) == 1)
            && (a.verticalStage != null && a.verticalScroll != null && a.verticalCol != null);
        if (a.carouselWrap != null) a.carouselWrap.setVisibility(isVerticalMode ? View.GONE : View.VISIBLE);
        if (a.dotsRow != null) a.dotsRow.setVisibility(isVerticalMode ? View.GONE : View.VISIBLE);
        if (a.carouselTopSpacer != null) a.carouselTopSpacer.setVisibility(isVerticalMode ? View.GONE : View.VISIBLE);
        if (a.carouselBotSpacer != null) a.carouselBotSpacer.setVisibility(isVerticalMode ? View.GONE : View.VISIBLE);
        if (a.verticalStage != null) {
            a.verticalStage.setVisibility(isVerticalMode ? View.VISIBLE : View.GONE);
            if (isVerticalMode) a.verticalCol.removeAllViews();
        }
        a.placeHeroRow(isVerticalMode);

        // Balanced 4:5 console glass card proportions on APPS tab (instead of skinny 2:3 game posters)
        int ch = a.dp(a.activeTab == MainActivity.TAB_ALL_APPS ? Math.round(a.cardHDp * 0.82f) : a.cardHDp);
        int gap = a.dp(a.cardGapDp);
        int rad = a.dp(LauncherUiHelpers.CARD_RADIUS_DP);
        int vGap = a.dp(a.isCompact ? 14 : 22);

        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            final AppEntry entry = list.get(i);
            final boolean useFloatingLogo = DeXAutoService.isHeroLogosEnabled(a)
                && entry.isGame && entry.media.logo != null && a.activeTab != MainActivity.TAB_ALL_APPS;
            final boolean isWide = isVerticalMode
                ? (!useFloatingLogo && a.activeTab != MainActivity.TAB_ALL_APPS)
                : (!useFloatingLogo && (a.activeTab == MainActivity.TAB_GAMES && i == 0));
            int cw;
            int itemH;
            if (isVerticalMode) {
                if (useFloatingLogo) {
                    cw = a.dp(a.isPortrait ? 210 : (a.isCompact ? 205 : 295));
                    itemH = a.dp(a.isPortrait ? 82 : (a.isCompact ? 76 : 112));
                } else if (a.activeTab == MainActivity.TAB_ALL_APPS) {
                    cw = a.dp(a.isPortrait ? 180 : (a.isCompact ? 175 : 245));
                    itemH = a.dp(a.isPortrait ? 88 : (a.isCompact ? 84 : 120));
                } else {
                    cw = a.dp(a.isPortrait ? 205 : (a.isCompact ? 195 : 280));
                    itemH = a.dp(a.isPortrait ? 102 : (a.isCompact ? 96 : 142));
                }
            } else {
                cw = useFloatingLogo
                    ? a.dp(a.isCompact ? 185 : 270)
                    : a.dp(isWide ? a.wideCardWDp : a.cardWDp);
                itemH = ch;
            }

            FrameLayout card = new FrameLayout(a);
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
                card.setBackground(a.roundBg(Color.parseColor("#11192B"), LauncherUiHelpers.CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));
            }

            if (useFloatingLogo) {
                View logoAura = new View(a);
                logoAura.setTag("logo_aura");
                logoAura.setAlpha(0f);
                int auraSz = a.dp(a.isCompact ? 175 : 260);
                FrameLayout.LayoutParams alp = new FrameLayout.LayoutParams(auraSz, auraSz);
                alp.gravity = Gravity.CENTER;
                card.addView(logoAura, alp);
            }

            ImageView coverIv = new ImageView(a);
            coverIv.setTag("cover");
            coverIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (useFloatingLogo) coverIv.setVisibility(View.GONE);
            card.addView(coverIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            View shadeV = new View(a);
            shadeV.setTag("shade");
            shadeV.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { Color.parseColor("#38070B14"), Color.parseColor("#55070B14"), Color.parseColor("#CC050810") }
            ));
            shadeV.setVisibility(View.GONE);
            card.addView(shadeV, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            ImageView logoIv = new ImageView(a);
            logoIv.setTag("logo");
            logoIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int logoPadX = a.dp(useFloatingLogo ? (a.isCompact ? 8 : 14) : (a.isCompact ? 10 : 18));
            int logoPadY = a.dp(useFloatingLogo ? (a.isCompact ? 8 : 14) : (a.isCompact ? 12 : 24));
            logoIv.setPadding(logoPadX, logoPadY, logoPadX, logoPadY);
            logoIv.setVisibility(useFloatingLogo ? View.VISIBLE : View.GONE);
            card.addView(logoIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            FrameLayout fallbackBox = new FrameLayout(a);
            fallbackBox.setTag("fallback");
            if (useFloatingLogo) fallbackBox.setVisibility(View.GONE);
            fallbackBox.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] { Color.parseColor("#18243C"), Color.parseColor("#0D1524") }
            ));

            // Soft centered radial spotlight behind the icon badge
            View iconGlow = new View(a);
            iconGlow.setTag("icon_glow");
            int glowSz = a.dp(isVerticalMode ? (a.isCompact ? 74 : 110) : (a.isCompact ? 110 : 180));
            FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(glowSz, glowSz);
            glp.gravity = Gravity.CENTER;
            glp.bottomMargin = a.dp(isVerticalMode ? (a.isCompact ? 8 : 12) : (a.isCompact ? 10 : 16));
            fallbackBox.addView(iconGlow, glp);

            // Crisp uniform squircle glass frame around launcher icons
            int badgeRadDp = isVerticalMode ? (a.isCompact ? 10 : 14) : (a.isCompact ? 14 : 20);
            final int badgeRad = a.dp(badgeRadDp);
            int badgeSz = a.dp(isVerticalMode ? (a.isCompact ? 42 : 62) : (a.isCompact ? 62 : 98));
            FrameLayout iconFrame = new FrameLayout(a);
            iconFrame.setTag("icon_frame");
            iconFrame.setBackground(a.roundBg(Color.parseColor("#2AFFFFFF"), badgeRadDp, Color.parseColor("#38FFFFFF"), 1));
            iconFrame.setElevation(a.dp(8));
            iconFrame.setClipToOutline(true);
            iconFrame.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), badgeRad);
                }
            });
            ImageView iconIv = new ImageView(a);
            iconIv.setTag("icon");
            iconIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int icoPad = a.dp(isVerticalMode ? (a.isCompact ? 4 : 6) : (a.isCompact ? 7 : 10));
            iconIv.setPadding(icoPad, icoPad, icoPad, icoPad);
            iconFrame.addView(iconIv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            FrameLayout.LayoutParams icoLp = new FrameLayout.LayoutParams(badgeSz, badgeSz);
            icoLp.gravity = Gravity.CENTER;
            icoLp.bottomMargin = a.dp(isVerticalMode ? (a.isCompact ? 10 : 14) : (a.isCompact ? 10 : 16));
            fallbackBox.addView(iconFrame, icoLp);

            TextView fbTitle = new TextView(a);
            fbTitle.setText(entry.title);
            fbTitle.setTextColor(LauncherUiHelpers.COL_TEXT);
            fbTitle.setTypeface(Typeface.DEFAULT_BOLD);
            fbTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, isVerticalMode ? (a.isCompact ? 9.5f : 11.5f) : (a.isCompact ? 10 : 13));
            fbTitle.setGravity(Gravity.CENTER);
            fbTitle.setMaxLines(isVerticalMode ? 1 : 2);
            fbTitle.setEllipsize(TextUtils.TruncateAt.END);
            fbTitle.setPadding(a.dp(8), a.dp(isVerticalMode ? 10 : 16), a.dp(8), a.dp(isVerticalMode ? 6 : 10));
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

            if (!useFloatingLogo && isWide && DeXAutoService.getLastPlayedMs(a, entry.pkg) > 0L) {
                TextView lpBadge = new TextView(a);
                lpBadge.setText("LAST PLAYED");
                lpBadge.setTextColor(LauncherUiHelpers.COL_STEAM_ICE);
                lpBadge.setTypeface(Typeface.DEFAULT_BOLD);
                lpBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, a.isCompact ? 8 : 9.5f);
                lpBadge.setLetterSpacing(0.10f);
                lpBadge.setPadding(a.dp(8), a.dp(3), a.dp(8), a.dp(3));
                lpBadge.setBackground(a.roundBg(Color.parseColor("#CC0B1016"), 4, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
                FrameLayout.LayoutParams lbp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lbp.gravity = Gravity.TOP | Gravity.START;
                lbp.leftMargin = a.dp(10);
                lbp.topMargin = a.dp(10);
                card.addView(lpBadge, lbp);
            }

            View borderOverlay = new View(a);
            borderOverlay.setTag("border");
            borderOverlay.setBackground(a.roundBg(Color.TRANSPARENT, LauncherUiHelpers.CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));
            if (useFloatingLogo) borderOverlay.setVisibility(View.GONE);
            card.addView(borderOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            if (isVerticalMode) {
                LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(cw, itemH);
                vlp.gravity = Gravity.CENTER_HORIZONTAL;
                if (i < list.size() - 1) vlp.bottomMargin = vGap;
                a.verticalCol.addView(card, vlp);
            } else {
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(cw, ch);
                clp.rightMargin = (i < list.size() - 1) ? gap : a.dp(a.isCompact ? 32 : 64);
                a.carouselRow.addView(card, clp);
            }
            a.cardViews.add(card);

            card.setOnClickListener(v -> {
                if (a.selectedIndex == idx) {
                    a.launchEntry(entry, (a.activeTab == MainActivity.TAB_GAMES) || entry.isGame);
                } else {
                    int dir = (idx > a.selectedIndex) ? 1 : -1;
                    a.selectedIndex = idx;
                    a.playSfx(a.sfxScrollId, 0.54f, dir > 0 ? 1.03f : 0.97f);
                    a.updateSelection(true, false, dir, false);
                }
            });

            a.loadCardArtAsync(entry, isWide, coverIv, logoIv, shadeV, iconIv, fallbackBox);
        }

        a.rebuildDots(isVerticalMode ? 0 : list.size());
        if (a.selectedIndex >= list.size()) a.selectedIndex = list.size() - 1;
        if (a.selectedIndex < 0) a.selectedIndex = 0;
        if (isVerticalMode) {
            a.verticalScroll.post(() -> {
                int vpH = a.verticalScroll.getHeight();
                int firstH = (!a.cardViews.isEmpty() && a.cardViews.get(0).getHeight() > 0)
                    ? a.cardViews.get(0).getHeight()
                    : a.dp(a.isCompact ? 84 : 120);
                a.verticalItemStride = firstH + vGap;
                int padY = Math.max(a.dp(24), (vpH - firstH) / 2);
                a.verticalCol.setPadding(a.dp(18), padY, a.dp(22), padY);
                a.verticalScroll.post(() -> a.updateSelection(false, false, 0, false));
            });
        } else {
            a.carouselScroll.post(() -> a.updateSelection(false, false, 0, false));
        }
    }

    void loadCardArtAsync(final AppEntry entry, final boolean isWide,
                                  final ImageView coverIv, final ImageView logoIv,
                                  final View shadeV, final ImageView iconIv,
                                  final View fallbackBox) {
        a.pool.execute(() -> {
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
                Bitmap logoBmp = a.coverCache.get(lk);
                if (logoBmp == null) {
                    Bitmap raw = LauncherUiHelpers.decodeSampled(m.logo, 640, 320, true);
                    logoBmp = LauncherUiHelpers.trimTransparentPadding(raw);
                    if (logoBmp != null) a.coverCache.put(lk, logoBmp);
                }
                final Bitmap fLogoOnly = logoBmp;
                if (fLogoOnly != null) {
                    a.ui.post(() -> {
                        if (a.needsReloadOnStart) return;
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
                bgCard = a.coverCache.get(k);
                if (bgCard == null) {
                    bgCard = LauncherUiHelpers.decodeSampled(bgSource, reqW, reqH, false);
                    if (bgCard != null) a.coverCache.put(k, bgCard);
                }
            }
            if (!hasDedicatedGrid && m.logo != null) {
                String lk = "logo:" + m.logo;
                logoBmp = a.coverCache.get(lk);
                if (logoBmp == null) {
                    logoBmp = LauncherUiHelpers.decodeSampled(m.logo, isWide ? 460 : 360, isWide ? 240 : 260, true);
                    if (logoBmp != null) a.coverCache.put(lk, logoBmp);
                }
            }

            final Bitmap fBg = bgCard;
            final Bitmap fLogo = logoBmp;
            final boolean fShowLogo = !hasDedicatedGrid && fLogo != null;

            if (fBg != null) {
                a.ui.post(() -> {
                    if (a.needsReloadOnStart) return;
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
                Bitmap onlyLogo = a.coverCache.get("logo:" + m.logo);
                if (onlyLogo == null) {
                    onlyLogo = LauncherUiHelpers.decodeSampled(m.logo, 360, 260, true);
                    if (onlyLogo != null) a.coverCache.put("logo:" + m.logo, onlyLogo);
                }
                final Bitmap fOnly = onlyLogo;
                if (fOnly != null) {
                    a.ui.post(() -> {
                        if (a.needsReloadOnStart) return;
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
                    final Drawable icon = a.getPackageManager().getApplicationIcon(entry.pkg);
                    final int brandCol;
                    Integer cachedBrand = a.accentCache.get("icon:" + entry.pkg);
                    if (cachedBrand != null) {
                        brandCol = cachedBrand;
                    } else {
                        Bitmap tiny = LauncherUiHelpers.drawableToSmallBitmap(icon, 48);
                        brandCol = (tiny != null) ? LauncherUiHelpers.extractAccentColor(tiny) : LauncherUiHelpers.COL_STEAM_BLUE;
                        if (tiny != null) tiny.recycle();
                        a.accentCache.put("icon:" + entry.pkg, brandCol);
                    }
                    final int topBg = LauncherUiHelpers.blendColor(Color.parseColor("#0B1018"), brandCol, 0.34f);
                    final int botBg = LauncherUiHelpers.blendColor(Color.parseColor("#090D14"), brandCol, 0.14f);
                    final View iconGlow = fallbackBox.findViewWithTag("icon_glow");
                    a.ui.post(() -> {
                        if (a.needsReloadOnStart) return;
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
                                : a.dp(a.isCompact ? 110 : 180);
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
        List<AppEntry> list = a.activeList();
        if (list.isEmpty() || a.cardViews.isEmpty()) return;
        a.selectedIndex = Math.max(0, Math.min(a.selectedIndex, list.size() - 1));
        AppEntry cur = list.get(a.selectedIndex);

        int liftDp = a.isCompact ? 4 : 8;
        int sinkDp = a.isCompact ? 2 : 4;
        long cardDur = fast ? 110L : 210L;
        boolean isVertNow = (DeXAutoService.getLibraryLayout(a) == 1)
            && (a.verticalStage != null && a.verticalStage.getVisibility() == View.VISIBLE);

        // Depth-of-field spring lift on cards (and pure floating aura for Clear Logo cards)
        for (int i = 0; i < a.cardViews.size(); i++) {
            FrameLayout card = a.cardViews.get(i);
            boolean isLogoCard = "logo_card".equals(card.getTag());
            View border = card.findViewWithTag("border");
            View logoAura = card.findViewWithTag("logo_aura");
            int dist = Math.abs(i - a.selectedIndex);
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
                tTransX = sel ? a.dp(a.isCompact ? 10 : 18) : (dist == 1 ? 0f : -a.dp(a.isCompact ? 6 : 10));
                tTransY = 0f;
            } else {
                tScale = isLogoCard
                    ? (sel ? 1.16f : (dist == 1 ? 0.86f : 0.76f))
                    : (sel ? 1.09f : (dist == 1 ? 0.97f : 0.93f));
                tTransX = 0f;
                tTransY = isLogoCard
                    ? (sel ? -a.dp(a.isCompact ? 6 : 10) : 0f)
                    : (sel ? -a.dp(liftDp) : (dist == 1 ? 0f : a.dp(sinkDp)));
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
                        radial.setGradientRadius(a.dp(a.isCompact ? 85 : 130));
                        radial.setColors(new int[] {
                            Color.argb(78, Color.red(a.currentAccentColor), Color.green(a.currentAccentColor), Color.blue(a.currentAccentColor)),
                            Color.TRANSPARENT
                        });
                        logoAura.setBackground(radial);
                    }
                    logoAura.animate().cancel();
                    if (smooth) logoAura.animate().alpha(sel ? 1f : 0f).setDuration(cardDur).start();
                    else logoAura.setAlpha(sel ? 1f : 0f);
                }
            } else {
                card.setElevation(sel ? a.dp(22) : (dist == 1 ? a.dp(6) : a.dp(2)));
                if (border != null) {
                    border.setBackground(sel
                        ? a.roundBg(Color.TRANSPARENT, LauncherUiHelpers.CARD_RADIUS_DP, LauncherUiHelpers.COL_TEXT, a.isCompact ? 2 : 3)
                        : a.roundBg(Color.TRANSPARENT, LauncherUiHelpers.CARD_RADIUS_DP, Color.parseColor("#FF2A3544"), 1));
                }
            }
        }

        // Custom smooth scroll (Horizontal OR Vertical Carousel)
        final FrameLayout target = a.cardViews.get(a.selectedIndex);
        if (isVertNow) {
            int scrollH = a.verticalScroll.getHeight();
            if (scrollH > 0) {
                int maxScroll = Math.max(0, a.verticalCol.getHeight() - scrollH);
                int destY = target.getTop() - (scrollH - target.getHeight()) / 2;
                if (destY < 0) destY = 0;
                if (destY > maxScroll) destY = maxScroll;
                if (a.scrollAnim != null) a.scrollAnim.cancel();
                if (smooth) {
                    int startY = a.verticalScroll.getScrollY();
                    long sDur = wrapped ? 310L : (fast ? 125L : 230L);
                    a.scrollAnim = ValueAnimator.ofInt(startY, destY);
                    a.scrollAnim.setDuration(sDur);
                    a.scrollAnim.setInterpolator(new DecelerateInterpolator(2.2f));
                    a.scrollAnim.addUpdateListener(anim -> a.verticalScroll.scrollTo(0, (Integer) anim.getAnimatedValue()));
                    a.scrollAnim.start();
                } else {
                    a.verticalScroll.scrollTo(0, destY);
                }
            }
        } else {
            int scrollW = a.carouselScroll.getWidth();
            if (scrollW > 0) {
                int maxScroll = Math.max(0, a.carouselRow.getWidth() - scrollW);
                int dest = target.getLeft() - Math.max(a.dp(a.isCompact ? 14 : 28), (scrollW - target.getWidth()) / 3);
                if (dest < 0) dest = 0;
                if (dest > maxScroll) dest = maxScroll;
                if (a.scrollAnim != null) a.scrollAnim.cancel();
                if (smooth) {
                    int startX = a.carouselScroll.getScrollX();
                    long sDur = wrapped ? 310L : (fast ? 125L : 230L);
                    a.scrollAnim = ValueAnimator.ofInt(startX, dest);
                    a.scrollAnim.setDuration(sDur);
                    a.scrollAnim.setInterpolator(new DecelerateInterpolator(2.2f));
                    a.scrollAnim.addUpdateListener(anim -> a.carouselScroll.scrollTo((Integer) anim.getAnimatedValue(), 0));
                    a.scrollAnim.start();
                } else {
                    a.carouselScroll.scrollTo(dest, 0);
                }
            }
        }

        if (a.shelfCountView != null) {
            a.shelfCountView.setText((a.selectedIndex + 1) + " / " + list.size());
        }

        // Directional slide-fade on hero detail block
        a.heroTagView.setText(cur.tag);
        a.heroTagView.setTextColor(cur.tagColor);
        a.heroTitleView.setText(cur.title);
        a.updateHeroSubStatus(cur);
        a.updateHeroLogo(cur);
        a.updateDynamicAccentFor(cur);
        if (smooth && !fast && dir != 0 && a.heroLeft != null) {
            a.heroLeft.animate().cancel();
            if (isVertNow) {
                a.heroLeft.setTranslationX(0f);
                a.heroLeft.setTranslationY(dir * a.dp(16));
            } else {
                a.heroLeft.setTranslationY(0f);
                a.heroLeft.setTranslationX(dir * a.dp(20));
            }
            a.heroLeft.setAlpha(0.25f);
            a.heroLeft.animate()
                .translationX(0f)
                .translationY(0f)
                .alpha(1.0f)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator(2f))
                .start();
            if (a.playBtnView != null) {
                a.playBtnView.animate().cancel();
                a.playBtnView.setScaleX(1.04f);
                a.playBtnView.setScaleY(1.04f);
                a.playBtnView.animate().scaleX(1.0f).scaleY(1.0f).setDuration(150).start();
            }
        } else if (a.heroLeft != null) {
            a.heroLeft.setTranslationX(0f);
            a.heroLeft.setTranslationY(0f);
            a.heroLeft.setAlpha(1.0f);
        }

        a.updateDots();
        a.updateHeroBackground(cur, dir, !fast);
    }

    void updateHeroBackground(final AppEntry entry, final int dir, boolean immediate) {
        if (a.pendingBgRunnable != null) {
            a.ui.removeCallbacks(a.pendingBgRunnable);
            a.pendingBgRunnable = null;
        }
        if (immediate) {
            a.applyHeroBackgroundNow(entry, dir);
        } else {
            // Debounce rapid turbo hold-scroll so framerate stays locked at 60 FPS
            a.pendingBgRunnable = () -> a.applyHeroBackgroundNow(entry, dir);
            a.ui.postDelayed(a.pendingBgRunnable, 110L);
        }
    }

    void applyHeroBackgroundNow(final AppEntry entry, final int dir) {
        a.schedulePreviewVideo(entry);
        ArtworkScraper.MediaPaths m = entry.media;
        final String path = (m.heroBg != null) ? m.heroBg : ((m.wideGrid != null) ? m.wideGrid : m.portraitGrid);
        if (path == null) {
            a.lastBgKey = null;
            a.bgViewA.animate().alpha(0f).setDuration(260).start();
            a.bgViewB.animate().alpha(0f).setDuration(260).start();
            return;
        }
        if (path.equals(a.lastBgKey)) return;
        a.lastBgKey = path;

        Bitmap cached = a.bgCache.get(path);
        if (cached != null) {
            a.crossFadeBg(cached, dir);
            return;
        }

        a.pool.execute(() -> {
            final Bitmap bmp = LauncherUiHelpers.decodeSampled(path, 1280, 720, false);
            if (bmp != null) {
                a.bgCache.put(path, bmp);
                if (DeXAutoService.isDynamicAccent(a)) {
                    int c = LauncherUiHelpers.extractAccentColor(bmp);
                    a.accentCache.put("art:" + entry.pkg, c);
                }
                a.ui.post(() -> {
                    if (!a.needsReloadOnStart && path.equals(a.lastBgKey)) {
                        a.crossFadeBg(bmp, dir);
                        if (DeXAutoService.isDynamicAccent(a)) {
                            Integer ac = a.accentCache.get("art:" + entry.pkg);
                            if (ac != null) a.applyAccentColor(ac);
                        }
                    }
                });
            }
        });
    }

    void updateHeroLogo(final AppEntry entry) {
        if (a.heroLogoView == null || a.heroTitleView == null) return;
        // Clear logos now live directly in the carousel; hero always displays crisp game title text
        a.lastHeroLogoKey = null;
        a.heroLogoView.setVisibility(View.GONE);
        a.heroTitleView.setVisibility(View.VISIBLE);
    }

    void updateDynamicAccentFor(final AppEntry entry) {
        if (!DeXAutoService.isDynamicAccent(a)) {
            a.applyAccentColor(LauncherUiHelpers.COL_STEAM_BLUE);
            return;
        }
        Integer ac = a.accentCache.get("art:" + entry.pkg);
        if (ac == null) ac = a.accentCache.get("icon:" + entry.pkg);
        if (ac != null) {
            a.applyAccentColor(ac);
            return;
        }
        final String artPath = (entry.media.portraitGrid != null) ? entry.media.portraitGrid
            : ((entry.media.wideGrid != null) ? entry.media.wideGrid : entry.media.heroBg);
        if (artPath != null) {
            a.pool.execute(() -> {
                Bitmap b = LauncherUiHelpers.decodeSampled(artPath, 160, 160, false);
                if (b != null) {
                    final int col = LauncherUiHelpers.extractAccentColor(b);
                    b.recycle();
                    a.accentCache.put("art:" + entry.pkg, col);
                    a.ui.post(() -> {
                        AppEntry cur = a.getSelectedEntry();
                        if (cur != null && cur.pkg.equals(entry.pkg) && DeXAutoService.isDynamicAccent(a)) {
                            a.applyAccentColor(col);
                        }
                    });
                }
            });
        } else {
            a.applyAccentColor(entry.tagColor != 0 ? entry.tagColor : LauncherUiHelpers.COL_STEAM_BLUE);
        }
    }

    void applyAccentColor(int targetColor) {
        if (a.accentColorAnim != null) a.accentColorAnim.cancel();
        if (targetColor == a.currentAccentColor) {
            a.applyAccentColorImmediate(targetColor);
            return;
        }
        final int startColor = a.currentAccentColor;
        final ArgbEvaluator eval = new ArgbEvaluator();
        a.accentColorAnim = ValueAnimator.ofFloat(0f, 1f);
        a.accentColorAnim.setDuration(300L);
        a.accentColorAnim.setInterpolator(new DecelerateInterpolator(1.6f));
        a.accentColorAnim.addUpdateListener(anim -> {
            int c = (Integer) eval.evaluate((Float) anim.getAnimatedValue(), startColor, targetColor);
            a.applyAccentColorImmediate(c);
        });
        a.accentColorAnim.start();
    }

    void applyAccentColorImmediate(int color) {
        a.currentAccentColor = color;
        if (a.ambientGlowOrb != null) {
            a.ambientGlowOrb.setBackground(a.makeGlowOrb(color));
        }
        if (a.topAccentBar != null) {
            int fade = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color));
            a.topAccentBar.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] { fade, color, fade }
            ));
        }
        if (a.liveBackdrop != null) {
            a.liveBackdrop.setAccentColor(color);
        }
        if (a.tabIndicator != null) {
            a.tabIndicator.setBackground(a.roundBg(color, 2, 0, 0));
        }
        a.updateTabVisuals();
        a.updateDots();
    }

    void crossFadeBg(Bitmap bmp, int dir) {
        a.bgToggle = !a.bgToggle;
        ImageView in = a.bgToggle ? a.bgViewA : a.bgViewB;
        ImageView out = a.bgToggle ? a.bgViewB : a.bgViewA;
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

    void schedulePreviewVideo(final AppEntry entry) {
        a.stopPreviewVideo();
        if (entry == null || !DeXAutoService.isPreviewVideosEnabled(a)) return;
        if (a.quickMenu.menuOpen || a.wpPicker.wpOpen || a.gameDetails.detailOpen || a.artPicker.artOpen || a.activeBootSplash != null) return;
        final String vPath = ArtworkScraper.resolveVideo(entry.pkg);
        if (vPath == null) return;
        a.pendingPreviewRunnable = () -> {
            if (a.previewVideoView == null || a.quickMenu.menuOpen || a.wpPicker.wpOpen || a.gameDetails.detailOpen || a.artPicker.artOpen) return;
            AppEntry cur = a.getSelectedEntry();
            if (cur == null || !entry.pkg.equals(cur.pkg)) return;
            a.activePreviewPath = vPath;
            a.previewVideoView.setVideoPath(vPath);
            a.previewVideoView.setVisibility(View.VISIBLE);
            a.previewVideoView.setAlpha(0f);
            a.previewVideoView.setPlaying(true);
            a.previewVideoView.animate().alpha(0.82f).setDuration(420L).start();
        };
        a.ui.postDelayed(a.pendingPreviewRunnable, 5000L);
    }

    void stopPreviewVideo() {
        if (a.pendingPreviewRunnable != null) {
            a.ui.removeCallbacks(a.pendingPreviewRunnable);
            a.pendingPreviewRunnable = null;
        }
        if (a.previewVideoView != null) {
            a.previewVideoView.animate().cancel();
            a.previewVideoView.setAlpha(0f);
            a.previewVideoView.setPlaying(false);
            a.previewVideoView.releasePlayer();
            a.previewVideoView.setVisibility(View.GONE);
        }
        a.activePreviewPath = null;
    }

    void refreshCurrentHeroMeta() {
        AppEntry cur = a.getSelectedEntry();
        if (cur != null) {
            a.updateHeroSubStatus(cur);
        }
        if (a.quickMenu.menuOpen) {
            a.quickMenu.updateMenuVisuals();
        }
    }

    void updateHeroSubStatus(AppEntry cur) {
        if (a.heroSubView == null || cur == null) return;
        String base = a.formatGameMeta(cur.pkg);
        String trackedPkg = ExternalUpdateChecker.resolveTrackedPackage(a, cur.pkg, cur.emulatorPkg);
        if (trackedPkg != null) {
            ExternalUpdateChecker.Status st = ExternalUpdateChecker.getStatus(a, trackedPkg);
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
                a.heroSubView.setText(sb);
                return;
            }
        }
        a.heroSubView.setText(base);
    }
}
