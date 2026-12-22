package com.bubline.dexhub;

import android.content.Context;
import android.content.SharedPreferences;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HashSet;
import java.util.Set;

/**
 * Kids / Guest Lock Mode backed by a salted SHA-256 4-digit PIN.
 * Locks Quick Access, Uninstall, Hide, Artwork/Settings editing, and unapproved apps.
 */
public class GuestModeManager {

    private static final String KEY_ACTIVE = "guest_mode_active";
    private static final String KEY_PIN_HASH = "guest_pin_hash";
    private static final String KEY_PIN_SALT = "guest_pin_salt";
    private static final String KEY_APPROVED = "guest_approved_pkgs";

    public static boolean isActive(Context ctx) {
        return ctx != null && DeXAutoService.getPrefs(ctx).getBoolean(KEY_ACTIVE, false);
    }

    public static void setActive(Context ctx, boolean active) {
        if (ctx == null) return;
        DeXAutoService.getPrefs(ctx).edit().putBoolean(KEY_ACTIVE, active).apply();
    }

    public static boolean hasPin(Context ctx) {
        if (ctx == null) return false;
        String h = DeXAutoService.getPrefs(ctx).getString(KEY_PIN_HASH, "");
        return h != null && !h.isEmpty();
    }

    public static void setPin(Context ctx, String pin) {
        if (ctx == null || pin == null || pin.trim().length() < 4) return;
        String salt = randomSaltHex();
        String hash = sha256(salt + ":" + pin.trim());
        DeXAutoService.getPrefs(ctx).edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .apply();
    }

    public static void clearPin(Context ctx) {
        if (ctx == null) return;
        DeXAutoService.getPrefs(ctx).edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .putBoolean(KEY_ACTIVE, false)
            .apply();
    }

    public static boolean verifyPin(Context ctx, String pin) {
        if (ctx == null || pin == null) return false;
        SharedPreferences sp = DeXAutoService.getPrefs(ctx);
        String salt = sp.getString(KEY_PIN_SALT, "");
        String expected = sp.getString(KEY_PIN_HASH, "");
        if (salt.isEmpty() || expected.isEmpty()) return false;
        return expected.equals(sha256(salt + ":" + pin.trim()));
    }

    public static Set<String> getApprovedPkgs(Context ctx) {
        if (ctx == null) return new HashSet<>();
        Set<String> stored = DeXAutoService.getPrefs(ctx).getStringSet(KEY_APPROVED, null);
        return (stored != null) ? new HashSet<>(stored) : new HashSet<>();
    }

    public static void setApprovedPkgs(Context ctx, Set<String> pkgs) {
        if (ctx == null) return;
        DeXAutoService.getPrefs(ctx).edit()
            .putStringSet(KEY_APPROVED, (pkgs != null) ? new HashSet<>(pkgs) : new HashSet<>())
            .apply();
    }

    /** When Guest Mode is active: if a whitelist exists require membership; otherwise allow games only. */
    public static boolean isAllowed(Context ctx, String pkg, boolean isGame) {
        if (!isActive(ctx)) return true;
        Set<String> approved = getApprovedPkgs(ctx);
        if (!approved.isEmpty()) {
            return pkg != null && approved.contains(pkg);
        }
        return isGame;
    }

    private static String randomSaltHex() {
        byte[] b = new byte[8];
        new SecureRandom().nextBytes(b);
        return toHex(b);
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Throwable t) {
            return input;
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xFF));
        }
        return sb.toString();
    }
}
