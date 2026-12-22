package com.bubline.dexhub;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.Locale;

/**
 * Read-only ContentProvider that safely exposes local ROM files over content:// URIs
 * so scoped-storage emulators (such as Dolphin on Android 11-17) can open them via
 * ContentResolver without requiring raw filesystem permissions.
 */
public class RomFileProvider extends ContentProvider {

    public static final String AUTHORITY = "com.bubline.dexhub.romprovider";
    private static final String PATH_ROM = "rom";
    private static final String MIME_OCTET_STREAM = "application/octet-stream";

    private static final String[] DEFAULT_PROJECTION = {
        OpenableColumns.DISPLAY_NAME,
        OpenableColumns.SIZE,
        DocumentsContract.Document.COLUMN_MIME_TYPE
    };

    public static Uri getUriForFile(File file) {
        if (file == null) return null;
        File canon;
        try {
            canon = file.getCanonicalFile();
        } catch (Throwable t) {
            canon = file.getAbsoluteFile();
        }
        String path = canon.getPath().replace('\\', '/');

        String spec = buildSpecFromPath(path);
        if (spec == null || spec.isEmpty()) return null;

        // Single-segment appendPath encodes ':' as %3A and '/' as %2F with zero '/'
        // after the last '%', keeping Dolphin's ContentHandler.unmangle() intact and
        // ensuring isTreeUri() evaluates to false.
        return new Uri.Builder()
            .scheme("content")
            .authority(AUTHORITY)
            .appendPath(PATH_ROM)
            .appendPath(spec)
            .build();
    }

    private static String buildSpecFromPath(String path) {
        String primaryRoot;
        try {
            primaryRoot = Environment.getExternalStorageDirectory().getCanonicalPath().replace('\\', '/');
        } catch (Throwable t) {
            primaryRoot = Environment.getExternalStorageDirectory().getAbsolutePath().replace('\\', '/');
        }
        if (primaryRoot.endsWith("/")) {
            primaryRoot = primaryRoot.substring(0, primaryRoot.length() - 1);
        }

        if (path.startsWith(primaryRoot + "/")) {
            String rel = path.substring(primaryRoot.length() + 1);
            if (!rel.isEmpty()) return "primary:" + rel;
        }
        if (path.startsWith("/sdcard/")) {
            String rel = path.substring("/sdcard/".length());
            if (!rel.isEmpty()) return "primary:" + rel;
        }
        if (path.startsWith("/storage/emulated/0/")) {
            String rel = path.substring("/storage/emulated/0/".length());
            if (!rel.isEmpty()) return "primary:" + rel;
        }
        if (path.startsWith("/storage/")) {
            String rest = path.substring("/storage/".length());
            int slash = rest.indexOf('/');
            if (slash > 0 && slash < rest.length() - 1) {
                String vol = rest.substring(0, slash);
                String rel = rest.substring(slash + 1);
                if (isValidVolumeName(vol) && !rel.isEmpty()) {
                    return vol + ":" + rel;
                }
            }
        }
        return null;
    }

    private static boolean isValidVolumeName(String vol) {
        if (vol == null || vol.isEmpty()) return false;
        for (int i = 0; i < vol.length(); i++) {
            char c = vol.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z')
                || (c >= 'a' && c <= 'z')
                || (c >= '0' && c <= '9')
                || c == '.' || c == '_' || c == '-';
            if (!ok) return false;
        }
        return !".".equals(vol) && !"..".equals(vol);
    }

    private static File resolveFile(Uri uri) {
        if (uri == null || !AUTHORITY.equals(uri.getAuthority())) return null;
        List<String> segments = uri.getPathSegments();
        if (segments == null || segments.size() != 2 || !PATH_ROM.equals(segments.get(0))) {
            return null;
        }
        String spec = segments.get(1);
        if (spec == null) return null;
        int colon = spec.indexOf(':');
        if (colon <= 0 || colon >= spec.length() - 1) return null;

        String vol = spec.substring(0, colon);
        String rel = spec.substring(colon + 1);
        if (!isValidVolumeName(vol) || rel.isEmpty() || rel.startsWith("/")) {
            return null;
        }

        try {
            File baseDir = "primary".equals(vol)
                ? Environment.getExternalStorageDirectory().getCanonicalFile()
                : new File("/storage", vol).getCanonicalFile();
            File target = new File(baseDir, rel).getCanonicalFile();

            String basePath = baseDir.getPath();
            String targetPath = target.getPath();
            if (!targetPath.startsWith(basePath + File.separator)) {
                return null;
            }

            String lowNorm = targetPath.replace('\\', '/').toLowerCase(Locale.US);
            if (lowNorm.contains("/android/data/") || lowNorm.contains("/android/obb/")) {
                return null;
            }
            if (!target.exists() || !target.isFile()) {
                return null;
            }
            if (!RomScanner.isSupportedRomFileName(target.getName())) {
                return null;
            }
            return target;
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        String[] cols = (projection != null && projection.length > 0) ? projection : DEFAULT_PROJECTION;
        MatrixCursor cursor = new MatrixCursor(cols, 1);
        File f = resolveFile(uri);
        if (f == null) {
            return cursor;
        }
        Object[] row = new Object[cols.length];
        String docId = uri.getPathSegments().get(1);
        for (int i = 0; i < cols.length; i++) {
            String col = cols[i];
            if (OpenableColumns.DISPLAY_NAME.equals(col) || DocumentsContract.Document.COLUMN_DISPLAY_NAME.equals(col)) {
                row[i] = f.getName();
            } else if (OpenableColumns.SIZE.equals(col) || DocumentsContract.Document.COLUMN_SIZE.equals(col)) {
                row[i] = Long.valueOf(f.length());
            } else if (DocumentsContract.Document.COLUMN_MIME_TYPE.equals(col)) {
                row[i] = MIME_OCTET_STREAM;
            } else if (DocumentsContract.Document.COLUMN_DOCUMENT_ID.equals(col)) {
                row[i] = docId;
            } else {
                row[i] = null;
            }
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        return MIME_OCTET_STREAM;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolveFile(uri);
        if (f == null) {
            throw new FileNotFoundException("ROM not found or disallowed: " + uri);
        }
        if (mode != null && (mode.contains("w") || mode.contains("W") || mode.contains("t") || mode.contains("a"))) {
            throw new FileNotFoundException("Read-only provider: " + uri);
        }
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }
}
