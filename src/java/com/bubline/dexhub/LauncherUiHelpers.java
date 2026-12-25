package com.bubline.dexhub;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.TypedValue;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class LauncherUiHelpers {
    private LauncherUiHelpers() {}

    static final int COL_BG_DARK = Color.parseColor("#0E141B");
    static final int COL_STEAM_BLUE = Color.parseColor("#1A9FFF");
    static final int COL_STEAM_ICE = Color.parseColor("#66C0F4");
    static final int COL_STEAM_GREEN_TOP = Color.parseColor("#59BF40");
    static final int COL_STEAM_GREEN_BOT = Color.parseColor("#429A2E");
    static final int COL_STEAM_HAIRLINE = Color.parseColor("#FF25303F");
    static final int COL_PANEL_BORDER = Color.parseColor("#FF2A3646");
    static final int COL_TEXT = Color.parseColor("#FFFFFF");
    static final int COL_MUTED = Color.parseColor("#8B929A");
    static final int COL_GREEN = Color.parseColor("#59BF40");
    static final int COL_AMBER = Color.parseColor("#FBBF24");
    static final int COL_RED = Color.parseColor("#F87171");
    static final int CARD_RADIUS_DP = 6;
    static final String BULLET = "\u2022";
    static final String DEG = "\u00B0";
    static final String PLAY = "\u25B6";
    static final String BOLT = "\u26A1";
    static class CuratedDef {
        final String pkg;
        final String title;
        final String tag;
        final int tagColor;
        CuratedDef(String pkg, String title, String tag, int tagColor) {
            this.pkg = pkg;
            this.title = title;
            this.tag = tag;
            this.tagColor = tagColor;
        }
    }

    static final CuratedDef[] CURATED_GAMES = new CuratedDef[] {
        new CuratedDef("com.bubline.totk", "Tears of the Kingdom", "PEANUTS NATIVE", Color.parseColor("#34D399")),
        new CuratedDef("com.bubline.smo", "Super Mario Odyssey", "PEANUTS NATIVE", Color.parseColor("#F87171")),
        new CuratedDef("com.bubline.metroidprime", "Metroid Prime Remastered", "PEANUTS NATIVE", Color.parseColor("#F59E0B")),
        new CuratedDef("com.bubline.mkwdeluxex", "Mario Kart Deluxe", "DOLPHIN", Color.parseColor("#38BDF8")),
        new CuratedDef("com.bubline.burnout", "Burnout Paradise", "PEANUTS NATIVE", Color.parseColor("#FB923C")),
        new CuratedDef("com.bubline.mcd2", "Minecraft Dungeons II", "PEANUTS NATIVE", Color.parseColor("#A78BFA")),
        new CuratedDef("com.mhgu.recomp", "Monster Hunter GU", "RECOMP", Color.parseColor("#FBBF24")),
        new CuratedDef("com.linkzenic.soh", "Ship of Harkinian", "RECOMP", Color.parseColor("#4ADE80")),
        new CuratedDef("org.wwhdrecomp.wwhd", "Wind Waker HD", "RECOMP", Color.parseColor("#38BDF8")),
        new CuratedDef("com.mojang.minecraftpe", "Minecraft", "ANDROID GAME", Color.parseColor("#4ADE80")),
        new CuratedDef("com.dogbytegames.otrnext", "Off The Road 2", "ANDROID GAME", Color.parseColor("#FB923C")),
        new CuratedDef("com.and.games505.TerrariaPaid", "Terraria", "ANDROID GAME", Color.parseColor("#34D399")),
        new CuratedDef("com.brotato.shooting.survivors.games.paid.android", "Brotato", "ANDROID GAME", Color.parseColor("#FBBF24")),
        new CuratedDef("com.gameloft.android.ANMP.GloftA9HM", "Asphalt Legends", "ANDROID GAME", Color.parseColor("#F472B6")),
    };
    static final String[] EMU_KEYWORDS = {
        "retroarch", "ppsspp", "yuzu", "eden", "citron", "azahar", "aethersx2", "nethersx2",
        "duckstation", "melonds", "drastic", "flycast", "vita3k", "winlator", "cemu", "rpcs"
    };
    static int dp(Context ctx, float v) {
        return Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    static GradientDrawable roundBg(Context ctx, int fillColor, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(ctx, radiusDp));
        if (strokeDp > 0 && strokeColor != 0) {
            d.setStroke(dp(ctx, strokeDp), strokeColor);
        }
        return d;
    }

    static GradientDrawable makeGlowOrb(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setColors(new int[] {
            Color.argb(92, Color.red(color), Color.green(color), Color.blue(color)),
            Color.argb(26, Color.red(color), Color.green(color), Color.blue(color)),
            Color.TRANSPARENT
        });
        g.setGradientRadius(360f);
        return g;
    }

    static GradientDrawable makeSteamPlayBg(Context ctx) {
        GradientDrawable g = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { COL_STEAM_GREEN_TOP, COL_STEAM_GREEN_BOT }
        );
        g.setCornerRadius(dp(ctx, 5));
        g.setStroke(dp(ctx, 1), Color.parseColor("#88A3E68F"));
        return g;
    }

    static Drawable makeDrawerBg(Context ctx) {
        GradientDrawable g = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] { Color.parseColor("#EC131B26"), Color.parseColor("#F40D131B") }
        );
        g.setStroke(dp(ctx, 1), Color.parseColor("#2AFFFFFF"));
        return g;
    }

    static Drawable makeActiveTabBg(Context ctx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.parseColor("#22FFFFFF"));
        g.setCornerRadius(dp(ctx, 7));
        return g;
    }

    static boolean isEmulatorOrEngine(String pkg) {
        if (pkg == null) return false;
        String low = pkg.toLowerCase(Locale.US);
        if (low.equals("dev.nxnative.android.peanuts") || low.equals("dev.nxnative.android")
            || low.equals("org.dolphinemu.dolphinemu")) {
            return true;
        }
        for (String kw : EMU_KEYWORDS) {
            if (low.contains(kw)) return true;
        }
        return false;
    }

    static int tagColorFor(String tag, int fallback) {
        if (tag == null) return fallback;
        String u = tag.toUpperCase(Locale.US);
        if (u.contains("DOLPHIN") || u.contains("WII") || u.contains("GC")) return Color.parseColor("#38BDF8");
        if (u.contains("PEANUTS")) return Color.parseColor("#34D399");
        if (u.contains("RECOMP")) return Color.parseColor("#FBBF24");
        if (u.contains("ANDROID")) return Color.parseColor("#4ADE80");
        if (u.contains("EMULATOR")) return Color.parseColor("#60A5FA");
        return fallback;
    }

    static Bitmap trimTransparentPadding(Bitmap src) {
        if (src == null) return null;
        try {
            int w = src.getWidth();
            int h = src.getHeight();
            if (w <= 4 || h <= 4) return src;
            int[] pixels = new int[w * h];
            src.getPixels(pixels, 0, w, 0, 0, w, h);

            int minX = w, minY = h, maxX = -1, maxY = -1;
            for (int y = 0; y < h; y++) {
                int row = y * w;
                for (int x = 0; x < w; x++) {
                    if (Color.alpha(pixels[row + x]) > 12) {
                        if (x < minX) minX = x;
                        if (x > maxX) maxX = x;
                        if (y < minY) minY = y;
                        if (y > maxY) maxY = y;
                    }
                }
            }
            if (maxX < minX || maxY < minY) return src;
            // Small safety margin so anti-aliased edges stay crisp
            minX = Math.max(0, minX - 2);
            minY = Math.max(0, minY - 2);
            maxX = Math.min(w - 1, maxX + 2);
            maxY = Math.min(h - 1, maxY + 2);
            int nw = maxX - minX + 1;
            int nh = maxY - minY + 1;
            if (nw >= w - 4 && nh >= h - 4) return src;
            Bitmap trimmed = Bitmap.createBitmap(src, minX, minY, nw, nh);
            if (trimmed != src) src.recycle();
            return trimmed;
        } catch (Throwable t) {
            return src;
        }
    }

    static Bitmap drawableToSmallBitmap(Drawable d, int size) {
        if (d == null) return null;
        try {
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            d.setBounds(0, 0, size, size);
            d.draw(c);
            return bmp;
        } catch (Throwable t) {
            return null;
        }
    }

    static int extractAccentColor(Bitmap bmp) {
        if (bmp == null) return COL_STEAM_BLUE;
        try {
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            if (w <= 0 || h <= 0) return COL_STEAM_BLUE;
            float[] hsv = new float[3];
            float bestScore = -1f;
            int bestCol = COL_STEAM_BLUE;
            int grid = 12;
            for (int gy = 0; gy < grid; gy++) {
                int y = Math.min(h - 1, (gy * h) / grid + h / (grid * 2));
                for (int gx = 0; gx < grid; gx++) {
                    int x = Math.min(w - 1, (gx * w) / grid + w / (grid * 2));
                    int p = bmp.getPixel(x, y);
                    if (Color.alpha(p) < 128) continue;
                    Color.colorToHSV(p, hsv);
                    float sat = hsv[1];
                    float val = hsv[2];
                    if (sat < 0.22f || val < 0.20f || val > 0.96f) continue;
                    float score = sat * val * (1f - Math.abs(val - 0.65f) * 0.5f);
                    if (score > bestScore) {
                        bestScore = score;
                        bestCol = p;
                    }
                }
            }
            if (bestScore < 0f) return COL_STEAM_BLUE;
            Color.colorToHSV(bestCol, hsv);
            hsv[1] = Math.max(0.45f, Math.min(0.85f, hsv[1]));
            hsv[2] = Math.max(0.68f, Math.min(0.95f, hsv[2]));
            return Color.HSVToColor(hsv);
        } catch (Throwable t) {
            return COL_STEAM_BLUE;
        }
    }

    static int blendColor(int c1, int c2, float ratio) {
        float inv = 1f - ratio;
        int r = Math.round(Color.red(c1) * inv + Color.red(c2) * ratio);
        int g = Math.round(Color.green(c1) * inv + Color.green(c2) * ratio);
        int b = Math.round(Color.blue(c1) * inv + Color.blue(c2) * ratio);
        return Color.rgb(r, g, b);
    }

    static Bitmap decodeSampled(String path, int reqW, int reqH, boolean keepAlpha) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int inSample = 1;
            int h = o.outHeight;
            int w = o.outWidth;
            while ((h / inSample) > reqH * 1.4 && (w / inSample) > reqW * 1.4) {
                inSample *= 2;
            }
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = inSample;
            o2.inPreferredConfig = keepAlpha ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
            Bitmap raw = BitmapFactory.decodeFile(path, o2);
            if (raw == null) return null;
            if (raw.getWidth() > reqW * 1.25f || raw.getHeight() > reqH * 1.25f) {
                float scale = Math.min((float) reqW / raw.getWidth(), (float) reqH / raw.getHeight());
                int nw = Math.max(1, Math.round(raw.getWidth() * scale));
                int nh = Math.max(1, Math.round(raw.getHeight() * scale));
                Bitmap scaled = Bitmap.createScaledBitmap(raw, nw, nh, true);
                if (scaled != raw) raw.recycle();
                return scaled;
            }
            return raw;
        } catch (Throwable t) {
            return null;
        }
    }

    static String formatRelativeTime(long tsMs) {
        long diff = Math.max(0L, System.currentTimeMillis() - tsMs);
        long mins = diff / 60_000L;
        if (mins < 2) return "just now";
        if (mins < 60) return mins + "m ago";
        long hrs = mins / 60L;
        if (hrs < 24) return hrs + "h ago";
        return (hrs / 24L) + "d ago";
    }

}
