package com.bubline.dexhub;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Automatic discovery & direct launching for Peanuts Native (dev.nxnative.android.peanuts).
 *
 * Supports:
 *  1) Official .nutshell Frontend folder entries (Settings -> Frontend -> Frontend folder).
 *  2) Standalone .nup unified package files.
 *  3) Optional manual quick-add entries (Name + 16-hex Title ID) stored in SharedPreferences.
 */
public class PeanutsManager {

    private static final String TAG = "DreamDeckPeanuts";
    public static final String PEANUTS_PKG = "dev.nxnative.android.peanuts";
    public static final String PEANUTS_LAUNCH_ACTIVITY = "dev.nxnative.android.peanuts.Launch";
    public static final String PEANUTS_OPEN_ACTIVITY = "dev.nxnative.android.peanuts.Open";
    public static final String PEANUTS_TAG = "PEANUTS NATIVE";
    public static final int PEANUTS_ACCENT = 0xFF34D399;
    public static final String TID_PREFIX = "peanuts_tid:";
    private static final int SWITCH_SS_ID = 225;

    private static final String PREF_MANUAL = "peanuts_manual_games";
    private static final int MAX_DEPTH = 3;
    private static final int MAX_GAMES = 120;

    private static final Pattern BRACKET_TID = Pattern.compile("\\[([0-9A-Fa-f]{16})\\]");
    private static final Pattern BARE_TID = Pattern.compile("([0-9A-Fa-f]{16})");

    private static final String[] DEFAULT_DIRS = {
        "/sdcard/ROMs/Peanuts",
        "/sdcard/Peanuts",
        "/sdcard/ROMs/Switch",
        "/sdcard/Download/Android Games"
    };

    public static class ManualGame {
        public final String title;
        public final String titleId;

        public ManualGame(String title, String titleId) {
            this.title = title;
            this.titleId = titleId;
        }
    }

    public static List<ManualGame> getManualGames(Context ctx) {
        List<ManualGame> out = new ArrayList<ManualGame>();
        if (ctx == null) return out;
        try {
            String raw = DeXAutoService.getPrefs(ctx).getString(PREF_MANUAL, "[]");
            JSONArray arr = new JSONArray(raw != null && !raw.isEmpty() ? raw : "[]");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String t = o.optString("title", "").trim();
                String tid = o.optString("titleId", "").trim().toUpperCase(Locale.US);
                if (!t.isEmpty() && isValidTitleId(tid)) {
                    out.add(new ManualGame(t, tid));
                }
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static boolean isValidTitleId(String tid) {
        if (tid == null) return false;
        String clean = tid.trim();
        return clean.length() == 16 && BARE_TID.matcher(clean).matches();
    }

    public static boolean addManualGame(Context ctx, String title, String titleId) {
        if (ctx == null || title == null || !isValidTitleId(titleId)) return false;
        String cleanTitle = title.trim();
        if (cleanTitle.isEmpty()) return false;
        String tidUp = titleId.trim().toUpperCase(Locale.US);

        List<ManualGame> list = getManualGames(ctx);
        List<ManualGame> updated = new ArrayList<ManualGame>();
        for (ManualGame mg : list) {
            if (!mg.titleId.equalsIgnoreCase(tidUp)) {
                updated.add(mg);
            }
        }
        updated.add(new ManualGame(cleanTitle, tidUp));
        saveManualGames(ctx, updated);
        return true;
    }

    public static void removeManualGame(Context ctx, String titleId) {
        if (ctx == null || titleId == null) return;
        String tidUp = titleId.trim().toUpperCase(Locale.US);
        List<ManualGame> list = getManualGames(ctx);
        List<ManualGame> updated = new ArrayList<ManualGame>();
        for (ManualGame mg : list) {
            if (!mg.titleId.equalsIgnoreCase(tidUp)) {
                updated.add(mg);
            }
        }
        saveManualGames(ctx, updated);
    }

    private static void saveManualGames(Context ctx, List<ManualGame> list) {
        try {
            JSONArray arr = new JSONArray();
            for (ManualGame mg : list) {
                JSONObject o = new JSONObject();
                o.put("title", mg.title);
                o.put("titleId", mg.titleId);
                arr.put(o);
            }
            DeXAutoService.getPrefs(ctx).edit().putString(PREF_MANUAL, arr.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static List<RomScanner.RomEntry> scanPeanutsGames(Context ctx) {
        List<RomScanner.RomEntry> out = new ArrayList<RomScanner.RomEntry>();
        Set<String> seenIds = new HashSet<String>();
        Set<String> seenPaths = new HashSet<String>();
        Set<String> dirsToScan = new LinkedHashSet<String>();

        for (String d : DEFAULT_DIRS) {
            dirsToScan.add(d);
        }
        Set<String> userDirs = DeXAutoService.getRomFolders(ctx);
        for (String d : userDirs) {
            if (d != null && !d.trim().isEmpty()) {
                dirsToScan.add(d.trim());
            }
        }

        // 1) Scan default + user ROM folders for .nutshell and .nup files
        for (String path : dirsToScan) {
            if (out.size() >= MAX_GAMES) break;
            if (path.startsWith("content://")) {
                try {
                    Uri treeUri = Uri.parse(path);
                    String primary = resolvePrimaryPath(treeUri);
                    if (primary != null) {
                        File pDir = new File(primary);
                        if (pDir.exists() && pDir.isDirectory() && pDir.listFiles() != null) {
                            scanDir(pDir, 0, seenIds, seenPaths, out);
                            continue;
                        }
                    }
                    String rootDocId = DocumentsContract.getTreeDocumentId(treeUri);
                    scanDocumentTree(ctx, treeUri, rootDocId, 0, seenIds, seenPaths, out);
                } catch (Throwable t) {
                    Log.w(TAG, "Error scanning Peanuts SAF URI " + path + ": " + t.getMessage());
                }
                continue;
            }
            File dir = new File(path);
            if (!dir.exists() || !dir.isDirectory()) continue;
            try {
                scanDir(dir, 0, seenIds, seenPaths, out);
            } catch (Throwable t) {
                Log.w(TAG, "Error scanning Peanuts dir " + path + ": " + t.getMessage());
            }
        }

        // 2) Add manual quick-add entries (deduped by titleId)
        for (ManualGame mg : getManualGames(ctx)) {
            String id = "rom_peanuts_" + mg.titleId.toLowerCase(Locale.US);
            if (seenIds.add(id)) {
                out.add(new RomScanner.RomEntry(
                    id, mg.title, TID_PREFIX + mg.titleId, PEANUTS_PKG,
                    PEANUTS_TAG, SWITCH_SS_ID, PEANUTS_ACCENT));
            }
        }

        Collections.sort(out, new Comparator<RomScanner.RomEntry>() {
            @Override
            public int compare(RomScanner.RomEntry a, RomScanner.RomEntry b) {
                return a.title.compareToIgnoreCase(b.title);
            }
        });
        return out;
    }

    private static void scanDir(File dir, int depth, Set<String> seenIds,
                                Set<String> seenPaths, List<RomScanner.RomEntry> out) {
        if (depth > MAX_DEPTH || out.size() >= MAX_GAMES) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        Arrays.sort(files);
        for (File f : files) {
            if (out.size() >= MAX_GAMES) break;
            if (f == null) continue;
            String name = f.getName();
            if (name.startsWith(".")) continue;
            if (f.isDirectory()) {
                if (depth < MAX_DEPTH) {
                    scanDir(f, depth + 1, seenIds, seenPaths, out);
                }
                continue;
            }
            if (!f.isFile()) continue;
            String low = name.toLowerCase(Locale.US);
            if (low.endsWith(".nutshell")) {
                String tid = extractTitleIdFromName(name);
                if (tid == null) {
                    tid = readTitleIdFromFile(f);
                }
                if (tid == null) continue;
                String id = "rom_peanuts_" + tid.toLowerCase(Locale.US);
                if (!seenIds.add(id)) continue;
                String title = cleanNutshellTitle(name);
                out.add(new RomScanner.RomEntry(
                    id, title, TID_PREFIX + tid.toUpperCase(Locale.US),
                    PEANUTS_PKG, PEANUTS_TAG, SWITCH_SS_ID, PEANUTS_ACCENT));
            } else if (low.endsWith(".nup")) {
                String canon;
                try {
                    canon = f.getCanonicalPath();
                } catch (Throwable t) {
                    canon = f.getAbsolutePath();
                }
                if (!seenPaths.add(canon)) continue;
                String title = RomScanner.cleanRomTitle(name);
                String slug = sanitizeSlug(title);
                if (slug.isEmpty()) slug = Integer.toHexString(canon.hashCode());
                String id = "rom_peanuts_nup_" + slug;
                if (!seenIds.add(id)) continue;
                out.add(new RomScanner.RomEntry(
                    id, title, canon, PEANUTS_PKG, PEANUTS_TAG, SWITCH_SS_ID, PEANUTS_ACCENT));
            }
        }
    }

    private static void scanDocumentTree(Context ctx, Uri treeUri, String parentDocId,
                                         int depth, Set<String> seenIds,
                                         Set<String> seenPaths, List<RomScanner.RomEntry> out) {
        if (depth > MAX_DEPTH || out.size() >= MAX_GAMES || parentDocId == null) return;
        ContentResolver cr = ctx.getContentResolver();
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId);
        String[] proj = {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        };
        Cursor c = null;
        try {
            c = cr.query(childrenUri, proj, null, null, null);
            if (c == null) return;
            while (c.moveToNext() && out.size() < MAX_GAMES) {
                String docId = c.getString(0);
                String name = c.getString(1);
                String mime = c.getString(2);
                if (docId == null || name == null || name.startsWith(".")) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    if (depth < MAX_DEPTH) {
                        scanDocumentTree(ctx, treeUri, docId, depth + 1, seenIds, seenPaths, out);
                    }
                    continue;
                }
                String low = name.toLowerCase(Locale.US);
                if (low.endsWith(".nutshell")) {
                    Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                    String tid = extractTitleIdFromName(name);
                    if (tid == null) {
                        tid = readTitleIdFromUri(cr, docUri);
                    }
                    if (tid == null) continue;
                    String id = "rom_peanuts_" + tid.toLowerCase(Locale.US);
                    if (!seenIds.add(id)) continue;
                    String title = cleanNutshellTitle(name);
                    out.add(new RomScanner.RomEntry(
                        id, title, TID_PREFIX + tid.toUpperCase(Locale.US),
                        PEANUTS_PKG, PEANUTS_TAG, SWITCH_SS_ID, PEANUTS_ACCENT));
                } else if (low.endsWith(".nup")) {
                    Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                    String uriStr = docUri.toString();
                    if (!seenPaths.add(uriStr)) continue;
                    String title = RomScanner.cleanRomTitle(name);
                    String slug = sanitizeSlug(title);
                    if (slug.isEmpty()) slug = Integer.toHexString(uriStr.hashCode());
                    String id = "rom_peanuts_nup_" + slug;
                    if (!seenIds.add(id)) continue;
                    out.add(new RomScanner.RomEntry(
                        id, title, uriStr, PEANUTS_PKG, PEANUTS_TAG, SWITCH_SS_ID, PEANUTS_ACCENT));
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Peanuts SAF query failed: " + t.getMessage());
        } finally {
            if (c != null) {
                try { c.close(); } catch (Throwable ignored) {}
            }
        }
    }

    public static String extractTitleIdFromName(String name) {
        if (name == null) return null;
        Matcher m = BRACKET_TID.matcher(name);
        if (m.find()) return m.group(1).toUpperCase(Locale.US);
        return null;
    }

    private static String readTitleIdFromFile(File f) {
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(f);
            return readTitleIdFromStream(fis);
        } catch (Throwable t) {
            return null;
        } finally {
            if (fis != null) {
                try { fis.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String readTitleIdFromUri(ContentResolver cr, Uri uri) {
        InputStream is = null;
        try {
            is = cr.openInputStream(uri);
            return (is != null) ? readTitleIdFromStream(is) : null;
        } catch (Throwable t) {
            return null;
        } finally {
            if (is != null) {
                try { is.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private static String readTitleIdFromStream(InputStream is) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[256];
            int total = 0;
            int r;
            while (total < 256 && (r = is.read(buf, 0, Math.min(buf.length, 256 - total))) != -1) {
                baos.write(buf, 0, r);
                total += r;
            }
            String txt = new String(baos.toByteArray(), StandardCharsets.UTF_8);
            Matcher m = BARE_TID.matcher(txt);
            if (m.find()) return m.group(1).toUpperCase(Locale.US);
        } catch (Throwable ignored) {}
        return null;
    }

    public static String cleanNutshellTitle(String fileName) {
        if (fileName == null) return "";
        String s = fileName;
        if (s.toLowerCase(Locale.US).endsWith(".nutshell")) {
            s = s.substring(0, s.length() - ".nutshell".length());
        }
        s = BRACKET_TID.matcher(s).replaceAll(" ");
        s = s.replace('_', ' ').replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? fileName : s;
    }

    public static String normalizeTitleForDedup(String title) {
        if (title == null) return "";
        String s = title.toLowerCase(Locale.US);
        s = s.replace("the legend of zelda:", "").replace("the legend of zelda", "");
        s = s.replace("remastered", "").replace("deluxe", "");
        s = s.replaceAll("[^a-z0-9]+", " ").trim();
        return s;
    }

    private static String sanitizeSlug(String title) {
        if (title == null) return "";
        String s = title.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "_");
        s = s.replaceAll("^_+|_+$", "");
        if (s.length() > 48) s = s.substring(0, 48);
        return s;
    }

    private static String resolvePrimaryPath(Uri treeUri) {
        try {
            String docId = DocumentsContract.getTreeDocumentId(treeUri);
            if (docId != null && docId.startsWith("primary:")) {
                String rel = docId.substring("primary:".length());
                return rel.isEmpty() ? "/sdcard" : ("/sdcard/" + rel);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    public static Intent buildPeanutsLaunchIntent(String romPath) {
        int baseFlags = Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP;
        if (romPath != null && romPath.startsWith(TID_PREFIX)) {
            String tid = romPath.substring(TID_PREFIX.length()).trim();
            Intent i = new Intent();
            i.setComponent(new ComponentName(PEANUTS_PKG, PEANUTS_LAUNCH_ACTIVITY));
            i.putExtra("title_id", tid);
            i.addFlags(baseFlags);
            return i;
        }
        if (romPath != null && romPath.startsWith("content://")) {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setComponent(new ComponentName(PEANUTS_PKG, PEANUTS_OPEN_ACTIVITY));
            i.setDataAndType(Uri.parse(romPath), "*/*");
            i.addFlags(baseFlags | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            return i;
        }
        Intent i = new Intent();
        i.setComponent(new ComponentName(PEANUTS_PKG, PEANUTS_LAUNCH_ACTIVITY));
        i.putExtra("game", romPath != null ? romPath : "");
        i.addFlags(baseFlags);
        return i;
    }
}
