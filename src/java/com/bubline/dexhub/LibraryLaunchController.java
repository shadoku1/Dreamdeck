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

/**
 * Library scanning, filtering, sorting, auto-scraping, media cache updates, ROM/app launching, per-game override save/restore, and Play Store helpers.
 */
class LibraryLaunchController {
    final MainActivity a;

    LibraryLaunchController(MainActivity activity) {
        this.a = activity;
    }

    void scanLibraryAsync() {
        a.pool.execute(() -> {
            PackageManager pm = a.getPackageManager();
            Intent q = new Intent(Intent.ACTION_MAIN);
            q.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(q, 0);

            Map<String, ResolveInfo> byPkg = new HashMap<>();
            for (ResolveInfo ri : resolved) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                if (pkg == null || pkg.equals(a.getPackageName())) continue;
                if (!byPkg.containsKey(pkg)) byPkg.put(pkg, ri);
            }

            List<AppEntry> games = new ArrayList<>();
            Set<String> seenGames = new HashSet<>();
            Set<String> manualGames = DeXAutoService.getManualGames(a);
            Set<String> manualApps = DeXAutoService.getManualApps(a);

            for (int i = 0; i < LauncherUiHelpers.CURATED_GAMES.length; i++) {
                LauncherUiHelpers.CuratedDef def = LauncherUiHelpers.CURATED_GAMES[i];
                if (manualApps.contains(def.pkg)) continue;
                if (pm.getLaunchIntentForPackage(def.pkg) == null) continue;
                String cTitle = DeXAutoService.getCustomTitle(a, def.pkg);
                String cTag = DeXAutoService.getCustomTag(a, def.pkg);
                String fTitle = !cTitle.isEmpty() ? cTitle : def.title;
                String fTag = !cTag.isEmpty() ? cTag : def.tag;
                int fTagCol = !cTag.isEmpty() ? LauncherUiHelpers.tagColorFor(fTag, def.tagColor) : def.tagColor;
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(def.pkg, true);
                games.add(new AppEntry(def.pkg, fTitle, fTag, fTagCol, i, true, media));
                seenGames.add(def.pkg);
            }

            List<AppEntry> extraGames = new ArrayList<>();
            for (Map.Entry<String, ResolveInfo> e : byPkg.entrySet()) {
                String pkg = e.getKey();
                if (seenGames.contains(pkg)) continue;
                ApplicationInfo ai = e.getValue().activityInfo.applicationInfo;
                boolean forcedGame = manualGames.contains(pkg);
                boolean forcedApp = manualApps.contains(pkg);
                boolean autoGame = ((ai != null && ai.category == ApplicationInfo.CATEGORY_GAME)
                    || pkg.startsWith("com.bubline.")) && !LauncherUiHelpers.isEmulatorOrEngine(pkg);
                if (!forcedGame && (forcedApp || !autoGame)) continue;
                String label = a.safeLabel(pm, e.getValue(), pkg);
                if (pkg.equals("dev.nxnative.android.peanuts")) label = "Peanuts Native";
                else if (pkg.equals("org.dolphinemu.dolphinemu")) label = "Dolphin Emulator";
                String tag = pkg.startsWith("com.bubline.") ? "PEANUTS NATIVE"
                    : (forcedGame ? "GAME" : "ANDROID GAME");
                int tagCol = pkg.startsWith("com.bubline.") ? LauncherUiHelpers.COL_STEAM_BLUE : LauncherUiHelpers.COL_GREEN;
                String cTitle = DeXAutoService.getCustomTitle(a, pkg);
                String cTag = DeXAutoService.getCustomTag(a, pkg);
                if (!cTitle.isEmpty()) label = cTitle;
                if (!cTag.isEmpty()) {
                    tag = cTag;
                    tagCol = LauncherUiHelpers.tagColorFor(tag, tagCol);
                }
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(pkg, true);
                extraGames.add(new AppEntry(pkg, label, tag, tagCol, 1000, true, media));
                seenGames.add(pkg);
            }
            Collections.sort(extraGames, (a, b) -> a.title.compareToIgnoreCase(b.title));
            games.addAll(extraGames);

            // Direct multi-emulator ROM entries (no wrapper APKs needed)
            List<RomScanner.RomEntry> roms = RomScanner.scanAllRoms(a);
            Set<String> existingWrapperNormTitles = new HashSet<>();
            for (AppEntry g : games) {
                if (g.pkg != null && g.pkg.startsWith("com.bubline.") && !g.pkg.equals("com.bubline.mkwdeluxex")) {
                    String n = PeanutsManager.normalizeTitleForDedup(g.title);
                    if (!n.isEmpty()) existingWrapperNormTitles.add(n);
                }
            }
            for (RomScanner.RomEntry rom : roms) {
                if (seenGames.contains(rom.id)) continue;
                String rTitle = rom.title;
                String rTag = rom.tag;
                String cTitle = DeXAutoService.getCustomTitle(a, rom.id);
                String cTag = DeXAutoService.getCustomTag(a, rom.id);
                if (!cTitle.isEmpty()) rTitle = cTitle;
                if (!cTag.isEmpty()) rTag = cTag;
                int rCol = LauncherUiHelpers.tagColorFor(rTag, rom.accentColor);
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(rom.id, false);
                games.add(new AppEntry(rom.id, rTitle, rTag, rCol, 1500, true, rom.romPath, rom.emulatorPkg, media));
                seenGames.add(rom.id);
            }

            // Direct Peanuts Native games (.nutshell Frontend folder, .nup files & manual Title IDs)
            List<RomScanner.RomEntry> peanutsGames = PeanutsManager.scanPeanutsGames(a);
            final int pCount = peanutsGames.size();
            for (RomScanner.RomEntry pg : peanutsGames) {
                if (seenGames.contains(pg.id)) continue;
                // Deduplicate against any existing com.bubline.* wrapper APK while migrating
                String normPg = PeanutsManager.normalizeTitleForDedup(pg.title);
                if (!normPg.isEmpty() && existingWrapperNormTitles.contains(normPg)) continue;
                String pTitle = pg.title;
                String pTag = pg.tag;
                String cTitle = DeXAutoService.getCustomTitle(a, pg.id);
                String cTag = DeXAutoService.getCustomTag(a, pg.id);
                if (!cTitle.isEmpty()) pTitle = cTitle;
                if (!cTag.isEmpty()) pTag = cTag;
                int pCol = LauncherUiHelpers.tagColorFor(pTag, pg.accentColor);
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(pg.id, false);
                games.add(new AppEntry(pg.id, pTitle, pTag, pCol, 1400, true, pg.romPath, pg.emulatorPkg, media));
                seenGames.add(pg.id);
            }

            List<AppEntry> all = new ArrayList<>();
            for (Map.Entry<String, ResolveInfo> e : byPkg.entrySet()) {
                String pkg = e.getKey();
                if (seenGames.contains(pkg)) continue;
                String label = a.safeLabel(pm, e.getValue(), pkg);
                if (pkg.equals("dev.nxnative.android.peanuts")) label = "Peanuts Native";
                else if (pkg.equals("dev.nxnative.android")) label = "Banana Native";
                else if (pkg.equals("org.dolphinemu.dolphinemu")) label = "Dolphin Emulator";
                // Skip WaveLauncher stretched icon dumps for non-game apps; custom art in BubLauncher still works
                ArtworkScraper.MediaPaths media = ArtworkScraper.resolveMedia(pkg, false);
                boolean isEmu = LauncherUiHelpers.isEmulatorOrEngine(pkg);
                String tag = (pkg.equals("dev.nxnative.android.peanuts") || pkg.equals("dev.nxnative.android")) ? "RECOMP ENGINE"
                    : (isEmu ? "EMULATOR" : "APP");
                int tagCol = isEmu ? Color.parseColor("#60A5FA") : Color.parseColor("#64748B");
                String cTitle = DeXAutoService.getCustomTitle(a, pkg);
                String cTag = DeXAutoService.getCustomTag(a, pkg);
                if (!cTitle.isEmpty()) label = cTitle;
                if (!cTag.isEmpty()) {
                    tag = cTag;
                    tagCol = LauncherUiHelpers.tagColorFor(tag, tagCol);
                }
                all.add(new AppEntry(pkg, label, tag, tagCol, 2000, false, media));
            }
            Collections.sort(all, (a, b) -> a.title.compareToIgnoreCase(b.title));

            a.ui.post(() -> {
                a.peanutsGameCount = pCount;
                a.rawGames.clear();
                a.rawGames.addAll(games);
                a.rawAllApps.clear();
                a.rawAllApps.addAll(all);
                a.rebuildFilteredLists();
                if (a.selectedIndex >= a.activeList().size()) a.selectedIndex = 0;
                a.needsReloadOnStart = false;
                a.rebuildCarousel();
                if (a.gameDetails.detailOpen && a.gameDetails.detailEntry != null) {
                    String wantPkg = a.gameDetails.detailEntry.pkg;
                    boolean isHidden = DeXAutoService.getHiddenApps(a).contains(wantPkg);
                    AppEntry refreshed = null;
                    if (!isHidden) {
                        for (AppEntry e : a.rawGames) {
                            if (wantPkg.equals(e.pkg)) { refreshed = e; break; }
                        }
                        if (refreshed == null) {
                            for (AppEntry e : a.rawAllApps) {
                                if (wantPkg.equals(e.pkg)) { refreshed = e; break; }
                            }
                        }
                    }
                    if (refreshed != null) {
                        a.gameDetails.openGameDetails(refreshed);
                    } else {
                        a.gameDetails.closeGameDetails();
                    }
                }
                if (!a.autoScrapeQueued) {
                    a.autoScrapeQueued = true;
                    a.triggerAutoScrape(false);
                }
            });
        });
    }

    void rebuildFilteredLists() {
        Set<String> hidden = DeXAutoService.getHiddenApps(a);
        Set<String> favs = DeXAutoService.getFavorites(a);
        int sortMode = DeXAutoService.getSortMode(a);

        TreeSet<String> tagSet = new TreeSet<>();
        List<AppEntry> visibleGames = new ArrayList<>();
        for (AppEntry e : a.rawGames) {
            if (!hidden.contains(e.pkg) && GuestModeManager.isAllowed(a, e.pkg, true)) {
                visibleGames.add(e);
                if (e.tag != null && !e.tag.isEmpty()) tagSet.add(e.tag);
            }
        }
        a.availablePlatformTags.clear();
        a.availablePlatformTags.addAll(tagSet);

        String filter = DeXAutoService.getPlatformFilter(a);
        boolean isSpecialFilter = (filter != null) && (filter.startsWith("SMART:") || filter.startsWith(CollectionManager.COL_FILTER_PREFIX));
        if (filter != null && !filter.isEmpty() && !isSpecialFilter && !a.availablePlatformTags.contains(filter)) {
            filter = "";
            DeXAutoService.setPlatformFilter(a, "");
        }

        a.gameEntries.clear();
        for (AppEntry e : visibleGames) {
            if (filter == null || filter.isEmpty()) {
                a.gameEntries.add(e);
            } else if (CollectionManager.FILTER_SMART_PLAYING.equals(filter)) {
                if (CollectionManager.getPlayStatus(a, e.pkg) == CollectionManager.STATUS_PLAYING) a.gameEntries.add(e);
            } else if (CollectionManager.FILTER_SMART_BACKLOG.equals(filter)) {
                if (CollectionManager.getPlayStatus(a, e.pkg) == CollectionManager.STATUS_BACKLOG) a.gameEntries.add(e);
            } else if (CollectionManager.FILTER_SMART_COMPLETED.equals(filter)) {
                int st = CollectionManager.getPlayStatus(a, e.pkg);
                if (st == CollectionManager.STATUS_COMPLETED || st == CollectionManager.STATUS_HUNDRED) a.gameEntries.add(e);
            } else if (CollectionManager.FILTER_SMART_NEVER.equals(filter)) {
                if (DeXAutoService.getPlayCount(a, e.pkg) == 0 && DeXAutoService.getTotalPlayMs(a, e.pkg) == 0L) a.gameEntries.add(e);
            } else if (CollectionManager.FILTER_SMART_UPDATES.equals(filter)) {
                String tracked = ExternalUpdateChecker.resolveTrackedPackage(a, e.pkg, e.emulatorPkg);
                ExternalUpdateChecker.Status ust = (tracked != null) ? ExternalUpdateChecker.getStatus(a, tracked) : null;
                if (ust != null && ust.checked && ust.updateAvailable) a.gameEntries.add(e);
            } else if (filter.startsWith(CollectionManager.COL_FILTER_PREFIX)) {
                String colName = filter.substring(CollectionManager.COL_FILTER_PREFIX.length());
                if (CollectionManager.isInCollection(a, colName, e.pkg)) a.gameEntries.add(e);
            } else if (filter.equals(e.tag)) {
                a.gameEntries.add(e);
            }
        }
        if (a.gameEntries.isEmpty() && !visibleGames.isEmpty() && (filter == null || filter.isEmpty())) {
            a.gameEntries.addAll(visibleGames);
        }
        a.sortEntries(a.gameEntries, sortMode);

        a.allAppEntries.clear();
        for (AppEntry e : a.rawAllApps) {
            if (!hidden.contains(e.pkg) && GuestModeManager.isAllowed(a, e.pkg, false)) a.allAppEntries.add(e);
        }
        if (sortMode == 2) {
            Collections.sort(a.allAppEntries, (a, b) -> a.title.compareToIgnoreCase(b.title));
        } else if (sortMode == 1) {
            a.sortEntries(a.allAppEntries, 1);
        } else {
            Collections.sort(a.allAppEntries, (a, b) -> a.title.compareToIgnoreCase(b.title));
        }

        a.favoriteEntries.clear();
        Set<String> seenFav = new HashSet<>();
        for (AppEntry e : visibleGames) {
            if (favs.contains(e.pkg) && seenFav.add(e.pkg)) a.favoriteEntries.add(e);
        }
        for (AppEntry e : a.allAppEntries) {
            if (favs.contains(e.pkg) && seenFav.add(e.pkg)) a.favoriteEntries.add(e);
        }
        a.sortEntries(a.favoriteEntries, sortMode);
        if (a.activeTab == MainActivity.TAB_FAVORITES && !a.hasFavorites()) {
            a.activeTab = MainActivity.TAB_GAMES;
            a.selectedIndex = 0;
        }
        a.updateTabVisuals();
    }

    void sortEntries(List<AppEntry> list, final int sortMode) {
        Collections.sort(list, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry ea, AppEntry eb) {
                if (sortMode == 2) {
                    return ea.title.compareToIgnoreCase(eb.title);
                }
                if (sortMode == 1) {
                    long ta = DeXAutoService.getTotalPlayMs(a, ea.pkg);
                    long tb = DeXAutoService.getTotalPlayMs(a, eb.pkg);
                    if (ta != tb) return Long.compare(tb, ta);
                    int ca = DeXAutoService.getPlayCount(a, ea.pkg);
                    int cb = DeXAutoService.getPlayCount(a, eb.pkg);
                    if (ca != cb) return Integer.compare(cb, ca);
                    return ea.title.compareToIgnoreCase(eb.title);
                }
                long la = DeXAutoService.getLastPlayedMs(a, ea.pkg);
                long lb = DeXAutoService.getLastPlayedMs(a, eb.pkg);
                if (la > 0L && lb > 0L) return Long.compare(lb, la);
                if (la > 0L) return -1;
                if (lb > 0L) return 1;
                if (ea.curatedOrder != eb.curatedOrder) return Integer.compare(ea.curatedOrder, eb.curatedOrder);
                return ea.title.compareToIgnoreCase(eb.title);
            }
        });
    }

    void triggerAutoScrape(boolean showToast) {
        List<ArtworkScraper.ScrapeTarget> targets = new ArrayList<>();
        for (AppEntry e : a.rawGames) {
            boolean needVid = ArtworkScraper.resolveVideo(e.pkg) == null
                && !DeXAutoService.isTrailerMissRecent(a, e.pkg);
            if (showToast || e.media.needsScrape() || needVid) {
                targets.add(new ArtworkScraper.ScrapeTarget(
                    e.pkg, e.title, RomScanner.guessScreenScraperSystemId(e.pkg, e.tag, e.romPath), e.tag));
            }
        }
        if (targets.isEmpty()) return;
        a.runScraper(targets, false);
    }

    void runScraper(List<ArtworkScraper.ScrapeTarget> targets, boolean forceOverwrite) {
        ArtworkScraper.scrapeTargetsAsync(a, targets, forceOverwrite, new ArtworkScraper.ScrapeCallback() {
            @Override
            public void onGameUpdated(String pkg, ArtworkScraper.MediaPaths paths) {
                a.updateMediaForPkg(pkg, paths);
            }

            @Override
            public void onComplete(int updatedCount, int totalChecked) {
                if (updatedCount > 0) {
                    Toast.makeText(a,
                        "Artwork updated for " + updatedCount + " game" + (updatedCount == 1 ? "" : "s"),
                        Toast.LENGTH_SHORT).show();
                } else if (forceOverwrite && totalChecked > 0) {
                    Toast.makeText(a, "No new artwork found", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    void updateMediaForPkg(String pkg, ArtworkScraper.MediaPaths paths) {
        for (AppEntry e : a.rawGames) {
            if (e.pkg.equals(pkg)) e.media = paths;
        }
        for (AppEntry e : a.rawAllApps) {
            if (e.pkg.equals(pkg)) e.media = paths;
        }
        a.evictPkgCaches(pkg);
        List<AppEntry> list = a.activeList();
        for (int i = 0; i < Math.min(list.size(), a.cardViews.size()); i++) {
            AppEntry e = list.get(i);
            if (!e.pkg.equals(pkg)) continue;
            FrameLayout card = a.cardViews.get(i);
            ImageView coverIv = card.findViewWithTag("cover");
            ImageView logoIv = card.findViewWithTag("logo");
            View shadeV = card.findViewWithTag("shade");
            ImageView iconIv = card.findViewWithTag("icon");
            View fallbackBox = card.findViewWithTag("fallback");
            boolean isWide = (a.activeTab == MainActivity.TAB_GAMES && i == 0);
            if (coverIv != null && logoIv != null && shadeV != null && iconIv != null && fallbackBox != null) {
                a.loadCardArtAsync(e, isWide, coverIv, logoIv, shadeV, iconIv, fallbackBox);
            }
            if (i == a.selectedIndex) {
                a.lastBgKey = null;
                a.updateHeroBackground(e, 0, true);
            }
        }
    }

    void evictPkgCaches(String pkg) {
        Map<String, Bitmap> cSnap = a.coverCache.snapshot();
        for (String k : cSnap.keySet()) {
            if (k.contains(pkg)) a.coverCache.remove(k);
        }
        Map<String, Bitmap> bSnap = a.bgCache.snapshot();
        for (String k : bSnap.keySet()) {
            if (k.contains(pkg)) a.bgCache.remove(k);
        }
    }

    String formatGameMeta(String pkg) {
        long ts = DeXAutoService.getLastPlayedMs(a, pkg);
        if (ts <= 0L) return "Ready to Play";

        long diffMs = Math.max(0L, System.currentTimeMillis() - ts);
        long mins = diffMs / 60_000L;
        long hrs = mins / 60L;
        long days = hrs / 24L;
        String when;
        if (mins < 2) when = "Just now";
        else if (mins < 60) when = mins + "m ago";
        else if (hrs < 24) when = hrs + "h ago";
        else if (days == 1) when = "Yesterday";
        else when = days + "d ago";

        long totalMs = DeXAutoService.getTotalPlayMs(a, pkg);
        String playStr;
        if (totalMs >= 3_600_000L) {
            playStr = String.format(Locale.US, "%.1f hrs played", totalMs / 3_600_000.0);
        } else if (totalMs >= 60_000L) {
            long pm = totalMs / 60_000L;
            playStr = pm + (pm == 1 ? " min played" : " mins played");
        } else {
            playStr = "< 1 min played";
        }
        return "Last played " + when + "   " + LauncherUiHelpers.BULLET + "   " + playStr;
    }

    String safeLabel(PackageManager pm, ResolveInfo ri, String fallback) {
        try {
            CharSequence cs = ri.loadLabel(pm);
            if (cs != null && cs.length() > 0) return cs.toString().trim();
        } catch (Throwable ignored) {}
        return fallback;
    }

    List<AppEntry> activeList() {
        if (a.activeTab == MainActivity.TAB_GAMES) return a.gameEntries;
        if (a.activeTab == MainActivity.TAB_FAVORITES) return a.favoriteEntries;
        return a.allAppEntries;
    }

    void launchSelected() {
        AppEntry e = a.getSelectedEntry();
        if (e != null) {
            a.launchEntry(e, (a.activeTab == MainActivity.TAB_GAMES) || e.isGame);
        }
    }

    void launchEntry(AppEntry e, boolean autoFullscreen) {
        if (e == null) return;
        a.stopPreviewVideo();
        GameMetadata.LaunchSettings ls = GameMetadata.getLaunchSettings(a, e.pkg);
        boolean effFs = (ls.fullscreen == 1) ? true : ((ls.fullscreen == 0) ? false : autoFullscreen);
        a.applyPerGameOverrides(ls);

        if (e.romPath != null && e.emulatorPkg != null) {
            try {
                Intent intent = RomScanner.buildLaunchIntent(a, e.emulatorPkg, e.romPath, e.tag);
                a.playSfx(a.sfxLaunchId, 0.64f, 1.0f);
                DeXAutoService.recordGameLaunched(a, e.pkg);
                a.needsResortOnResume = true;
                ActivityOptions opts = ActivityOptions.makeBasic();
                Display d = a.getDisplay();
                if (d != null) {
                    opts.setLaunchDisplayId(d.getDisplayId());
                    if (effFs && d.getDisplayId() != Display.DEFAULT_DISPLAY) {
                        DeXAutoService.armGameFullscreen(e.emulatorPkg, d.getDisplayId());
                    }
                }
                a.playLaunchZoomEffect();
                a.startActivity(intent, opts.toBundle());
            } catch (Throwable t) {
                a.restorePerGameOverrides();
                Toast.makeText(a, e.tag + " launch error: " + t.getMessage(), Toast.LENGTH_LONG).show();
            }
            return;
        }
        a.launchPackage(e.pkg, effFs);
    }

    void launchPackage(String pkg, boolean autoFullscreen) {
        try {
            PackageManager pm = a.getPackageManager();
            Intent intent = pm.getLaunchIntentForPackage(pkg);
            if (intent == null) {
                Toast.makeText(a, "Cannot launch " + pkg, Toast.LENGTH_SHORT).show();
                return;
            }
            a.playSfx(a.sfxLaunchId, 0.64f, 1.0f);
            DeXAutoService.recordGameLaunched(a, pkg);
            a.needsResortOnResume = true;
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ActivityOptions opts = ActivityOptions.makeBasic();
            Display d = a.getDisplay();
            if (d != null) {
                opts.setLaunchDisplayId(d.getDisplayId());
                if (autoFullscreen && d.getDisplayId() != Display.DEFAULT_DISPLAY) {
                    DeXAutoService.armGameFullscreen(pkg, d.getDisplayId());
                }
            }
            a.playLaunchZoomEffect();
            a.startActivity(intent, opts.toBundle());
        } catch (Throwable t) {
            Toast.makeText(a, "Launch error: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    void applyPerGameOverrides(GameMetadata.LaunchSettings ls) {
        if (ls == null || !ls.hasAnyOverride()) return;
        if (ls.audio != -1 && a.isDexBuild() && a.hasManifestPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS)) {
            a.savedGlobalAudio = a.readAudioMode();
            a.restoreAudioOnResume = true;
            try {
                Settings.Global.putInt(a.getContentResolver(), MainActivity.KEY_EXT_AUDIO, ls.audio);
            } catch (Throwable ignored) {}
        }
        if (ls.glyphs != -1) {
            a.savedGlobalGlyph = DeXAutoService.getGlyphMode(a);
            a.restoreGlyphOnResume = true;
            DeXAutoService.setGlyphMode(a, ls.glyphs);
        }
        if (ls.brightness != -1) {
            a.savedGlobalBrightness = DeXAutoService.getSavedBrightness(a);
            a.restoreBrightnessOnResume = true;
            DeXAutoService.setSavedBrightness(a, ls.brightness);
            a.applySavedBrightness();
        }
    }

    void restorePerGameOverrides() {
        if (a.restoreAudioOnResume) {
            a.restoreAudioOnResume = false;
            try {
                Settings.Global.putInt(a.getContentResolver(), MainActivity.KEY_EXT_AUDIO, a.savedGlobalAudio);
            } catch (Throwable ignored) {}
        }
        if (a.restoreGlyphOnResume) {
            a.restoreGlyphOnResume = false;
            DeXAutoService.setGlyphMode(a, a.savedGlobalGlyph);
            a.detectController();
            a.updateControllerGlyphs();
        }
        if (a.restoreBrightnessOnResume) {
            a.restoreBrightnessOnResume = false;
            DeXAutoService.setSavedBrightness(a, a.savedGlobalBrightness);
            a.applySavedBrightness();
        }
    }

    boolean isPlayStoreManaged(String pkg) {
        if (pkg == null || pkg.isEmpty() || pkg.startsWith("rom_")) return false;
        ExternalUpdateChecker.StoreInfo si = ExternalUpdateChecker.getStoreInfo(a, pkg);
        return si != null && si.isPlayStore;
    }

    void openPlayStorePage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        try {
            Intent market = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg));
            market.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(market);
        } catch (Throwable t) {
            a.openUrlInBrowser("https://play.google.com/store/apps/details?id=" + pkg);
        }
    }
}
