package com.bubline.dexhub;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Manages custom game collections, smart shelf filters, and per-game Play Status badges
 * (Playing / Completed / Backlog / 100%). Stored in SharedPreferences so BackupManager captures them.
 */
public class CollectionManager {

    public static final int STATUS_NONE = 0;
    public static final int STATUS_PLAYING = 1;
    public static final int STATUS_COMPLETED = 2;
    public static final int STATUS_BACKLOG = 3;
    public static final int STATUS_HUNDRED = 4;

    public static final String FILTER_SMART_PLAYING = "SMART:PLAYING";
    public static final String FILTER_SMART_BACKLOG = "SMART:BACKLOG";
    public static final String FILTER_SMART_COMPLETED = "SMART:COMPLETED";
    public static final String FILTER_SMART_NEVER = "SMART:NEVER_PLAYED";
    public static final String FILTER_SMART_UPDATES = "SMART:UPDATES";
    public static final String COL_FILTER_PREFIX = "COL:";

    private static final String KEY_COLLECTIONS = "custom_collections";
    private static final String KEY_COL_MEMBERS_PREFIX = "col_members_";
    private static final String KEY_STATUS_PREFIX = "play_status_";

    public static int getPlayStatus(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return STATUS_NONE;
        return DeXAutoService.getPrefs(ctx).getInt(KEY_STATUS_PREFIX + pkg, STATUS_NONE);
    }

    public static void setPlayStatus(Context ctx, String pkg, int status) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return;
        SharedPreferences.Editor ed = DeXAutoService.getPrefs(ctx).edit();
        if (status <= STATUS_NONE || status > STATUS_HUNDRED) {
            ed.remove(KEY_STATUS_PREFIX + pkg);
        } else {
            ed.putInt(KEY_STATUS_PREFIX + pkg, status);
        }
        ed.apply();
    }

    public static int cyclePlayStatus(Context ctx, String pkg) {
        int next = (getPlayStatus(ctx, pkg) + 1) % 5;
        setPlayStatus(ctx, pkg, next);
        return next;
    }

    public static String getStatusLabel(int status) {
        switch (status) {
            case STATUS_PLAYING: return "PLAYING";
            case STATUS_COMPLETED: return "COMPLETED";
            case STATUS_BACKLOG: return "BACKLOG";
            case STATUS_HUNDRED: return "100%";
            default: return "";
        }
    }

    public static int getStatusColor(int status) {
        switch (status) {
            case STATUS_PLAYING: return Color.parseColor("#FF38BDF8");
            case STATUS_COMPLETED: return Color.parseColor("#FF4ADE80");
            case STATUS_BACKLOG: return Color.parseColor("#FFFBBF24");
            case STATUS_HUNDRED: return Color.parseColor("#FFFACC15");
            default: return Color.parseColor("#FF94A3B8");
        }
    }

    public static List<String> getCollections(Context ctx) {
        List<String> out = new ArrayList<>();
        if (ctx == null) return out;
        Set<String> stored = DeXAutoService.getPrefs(ctx).getStringSet(KEY_COLLECTIONS, null);
        if (stored != null) out.addAll(stored);
        Collections.sort(out, String::compareToIgnoreCase);
        return out;
    }

    public static boolean createCollection(Context ctx, String rawName) {
        if (ctx == null || rawName == null) return false;
        String name = rawName.trim();
        if (name.isEmpty()) return false;
        Set<String> set = new HashSet<>(getCollections(ctx));
        for (String existing : set) {
            if (existing.equalsIgnoreCase(name)) return false;
        }
        set.add(name);
        DeXAutoService.getPrefs(ctx).edit().putStringSet(KEY_COLLECTIONS, set).apply();
        return true;
    }

    public static void deleteCollection(Context ctx, String name) {
        if (ctx == null || name == null || name.isEmpty()) return;
        Set<String> set = new HashSet<>(getCollections(ctx));
        set.remove(name);
        SharedPreferences.Editor ed = DeXAutoService.getPrefs(ctx).edit();
        ed.putStringSet(KEY_COLLECTIONS, set);
        ed.remove(KEY_COL_MEMBERS_PREFIX + name);
        ed.apply();
        String curFilter = DeXAutoService.getPlatformFilter(ctx);
        if ((COL_FILTER_PREFIX + name).equals(curFilter)) {
            DeXAutoService.setPlatformFilter(ctx, "");
        }
    }

    public static Set<String> getMembers(Context ctx, String colName) {
        if (ctx == null || colName == null || colName.isEmpty()) return new HashSet<>();
        Set<String> stored = DeXAutoService.getPrefs(ctx).getStringSet(KEY_COL_MEMBERS_PREFIX + colName, null);
        return (stored != null) ? new HashSet<>(stored) : new HashSet<>();
    }

    public static boolean isInCollection(Context ctx, String colName, String pkg) {
        return pkg != null && getMembers(ctx, colName).contains(pkg);
    }

    public static boolean toggleMember(Context ctx, String colName, String pkg) {
        if (ctx == null || colName == null || colName.isEmpty() || pkg == null || pkg.isEmpty()) return false;
        Set<String> members = getMembers(ctx, colName);
        boolean added;
        if (members.contains(pkg)) {
            members.remove(pkg);
            added = false;
        } else {
            members.add(pkg);
            added = true;
        }
        DeXAutoService.getPrefs(ctx).edit().putStringSet(KEY_COL_MEMBERS_PREFIX + colName, members).apply();
        return added;
    }

    public static List<String> getCollectionsForPkg(Context ctx, String pkg) {
        List<String> out = new ArrayList<>();
        if (ctx == null || pkg == null || pkg.isEmpty()) return out;
        for (String name : getCollections(ctx)) {
            if (getMembers(ctx, name).contains(pkg)) out.add(name);
        }
        return out;
    }

    public static String formatFilterLabel(String rawFilter) {
        if (rawFilter == null || rawFilter.isEmpty()) return "ALL";
        if (FILTER_SMART_PLAYING.equals(rawFilter)) return "PLAYING";
        if (FILTER_SMART_BACKLOG.equals(rawFilter)) return "BACKLOG";
        if (FILTER_SMART_COMPLETED.equals(rawFilter)) return "COMPLETED";
        if (FILTER_SMART_NEVER.equals(rawFilter)) return "NEVER PLAYED";
        if (FILTER_SMART_UPDATES.equals(rawFilter)) return "UPDATES";
        if (rawFilter.startsWith(COL_FILTER_PREFIX)) {
            return "#" + rawFilter.substring(COL_FILTER_PREFIX.length()).toUpperCase(Locale.US);
        }
        return rawFilter.toUpperCase(Locale.US);
    }
}
