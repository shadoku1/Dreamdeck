package com.bubline.dexhub;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class AppUpdater {

    private static final String TAG = "DreamDeckUpdater";
    private static final String LATEST_API = "https://api.github.com/repos/shadoku1/Dreamdeck/releases/latest";
    private static final String UA = "DreamDeck-Updater";

    public static class ReleaseInfo {
        public final String tag;
        public final String version;
        public final String notes;
        public final String apkUrl;
        public final String apkName;
        public final long apkSize;

        public ReleaseInfo(String tag, String version, String notes,
                           String apkUrl, String apkName, long apkSize) {
            this.tag = tag;
            this.version = version;
            this.notes = notes;
            this.apkUrl = apkUrl;
            this.apkName = apkName;
            this.apkSize = apkSize;
        }
    }

    public interface ProgressCallback {
        void onProgress(long done, long total);
    }

    public static ReleaseInfo fetchLatestRelease() throws Exception {
        return fetchLatestRelease(false);
    }

    public static ReleaseInfo fetchLatestRelease(boolean preferDexAsset) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(LATEST_API);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", UA);

            int code = conn.getResponseCode();
            if (code != 200) {
                throw new IllegalStateException("GitHub API returned HTTP " + code);
            }

            InputStream is = conn.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            is.close();

            JSONObject obj = new JSONObject(bos.toString("UTF-8"));
            String tag = obj.optString("tag_name", "").trim();
            if (tag.isEmpty()) throw new IllegalStateException("Missing release tag");
            String version = (tag.startsWith("v") || tag.startsWith("V")) ? tag.substring(1) : tag;
            String notes = obj.optString("body", "").trim();

            String apkUrl = null;
            String apkName = null;
            long apkSize = -1L;
            String fallbackUrl = null;
            String fallbackName = null;
            long fallbackSize = -1L;
            JSONArray assets = obj.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.optJSONObject(i);
                    if (a == null) continue;
                    String nm = a.optString("name", "");
                    String low = nm.toLowerCase(java.util.Locale.US);
                    if (!low.endsWith(".apk")) continue;
                    String u = a.optString("browser_download_url", "");
                    long sz = a.optLong("size", -1L);
                    if (fallbackUrl == null) {
                        fallbackUrl = u;
                        fallbackName = nm;
                        fallbackSize = sz;
                    }
                    boolean isDexAsset = low.contains("-dex.apk");
                    if (preferDexAsset == isDexAsset) {
                        apkUrl = u;
                        apkName = nm;
                        apkSize = sz;
                        break;
                    }
                }
            }
            if (apkUrl == null || apkUrl.isEmpty()) {
                apkUrl = fallbackUrl;
                apkName = fallbackName;
                apkSize = fallbackSize;
            }
            if (apkUrl == null || apkUrl.isEmpty()) {
                throw new IllegalStateException("No APK asset found in release " + tag);
            }
            return new ReleaseInfo(tag, version, notes, apkUrl, apkName, apkSize);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static boolean isNewerVersion(String remoteVer, String localVer) {
        if (remoteVer == null || remoteVer.isEmpty()) return false;
        if (localVer == null || localVer.isEmpty()) return true;
        String[] rParts = remoteVer.replaceAll("[^0-9.]", "").split("\\.");
        String[] lParts = localVer.replaceAll("[^0-9.]", "").split("\\.");
        int max = Math.max(rParts.length, lParts.length);
        for (int i = 0; i < max; i++) {
            int rv = (i < rParts.length && !rParts[i].isEmpty()) ? safeInt(rParts[i]) : 0;
            int lv = (i < lParts.length && !lParts[i].isEmpty()) ? safeInt(lParts[i]) : 0;
            if (rv != lv) return rv > lv;
        }
        return false;
    }

    private static int safeInt(String s) {
        try { return Integer.parseInt(s); } catch (Throwable ignored) { return 0; }
    }

    public static void downloadAndInstall(Context ctx, ReleaseInfo info, ProgressCallback progress) throws Exception {
        downloadAndInstallApk(ctx, ctx.getPackageName(), "DreamDeck", info.apkUrl, info.apkSize, progress);
    }

    public static void downloadAndInstallApk(Context ctx, String targetPkg, String displayName,
                                             String apkUrl, long expectedSize, ProgressCallback progress) throws Exception {
        HttpURLConnection conn = null;
        PackageInstaller pi = ctx.getPackageManager().getPackageInstaller();
        int sessionId = -1;
        PackageInstaller.Session session = null;

        try {
            URL url = new URL(apkUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(25000);
            conn.setRequestProperty("User-Agent", UA);

            int code = conn.getResponseCode();
            if (code != 200) {
                throw new IllegalStateException("APK download failed (HTTP " + code + ")");
            }
            long totalLen = conn.getContentLengthLong();
            if (totalLen <= 0L) totalLen = expectedSize;

            PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            if (targetPkg != null && !targetPkg.isEmpty()) {
                params.setAppPackageName(targetPkg);
            }
            if (totalLen > 0L) params.setSize(totalLen);

            sessionId = pi.createSession(params);
            session = pi.openSession(sessionId);

            InputStream is = conn.getInputStream();
            OutputStream out = session.openWrite("update.apk", 0L, totalLen > 0L ? totalLen : -1L);
            try {
                byte[] buf = new byte[32768];
                long done = 0L;
                long lastReport = 0L;
                int n;
                while ((n = is.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    done += n;
                    long now = System.currentTimeMillis();
                    if (progress != null && (now - lastReport >= 100L || (totalLen > 0L && done >= totalLen))) {
                        lastReport = now;
                        progress.onProgress(done, totalLen);
                    }
                }
                session.fsync(out);
            } finally {
                try { out.close(); } catch (Throwable ignored) {}
                try { is.close(); } catch (Throwable ignored) {}
            }

            Intent cbIntent = new Intent(ctx, UpdateInstallReceiver.class);
            String label = (displayName != null && !displayName.isEmpty()) ? displayName : "App";
            cbIntent.putExtra("app_name", label);
            cbIntent.putExtra("target_pkg", targetPkg != null ? targetPkg : "");
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pending = PendingIntent.getBroadcast(ctx, sessionId, cbIntent, flags);
            session.commit(pending.getIntentSender());
            session.close();
            session = null;
            Log.i(TAG, "Committed PackageInstaller session " + sessionId + " for " + label + " (" + targetPkg + ")");
        } catch (Exception e) {
            if (session != null) {
                try { session.abandon(); } catch (Throwable ignored) {}
                try { session.close(); } catch (Throwable ignored) {}
            } else if (sessionId >= 0) {
                try { pi.abandonSession(sessionId); } catch (Throwable ignored) {}
            }
            throw e;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
