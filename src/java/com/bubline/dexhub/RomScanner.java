package com.bubline.dexhub;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.Log;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class RomScanner {

    private static final String TAG = "DreamDeckRomScan";
    public static final String DOLPHIN_PKG = "org.dolphinemu.dolphinemu";
    public static final String DOLPHIN_MAIN_ACTIVITY = "org.dolphinemu.dolphinemu.ui.main.MainActivity";

    private static final int MAX_DEPTH = 2;
    private static final int MAX_ROMS = 200;

    private static final Set<String> DOLPHIN_EXTS = new HashSet<String>(Arrays.asList(
        ".rvz", ".iso", ".wbfs", ".gcm", ".ciso", ".gcz", ".wia", ".dol", ".elf"
    ));

    private static final String[] DEFAULT_DIRS = {
        "/sdcard/ROMs/Wii",
        "/sdcard/ROMs/GC",
        "/sdcard/ROMs/GameCube",
        "/sdcard/ROMs/Dolphin"
    };

    public static class RomEntry {
        public final String id;
        public final String title;
        public final String romPath;
        public final String emulatorPkg;
        public final String tag;

        public RomEntry(String id, String title, String romPath, String emulatorPkg, String tag) {
            this.id = id;
            this.title = title;
            this.romPath = romPath;
            this.emulatorPkg = emulatorPkg;
            this.tag = tag;
        }
    }

    public static List<RomEntry> scanDolphinRoms(Context ctx) {
        List<RomEntry> out = new ArrayList<RomEntry>();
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

        for (String path : dirsToScan) {
            if (out.size() >= MAX_ROMS) break;
            if (path.startsWith("content://")) {
                try {
                    Uri treeUri = Uri.parse(path);
                    String primary = resolvePrimaryPath(treeUri);
                    if (primary != null) {
                        File pDir = new File(primary);
                        if (pDir.exists() && pDir.isDirectory() && pDir.listFiles() != null) {
                            scanDir(pDir, 0, seenPaths, out);
                            continue;
                        }
                    }
                    String rootDocId = DocumentsContract.getTreeDocumentId(treeUri);
                    scanDocumentTree(ctx, treeUri, rootDocId, 0, seenPaths, out);
                } catch (Throwable t) {
                    Log.w(TAG, "Error scanning tree URI " + path + ": " + t.getMessage());
                }
                continue;
            }
            File dir = new File(path);
            if (!dir.exists() || !dir.isDirectory()) continue;
            try {
                scanDir(dir, 0, seenPaths, out);
            } catch (Throwable t) {
                Log.w(TAG, "Error scanning " + path + ": " + t.getMessage());
            }
        }

        Collections.sort(out, new Comparator<RomEntry>() {
            @Override
            public int compare(RomEntry a, RomEntry b) {
                return a.title.compareToIgnoreCase(b.title);
            }
        });
        return out;
    }

    private static void scanDir(File dir, int depth, Set<String> seenPaths, List<RomEntry> out) {
        if (depth > MAX_DEPTH || out.size() >= MAX_ROMS) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        Arrays.sort(files);
        for (File f : files) {
            if (out.size() >= MAX_ROMS) break;
            if (f == null) continue;
            String name = f.getName();
            if (name.startsWith(".")) continue;
            if (f.isDirectory()) {
                if (depth < MAX_DEPTH) {
                    scanDir(f, depth + 1, seenPaths, out);
                }
                continue;
            }
            if (!f.isFile()) continue;
            String low = name.toLowerCase(Locale.US);
            int dot = low.lastIndexOf('.');
            if (dot <= 0) continue;
            String ext = low.substring(dot);
            if (!DOLPHIN_EXTS.contains(ext)) continue;

            String canon;
            try {
                canon = f.getCanonicalPath();
            } catch (Throwable t) {
                canon = f.getAbsolutePath();
            }
            if (!seenPaths.add(canon)) continue;

            String title = cleanRomTitle(name);
            String slug = sanitizeSlug(title);
            if (slug.isEmpty()) slug = Integer.toHexString(canon.hashCode());
            String id = "rom_dolphin_" + slug;
            out.add(new RomEntry(id, title, canon, DOLPHIN_PKG, "DOLPHIN"));
        }
    }

    public static String cleanRomTitle(String fileName) {
        if (fileName == null) return "";
        String s = fileName;
        int dot = s.lastIndexOf('.');
        if (dot > 0) s = s.substring(0, dot);
        // Strip bracketed and parenthesized region/revision tags like (USA), [!], (Rev 1)
        s = s.replaceAll("\\([^)]*\\)", " ");
        s = s.replaceAll("\\[[^\\]]*\\]", " ");
        s = s.replace('_', ' ');
        s = s.replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? fileName : s;
    }

    private static String sanitizeSlug(String title) {
        if (title == null) return "";
        String s = title.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "_");
        s = s.replaceAll("^_+|_+$", "");
        if (s.length() > 48) s = s.substring(0, 48);
        return s;
    }

    public static String formatFolderLabel(String stored) {
        if (stored == null || stored.isEmpty()) return "";
        if (!stored.startsWith("content://")) return stored;
        try {
            String docId = DocumentsContract.getTreeDocumentId(Uri.parse(stored));
            if (docId == null || docId.isEmpty()) return stored;
            int colon = docId.indexOf(':');
            if (colon < 0) return docId;
            String vol = docId.substring(0, colon);
            String rel = docId.substring(colon + 1);
            String label = "primary".equalsIgnoreCase(vol) ? "Internal Storage" : vol;
            return rel.isEmpty() ? label : (label + " / " + rel);
        } catch (Throwable t) {
            return stored;
        }
    }

    private static String resolvePrimaryPath(Uri treeUri) {
        try {
            String docId = DocumentsContract.getTreeDocumentId(treeUri);
            if (docId == null) return null;
            if (docId.startsWith("primary:")) {
                String rel = docId.substring("primary:".length());
                return rel.isEmpty() ? "/sdcard" : ("/sdcard/" + rel);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void scanDocumentTree(Context ctx, Uri treeUri, String parentDocId,
                                         int depth, Set<String> seenPaths, List<RomEntry> out) {
        if (depth > MAX_DEPTH || out.size() >= MAX_ROMS || parentDocId == null) return;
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
            while (c.moveToNext() && out.size() < MAX_ROMS) {
                String docId = c.getString(0);
                String name = c.getString(1);
                String mime = c.getString(2);
                if (docId == null || name == null || name.startsWith(".")) continue;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    if (depth < MAX_DEPTH) {
                        scanDocumentTree(ctx, treeUri, docId, depth + 1, seenPaths, out);
                    }
                    continue;
                }
                String low = name.toLowerCase(Locale.US);
                int dot = low.lastIndexOf('.');
                if (dot <= 0) continue;
                String ext = low.substring(dot);
                if (!DOLPHIN_EXTS.contains(ext)) continue;

                Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                String uriStr = docUri.toString();
                if (!seenPaths.add(uriStr)) continue;

                String title = cleanRomTitle(name);
                String slug = sanitizeSlug(title);
                if (slug.isEmpty()) slug = Integer.toHexString(uriStr.hashCode());
                String id = "rom_dolphin_" + slug;
                out.add(new RomEntry(id, title, uriStr, DOLPHIN_PKG, "DOLPHIN"));
            }
        } catch (Throwable t) {
            Log.w(TAG, "SAF query failed for " + parentDocId + ": " + t.getMessage());
        } finally {
            if (c != null) {
                try { c.close(); } catch (Throwable ignored) {}
            }
        }
    }

    public static Intent buildDolphinLaunchIntent(String romPath) {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.setComponent(new ComponentName(DOLPHIN_PKG, DOLPHIN_MAIN_ACTIVITY));
        intent.putExtra("AutoStartFile", romPath);
        int flags = Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP;
        if (romPath != null && romPath.startsWith("content://")) {
            flags |= Intent.FLAG_GRANT_READ_URI_PERMISSION;
        }
        intent.addFlags(flags);
        return intent;
    }
}
