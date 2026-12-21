package com.bubline.dexhub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.util.Log;
import android.widget.Toast;

public class UpdateInstallReceiver extends BroadcastReceiver {

    private static final String TAG = "DreamDeckUpdater";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null) return;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1);
        String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        String appName = intent.getStringExtra("app_name");
        if (appName == null || appName.isEmpty()) appName = "DreamDeck";
        String targetPkg = intent.getStringExtra("target_pkg");

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @SuppressWarnings("deprecation")
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    ctx.startActivity(confirm);
                } catch (Throwable t) {
                    Log.e(TAG, "Failed to launch install confirmation", t);
                    Toast.makeText(ctx, appName + " update prompt failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            if (targetPkg != null && !targetPkg.isEmpty() && !targetPkg.equals(ctx.getPackageName())) {
                ExternalUpdateChecker.clearCachedStatus(ctx, targetPkg);
            }
            Toast.makeText(ctx, appName + " updated successfully!", Toast.LENGTH_LONG).show();
        } else if (status == PackageInstaller.STATUS_FAILURE_CONFLICT) {
            Log.w(TAG, "Update signing conflict for " + appName + " (" + targetPkg + "): " + msg);
            Toast.makeText(ctx, appName + " update blocked (signing key mismatch — try Play Store or reinstall)", Toast.LENGTH_LONG).show();
        } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            Log.i(TAG, appName + " update aborted by user");
        } else {
            Log.e(TAG, appName + " update install failed status=" + status + " msg=" + msg);
            Toast.makeText(ctx, appName + " update failed" + (msg != null ? (": " + msg) : ""), Toast.LENGTH_LONG).show();
        }
    }
}
