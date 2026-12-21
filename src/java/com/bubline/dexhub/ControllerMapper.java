package com.bubline.dexhub;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.KeyEvent;

/**
 * Controller button remapping, layout presets (Xbox/S9 vs Nintendo A/B & X/Y swap vs Custom),
 * and hold-shortcut configuration.
 */
public class ControllerMapper {

    public static final int PRESET_DEFAULT = 0;  // Xbox / S9 / PlayStation standard
    public static final int PRESET_NINTENDO = 1; // Swaps A<->B and X<->Y
    public static final int PRESET_CUSTOM = 2;

    public static final String ACT_CONFIRM = "confirm";
    public static final String ACT_BACK = "back";
    public static final String ACT_DETAILS = "details";
    public static final String ACT_MENU = "menu";
    public static final String ACT_FAV = "fav";
    public static final String ACT_TAB_PREV = "tab_prev";
    public static final String ACT_TAB_NEXT = "tab_next";

    public static final String[] ACTIONS = {
        ACT_CONFIRM, ACT_BACK, ACT_DETAILS, ACT_MENU, ACT_FAV, ACT_TAB_PREV, ACT_TAB_NEXT
    };

    public static final String[] ACTION_LABELS = {
        "Launch / Confirm",
        "Back / Cancel",
        "Game Details",
        "Quick Menu",
        "Toggle Favorite",
        "Previous Tab",
        "Next Tab"
    };

    private static final String KEY_PRESET = "pad_remap_preset";
    private static final String KEY_MAP_PREFIX = "pad_map_";
    private static final String KEY_HOLD_SELECT_DETAILS = "pad_hold_select_details";

    public static int getPreset(Context ctx) {
        return DeXAutoService.getPrefs(ctx).getInt(KEY_PRESET, PRESET_DEFAULT);
    }

    public static String getPresetLabel(int preset) {
        if (preset == PRESET_NINTENDO) return "NINTENDO";
        if (preset == PRESET_CUSTOM) return "CUSTOM";
        return "DEFAULT";
    }

    public static void setPreset(Context ctx, int preset) {
        SharedPreferences.Editor ed = DeXAutoService.getPrefs(ctx).edit();
        ed.putInt(KEY_PRESET, preset);
        if (preset == PRESET_DEFAULT || preset == PRESET_NINTENDO) {
            for (String a : ACTIONS) {
                ed.remove(KEY_MAP_PREFIX + a);
            }
        }
        ed.apply();
    }

    public static boolean isHoldSelectDetails(Context ctx) {
        return DeXAutoService.getPrefs(ctx).getBoolean(KEY_HOLD_SELECT_DETAILS, true);
    }

    public static void setHoldSelectDetails(Context ctx, boolean enabled) {
        DeXAutoService.getPrefs(ctx).edit().putBoolean(KEY_HOLD_SELECT_DETAILS, enabled).apply();
    }

    public static int getDefaultKeyFor(String action, int preset) {
        boolean nin = (preset == PRESET_NINTENDO);
        if (ACT_CONFIRM.equals(action)) return nin ? KeyEvent.KEYCODE_BUTTON_B : KeyEvent.KEYCODE_BUTTON_A;
        if (ACT_BACK.equals(action)) return nin ? KeyEvent.KEYCODE_BUTTON_A : KeyEvent.KEYCODE_BUTTON_B;
        if (ACT_DETAILS.equals(action)) return nin ? KeyEvent.KEYCODE_BUTTON_Y : KeyEvent.KEYCODE_BUTTON_X;
        if (ACT_MENU.equals(action)) return nin ? KeyEvent.KEYCODE_BUTTON_X : KeyEvent.KEYCODE_BUTTON_Y;
        if (ACT_FAV.equals(action)) return KeyEvent.KEYCODE_BUTTON_SELECT;
        if (ACT_TAB_PREV.equals(action)) return KeyEvent.KEYCODE_BUTTON_L1;
        if (ACT_TAB_NEXT.equals(action)) return KeyEvent.KEYCODE_BUTTON_R1;
        return KeyEvent.KEYCODE_UNKNOWN;
    }

    public static int getBoundKey(Context ctx, String action) {
        int preset = getPreset(ctx);
        if (preset == PRESET_CUSTOM) {
            int custom = DeXAutoService.getPrefs(ctx).getInt(KEY_MAP_PREFIX + action, KeyEvent.KEYCODE_UNKNOWN);
            if (custom != KeyEvent.KEYCODE_UNKNOWN) return custom;
        }
        return getDefaultKeyFor(action, preset);
    }

    public static void setCustomBinding(Context ctx, String action, int keyCode) {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return;
        SharedPreferences sp = DeXAutoService.getPrefs(ctx);
        SharedPreferences.Editor ed = sp.edit();
        // If switching from Default/Nintendo, snapshot current defaults first
        int prevPreset = sp.getInt(KEY_PRESET, PRESET_DEFAULT);
        if (prevPreset != PRESET_CUSTOM) {
            for (String a : ACTIONS) {
                if (!a.equals(action)) {
                    ed.putInt(KEY_MAP_PREFIX + a, getDefaultKeyFor(a, prevPreset));
                }
            }
        }
        ed.putInt(KEY_PRESET, PRESET_CUSTOM);
        ed.putInt(KEY_MAP_PREFIX + action, keyCode);
        ed.apply();
    }

    public static void resetDefaults(Context ctx) {
        setPreset(ctx, PRESET_DEFAULT);
    }

    /**
     * Translates a physical gamepad KeyCode into DreamDeck's canonical virtual action keycode.
     * Leaves D-Pad, triggers, Enter, Back, Escape, Menu, and Start untouched.
     */
    public static int translateKeyCode(Context ctx, int rawKeyCode) {
        int preset = getPreset(ctx);
        if (preset == PRESET_DEFAULT) return rawKeyCode;
        // Avoid remapping non-gamepad navigation keys
        if (rawKeyCode == KeyEvent.KEYCODE_BACK
            || rawKeyCode == KeyEvent.KEYCODE_ESCAPE
            || rawKeyCode == KeyEvent.KEYCODE_ENTER
            || rawKeyCode == KeyEvent.KEYCODE_DPAD_CENTER
            || rawKeyCode == KeyEvent.KEYCODE_DPAD_UP
            || rawKeyCode == KeyEvent.KEYCODE_DPAD_DOWN
            || rawKeyCode == KeyEvent.KEYCODE_DPAD_LEFT
            || rawKeyCode == KeyEvent.KEYCODE_DPAD_RIGHT
            || rawKeyCode == KeyEvent.KEYCODE_MENU
            || rawKeyCode == KeyEvent.KEYCODE_BUTTON_START) {
            return rawKeyCode;
        }
        for (String a : ACTIONS) {
            if (getBoundKey(ctx, a) == rawKeyCode) {
                return getDefaultKeyFor(a, PRESET_DEFAULT);
            }
        }
        return rawKeyCode;
    }

    public static String keyLabel(int keyCode, boolean playStation) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_BUTTON_A: return playStation ? "Cross" : "A";
            case KeyEvent.KEYCODE_BUTTON_B: return playStation ? "Circle" : "B";
            case KeyEvent.KEYCODE_BUTTON_X: return playStation ? "Square" : "X";
            case KeyEvent.KEYCODE_BUTTON_Y: return playStation ? "Triangle" : "Y";
            case KeyEvent.KEYCODE_BUTTON_L1: return playStation ? "L1" : "LB";
            case KeyEvent.KEYCODE_BUTTON_R1: return playStation ? "R1" : "RB";
            case KeyEvent.KEYCODE_BUTTON_L2: return playStation ? "L2" : "LT";
            case KeyEvent.KEYCODE_BUTTON_R2: return playStation ? "R2" : "RT";
            case KeyEvent.KEYCODE_BUTTON_THUMBL: return "L3";
            case KeyEvent.KEYCODE_BUTTON_THUMBR: return "R3";
            case KeyEvent.KEYCODE_BUTTON_SELECT: return playStation ? "Share" : "Select";
            case KeyEvent.KEYCODE_BUTTON_START: return playStation ? "Options" : "Start";
            default:
                String name = KeyEvent.keyCodeToString(keyCode);
                if (name.startsWith("KEYCODE_")) name = name.substring(8);
                return name.replace('_', ' ');
        }
    }
}
