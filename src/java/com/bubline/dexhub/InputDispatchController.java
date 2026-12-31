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
 * Controller detection, glyph labels, hold-to-scroll, fast-jump, tab switching, and key/motion dispatch.
 */
class InputDispatchController {
    final MainActivity a;

    InputDispatchController(MainActivity activity) {
        this.a = activity;
    }

    void handleSelectHold() {
        if (a.selectDown && !a.selectHoldFired && !a.quickMenu.menuOpen && !a.wpPicker.wpOpen && !a.gameDetails.detailOpen && !a.artPicker.artOpen) {
            a.selectHoldFired = true;
            a.gameDetails.openGameDetails(a.getSelectedEntry());
        }
    }

    boolean hasUsbDualSenseDevice() {
        try {
            UsbManager um = (UsbManager) a.getSystemService(Context.USB_SERVICE);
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
        boolean usbDs = a.hasUsbDualSenseDevice();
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
                    if ((isDsVidPid || usbDs) && !a.isExternalDisplay()) {
                        foundPs = false;
                        foundName = "Abxylute S9";
                        a.connectedPadDeviceId = -1;
                        a.connectedPadBatteryPct = -1;
                        a.connectedPadCharging = false;
                    } else {
                        foundPs = true;
                        foundName = low.contains("dualshock") ? "DualShock" : "DualSense";
                        a.connectedPadDeviceId = dev.getId();
                        a.readGamepadBattery(dev);
                    }
                    break;
                }
                if (foundName == null) {
                    if (low.contains("abxylute") || low.contains("s9")) {
                        foundName = "Abxylute S9";
                        a.connectedPadDeviceId = -1;
                        a.connectedPadBatteryPct = -1;
                        a.connectedPadCharging = false;
                    } else if (low.contains("xbox")) {
                        foundName = "Xbox Gamepad";
                        a.connectedPadDeviceId = dev.getId();
                        a.readGamepadBattery(dev);
                    } else {
                        String trimmed = raw.trim();
                        foundName = trimmed.length() > 14 ? trimmed.substring(0, 14) : trimmed;
                        a.connectedPadDeviceId = dev.getId();
                        a.readGamepadBattery(dev);
                    }
                }
            }
        } catch (Throwable ignored) {}

        int glyphMode = DeXAutoService.getGlyphMode(a);
        if (glyphMode == 1) {
            foundPs = false;
            if ("DualSense".equals(foundName) && usbDs) {
                foundName = "Abxylute S9";
                a.connectedPadDeviceId = -1;
                a.connectedPadBatteryPct = -1;
                a.connectedPadCharging = false;
            }
        } else if (glyphMode == 2) {
            foundPs = true;
        }
        a.isPlayStationPad = foundPs;
        a.connectedPadName = foundName;
        if (foundName == null) {
            a.connectedPadDeviceId = -1;
            a.connectedPadBatteryPct = -1;
            a.connectedPadCharging = false;
        }
    }

    void readGamepadBattery(InputDevice dev) {
        a.connectedPadBatteryPct = -1;
        a.connectedPadCharging = false;
        if (dev == null) return;
        try {
            BatteryState bs = dev.getBatteryState();
            if (bs != null && bs.isPresent() && bs.getCapacity() > 0f) {
                a.connectedPadBatteryPct = Math.max(1, Math.min(100, Math.round(bs.getCapacity() * 100f)));
                a.connectedPadCharging = (bs.getStatus() == BatteryState.STATUS_CHARGING);
            }
        } catch (Throwable ignored) {}
    }

    String formatPadPillLabel(String name) {
        if (name == null) return "TOUCH MODE";
        if (a.connectedPadBatteryPct > 0) {
            return "GAMEPAD: " + name + " (" + (a.connectedPadCharging ? LauncherUiHelpers.BOLT : "") + a.connectedPadBatteryPct + "%)";
        }
        return "GAMEPAD: " + name;
    }

    void updateControllerGlyphs() {
        if (a.padPill != null) {
            if (a.connectedPadName != null && !a.isNarrow) {
                a.padPill.setText(a.formatPadPillLabel(a.connectedPadName));
                a.padPill.setVisibility(View.VISIBLE);
            } else {
                a.padPill.setVisibility(View.GONE);
            }
        }
        if (a.quickMenu.drawerPadView != null) {
            a.quickMenu.drawerPadView.setText(a.connectedPadName != null ? a.formatPadPillLabel(a.connectedPadName) : "TOUCH MODE");
        }
        if (a.guestBadge != null) {
            a.guestBadge.setVisibility(GuestModeManager.isActive(a) ? View.VISIBLE : View.GONE);
        }
        if (a.l1Badge != null) a.l1Badge.setText(a.isPlayStationPad ? "L1" : "LB");
        if (a.r1Badge != null) a.r1Badge.setText(a.isPlayStationPad ? "R1" : "RB");

        if (a.footerMenuChip != null) {
            String base = a.isPlayStationPad ? "[Triangle]  MENU" : "[Y]  MENU";
            if (a.availableUpdateTag != null && !a.availableUpdateTag.isEmpty()) {
                a.footerMenuChip.setText(base + "  " + LauncherUiHelpers.BULLET + "  UPDATE");
                a.footerMenuChip.setBackground(a.roundBg(Color.parseColor("#FF1C2D42"), 4, LauncherUiHelpers.COL_STEAM_BLUE, 1));
            } else {
                a.footerMenuChip.setText(base);
                a.footerMenuChip.setBackground(a.roundBg(Color.parseColor("#FF1E2733"), 4, Color.parseColor("#FF334155"), 1));
            }
        }
        if (a.footerHintsView != null) {
            String xHint = a.hasExternalDisplayConnected()
                ? (a.isPlayStationPad ? "Square: Audio" : "X: Audio")
                : (a.isPlayStationPad ? "Square: Game Settings" : "X: Game Settings");
            if (a.isNarrow) {
                a.footerHintsView.setText(a.isPlayStationPad
                    ? "Cross: Play   " + LauncherUiHelpers.BULLET + "   " + xHint + "   " + LauncherUiHelpers.BULLET + "   Triangle: Menu"
                    : "A: Play   " + LauncherUiHelpers.BULLET + "   " + xHint + "   " + LauncherUiHelpers.BULLET + "   Y: Menu");
            } else if (a.isCompact) {
                a.footerHintsView.setText(a.isPlayStationPad
                    ? "D-Pad: Browse  " + LauncherUiHelpers.BULLET + "  Cross: Play  " + LauncherUiHelpers.BULLET + "  " + xHint + "  " + LauncherUiHelpers.BULLET + "  Select: Fav  " + LauncherUiHelpers.BULLET + "  Triangle: Menu"
                    : "D-Pad: Browse  " + LauncherUiHelpers.BULLET + "  A: Play  " + LauncherUiHelpers.BULLET + "  " + xHint + "  " + LauncherUiHelpers.BULLET + "  Select: Fav  " + LauncherUiHelpers.BULLET + "  Y: Menu");
            } else {
                a.footerHintsView.setText(a.isPlayStationPad
                    ? "D-Pad / Stick: Browse   " + LauncherUiHelpers.BULLET + "   Cross: Play   " + LauncherUiHelpers.BULLET
                        + "   " + xHint + "   " + LauncherUiHelpers.BULLET + "   L2/R2: Jump   " + LauncherUiHelpers.BULLET
                        + "   L1 / R1: Tabs   " + LauncherUiHelpers.BULLET + "   Triangle: Menu"
                    : "D-Pad / Stick: Browse   " + LauncherUiHelpers.BULLET + "   A: Play   " + LauncherUiHelpers.BULLET
                        + "   " + xHint + "   " + LauncherUiHelpers.BULLET + "   LT/RT: Jump   " + LauncherUiHelpers.BULLET
                        + "   LB / RB: Tabs   " + LauncherUiHelpers.BULLET + "   Y: Menu");
            }
        }
        if (a.quickMenu.drawerFooterView != null) {
            a.quickMenu.drawerFooterView.setText(a.isPlayStationPad
                ? "Up/Down: Select  " + LauncherUiHelpers.BULLET + "  Left/Right: Adjust  " + LauncherUiHelpers.BULLET + "  Cross: OK  " + LauncherUiHelpers.BULLET + "  Circle: Back"
                : "Up/Down: Select  " + LauncherUiHelpers.BULLET + "  Left/Right: Adjust  " + LauncherUiHelpers.BULLET + "  A: OK  " + LauncherUiHelpers.BULLET + "  B: Back");
        }
        if (a.gameDetails.detailFooterTv != null) {
            a.gameDetails.detailFooterTv.setText(a.isPlayStationPad
                ? "D-Pad: Select  " + LauncherUiHelpers.BULLET + "  Cross: Confirm  " + LauncherUiHelpers.BULLET + "  Select: Fav  " + LauncherUiHelpers.BULLET + "  Circle: Close"
                : "D-Pad: Select  " + LauncherUiHelpers.BULLET + "  A: Confirm  " + LauncherUiHelpers.BULLET + "  Select: Fav  " + LauncherUiHelpers.BULLET + "  B: Close");
        }
    }

    void startHoldScroll(int dir) {
        if (dir == 0) return;
        a.stopHoldScroll();
        a.holdDir = dir;
        a.holdRepeatCount = 0;
        a.stepSelection(dir, false);
        a.ui.postDelayed(a.holdRunnable, 300L);
    }

    void stopHoldScroll() {
        a.ui.removeCallbacks(a.holdRunnable);
        a.holdDir = 0;
        a.holdRepeatCount = 0;
    }

    void stepSelection(int delta, boolean fast) {
        List<AppEntry> list = a.activeList();
        int count = list.size();
        if (count <= 1) return;
        int next = (a.selectedIndex + delta + count) % count;
        boolean wrapped = Math.abs(next - a.selectedIndex) > 1;
        a.selectedIndex = next;
        float vol = fast ? 0.42f : 0.56f;
        float rate = wrapped ? (delta > 0 ? 1.05f : 0.94f) : (delta > 0 ? 1.03f : 0.97f);
        a.playSfx(a.sfxScrollId, vol, rate);
        a.updateSelection(true, fast, delta > 0 ? 1 : -1, wrapped);
    }

    void switchTab(int delta) {
        long now = SystemClock.uptimeMillis();
        if (now - a.lastTabMs < 180) return;
        a.lastTabMs = now;
        a.stopHoldScroll();
        if (a.hasFavorites()) {
            a.activeTab = (a.activeTab + delta + 3) % 3;
        } else {
            a.activeTab = (a.activeTab == MainActivity.TAB_GAMES) ? MainActivity.TAB_ALL_APPS : MainActivity.TAB_GAMES;
        }
        a.selectedIndex = 0;
        a.playSfx(a.sfxTabId, 0.48f, 1.0f);
        a.updateTabVisuals();
        a.rebuildCarousel();
    }

    void fastJump(int dir) {
        List<AppEntry> list = a.activeList();
        int n = list.size();
        if (n <= 1) return;
        int sortMode = DeXAutoService.getSortMode(a);
        int target;
        if (sortMode == 2 || a.activeTab == MainActivity.TAB_ALL_APPS) {
            char curCh = list.get(a.selectedIndex).title.isEmpty() ? ' '
                : Character.toUpperCase(list.get(a.selectedIndex).title.charAt(0));
            target = a.selectedIndex;
            int step = dir > 0 ? 1 : -1;
            for (int i = 1; i <= n; i++) {
                int idx = (a.selectedIndex + step * i + n) % n;
                char ch = list.get(idx).title.isEmpty() ? ' '
                    : Character.toUpperCase(list.get(idx).title.charAt(0));
                if (ch != curCh) {
                    target = idx;
                    break;
                }
            }
            if (target == a.selectedIndex) {
                target = (a.selectedIndex + dir * 5 + n) % n;
            }
        } else {
            target = (a.selectedIndex + dir * 5 + n) % n;
        }
        a.selectedIndex = target;
        a.playSfx(a.sfxTabId, 0.42f, dir > 0 ? 1.05f : 0.95f);
        a.updateSelection(true, true, dir, false);
    }

    public boolean dispatchKeyEvent(KeyEvent event) {
        int rawKc = event.getKeyCode();
        int action = event.getAction();
        int kc = ControllerMapper.translateKeyCode(a, rawKc);

        if (a.activeBootSplash != null) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_BUTTON_B
                    || kc == KeyEvent.KEYCODE_ENTER || kc == KeyEvent.KEYCODE_DPAD_CENTER
                    || kc == KeyEvent.KEYCODE_BUTTON_START) {
                    a.activeBootSplash.dismissFast();
                }
            }
            return true;
        }

        if (a.artPicker.artOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) a.artPicker.closeArtPicker();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_L1 && event.getRepeatCount() == 0) {
                    if (a.artPicker.artEntry != null) a.artPicker.loadArtSlot((a.artPicker.artSlotIdx + 2) % 3);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_R1 && event.getRepeatCount() == 0) {
                    if (a.artPicker.artEntry != null) a.artPicker.loadArtSlot((a.artPicker.artSlotIdx + 1) % 3);
                    return true;
                }
            }
            return a.superDispatchKeyEvent(event);
        }

        if (a.overlays.mediaOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) a.overlays.closeMediaViewer();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_BUTTON_L1) {
                    if (event.getRepeatCount() == 0) a.overlays.stepMediaViewer(-1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_RIGHT || kc == KeyEvent.KEYCODE_BUTTON_R1) {
                    if (event.getRepeatCount() == 0) a.overlays.stepMediaViewer(1);
                    return true;
                }
            }
            return true;
        }
        if (a.overlays.statsOpen) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                && (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE)) {
                a.overlays.closeStatsOverlay();
                return true;
            }
            return a.superDispatchKeyEvent(event);
        }
        if (a.overlays.searchOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) a.overlays.closeSearchOverlay();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN && !a.overlays.searchResults.isEmpty()) {
                    a.overlays.searchFocusIdx = Math.min(a.overlays.searchResults.size() - 1, a.overlays.searchFocusIdx + 1);
                    a.overlays.updateSearchFocusVisuals();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_UP && !a.overlays.searchResults.isEmpty()) {
                    a.overlays.searchFocusIdx = Math.max(0, a.overlays.searchFocusIdx - 1);
                    a.overlays.updateSearchFocusVisuals();
                    return true;
                }
                if ((kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_ENTER) && !a.overlays.searchResults.isEmpty() && event.getRepeatCount() == 0) {
                    AppEntry pick = a.overlays.searchResults.get(Math.max(0, Math.min(a.overlays.searchFocusIdx, a.overlays.searchResults.size() - 1)));
                    a.overlays.closeSearchOverlay();
                    a.launchEntry(pick, pick.isGame);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_X && !a.overlays.searchResults.isEmpty() && event.getRepeatCount() == 0) {
                    AppEntry pick = a.overlays.searchResults.get(Math.max(0, Math.min(a.overlays.searchFocusIdx, a.overlays.searchResults.size() - 1)));
                    a.overlays.closeSearchOverlay();
                    a.gameDetails.openGameDetails(pick);
                    return true;
                }
            }
            return a.superDispatchKeyEvent(event);
        }
        if (a.gameDetails.detailOpen) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) {
                        if (a.gameDetails.detailLaunchSubmenu) {
                            a.gameDetails.detailLaunchSubmenu = false;
                            a.gameDetails.detailFocusIdx = 0;
                            a.playSfx(a.sfxMenuBackId, 0.44f, 1.0f);
                            a.gameDetails.renderDetailOptions();
                            a.gameDetails.updateDetailOptionFocus(true);
                            a.gameDetails.slideDetailOptionsWrap(-1);
                        } else {
                            a.gameDetails.closeGameDetails();
                        }
                    }
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_UP) {
                    a.gameDetails.stepDetailFocus(-1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN) {
                    a.gameDetails.stepDetailFocus(1);
                    return true;
                }
                if (a.gameDetails.detailLaunchSubmenu && a.gameDetails.detailFocusIdx >= 0
                    && (kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                    a.gameDetails.adjustDetailLaunchOption(a.gameDetails.detailFocusIdx, kc == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
                    return true;
                }
                if ((kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER)
                    && event.getRepeatCount() == 0) {
                    a.gameDetails.executeDetailOption(a.gameDetails.detailFocusIdx);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_SELECT && event.getRepeatCount() == 0 && a.gameDetails.detailEntry != null) {
                    boolean added = DeXAutoService.toggleFavorite(a, a.gameDetails.detailEntry.pkg);
                    a.gameDetails.refreshDetailFavButton();
                    a.gameDetails.renderDetailOptions();
                    Toast.makeText(a, added ? "Pinned to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
                    a.rebuildFilteredLists();
                    a.rebuildCarousel();
                    return true;
                }
            }
            return true;
        }

        // Hold-Select shortcut for Game Details (short-press still toggles Favorite)
        if (!a.wpPicker.wpOpen && !a.quickMenu.menuOpen && kc == KeyEvent.KEYCODE_BUTTON_SELECT
            && ControllerMapper.isHoldSelectDetails(a)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                a.selectDown = true;
                a.selectHoldFired = false;
                a.ui.removeCallbacks(a.selectHoldRunnable);
                a.ui.postDelayed(a.selectHoldRunnable, 480L);
                return true;
            } else if (action == KeyEvent.ACTION_UP) {
                a.ui.removeCallbacks(a.selectHoldRunnable);
                boolean wasFired = a.selectHoldFired;
                a.selectDown = false;
                a.selectHoldFired = false;
                if (!wasFired) a.toggleFavoriteSelected();
                return true;
            }
            return true;
        }

        boolean isVertLayout = DeXAutoService.getLibraryLayout(a) == 1;
        if (!a.wpPicker.wpOpen && !a.quickMenu.menuOpen) {
            int dir = 0;
            if (!isVertLayout && (kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_DPAD_RIGHT)) {
                dir = (kc == KeyEvent.KEYCODE_DPAD_RIGHT) ? 1 : -1;
            } else if (isVertLayout && (kc == KeyEvent.KEYCODE_DPAD_UP || kc == KeyEvent.KEYCODE_DPAD_DOWN)) {
                dir = (kc == KeyEvent.KEYCODE_DPAD_DOWN) ? 1 : -1;
            }
            if (dir != 0) {
                if (action == KeyEvent.ACTION_DOWN) {
                    if (event.getRepeatCount() == 0) {
                        a.startHoldScroll(dir);
                    }
                    return true;
                } else if (action == KeyEvent.ACTION_UP) {
                    a.stopHoldScroll();
                    return true;
                }
            }
        }

        if (a.wpPicker.wpOpen) {
            if (action == KeyEvent.ACTION_UP) return true;
        }
        if (a.quickMenu.menuOpen) {
            if (action == KeyEvent.ACTION_UP) return true;
        }

        if (action == KeyEvent.ACTION_DOWN) {
            if (a.wpPicker.wpOpen) {
                if (kc == KeyEvent.KEYCODE_DPAD_LEFT) { a.wpPicker.stepWallpaperFocus(-1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_RIGHT) { a.wpPicker.stepWallpaperFocus(1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_UP) { a.wpPicker.stepWallpaperFocus(-a.wpPicker.wpCols); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN) { a.wpPicker.stepWallpaperFocus(a.wpPicker.wpCols); return true; }
                if (kc == KeyEvent.KEYCODE_BUTTON_L1) {
                    if (event.getRepeatCount() == 0) a.wpPicker.switchWallpaperCategory(-1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_R1) {
                    if (event.getRepeatCount() == 0) a.wpPicker.switchWallpaperCategory(1);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER) {
                    if (event.getRepeatCount() == 0 && a.wpPicker.wpFocusIndex >= 0 && a.wpPicker.wpFocusIndex < a.wpPicker.wpItems.size()) {
                        a.wpPicker.selectWallpaperItem(a.wpPicker.wpItems.get(a.wpPicker.wpFocusIndex));
                    }
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK
                    || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) a.wpPicker.closeWallpaperPicker();
                    return true;
                }
                return true;
            }
            if (a.quickMenu.menuOpen) {
                if (kc == KeyEvent.KEYCODE_DPAD_UP) { a.quickMenu.stepMenu(-1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_DOWN) { a.quickMenu.stepMenu(1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_LEFT) { a.quickMenu.adjustFocusedMenuSlider(-1); return true; }
                if (kc == KeyEvent.KEYCODE_DPAD_RIGHT) { a.quickMenu.adjustFocusedMenuSlider(1); return true; }
                if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER) {
                    if (event.getRepeatCount() == 0) a.quickMenu.executeMenuItem(a.quickMenu.menuIndex);
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK
                    || kc == KeyEvent.KEYCODE_ESCAPE) {
                    if (event.getRepeatCount() == 0) a.quickMenu.navigateMenuBack();
                    return true;
                }
                if (kc == KeyEvent.KEYCODE_BUTTON_Y || kc == KeyEvent.KEYCODE_MENU) {
                    if (event.getRepeatCount() == 0) a.quickMenu.closeQuickMenu();
                    return true;
                }
                return true;
            }

            if (kc == KeyEvent.KEYCODE_BUTTON_L1) {
                if (event.getRepeatCount() == 0) a.switchTab(-1);
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_R1) {
                if (event.getRepeatCount() == 0) a.switchTab(1);
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_L2) {
                if (event.getRepeatCount() == 0) a.fastJump(-1);
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_R2) {
                if (event.getRepeatCount() == 0) a.fastJump(1);
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_A || kc == KeyEvent.KEYCODE_DPAD_CENTER || kc == KeyEvent.KEYCODE_ENTER) {
                if (event.getRepeatCount() == 0) a.launchSelected();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_X) {
                if (event.getRepeatCount() == 0) {
                    if (a.hasExternalDisplayConnected()) a.toggleAudioOutput();
                    else a.gameDetails.openGameDetails(a.getSelectedEntry());
                }
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_SELECT) {
                if (event.getRepeatCount() == 0) a.toggleFavoriteSelected();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_Y || kc == KeyEvent.KEYCODE_MENU || kc == KeyEvent.KEYCODE_BUTTON_START) {
                if (event.getRepeatCount() == 0) a.quickMenu.toggleQuickMenu();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_SEARCH || kc == KeyEvent.KEYCODE_BUTTON_THUMBL) {
                if (event.getRepeatCount() == 0) a.overlays.openSearchOverlay();
                return true;
            }
            if (kc == KeyEvent.KEYCODE_BUTTON_B || kc == KeyEvent.KEYCODE_BACK) {
                return true;
            }
        }
        return a.superDispatchKeyEvent(event);
    }

    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if ((event.getSource() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            && event.getAction() == MotionEvent.ACTION_MOVE) {
            float hx = event.getAxisValue(MotionEvent.AXIS_HAT_X);
            float hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y);
            float lx = event.getAxisValue(MotionEvent.AXIS_X);
            float ly = event.getAxisValue(MotionEvent.AXIS_Y);

            if (a.wpPicker.wpOpen) {
                if (hx < -0.50f || lx < -0.50f) { a.wpPicker.stepWallpaperFocus(-1); return true; }
                if (hx > 0.50f || lx > 0.50f) { a.wpPicker.stepWallpaperFocus(1); return true; }
                if (hy < -0.50f || ly < -0.50f) { a.wpPicker.stepWallpaperFocus(-a.wpPicker.wpCols); return true; }
                if (hy > 0.50f || ly > 0.50f) { a.wpPicker.stepWallpaperFocus(a.wpPicker.wpCols); return true; }
                return true;
            }
            if (a.overlays.mediaOpen || a.overlays.statsOpen || a.overlays.searchOpen) {
                return true;
            }
            if (a.gameDetails.detailOpen) {
                if (hy < -0.50f || ly < -0.50f) { a.gameDetails.stepDetailFocus(-1); return true; }
                if (hy > 0.50f || ly > 0.50f) { a.gameDetails.stepDetailFocus(1); return true; }
                if (a.gameDetails.detailLaunchSubmenu && a.gameDetails.detailFocusIdx >= 0) {
                    long now = SystemClock.uptimeMillis();
                    if (now - a.gameDetails.lastDetailNavMs >= 160L) {
                        if (hx < -0.50f || lx < -0.50f) {
                            a.gameDetails.lastDetailNavMs = now;
                            a.gameDetails.adjustDetailLaunchOption(a.gameDetails.detailFocusIdx, -1);
                        } else if (hx > 0.50f || lx > 0.50f) {
                            a.gameDetails.lastDetailNavMs = now;
                            a.gameDetails.adjustDetailLaunchOption(a.gameDetails.detailFocusIdx, 1);
                        }
                    }
                }
                return true;
            }
            if (a.quickMenu.menuOpen) {
                if (hy < -0.50f || ly < -0.50f) { a.quickMenu.stepMenu(-1); return true; }
                if (hy > 0.50f || ly > 0.50f) { a.quickMenu.stepMenu(1); return true; }
                if (hx < -0.50f || lx < -0.50f) { a.quickMenu.adjustFocusedMenuSlider(-1); return true; }
                if (hx > 0.50f || lx > 0.50f) { a.quickMenu.adjustFocusedMenuSlider(1); return true; }
                return true;
            }

            float lt = Math.max(event.getAxisValue(MotionEvent.AXIS_LTRIGGER), event.getAxisValue(MotionEvent.AXIS_BRAKE));
            float rt = Math.max(event.getAxisValue(MotionEvent.AXIS_RTRIGGER), event.getAxisValue(MotionEvent.AXIS_GAS));
            if (lt > 0.55f && !a.l2Held) {
                a.l2Held = true;
                a.fastJump(-1);
                return true;
            } else if (lt < 0.25f) {
                a.l2Held = false;
            }
            if (rt > 0.55f && !a.r2Held) {
                a.r2Held = true;
                a.fastJump(1);
                return true;
            } else if (rt < 0.25f) {
                a.r2Held = false;
            }

            int newDir = 0;
            if (DeXAutoService.getLibraryLayout(a) == 1) {
                if (hy < -0.50f || ly < -0.50f) newDir = -1;
                else if (hy > 0.50f || ly > 0.50f) newDir = 1;
            } else {
                if (hx < -0.50f || lx < -0.50f) newDir = -1;
                else if (hx > 0.50f || lx > 0.50f) newDir = 1;
            }

            if (newDir != a.stickHoldDir) {
                a.stickHoldDir = newDir;
                if (newDir != 0) a.startHoldScroll(newDir);
                else a.stopHoldScroll();
            }
            return true;
        }
        return a.superDispatchGenericMotionEvent(event);
    }
}
