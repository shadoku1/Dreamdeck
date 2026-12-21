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

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @SuppressWarnings("deprecation")
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    ctx.startActivity(confirm);
                } catch (Throwable t) {
                    Log.e(TAG, "Failed to launch install confirmation", t);
                    Toast.makeText(ctx, "Update prompt failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            Toast.makeText(ctx, "DreamDeck updated successfully!", Toast.LENGTH_LONG).show();
        } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            Log.i(TAG, "Update aborted by user");
        } else {
            Log.e(TAG, "Update install failed status=" + status + " msg=" + msg);
            Toast.makeText(ctx, "Update failed" + (msg != null ? (": " + msg) : ""), Toast.LENGTH_LONG).show();
        }
    }
}
