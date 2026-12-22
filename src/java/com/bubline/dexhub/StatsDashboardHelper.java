package com.bubline.dexhub;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Computes and renders the Steam-style Library Stats & Gaming Recap dashboard.
 */
public class StatsDashboardHelper {

    public static class Item {
        public final String pkg;
        public final String title;
        public final String tag;

        public Item(String pkg, String title, String tag) {
            this.pkg = pkg;
            this.title = title;
            this.tag = (tag != null && !tag.isEmpty()) ? tag : "OTHER";
        }
    }

    public static class GameStat {
        public final String pkg, title, tag;
        public final long playMs;
        public final int launches;

        GameStat(String pkg, String title, String tag, long playMs, int launches) {
            this.pkg = pkg;
            this.title = title;
            this.tag = tag;
            this.playMs = playMs;
            this.launches = launches;
        }
    }

    public static class PlatformStat {
        public final String tag;
        public final int gameCount;
        public final long playMs;

        PlatformStat(String tag, int gameCount, long playMs) {
            this.tag = tag;
            this.gameCount = gameCount;
            this.playMs = playMs;
        }
    }

    public static class Summary {
        public long totalMs;
        public int totalLaunches;
        public int gamesPlayed;
        public int totalGames;
        public int completedCount;
        public int hundredCount;
        public int currentStreak;
        public int longestStreak;
        public final List<GameStat> top5 = new ArrayList<>();
        public final List<PlatformStat> platforms = new ArrayList<>();
    }

    public static Summary compute(Context ctx, List<Item> games) {
        Summary s = new Summary();
        if (games == null) return s;
        s.totalGames = games.size();

        List<GameStat> all = new ArrayList<>();
        Map<String, Integer> pCount = new HashMap<>();
        Map<String, Long> pMs = new HashMap<>();

        for (Item it : games) {
            long ms = DeXAutoService.getTotalPlayMs(ctx, it.pkg);
            int launches = DeXAutoService.getPlayCount(ctx, it.pkg);
            int status = CollectionManager.getPlayStatus(ctx, it.pkg);
            s.totalMs += ms;
            s.totalLaunches += launches;
            if (ms > 0 || launches > 0) s.gamesPlayed++;
            if (status == CollectionManager.STATUS_COMPLETED) s.completedCount++;
            if (status == CollectionManager.STATUS_HUNDRED) {
                s.completedCount++;
                s.hundredCount++;
            }
            if (ms > 0 || launches > 0) {
                all.add(new GameStat(it.pkg, it.title, it.tag, ms, launches));
            }
            Integer prevC = pCount.get(it.tag);
            pCount.put(it.tag, (prevC != null ? prevC : 0) + 1);
            Long prevM = pMs.get(it.tag);
            pMs.put(it.tag, (prevM != null ? prevM : 0L) + ms);
        }

        Collections.sort(all, (a, b) -> {
            int c = Long.compare(b.playMs, a.playMs);
            return (c != 0) ? c : Integer.compare(b.launches, a.launches);
        });
        for (int i = 0; i < Math.min(5, all.size()); i++) {
            s.top5.add(all.get(i));
        }

        for (Map.Entry<String, Integer> e : pCount.entrySet()) {
            String tag = e.getKey();
            s.platforms.add(new PlatformStat(tag, e.getValue(), pMs.containsKey(tag) ? pMs.get(tag) : 0L));
        }
        Collections.sort(s.platforms, (a, b) -> {
            int c = Integer.compare(b.gameCount, a.gameCount);
            return (c != 0) ? c : Long.compare(b.playMs, a.playMs);
        });

        int[] streaks = computeStreaks(DeXAutoService.getPlayDays(ctx));
        s.currentStreak = streaks[0];
        s.longestStreak = streaks[1];
        return s;
    }

    private static int[] computeStreaks(Set<String> playDays) {
        if (playDays == null || playDays.isEmpty()) return new int[]{ 0, 0 };
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

        // Current streak (starting today, or yesterday if not played yet today)
        Calendar cal = Calendar.getInstance();
        int current = 0;
        String todayStr = fmt.format(cal.getTime());
        if (!playDays.contains(todayStr)) {
            cal.add(Calendar.DAY_OF_YEAR, -1);
        }
        while (playDays.contains(fmt.format(cal.getTime()))) {
            current++;
            cal.add(Calendar.DAY_OF_YEAR, -1);
        }

        // Longest streak
        List<String> sorted = new ArrayList<>(playDays);
        Collections.sort(sorted);
        int longest = 0;
        int run = 0;
        Long prevDayIdx = null;
        for (String d : sorted) {
            try {
                long ms = fmt.parse(d).getTime();
                long dayIdx = Math.round(ms / 86_400_000.0);
                if (prevDayIdx != null && dayIdx == prevDayIdx + 1) run++;
                else run = 1;
                if (run > longest) longest = run;
                prevDayIdx = dayIdx;
            } catch (Throwable ignored) {}
        }
        return new int[]{ current, longest };
    }

    public static void populateView(Context ctx, LinearLayout root, Summary s, int accentColor, boolean isCompact) {
        root.removeAllViews();
        float d = ctx.getResources().getDisplayMetrics().density;

        // 1) KPI cards row
        LinearLayout kpiRow = new LinearLayout(ctx);
        kpiRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        klp.bottomMargin = Math.round(14 * d);
        root.addView(kpiRow, klp);

        String totalTime = formatDuration(s.totalMs);
        String[] kVals = {
            totalTime,
            String.valueOf(s.totalLaunches),
            s.gamesPlayed + " / " + s.totalGames,
            s.completedCount + (s.hundredCount > 0 ? (" (" + s.hundredCount + " ★)") : ""),
            s.currentStreak + "d"
        };
        String[] kLbls = { "PLAY TIME", "LAUNCHES", "PLAYED", "COMPLETED", "STREAK" };
        for (int i = 0; i < kVals.length; i++) {
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setBackground(roundBg(Color.parseColor("#FF141D29"), 8 * d, Color.parseColor("#FF2A3544"), 1));
            int pv = Math.round((isCompact ? 9 : 14) * d);
            int ph = Math.round((isCompact ? 6 : 10) * d);
            card.setPadding(ph, pv, ph, pv);

            TextView val = new TextView(ctx);
            val.setText(kVals[i]);
            val.setTextColor(Color.WHITE);
            val.setTypeface(Typeface.DEFAULT_BOLD);
            val.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 13 : 19);
            val.setSingleLine(true);
            card.addView(val);

            TextView lbl = new TextView(ctx);
            lbl.setText(kLbls[i]);
            lbl.setTextColor(Color.parseColor("#94A3B8"));
            lbl.setTypeface(Typeface.DEFAULT_BOLD);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 8.5f : 10);
            lbl.setLetterSpacing(0.08f);
            card.addView(lbl);

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < kVals.length - 1) clp.rightMargin = Math.round(8 * d);
            kpiRow.addView(card, clp);
        }

        // 2) Top 5 Most Played bar chart
        addSectionTitle(ctx, root, "TOP 5 MOST PLAYED", d, isCompact);
        LinearLayout topBox = makeGlassBox(ctx, d, isCompact);
        if (s.top5.isEmpty()) {
            TextView empty = new TextView(ctx);
            empty.setText("Play some games to build your personal chart!");
            empty.setTextColor(Color.parseColor("#94A3B8"));
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 11.5f : 13);
            topBox.addView(empty);
        } else {
            long maxMs = Math.max(1L, s.top5.get(0).playMs);
            int maxLaunches = Math.max(1, s.top5.get(0).launches);
            for (int i = 0; i < s.top5.size(); i++) {
                GameStat g = s.top5.get(i);
                float frac = (s.top5.get(0).playMs > 0)
                    ? (g.playMs / (float) maxMs)
                    : (g.launches / (float) maxLaunches);
                String right = (g.playMs > 0)
                    ? (formatDuration(g.playMs) + " · " + g.launches + "x")
                    : (g.launches + " launch" + (g.launches == 1 ? "" : "es"));
                addBarRow(ctx, topBox, (i + 1) + ". " + g.title, right, Math.max(0.06f, frac), accentColor, d, isCompact, i < s.top5.size() - 1);
            }
        }
        root.addView(topBox, boxLp(d));

        // 3) Platform breakdown
        addSectionTitle(ctx, root, "PLATFORM BREAKDOWN", d, isCompact);
        LinearLayout platBox = makeGlassBox(ctx, d, isCompact);
        int maxCount = 1;
        for (PlatformStat p : s.platforms) {
            if (p.gameCount > maxCount) maxCount = p.gameCount;
        }
        int limit = Math.min(8, s.platforms.size());
        for (int i = 0; i < limit; i++) {
            PlatformStat p = s.platforms.get(i);
            float frac = Math.max(0.06f, p.gameCount / (float) maxCount);
            String right = p.gameCount + (p.gameCount == 1 ? " game" : " games")
                + (p.playMs > 0 ? (" · " + formatDuration(p.playMs)) : "");
            addBarRow(ctx, platBox, p.tag, right, frac, Color.parseColor("#FF38BDF8"), d, isCompact, i < limit - 1);
        }
        root.addView(platBox, boxLp(d));
    }

    private static void addSectionTitle(Context ctx, LinearLayout root, String title, float d, boolean isCompact) {
        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextColor(Color.parseColor("#94A3B8"));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 9.5f : 11);
        tv.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(6 * d);
        lp.bottomMargin = Math.round(6 * d);
        root.addView(tv, lp);
    }

    private static LinearLayout makeGlassBox(Context ctx, float d, boolean isCompact) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(roundBg(Color.parseColor("#FF141D29"), 8 * d, Color.parseColor("#FF2A3544"), 1));
        int p = Math.round((isCompact ? 12 : 16) * d);
        box.setPadding(p, p, p, p);
        return box;
    }

    private static LinearLayout.LayoutParams boxLp(float d) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Math.round(12 * d);
        return lp;
    }

    private static void addBarRow(Context ctx, LinearLayout parent, String left, String right,
                                  float frac, int barColor, float d, boolean isCompact, boolean marginBottom) {
        LinearLayout wrap = new LinearLayout(ctx);
        wrap.setOrientation(LinearLayout.VERTICAL);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        TextView lTv = new TextView(ctx);
        lTv.setText(left);
        lTv.setTextColor(Color.parseColor("#DCE3EC"));
        lTv.setTypeface(Typeface.DEFAULT_BOLD);
        lTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 11.5f : 13);
        lTv.setSingleLine(true);
        lTv.setEllipsize(TextUtils.TruncateAt.END);
        hdr.addView(lTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView rTv = new TextView(ctx);
        rTv.setText(right);
        rTv.setTextColor(Color.parseColor("#94A3B8"));
        rTv.setTypeface(Typeface.DEFAULT_BOLD);
        rTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, isCompact ? 10.5f : 12);
        hdr.addView(rTv);
        wrap.addView(hdr);

        LinearLayout track = new LinearLayout(ctx);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackground(roundBg(Color.parseColor("#FF202B3A"), 4 * d, 0, 0));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Math.round((isCompact ? 7 : 9) * d));
        tlp.topMargin = Math.round(4 * d);
        wrap.addView(track, tlp);

        View fill = new View(ctx);
        fill.setBackground(roundBg(barColor, 4 * d, 0, 0));
        track.addView(fill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, Math.min(1f, frac)));
        track.addView(new View(ctx), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, Math.max(0f, 1f - Math.min(1f, frac))));

        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (marginBottom) wlp.bottomMargin = Math.round(10 * d);
        parent.addView(wrap, wlp);
    }

    private static String formatDuration(long ms) {
        if (ms <= 0L) return "0m";
        long mins = Math.max(1L, ms / 60_000L);
        if (mins < 60L) return mins + "m";
        long hrs = mins / 60L;
        long rem = mins % 60L;
        return rem > 0 ? (hrs + "h " + rem + "m") : (hrs + "h");
    }

    private static GradientDrawable roundBg(int fill, float radiusPx, int stroke, int strokeW) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radiusPx);
        if (strokeW > 0) g.setStroke(strokeW, stroke);
        return g;
    }
}
