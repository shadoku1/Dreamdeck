package com.bubline.dexhub;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.content.ComponentCallbacks2;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.hardware.BatteryState;
import android.hardware.display.DisplayManager;
import android.hardware.input.InputManager;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.OutcomeReceiver;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.DisplayMetrics;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.io.File;
import java.io.InputStream;
import java.util.LinkedHashSet;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

class LauncherDialogs {
    final MainActivity a;

    LauncherDialogs(MainActivity a) {
        this.a = a;
    }

    final List<ExternalUpdateChecker.Status> pendingBatchUpdates = new ArrayList<>();
    boolean batchPromptPending = false;

    void showFilterPickerDialog() {
        final List<String> keys = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        keys.add("");
        labels.add("All Games");

        keys.add(CollectionManager.FILTER_SMART_PLAYING);
        labels.add("Smart: Playing");
        keys.add(CollectionManager.FILTER_SMART_BACKLOG);
        labels.add("Smart: Backlog");
        keys.add(CollectionManager.FILTER_SMART_COMPLETED);
        labels.add("Smart: Completed / 100%");
        keys.add(CollectionManager.FILTER_SMART_NEVER);
        labels.add("Smart: Never Played");
        keys.add(CollectionManager.FILTER_SMART_UPDATES);
        labels.add("Smart: Updates Available");

        for (String col : CollectionManager.getCollections(a)) {
            keys.add(CollectionManager.COL_FILTER_PREFIX + col);
            labels.add("Collection: #" + col);
        }
        for (String tag : a.availablePlatformTags) {
            keys.add(tag);
            labels.add("Platform: " + tag);
        }

        String cur = DeXAutoService.getPlatformFilter(a);
        int checked = Math.max(0, keys.indexOf(cur != null ? cur : ""));
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Filter Library")
            .setSingleChoiceItems(labels.toArray(new String[0]), checked, (d, which) -> {
                d.dismiss();
                String pick = keys.get(which);
                DeXAutoService.setPlatformFilter(a, pick);
                a.selectedIndex = 0;
                a.rebuildFilteredLists();
                a.rebuildCarousel();
                a.playSfx(a.sfxTabId, 0.45f, 0.98f);
                Toast.makeText(a, "Filter: " + CollectionManager.formatFilterLabel(pick), Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    EditText makeDialogInput(String hint, String initialText) {
        EditText input = new EditText(a);
        input.setSingleLine(true);
        input.setHint(hint);
        input.setTextColor(LauncherUiHelpers.COL_TEXT);
        input.setHintTextColor(Color.parseColor("#FF8A98A8"));
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        input.setPadding(a.dp(14), a.dp(11), a.dp(14), a.dp(11));
        input.setBackground(a.roundBg(Color.parseColor("#FF141B24"), 8, LauncherUiHelpers.COL_STEAM_HAIRLINE, 1));
        if (initialText != null) {
            input.setText(initialText);
            input.setSelection(initialText.length());
        }
        return input;
    }

    FrameLayout wrapDialogInput(EditText input) {
        FrameLayout wrap = new FrameLayout(a);
        wrap.setPadding(a.dp(18), a.dp(12), a.dp(18), a.dp(4));
        wrap.addView(input, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return wrap;
    }

    void showEditTitleDialog(final AppEntry entry) {
        final EditText input = makeDialogInput("Blank resets to default",
            DeXAutoService.getCustomTitle(a, entry.pkg));
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Edit Display Title")
            .setMessage("Customize label for " + entry.title + ". Leave blank to reset.")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Save", (d, w) -> {
                DeXAutoService.setCustomTitle(a, entry.pkg, input.getText().toString());
                a.scanLibraryAsync();
                Toast.makeText(a, "Title updated", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showEditTagDialog(final AppEntry entry) {
        final EditText input = makeDialogInput("e.g. DOLPHIN, PEANUTS NATIVE, RECOMP",
            DeXAutoService.getCustomTag(a, entry.pkg));
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Edit Platform Tag")
            .setMessage("Current badge: " + entry.tag + ". Leave blank to reset.")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Save", (d, w) -> {
                DeXAutoService.setCustomTag(a, entry.pkg, input.getText().toString());
                a.scanLibraryAsync();
                Toast.makeText(a, "Tag updated", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showRomFoldersDialog() {
        Set<String> custom = DeXAutoService.getRomFolders(a);
        if (custom.isEmpty()) {
            a.openRomFolderPicker();
            return;
        }
        final List<String> storedList = new ArrayList<>(custom);
        Collections.sort(storedList);
        String[] labels = new String[storedList.size()];
        for (int i = 0; i < storedList.size(); i++) {
            labels[i] = RomScanner.formatFolderLabel(storedList.get(i));
        }
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Dolphin ROM Folders (tap to remove)")
            .setItems(labels, (d, which) -> {
                final String target = storedList.get(which);
                final String label = labels[which];
                new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Remove ROM Folder?")
                    .setMessage(label)
                    .setPositiveButton("Remove", (d2, w2) -> {
                        DeXAutoService.removeRomFolder(a, target);
                        Toast.makeText(a, "Removed: " + label, Toast.LENGTH_SHORT).show();
                        a.scanLibraryAsync();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            })
            .setPositiveButton("Browse Folder...", (d, w) -> a.openRomFolderPicker())
            .setNeutralButton("Clear All", (d, w) -> {
                DeXAutoService.clearRomFolders(a);
                Toast.makeText(a, "Cleared custom ROM folders", Toast.LENGTH_SHORT).show();
                a.scanLibraryAsync();
            })
            .setNegativeButton("Close", null)
            .show();
    }

    void showRestoreBackupDialog() {
        BackupManager.BackupInfo info = BackupManager.inspectBackup(a);
        if (!info.exists) {
            Toast.makeText(a, "No backup found at " + info.path, Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Restore Backup")
            .setMessage("Found " + info.entryCount + " saved settings from " + info.exportedAt + " at:\n" + info.path + "\n\nRestore now?")
            .setPositiveButton("Restore", (d, w) -> {
                try {
                    int n = BackupManager.importBackup(a);
                    Toast.makeText(a, "Restored " + n + " settings!", Toast.LENGTH_SHORT).show();
                    a.applySavedBrightness();
                    if (a.liveBackdrop != null) a.liveBackdrop.setThemePreset(DeXAutoService.getXmbTheme(a));
                    a.applyBackdropMode();
                    a.detectController();
                    a.updateControllerGlyphs();
                    a.scanLibraryAsync();
                } catch (Throwable t) {
                    Toast.makeText(a, "Restore failed: " + t.getMessage(), Toast.LENGTH_LONG).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showApiKeyDialog() {
        final EditText input = makeDialogInput("Paste SteamGridDB API key (blank to clear)",
            ArtworkScraper.getApiKey(a));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("SteamGridDB API Key")
            .setMessage("Free key from steamgriddb.com/profile/preferences/api unlocks custom grids, heroes & logos. Without a key, zero-key Steam CDN fallback runs automatically.")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Save & Scrape", (d, w) -> {
                ArtworkScraper.setApiKey(a, input.getText().toString());
                Toast.makeText(a,
                    ArtworkScraper.hasApiKey(a) ? "SteamGridDB key saved! Scraping..." : "Key cleared (using Steam CDN fallback)",
                    Toast.LENGTH_SHORT).show();
                if (a.gameDetails.detailOpen) a.gameDetails.refreshDetailScraperStatus();
                a.triggerAutoScrape(true);
            })
            .setNeutralButton("Open API Page", (d, w) -> a.openUrlInBrowser("https://www.steamgriddb.com/profile/preferences/api"))
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showScreenScraperDialog() {
        final ScreenScraperClient.Credentials c = ScreenScraperClient.getCredentials(a);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(a.dp(18), a.dp(12), a.dp(18), a.dp(4));

        final EditText userEt = makeDialogInput("ScreenScraper Username", c.user);
        final EditText passEt = makeDialogInput("ScreenScraper Password", c.pass);
        passEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        final EditText devIdEt = makeDialogInput("Developer ID (optional)", c.devId);
        final EditText devPassEt = makeDialogInput("Developer Password (optional)", c.devPass);
        devPassEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = a.dp(8);
        col.addView(userEt, lp);
        col.addView(passEt, lp);
        col.addView(devIdEt, lp);
        col.addView(devPassEt, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("ScreenScraper.fr Account")
            .setMessage("Unlocks retro box art, clear logos, descriptions, ratings & preview snap trailers for ROMs.")
            .setView(col)
            .setPositiveButton("Save", (d, w) -> {
                ScreenScraperClient.setCredentials(a,
                    userEt.getText().toString(),
                    passEt.getText().toString(),
                    devIdEt.getText().toString(),
                    devPassEt.getText().toString());
                Toast.makeText(a,
                    ScreenScraperClient.isConfigured(a) ? "ScreenScraper saved!" : "ScreenScraper cleared",
                    Toast.LENGTH_SHORT).show();
                if (a.gameDetails.detailOpen) a.gameDetails.refreshDetailScraperStatus();
            })
            .setNeutralButton("Open Sign-Up Page", (d, w) -> a.openUrlInBrowser("https://www.screenscraper.fr/"))
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showControllerRemapDialog() {
        int preset = ControllerMapper.getPreset(a);
        boolean holdSel = ControllerMapper.isHoldSelectDetails(a);
        String[] items = new String[ControllerMapper.ACTIONS.length + 3];
        items[0] = "Layout Preset:  " + ControllerMapper.getPresetLabel(preset) + " (tap to cycle)";
        items[1] = "Hold Select -> Game Details:  " + (holdSel ? "ON" : "OFF");
        for (int i = 0; i < ControllerMapper.ACTIONS.length; i++) {
            String act = ControllerMapper.ACTIONS[i];
            int kc = ControllerMapper.getBoundKey(a, act);
            items[i + 2] = ControllerMapper.ACTION_LABELS[i] + ":  " + ControllerMapper.keyLabel(kc, a.isPlayStationPad);
        }
        items[items.length - 1] = "Reset to Defaults";

        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Controller Remapping")
            .setItems(items, (d, which) -> {
                if (which == 0) {
                    int next = (preset == ControllerMapper.PRESET_DEFAULT)
                        ? ControllerMapper.PRESET_NINTENDO : ControllerMapper.PRESET_DEFAULT;
                    ControllerMapper.setPreset(a, next);
                    Toast.makeText(a, "Layout: " + ControllerMapper.getPresetLabel(next), Toast.LENGTH_SHORT).show();
                    showControllerRemapDialog();
                } else if (which == 1) {
                    ControllerMapper.setHoldSelectDetails(a, !holdSel);
                    showControllerRemapDialog();
                } else if (which == items.length - 1) {
                    ControllerMapper.resetDefaults(a);
                    Toast.makeText(a, "Controller map reset", Toast.LENGTH_SHORT).show();
                    showControllerRemapDialog();
                } else {
                    int actIdx = which - 2;
                    promptCaptureButton(ControllerMapper.ACTIONS[actIdx], ControllerMapper.ACTION_LABELS[actIdx]);
                }
            })
            .setNegativeButton("Done", null)
            .show();
    }

    void promptCaptureButton(final String action, final String label) {
        final AlertDialog dlg = new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Remap: " + label)
            .setMessage("Press any gamepad button to bind...")
            .setNegativeButton("Cancel", (d, w) -> showControllerRemapDialog())
            .create();
        dlg.setOnKeyListener((dialog, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() != 0) return false;
            if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
                dialog.dismiss();
                showControllerRemapDialog();
                return true;
            }
            if (KeyEvent.isGamepadButton(keyCode)) {
                ControllerMapper.setCustomBinding(a, action, keyCode);
                Toast.makeText(a,
                    label + " -> " + ControllerMapper.keyLabel(keyCode, a.isPlayStationPad),
                    Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                showControllerRemapDialog();
                return true;
            }
            return false;
        });
        dlg.show();
    }

    void showCustomRepoDialog(final AppEntry entry) {
        final EditText input = makeDialogInput("owner/repo (blank uses default)",
            ExternalUpdateChecker.getCustomRepo(a, entry.pkg));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Update Source — " + entry.title)
            .setMessage("Attach a GitHub repository (owner/repo) to track releases automatically. Leave blank to reset.")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Save & Check", (d, w) -> {
                ExternalUpdateChecker.setCustomRepo(a, entry.pkg, input.getText().toString());
                ExternalUpdateChecker.checkAllInstalledAsync(a, true, (chk, upd) -> {
                    a.refreshCurrentHeroMeta();
                    if (a.gameDetails.detailOpen) a.gameDetails.renderDetailOptions();
                });
                if (a.gameDetails.detailOpen) a.gameDetails.renderDetailOptions();
                Toast.makeText(a, "Update source saved", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showPeanutsSetupDialog() {
        final List<PeanutsManager.ManualGame> manuals = PeanutsManager.getManualGames(a);
        List<String> itemsList = new ArrayList<>();
        itemsList.add("+ Add Peanuts Game (Title ID)");
        itemsList.add("Open ROM Folders (Add .nutshell Folder)");
        for (PeanutsManager.ManualGame mg : manuals) {
            itemsList.add("Remove: " + mg.title + " [" + mg.titleId + "]");
        }
        final String[] items = itemsList.toArray(new String[0]);

        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Peanuts Native Games")
            .setMessage("Tip: In Peanuts Native, go to Settings -> Frontend -> Frontend folder and pick /sdcard/ROMs/Peanuts (or any ROM folder). Games sync automatically with no wrapper APKs needed.")
            .setItems(items, (d, which) -> {
                if (which == 0) {
                    showAddPeanutsGameDialog();
                } else if (which == 1) {
                    showRomFoldersDialog();
                } else {
                    int idx = which - 2;
                    if (idx >= 0 && idx < manuals.size()) {
                        PeanutsManager.ManualGame mg = manuals.get(idx);
                        PeanutsManager.removeManualGame(a, mg.titleId);
                        Toast.makeText(a, "Removed " + mg.title, Toast.LENGTH_SHORT).show();
                        a.scanLibraryAsync();
                    }
                }
            })
            .setNegativeButton("Done", null)
            .show();
    }

    void showAddPeanutsGameDialog() {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(a.dp(18), a.dp(12), a.dp(18), a.dp(4));

        final EditText titleEt = makeDialogInput("Game Title (e.g. Tears of the Kingdom)", "");
        final EditText tidEt = makeDialogInput("16-hex Title ID (e.g. 0100F2C0115B6000)", "");
        tidEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = a.dp(8);
        col.addView(titleEt, lp);
        col.addView(tidEt, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Add Peanuts Native Game")
            .setMessage("Creates a direct launchable tile using Peanuts Native's official Launch intent.")
            .setView(col)
            .setPositiveButton("Add", (d, w) -> {
                String t = titleEt.getText().toString().trim();
                String tid = tidEt.getText().toString().trim();
                if (t.isEmpty() || !PeanutsManager.isValidTitleId(tid)) {
                    Toast.makeText(a, "Enter a title and valid 16-hex Title ID", Toast.LENGTH_LONG).show();
                    return;
                }
                PeanutsManager.addManualGame(a, t, tid);
                Toast.makeText(a, "Added " + t + "!", Toast.LENGTH_SHORT).show();
                a.autoScrapeQueued = false;
                a.scanLibraryAsync();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showCollectionsManagerDialog() {
        final List<String> cols = CollectionManager.getCollections(a);
        List<String> items = new ArrayList<>();
        items.add("+ New Collection");
        for (String c : cols) {
            int cnt = CollectionManager.getMembers(a, c).size();
            items.add("Delete: " + c + " (" + cnt + ")");
        }
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Manage Collections")
            .setItems(items.toArray(new String[0]), (d, which) -> {
                if (which == 0) {
                    showCreateCollectionDialog(null);
                } else {
                    String name = cols.get(which - 1);
                    CollectionManager.deleteCollection(a, name);
                    Toast.makeText(a, "Deleted collection: " + name, Toast.LENGTH_SHORT).show();
                    a.rebuildFilteredLists();
                    a.rebuildCarousel();
                }
            })
            .setNegativeButton("Done", null)
            .show();
    }

    void showCreateCollectionDialog(final AppEntry autoAddEntry) {
        final EditText input = makeDialogInput("e.g. Zelda, Couch Co-Op, Quick Sessions", "");
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("New Collection")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Create", (d, w) -> {
                String nm = input.getText().toString().trim();
                if (!CollectionManager.createCollection(a, nm)) {
                    Toast.makeText(a, "Collection name invalid or already exists", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (autoAddEntry != null) {
                    CollectionManager.toggleMember(a, nm, autoAddEntry.pkg);
                    if (a.gameDetails.detailOpen) a.gameDetails.renderDetailOptions();
                }
                Toast.makeText(a, "Created #" + nm, Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showAssignCollectionsDialog(final AppEntry entry) {
        final List<String> cols = CollectionManager.getCollections(a);
        if (cols.isEmpty()) {
            showCreateCollectionDialog(entry);
            return;
        }
        final boolean[] checked = new boolean[cols.size()];
        for (int i = 0; i < cols.size(); i++) {
            checked[i] = CollectionManager.isInCollection(a, cols.get(i), entry.pkg);
        }
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Collections — " + entry.title)
            .setMultiChoiceItems(cols.toArray(new String[0]), checked, (d, which, isChecked) -> {
                CollectionManager.toggleMember(a, cols.get(which), entry.pkg);
            })
            .setNeutralButton("+ New", (d, w) -> showCreateCollectionDialog(entry))
            .setPositiveButton("Done", (d, w) -> {
                if (a.gameDetails.detailOpen) a.gameDetails.renderDetailOptions();
                a.rebuildFilteredLists();
                a.rebuildCarousel();
            })
            .show();
    }

    void showRetroAchievementsDialog() {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(a.dp(18), a.dp(12), a.dp(18), a.dp(4));

        final EditText userEt = makeDialogInput("RetroAchievements Username", RetroAchievementsClient.getUser(a));
        final EditText keyEt = makeDialogInput("Web API Key (blank to clear)", RetroAchievementsClient.getApiKey(a));
        keyEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = a.dp(8);
        col.addView(userEt, lp);
        col.addView(keyEt, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("RetroAchievements")
            .setMessage("Free API shows earned trophies, completion %, and your next achievement inside the Game Menu for retro ROMs.")
            .setView(col)
            .setPositiveButton("Save", (d, w) -> {
                RetroAchievementsClient.setCredentials(a, userEt.getText().toString(), keyEt.getText().toString());
                Toast.makeText(a,
                    RetroAchievementsClient.isConfigured(a) ? "RetroAchievements saved!" : "RetroAchievements cleared",
                    Toast.LENGTH_SHORT).show();
                if (a.gameDetails.detailOpen && a.gameDetails.detailEntry != null) a.gameDetails.openGameDetails(a.gameDetails.detailEntry);
            })
            .setNeutralButton("Open RA Settings", (d, w) -> a.openUrlInBrowser("https://retroachievements.org/settings"))
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showGuestModeDialog() {
        boolean hasPin = GuestModeManager.hasPin(a);
        boolean active = GuestModeManager.isActive(a);
        String[] items = {
            active ? "Disable Guest Mode" : "Enable Guest Mode",
            hasPin ? "Change 4-Digit PIN" : "Set 4-Digit PIN",
            "Choose Approved Games (" + GuestModeManager.getApprovedPkgs(a).size() + ")"
        };
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Kids / Guest Mode")
            .setMessage("Locks Quick Access, Settings, Uninstall, Hide, and unapproved apps behind a 4-digit PIN.")
            .setItems(items, (d, which) -> {
                if (which == 0) {
                    if (!hasPin) {
                        showGuestSetPinDialog(true);
                    } else {
                        GuestModeManager.setActive(a, !active);
                        a.rebuildFilteredLists();
                        a.rebuildCarousel();
                        a.updateControllerGlyphs();
                        Toast.makeText(a, !active ? "Guest Mode ENABLED" : "Guest Mode disabled", Toast.LENGTH_SHORT).show();
                    }
                } else if (which == 1) {
                    showGuestSetPinDialog(false);
                } else {
                    showGuestWhitelistDialog();
                }
            })
            .setNegativeButton("Close", null)
            .show();
    }

    void showGuestSetPinDialog(final boolean enableAfter) {
        final EditText input = makeDialogInput("Enter 4-digit PIN", "");
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Set Guest Mode PIN")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Save PIN", (d, w) -> {
                String pin = input.getText().toString().trim();
                if (pin.length() < 4) {
                    Toast.makeText(a, "PIN must be at least 4 digits", Toast.LENGTH_SHORT).show();
                    return;
                }
                GuestModeManager.setPin(a, pin);
                if (enableAfter) {
                    GuestModeManager.setActive(a, true);
                    a.rebuildFilteredLists();
                    a.rebuildCarousel();
                    a.updateControllerGlyphs();
                    Toast.makeText(a, "Guest Mode ENABLED", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(a, "Guest PIN saved", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showGuestPinUnlockDialog() {
        final EditText input = makeDialogInput("4-digit PIN", "");
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Guest Mode Locked")
            .setMessage("Enter PIN to unlock Quick Access and full library.")
            .setView(wrapDialogInput(input))
            .setPositiveButton("Unlock", (d, w) -> {
                if (GuestModeManager.verifyPin(a, input.getText().toString())) {
                    GuestModeManager.setActive(a, false);
                    a.rebuildFilteredLists();
                    a.rebuildCarousel();
                    a.updateControllerGlyphs();
                    Toast.makeText(a, "Guest Mode unlocked!", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(a, "Incorrect PIN", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    void showGuestWhitelistDialog() {
        final List<AppEntry> all = new ArrayList<>(a.rawGames);
        Collections.sort(all, (a, b) -> a.title.compareToIgnoreCase(b.title));
        if (all.isEmpty()) return;
        final Set<String> approved = GuestModeManager.getApprovedPkgs(a);
        String[] names = new String[all.size()];
        boolean[] checked = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) {
            names[i] = all.get(i).title;
            checked[i] = approved.contains(all.get(i).pkg);
        }
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Approved Games (Guest Mode)")
            .setMultiChoiceItems(names, checked, (d, which, isChecked) -> {
                String pkg = all.get(which).pkg;
                if (isChecked) approved.add(pkg);
                else approved.remove(pkg);
            })
            .setNeutralButton("Clear (All Games)", (d, w) -> {
                GuestModeManager.setApprovedPkgs(a, new HashSet<>());
                a.rebuildFilteredLists();
                a.rebuildCarousel();
            })
            .setPositiveButton("Save", (d, w) -> {
                GuestModeManager.setApprovedPkgs(a, approved);
                a.rebuildFilteredLists();
                a.rebuildCarousel();
                Toast.makeText(a, "Saved " + approved.size() + " approved games", Toast.LENGTH_SHORT).show();
            })
            .show();
    }

    void showAppUpdatesDialog() {
        final List<ExternalUpdateChecker.Status> list = ExternalUpdateChecker.getUpdatesList(a);
        if (list.isEmpty()) {
            Toast.makeText(a, "All tracked apps are up to date!", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            ExternalUpdateChecker.Status st = list.get(i);
            boolean isPlay = a.isPlayStoreManaged(st.pkg);
            items[i] = st.displayName + ":  v" + st.installedVersion + " -> " + st.latestVersion
                + (isPlay ? "  [Play Store]" : "");
        }
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("App Updates (" + list.size() + ")")
            .setItems(items, (d, which) -> {
                ExternalUpdateChecker.Status st = list.get(which);
                if (a.isPlayStoreManaged(st.pkg)) a.openPlayStorePage(st.pkg);
                else a.gameDetails.startExternalInPlaceUpdate(st.pkg, st);
            })
            .setPositiveButton("Update All", (d, w) -> {
                pendingBatchUpdates.clear();
                for (ExternalUpdateChecker.Status st : list) {
                    if (!a.isPlayStoreManaged(st.pkg)) pendingBatchUpdates.add(st);
                }
                if (pendingBatchUpdates.isEmpty()) {
                    Toast.makeText(a, "All updates are managed by Google Play", Toast.LENGTH_SHORT).show();
                } else {
                    startNextBatchUpdate();
                }
            })
            .setNeutralButton("Re-Check", (d, w) -> {
                ExternalUpdateChecker.checkAllInstalledAsync(a, true, (c, u) -> showAppUpdatesDialog());
            })
            .setNegativeButton("Close", null)
            .show();
    }

    void startNextBatchUpdate() {
        if (pendingBatchUpdates.isEmpty()) return;
        ExternalUpdateChecker.Status next = pendingBatchUpdates.remove(0);
        a.gameDetails.startExternalInPlaceUpdate(next.pkg, next);
    }

    void promptNextBatchUpdate() {
        if (pendingBatchUpdates.isEmpty()) return;
        final ExternalUpdateChecker.Status next = pendingBatchUpdates.get(0);
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Next Update (" + pendingBatchUpdates.size() + " remaining)")
            .setMessage("Continue updating " + next.displayName + " to " + next.latestVersion + "?")
            .setPositiveButton("Update", (d, w) -> startNextBatchUpdate())
            .setNegativeButton("Stop Batch", (d, w) -> pendingBatchUpdates.clear())
            .show();
    }

}
