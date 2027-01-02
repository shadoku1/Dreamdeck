package com.bubline.dexhub;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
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

/**
 * Multi-emulator ROM scanner & direct launcher supporting Dolphin (Wii/GC), PPSSPP (PSP),
 * DuckStation (PS1), NetherSX2/AetherSX2 (PS2), Azahar/Citra (3DS), melonDS/DraStic (NDS),
 * Yuzu/Eden/Sudachi/Citron (Switch), and RetroArch (NES/SNES/GBA/GBC/GB/N64/Genesis/SMS/PCE).
 */
public class RomScanner {

    private static final String TAG = "DreamDeckRomScan";
    public static final String DOLPHIN_PKG = "org.dolphinemu.dolphinemu";
    public static final String DOLPHIN_MAIN_ACTIVITY = "org.dolphinemu.dolphinemu.ui.main.MainActivity";

    private static final int MAX_DEPTH = 3;
    private static final int MAX_ROMS = 350;

    public static class EmuProfile {
        public final String tag;
        public final String idPrefix;
        public final String[] packages;
        public final String[] folderHints;
        public final Set<String> exts;
        public final int ssSystemId;
        public final int accentColor;

        EmuProfile(String tag, String idPrefix, String[] packages, String[] folderHints,
                   String[] exts, int ssSystemId, int accentColor) {
            this.tag = tag;
            this.idPrefix = idPrefix;
            this.packages = packages;
            this.folderHints = folderHints;
            this.exts = new HashSet<String>(Arrays.asList(exts));
            this.ssSystemId = ssSystemId;
            this.accentColor = accentColor;
        }
    }

    public static final EmuProfile[] PROFILES = {
        new EmuProfile("DOLPHIN", "rom_dolphin_",
            new String[] { DOLPHIN_PKG },
            new String[] { "wii", "gc", "gamecube", "dolphin" },
            new String[] { ".rvz", ".wbfs", ".gcm", ".ciso", ".gcz", ".wia", ".dol", ".elf", ".iso" },
            16, 0xFF38BDF8),
        new EmuProfile("PSP", "rom_psp_",
            new String[] { "org.ppsspp.ppssppgold", "org.ppsspp.ppsspp" },
            new String[] { "psp", "ppsspp" },
            new String[] { ".cso", ".pbp", ".iso", ".chd" },
            61, 0xFF60A5FA),
        new EmuProfile("PS2", "rom_ps2_",
            new String[] { "xyz.aethersx2.android", "xyz.aethersx2.tturnip", "xyz.aethersx2.cturnip" },
            new String[] { "ps2", "aethersx2", "nethersx2" },
            new String[] { ".chd", ".iso", ".cso", ".gz", ".bin" },
            58, 0xFF818CF8),
        new EmuProfile("PS1", "rom_ps1_",
            new String[] { "com.github.stenzek.duckstation" },
            new String[] { "ps1", "psx", "duckstation" },
            new String[] { ".chd", ".cue", ".m3u", ".pbp", ".iso", ".bin" },
            57, 0xFF94A3B8),
        new EmuProfile("3DS", "rom_3ds_",
            new String[] { "org.azahar_emu.azahar", "io.github.azaharplus.android", "io.github.lime3ds.android", "org.citra.citra_emu", "org.citra.citra_emu.canary", "org.citra.emu" },
            new String[] { "3ds", "citra", "azahar", "lime3ds" },
            new String[] { ".3ds", ".cci", ".cxi", ".zcci" },
            17, 0xFFFB7185),
        new EmuProfile("NDS", "rom_nds_",
            new String[] { "me.magnum.melonds", "me.magnum.melonds.nightly", "me.magnum.melondualds", "com.dsemu.drastic" },
            new String[] { "nds", "ds", "melonds", "drastic" },
            new String[] { ".nds" },
            15, 0xFFA78BFA),
        new EmuProfile("SWITCH", "rom_switch_",
            new String[] { "dev.eden.eden_emulator", "dev.eden.eden_emulator.nightly", "org.sudachi.sudachi_emu", "org.sudachi.sudachi_emu.ea", "org.citron.citron_emu", "org.yuzu.yuzu_emu" },
            new String[] { "switch", "ns", "yuzu", "eden", "sudachi", "citron" },
            new String[] { ".nsp", ".xci", ".nca", ".nro" },
            225, 0xFFEF4444),
        new EmuProfile("GBA", "rom_gba_",
            new String[] { "com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32" },
            new String[] { "gba", "gameboyadvance" },
            new String[] { ".gba" },
            12, 0xFF8B5CF6),
        new EmuProfile("GBC", "rom_gbc_",
            new String[] { "com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32" },
            new String[] { "gbc", "gb", "gameboy" },
            new String[] { ".gbc", ".gb" },
            10, 0xFF10B981),
        new EmuProfile("SNES", "rom_snes_",
            new String[] { "com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32" },
            new String[] { "snes", "sfc", "supernintendo" },
            new String[] { ".sfc", ".smc" },
            4, 0xFFC084FC),
        new EmuProfile("NES", "rom_nes_",
            new String[] { "com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32" },
            new String[] { "nes", "famicom" },
            new String[] { ".nes" },
            3, 0xFFF43F5E),
        new EmuProfile("N64", "rom_n64_",
            new String[] { "com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32" },
            new String[] { "n64", "nintendo64" },
            new String[] { ".n64", ".z64", ".v64" },
            14, 0xFFF59E0B),
        new EmuProfile("GENESIS", "rom_gen_",
            new String[] { "com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32" },
            new String[] { "genesis", "megadrive", "md" },
            new String[] { ".md", ".gen", ".smd" },
            1, 0xFF3B82F6),
        new EmuProfile("PCE", "rom_pce_",
            new String[] { "com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32" },
            new String[] { "pce", "tg16", "turbografx" },
            new String[] { ".pce" },
            31, 0xFFFB923C)
    };

    private static final String[] DEFAULT_DIRS = {
        "/sdcard/ROMs",
        "/sdcard/ROMS",
        "/sdcard/Download/ROMS",
        "/sdcard/Download/ROMs",
        "/sdcard/Download/Roms",
        "/sdcard/Games/ROMs",
        "/sdcard/Games",
        "/sdcard/ROMs/Wii",
        "/sdcard/ROMs/GC",
        "/sdcard/ROMs/GameCube",
        "/sdcard/ROMs/Dolphin",
        "/sdcard/ROMs/PSP",
        "/sdcard/ROMs/PS2",
        "/sdcard/ROMs/PS1",
        "/sdcard/ROMs/PSX",
        "/sdcard/ROMs/3DS",
        "/sdcard/ROMs/NDS",
        "/sdcard/ROMs/Switch",
        "/sdcard/ROMs/GBA",
        "/sdcard/ROMs/GBC",
        "/sdcard/ROMs/GB",
        "/sdcard/ROMs/SNES",
        "/sdcard/ROMs/NES",
        "/sdcard/ROMs/N64",
        "/sdcard/ROMs/Genesis",
        "/sdcard/ROMs/MegaDrive"
    };

    public static class RomEntry {
        public final String id;
        public final String title;
        public final String romPath;
        public final String emulatorPkg;
        public final String tag;
        public final int ssSystemId;
        public final int accentColor;

        public RomEntry(String id, String title, String romPath, String emulatorPkg,
                        String tag, int ssSystemId, int accentColor) {
            this.id = id;
            this.title = title;
            this.romPath = romPath;
            this.emulatorPkg = emulatorPkg;
            this.tag = tag;
            this.ssSystemId = ssSystemId;
            this.accentColor = accentColor;
        }
    }

    public static int guessScreenScraperSystemId(String pkg, String tag, String romPath) {
        if (pkg != null) {
            String lp = pkg.trim().toLowerCase(Locale.US);
            if (lp.equals("com.mhgu.recomp")) return 225;
            if (lp.equals("com.linkzenic.soh") || lp.contains("2ship")) return 14;
            if (lp.equals("org.wwhdrecomp.wwhd")) return 18;
            if (lp.equals("com.bubline.mkwdeluxex")) return 16;
            if (lp.equals("com.bubline.totk")
                || lp.equals("com.bubline.smo")
                || lp.equals("com.bubline.metroidprime")
                || lp.equals("com.bubline.burnout")
                || lp.equals("com.bubline.mcd2")) {
                return 225;
            }
        }
        return guessScreenScraperSystemId(tag, romPath);
    }

    public static int guessScreenScraperSystemId(String tag, String romPath) {
        if (tag != null) {
            String up = tag.trim().toUpperCase(Locale.US);
            if (up.contains("PEANUTS")) return 225;
            if (up.contains("GC") || up.contains("GAMECUBE")) return 13;
            if (up.contains("WII") || up.equals("DOLPHIN")) {
                if (romPath != null && romPath.toLowerCase(Locale.US).endsWith(".gcm")) return 13;
                return 16;
            }
            for (EmuProfile p : PROFILES) {
                if (p.tag.equals(up)) return p.ssSystemId;
            }
        }
        if (romPath != null) {
            String low = romPath.toLowerCase(Locale.US);
            for (EmuProfile p : PROFILES) {
                for (String ext : p.exts) {
                    if (!ext.equals(".iso") && !ext.equals(".chd") && !ext.equals(".bin") && !ext.equals(".pbp") && low.endsWith(ext)) {
                        return p.ssSystemId;
                    }
                }
            }
        }
        return 0;
    }

    public static List<RomEntry> scanDolphinRoms(Context ctx) {
        return scanAllRoms(ctx);
    }

    public static List<RomEntry> scanAllRoms(Context ctx) {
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
                            scanDir(ctx, pDir, 0, seenPaths, out);
                            continue;
                        }
                    }
                    String rootDocId = DocumentsContract.getTreeDocumentId(treeUri);
                    scanDocumentTree(ctx, treeUri, rootDocId, formatFolderLabel(path), 0, seenPaths, out);
                } catch (Throwable t) {
                    Log.w(TAG, "Error scanning tree URI " + path + ": " + t.getMessage());
                }
                continue;
            }
            File dir = new File(path);
            if (!dir.exists() || !dir.isDirectory()) continue;
            try {
                scanDir(ctx, dir, 0, seenPaths, out);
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

    private static EmuProfile matchProfile(String folderHint, String ext) {
        if (ext == null || ext.isEmpty()) return null;
        String lowFolder = (folderHint != null) ? folderHint.toLowerCase(Locale.US) : "";

        // 1) Strongest match: folder path explicitly names a system AND extension matches
        for (EmuProfile p : PROFILES) {
            if (!p.exts.contains(ext)) continue;
            for (String hint : p.folderHints) {
                if (containsWord(lowFolder, hint)) {
                    return p;
                }
            }
        }

        // 2) Unique extension match (unambiguous across systems)
        EmuProfile singleMatch = null;
        int count = 0;
        for (EmuProfile p : PROFILES) {
            if (p.exts.contains(ext)) {
                singleMatch = p;
                count++;
            }
        }
        if (count == 1) return singleMatch;

        // 3) Ambiguous extension (.iso/.chd/.bin/.pbp) without folder hint: default to Dolphin for .iso, PPSSPP for .pbp, DuckStation for .chd
        if (".iso".equals(ext)) return PROFILES[0];
        if (".pbp".equals(ext)) return PROFILES[1];
        if (".chd".equals(ext)) return PROFILES[3];
        return null;
    }

    private static boolean containsWord(String text, String word) {
        if (text.isEmpty() || word.isEmpty()) return false;
        String padded = "/" + text.replace('\\', '/').replace('_', '/').replace('-', '/').replace(' ', '/') + "/";
        return padded.contains("/" + word + "/");
    }

    private static String pickInstalledPackage(Context ctx, String[] candidates) {
        if (candidates == null || candidates.length == 0) return null;
        PackageManager pm = ctx.getPackageManager();
        for (String pkg : candidates) {
            try {
                if (pm.getLaunchIntentForPackage(pkg) != null) return pkg;
            } catch (Throwable ignored) {}
        }
        return candidates[0];
    }

    private static void scanDir(Context ctx, File dir, int depth, Set<String> seenPaths, List<RomEntry> out) {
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
                    scanDir(ctx, f, depth + 1, seenPaths, out);
                }
                continue;
            }
            if (!f.isFile()) continue;
            String low = name.toLowerCase(Locale.US);
            int dot = low.lastIndexOf('.');
            if (dot <= 0) continue;
            String ext = low.substring(dot);

            EmuProfile prof = matchProfile(dir.getAbsolutePath(), ext);
            if (prof == null) continue;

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
            String id = prof.idPrefix + slug;
            int ssId = prof.ssSystemId;
            if ("DOLPHIN".equals(prof.tag) && (containsWord(dir.getAbsolutePath().toLowerCase(Locale.US), "gc")
                || containsWord(dir.getAbsolutePath().toLowerCase(Locale.US), "gamecube")
                || ".gcm".equals(ext))) {
                ssId = 13;
            }
            String emuPkg = pickInstalledPackage(ctx, prof.packages);
            out.add(new RomEntry(id, title, canon, emuPkg, prof.tag, ssId, prof.accentColor));
        }
    }

    public static String cleanRomTitle(String fileName) {
        if (fileName == null) return "";
        String s = fileName;
        int dot = s.lastIndexOf('.');
        if (dot > 0) s = s.substring(0, dot);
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

    private static void scanDocumentTree(Context ctx, Uri treeUri, String parentDocId, String folderHint,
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
                        scanDocumentTree(ctx, treeUri, docId, folderHint + "/" + name, depth + 1, seenPaths, out);
                    }
                    continue;
                }
                String low = name.toLowerCase(Locale.US);
                int dot = low.lastIndexOf('.');
                if (dot <= 0) continue;
                String ext = low.substring(dot);
                EmuProfile prof = matchProfile(folderHint, ext);
                if (prof == null) continue;

                Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                String uriStr = docUri.toString();
                if (!seenPaths.add(uriStr)) continue;

                String title = cleanRomTitle(name);
                String slug = sanitizeSlug(title);
                if (slug.isEmpty()) slug = Integer.toHexString(uriStr.hashCode());
                String id = prof.idPrefix + slug;
                String emuPkg = pickInstalledPackage(ctx, prof.packages);
                out.add(new RomEntry(id, title, uriStr, emuPkg, prof.tag, prof.ssSystemId, prof.accentColor));
            }
        } catch (Throwable t) {
            Log.w(TAG, "SAF query failed for " + parentDocId + ": " + t.getMessage());
        } finally {
            if (c != null) {
                try { c.close(); } catch (Throwable ignored) {}
            }
        }
    }

    public static boolean isSupportedRomFileName(String fileName) {
        if (fileName == null || fileName.isEmpty()) return false;
        String low = fileName.toLowerCase(Locale.US);
        int dot = low.lastIndexOf('.');
        if (dot <= 0) return false;
        String ext = low.substring(dot);
        for (EmuProfile p : PROFILES) {
            if (p.exts.contains(ext)) return true;
        }
        return false;
    }

    private static Uri resolveShareableUri(String romPath) {
        if (romPath == null || romPath.isEmpty()) return null;
        if (romPath.startsWith("content://")) {
            return Uri.parse(romPath);
        }
        return RomFileProvider.getUriForFile(new File(romPath));
    }

    private static void grantRead(Context ctx, String targetPkg, Uri uri) {
        if (ctx == null || targetPkg == null || targetPkg.isEmpty() || uri == null) return;
        try {
            ctx.grantUriPermission(targetPkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {}
    }

    private static ComponentName resolveEmulatorComponent(Context ctx, String pkg, String... activityCandidates) {
        if (pkg == null || pkg.isEmpty() || activityCandidates == null || activityCandidates.length == 0) {
            return null;
        }
        if (ctx == null) {
            return new ComponentName(pkg, activityCandidates[0]);
        }
        PackageManager pm = ctx.getPackageManager();
        for (String cls : activityCandidates) {
            if (cls == null || cls.isEmpty()) continue;
            ComponentName cn = new ComponentName(pkg, cls);
            try {
                if (pm.getActivityInfo(cn, 0) != null) return cn;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static String resolveFilesystemPath(String romPath) {
        if (romPath == null || !romPath.startsWith("content://")) return romPath;
        try {
            String docId = DocumentsContract.getDocumentId(Uri.parse(romPath));
            if (docId != null) {
                if (docId.startsWith("primary:")) {
                    return "/storage/emulated/0/" + docId.substring("primary:".length());
                }
                int colon = docId.indexOf(':');
                if (colon > 0 && colon < docId.length() - 1) {
                    return "/storage/" + docId.substring(0, colon) + "/" + docId.substring(colon + 1);
                }
            }
        } catch (Throwable ignored) {}
        return romPath;
    }

    public static Intent buildDolphinLaunchIntent(String romPath) {
        return buildLaunchIntent(null, DOLPHIN_PKG, romPath, "DOLPHIN");
    }

    public static Intent buildLaunchIntent(String emulatorPkg, String romPath, String tag) {
        return buildLaunchIntent(null, emulatorPkg, romPath, tag);
    }

    public static Intent buildLaunchIntent(Context ctx, String emulatorPkg, String romPath, String tag) {
        String pkg = (emulatorPkg != null && !emulatorPkg.isEmpty()) ? emulatorPkg : DOLPHIN_PKG;
        Uri contentUri = resolveShareableUri(romPath);
        Uri uri = (contentUri != null)
            ? contentUri
            : Uri.fromFile(new File(romPath != null ? romPath : ""));
        boolean isContent = contentUri != null;
        int baseFlags = Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
            | (isContent ? Intent.FLAG_GRANT_READ_URI_PERMISSION : 0);
        int clearFlags = Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK
            | Intent.FLAG_ACTIVITY_CLEAR_TOP | (isContent ? Intent.FLAG_GRANT_READ_URI_PERMISSION : 0);

        // Peanuts Native (.nutshell Title ID or .nup direct launch)
        if (pkg.contains("peanuts") || (romPath != null && romPath.startsWith(PeanutsManager.TID_PREFIX))) {
            return PeanutsManager.buildPeanutsLaunchIntent(romPath);
        }
        // Dolphin (Wii / GC)
        if (pkg.contains("dolphinemu")) {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setComponent(new ComponentName(DOLPHIN_PKG, DOLPHIN_MAIN_ACTIVITY));
            if (contentUri != null) {
                intent.setData(contentUri);
                grantRead(ctx, DOLPHIN_PKG, contentUri);
            }
            intent.putExtra("AutoStartFile", contentUri != null ? contentUri.toString() : romPath);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK
                | (isContent ? Intent.FLAG_GRANT_READ_URI_PERMISSION : 0));
            return intent;
        }
        // PPSSPP (PSP)
        if (pkg.contains("ppsspp")) {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.addCategory(Intent.CATEGORY_DEFAULT);
            intent.setComponent(new ComponentName(pkg, "org.ppsspp.ppsspp.PpssppActivity"));
            intent.setData(uri);
            grantRead(ctx, pkg, contentUri);
            intent.addFlags(clearFlags);
            return intent;
        }
        // DuckStation (PS1)
        if (pkg.contains("duckstation")) {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.setComponent(new ComponentName(pkg, "com.github.stenzek.duckstation.EmulationActivity"));
            intent.putExtra("bootPath", contentUri != null ? contentUri.toString() : romPath);
            intent.setData(uri);
            grantRead(ctx, pkg, contentUri);
            intent.addFlags(clearFlags);
            return intent;
        }
        // NetherSX2 / AetherSX2 (PS2)
        if (pkg.contains("aethersx2")) {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.setComponent(new ComponentName(pkg, "xyz.aethersx2.android.EmulationActivity"));
            intent.putExtra("bootPath", contentUri != null ? contentUri.toString() : romPath);
            intent.setData(uri);
            grantRead(ctx, pkg, contentUri);
            intent.addFlags(clearFlags);
            return intent;
        }
        // Azahar / AzaharPlus / Lime3DS / Citra (3DS)
        if (pkg.contains("azahar") || pkg.contains("lime3ds") || pkg.contains("citra")) {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            ComponentName cn = resolveEmulatorComponent(ctx, pkg,
                "org.citra.citra_emu.activities.EmulationActivity",
                pkg + ".activities.EmulationActivity",
                "org.citra.emu.ui.EmulationActivity");
            if (cn != null) {
                intent.setComponent(cn);
            } else {
                intent.setPackage(pkg);
            }
            if ("org.citra.emu".equals(pkg)) {
                intent.putExtra("GamePath", resolveFilesystemPath(romPath));
            }
            intent.setData(uri);
            grantRead(ctx, pkg, contentUri);
            intent.addFlags(clearFlags);
            return intent;
        }
        // melonDS / melonDualDS (NDS)
        if (pkg.contains("melonds") || pkg.contains("melondualds")) {
            Intent intent = new Intent(pkg + ".LAUNCH_ROM");
            ComponentName cn = resolveEmulatorComponent(ctx, pkg,
                "me.magnum.melonds.ui.emulator.EmulatorActivity");
            if (cn != null) {
                intent.setComponent(cn);
            } else {
                intent.setPackage(pkg);
            }
            intent.setData(uri);
            intent.putExtra("uri", contentUri != null ? contentUri.toString() : romPath);
            grantRead(ctx, pkg, contentUri);
            intent.addFlags(baseFlags);
            return intent;
        }
        // DraStic (NDS)
        if (pkg.contains("drastic")) {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            ComponentName cn = resolveEmulatorComponent(ctx, pkg,
                "com.dsemu.drastic.DraSticActivity");
            if (cn != null) {
                intent.setComponent(cn);
            } else {
                intent.setPackage(pkg);
            }
            intent.setData(uri);
            String rawPath = resolveFilesystemPath(romPath);
            if (rawPath != null && !rawPath.isEmpty()) {
                intent.putExtra("GAMEPATH", rawPath);
            }
            grantRead(ctx, pkg, contentUri);
            intent.addFlags(clearFlags);
            return intent;
        }
        // Yuzu / Eden / Sudachi / Citron (Switch)
        if (pkg.contains("yuzu") || pkg.contains("eden") || pkg.contains("sudachi") || pkg.contains("citron")) {
            ComponentName cn = resolveEmulatorComponent(ctx, pkg,
                "org.yuzu.yuzu_emu.activities.EmulationActivity",
                "org.sudachi.sudachi_emu.activities.EmulationActivity",
                "org.citron.citron_emu.activities.EmulationActivity",
                pkg + ".activities.EmulationActivity");
            String action = (cn != null && (pkg.contains("eden") || pkg.contains("sudachi") || pkg.contains("yuzu")))
                ? "android.nfc.action.TECH_DISCOVERED"
                : Intent.ACTION_VIEW;
            Intent intent = new Intent(action);
            if (cn != null) {
                intent.setComponent(cn);
            } else {
                intent.setPackage(pkg);
            }
            intent.setData(uri);
            grantRead(ctx, pkg, contentUri);
            intent.addFlags(clearFlags);
            return intent;
        }
        // RetroArch (retro systems)
        if (pkg.contains("retroarch")) {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.setComponent(new ComponentName(pkg, "com.retroarch.browser.retroactivity.RetroActivityFuture"));
            intent.putExtra("ROM", resolveFilesystemPath(romPath));
            intent.putExtra("CONFIGFILE", "/storage/emulated/0/Android/data/" + pkg + "/files/retroarch.cfg");
            String core = retroArchCoreForTag(tag);
            if (!core.isEmpty()) {
                intent.putExtra("LIBRETRO", "/data/data/" + pkg + "/cores/" + core);
            }
            intent.addFlags(baseFlags);
            return intent;
        }

        // Generic fallback
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setPackage(pkg);
        intent.setDataAndType(uri, "*/*");
        grantRead(ctx, pkg, contentUri);
        intent.addFlags(baseFlags);
        return intent;
    }

    private static String retroArchCoreForTag(String tag) {
        if (tag == null) return "";
        String u = tag.toUpperCase(Locale.US);
        if ("GBA".equals(u)) return "mgba_libretro_android.so";
        if ("GBC".equals(u) || "GB".equals(u)) return "gambatte_libretro_android.so";
        if ("SNES".equals(u)) return "snes9x_libretro_android.so";
        if ("NES".equals(u)) return "nestopia_libretro_android.so";
        if ("N64".equals(u)) return "mupen64plus_next_gles3_libretro_android.so";
        if ("GENESIS".equals(u)) return "genesis_plus_gx_libretro_android.so";
        if ("PCE".equals(u)) return "mednafen_pce_fast_libretro_android.so";
        return "";
    }
}
