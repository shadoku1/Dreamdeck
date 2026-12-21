package com.bubline.dexhub;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Minimalist, quiet 2000s-console-inspired boot intro (PS2 / GameCube / PSP / Wii vibe).
 *
 * Uses true alpha-composited scrim dissolve + a coordinated RevealListener callback so the
 * live launcher dashboard lifts seamlessly through the mist with zero black flash or hard cut.
 */
public class BootSplashView extends View {

    public interface RevealListener {
        /** Called smoothly as the intro hands off to the live launcher UI (0 = hidden, 1 = visible). */
        void onRevealProgress(float t);
    }

    private static final int TOTAL_MS = 5200;
    private static final int MOTE_COUNT = 16;

    // Dissolve window: emblem & text soften ahead of scrim while launcher glides in underneath.
    private static final float REVEAL_START = 0.68f;
    private static final float SCRIM_OUT_START = 0.72f;

    private final float density;
    private final float spScale;
    private final Runnable onFinished;
    private final RevealListener revealListener;

    private ValueAnimator masterAnim;
    private ValueAnimator skipAnim;
    private float progress = 0f;
    private float skipFade = 0f; // 0 = normal playback, 1 = dismissed
    private float startRevealAtSkip = 0f;
    private boolean finished = false;
    private boolean dismissing = false;

    // Seeded ambient dust motes (very subtle, slow drift)
    private final float[] mX = new float[MOTE_COUNT];
    private final float[] mY = new float[MOTE_COUNT];
    private final float[] mDriftX = new float[MOTE_COUNT];
    private final float[] mDriftY = new float[MOTE_COUNT];
    private final float[] mSize = new float[MOTE_COUNT];
    private final float[] mPhase = new float[MOTE_COUNT];
    private final float[] mWeight = new float[MOTE_COUNT];

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpRect = new RectF();
    private final RectF glassRect = new RectF();
    private final Path tmpPath = new Path();
    private final Path clipPath = new Path();

    // Cached static shaders regenerated only when view size changes
    private int lastW = 0;
    private int lastH = 0;
    private RadialGradient baseGlowShader;
    private android.graphics.Bitmap bgBitmap;

    private void ensureBackdropBitmap(int w, int h, float cx, float cy) {
        if (bgBitmap != null && lastW == w && lastH == h) return;
        if (bgBitmap != null) {
            bgBitmap.recycle();
            bgBitmap = null;
        }
        lastW = w;
        lastH = h;
        // Render at quarter-res with ordered dithering so the dark midnight glow has zero 8-bit banding.
        int bw = Math.max(64, w / 4);
        int bh = Math.max(64, h / 4);
        float bcx = cx * 0.25f;
        float bcy = cy * 0.25f;
        float br = Math.max(bw, bh) * 0.65f;
        int[] px = new int[bw * bh];
        long s = 13379001L;
        for (int y = 0; y < bh; y++) {
            float dy = (y - bcy) / Math.max(1f, br);
            for (int x = 0; x < bw; x++) {
                float dx = (x - bcx) / Math.max(1f, br);
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d > 1f) d = 1f;
                float inv = 1f - d;
                float glow = inv * inv * (0.65f + 0.35f * inv);
                s = s * 6364136223846793005L + 1442695040888963407L;
                float dither = (((s >>> 48) & 0xFF) / 255f - 0.5f) * 1.15f;
                int r = Math.max(0, Math.min(255, Math.round(5f + 13f * glow + dither)));
                int g = Math.max(0, Math.min(255, Math.round(7f + 18f * glow + dither)));
                int b = Math.max(0, Math.min(255, Math.round(12f + 27f * glow + dither)));
                px[y * bw + x] = Color.rgb(r, g, b);
            }
        }
        bgBitmap = android.graphics.Bitmap.createBitmap(px, bw, bh, android.graphics.Bitmap.Config.ARGB_8888);
    }

    public BootSplashView(Context context, Runnable onFinished, RevealListener revealListener) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        this.spScale = context.getResources().getDisplayMetrics().scaledDensity;
        this.onFinished = onFinished;
        this.revealListener = revealListener;

        setClickable(true);
        setFocusable(false);
        setFocusableInTouchMode(false);
        setDefaultFocusHighlightEnabled(false);

        paint.setDither(true);
        strokePaint.setDither(true);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        Typeface lightTf;
        try {
            lightTf = Typeface.create("sans-serif-light", Typeface.NORMAL);
        } catch (Throwable ignored) {
            lightTf = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL);
        }
        titlePaint.setTypeface(lightTf);
        titlePaint.setTextAlign(Paint.Align.CENTER);

        long seed = 20010914L;
        for (int i = 0; i < MOTE_COUNT; i++) {
            float r1 = nextRand(seed); seed = advance(seed);
            float r2 = nextRand(seed); seed = advance(seed);
            float r3 = nextRand(seed); seed = advance(seed);
            float r4 = nextRand(seed); seed = advance(seed);
            float r5 = nextRand(seed); seed = advance(seed);
            float r6 = nextRand(seed); seed = advance(seed);
            mX[i] = 0.08f + r1 * 0.84f;
            mY[i] = 0.14f + r2 * 0.72f;
            mDriftX[i] = (r3 - 0.5f) * 0.036f;
            mDriftY[i] = -(0.015f + r4 * 0.042f);
            mSize[i] = 1.0f + r5 * 2.1f;
            mPhase[i] = r6 * (float) (Math.PI * 2.0);
            mWeight[i] = 0.35f + r4 * 0.65f;
        }

        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissFast();
            }
        });
    }

    private long advance(long s) {
        return s * 6364136223846793005L + 1442695040888963407L;
    }

    private float nextRand(long s) {
        long x = advance(s);
        return ((x >>> 40) & 0xFFFF) / 65535f;
    }

    private float dp(float v) {
        return v * density;
    }

    private float sp(float v) {
        return v * spScale;
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static float range(float p, float a, float b) {
        return clamp01((p - a) / Math.max(0.0001f, b - a));
    }

    private static float easeOutQuint(float t) {
        float inv = 1f - t;
        float i2 = inv * inv;
        return 1f - i2 * i2 * inv;
    }

    private static float easeOutCubic(float t) {
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    private static float easeInOutSine(float t) {
        return 0.5f - 0.5f * (float) Math.cos(Math.PI * t);
    }

    private static float easeInOutCubic(float t) {
        return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
    }

    public void start() {
        cancelAnims();
        finished = false;
        dismissing = false;
        progress = 0f;
        skipFade = 0f;
        startRevealAtSkip = 0f;
        if (revealListener != null) {
            revealListener.onRevealProgress(0f);
        }

        masterAnim = ValueAnimator.ofFloat(0f, 1f);
        masterAnim.setDuration(TOTAL_MS);
        masterAnim.setInterpolator(new LinearInterpolator());
        masterAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                if (dismissing || finished) return;
                progress = ((Float) animation.getAnimatedValue()).floatValue();
                float revealT = easeInOutCubic(range(progress, REVEAL_START, 1.0f));
                if (revealListener != null) {
                    revealListener.onRevealProgress(revealT);
                }
                invalidate();
            }
        });
        masterAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (!dismissing) {
                    finishOnce();
                }
            }
        });
        masterAnim.start();
    }

    public void dismissFast() {
        if (dismissing || finished) return;
        dismissing = true;
        startRevealAtSkip = easeInOutCubic(range(progress, REVEAL_START, 1.0f));
        if (masterAnim != null) {
            masterAnim.cancel();
            masterAnim = null;
        }
        skipAnim = ValueAnimator.ofFloat(0f, 1f);
        skipAnim.setDuration(260L);
        skipAnim.setInterpolator(new LinearInterpolator());
        skipAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                float raw = ((Float) animation.getAnimatedValue()).floatValue();
                skipFade = easeInOutSine(raw);
                float rev = startRevealAtSkip + (1f - startRevealAtSkip) * skipFade;
                if (revealListener != null) {
                    revealListener.onRevealProgress(rev);
                }
                invalidate();
            }
        });
        skipAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                finishOnce();
            }
        });
        skipAnim.start();
    }

    public void cancelSilently() {
        finished = true;
        dismissing = true;
        cancelAnims();
    }

    private void cancelAnims() {
        if (masterAnim != null) {
            masterAnim.cancel();
            masterAnim = null;
        }
        if (skipAnim != null) {
            skipAnim.cancel();
            skipAnim = null;
        }
    }

    private void finishOnce() {
        if (finished) return;
        finished = true;
        cancelAnims();
        if (revealListener != null) {
            revealListener.onRevealProgress(1f);
        }
        if (onFinished != null) {
            onFinished.run();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        cancelAnims();
        if (bgBitmap != null) {
            bgBitmap.recycle();
            bgBitmap = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float cx = w * 0.5f;
        float minDim = Math.min(w, h);
        boolean compact = minDim < dp(560);
        float cy = h * (compact ? 0.44f : 0.45f);
        float p = progress;

        // Separate fade curves for clean mist-like handoff over the live launcher
        float skipMult = 1f - skipFade;
        float scrimAlpha = (1f - easeInOutSine(range(p, SCRIM_OUT_START, 1.0f))) * skipMult;
        float contentFadeOut = (1f - easeInOutCubic(range(p, 0.69f, 0.90f))) * skipMult;
        float exhaleScale = 1f + 0.048f * easeInOutSine(range(p, 0.68f, 0.94f));

        ensureBackdropBitmap(w, h, cx, cy);

        // 1. Quiet deep midnight backdrop dissolving smoothly to transparent over live launcher
        int bgA = Math.round(255f * scrimAlpha);
        if (bgA > 1 && bgBitmap != null) {
            paint.setFilterBitmap(true);
            paint.setAlpha(bgA);
            tmpRect.set(0f, 0f, w, h);
            canvas.drawBitmap(bgBitmap, null, tmpRect, paint);
            paint.setAlpha(255);
        }

        if (contentFadeOut <= 0.004f) {
            return;
        }

        // 2. Soft breathing moonlight-slate ambient halo behind the emblem (no loud neon)
        float wakeIn = easeOutCubic(range(p, 0.00f, 0.36f));
        float breath = 0.92f + 0.08f * (float) Math.sin(p * Math.PI * 2.2);
        float haloR = minDim * (0.28f + 0.14f * wakeIn) * breath;
        paint.setShader(new RadialGradient(
            cx, cy, Math.max(1f, haloR),
            new int[] {
                Color.argb(Math.round(52f * wakeIn * contentFadeOut), 148, 180, 218),
                Color.argb(Math.round(22f * wakeIn * contentFadeOut), 96, 126, 168),
                Color.TRANSPARENT
            },
            new float[] { 0f, 0.48f, 1f },
            Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(cx, cy, haloR, paint);
        paint.setShader(null);

        // 3. Whisper-soft slow-drifting ambient dust motes (PSP / PS2 serenity)
        float moteAlphaBase = easeOutCubic(range(p, 0.05f, 0.30f)) * contentFadeOut;
        if (moteAlphaBase > 0.01f) {
            for (int i = 0; i < MOTE_COUNT; i++) {
                float mx = (mX[i] + mDriftX[i] * p) * w;
                float my = (mY[i] + mDriftY[i] * p) * h;
                float twinkle = 0.55f + 0.45f * (float) Math.sin(p * 8.5f + mPhase[i]);
                int a = Math.round(56f * moteAlphaBase * twinkle * mWeight[i]);
                if (a <= 1) continue;
                paint.setColor(Color.argb(a, 198, 216, 238));
                canvas.drawCircle(mx, my, dp(mSize[i]), paint);
            }
        }

        // 4. Minimalist geometric emblem assembly (GameCube / PS2 / PSP translucent glass mark)
        float markSize = compact ? dp(68) : dp(86);
        float markHalf = markSize * 0.5f;
        float corner = markSize * 0.23f;

        canvas.save();
        canvas.translate(cx, cy - dp(compact ? 14 : 18));
        canvas.scale(exhaleScale, exhaleScale);

        // 4a. Subtle rounded glass tile cradle that materializes gently as segments lock in
        float frameIn = easeOutCubic(range(p, 0.16f, 0.46f));
        float frameA = frameIn * contentFadeOut;
        if (frameA > 0.01f) {
            glassRect.set(-markHalf, -markHalf, markHalf, markHalf);
            paint.setShader(new LinearGradient(
                -markHalf, -markHalf, markHalf, markHalf,
                Color.argb(Math.round(54f * frameA), 198, 218, 240),
                Color.argb(Math.round(18f * frameA), 74, 98, 128),
                Shader.TileMode.CLAMP
            ));
            canvas.drawRoundRect(glassRect, corner, corner, paint);
            paint.setShader(null);

            strokePaint.setStrokeWidth(dp(1.0f));
            strokePaint.setColor(Color.argb(Math.round(108f * frameA), 210, 224, 242));
            canvas.drawRoundRect(glassRect, corner, corner, strokePaint);
        }

        // 4b. Four sleek translucent segments gliding inward with quintic damping (zero bounce)
        float strokeW = markSize * 0.095f;
        strokePaint.setStrokeWidth(strokeW);

        // Left vertical frosted pillar (forms spine of minimalist D)
        float tLeft = easeOutQuint(range(p, 0.08f, 0.36f));
        if (tLeft > 0.005f) {
            float offX = -dp(18) * (1f - tLeft);
            float offY = dp(6) * (1f - tLeft);
            float a = tLeft * contentFadeOut;
            canvas.save();
            canvas.translate(offX, offY);
            canvas.rotate(-6f * (1f - tLeft));
            strokePaint.setColor(Color.argb(Math.round(235f * a), 232, 240, 250));
            float x = -markSize * 0.18f;
            float y = markSize * 0.21f;
            canvas.drawLine(x, -y, x, y, strokePaint);
            canvas.restore();
        }

        // Top-right frosted glass arc
        float tTop = easeOutQuint(range(p, 0.14f, 0.42f));
        if (tTop > 0.005f) {
            float offX = dp(14) * (1f - tTop);
            float offY = -dp(14) * (1f - tTop);
            float a = tTop * contentFadeOut;
            canvas.save();
            canvas.translate(offX, offY);
            canvas.rotate(8f * (1f - tTop));
            strokePaint.setColor(Color.argb(Math.round(220f * a), 214, 228, 244));
            float x = -markSize * 0.18f;
            float y = markSize * 0.21f;
            tmpPath.reset();
            tmpPath.moveTo(x, -y);
            tmpPath.lineTo(x + markSize * 0.12f, -y);
            tmpRect.set(x - markSize * 0.09f, -y, x + markSize * 0.39f, y);
            tmpPath.arcTo(tmpRect, -90f, 92f, false);
            canvas.drawPath(tmpPath, strokePaint);
            canvas.restore();
        }

        // Bottom-right frosted glass arc
        float tBot = easeOutQuint(range(p, 0.20f, 0.48f));
        if (tBot > 0.005f) {
            float offX = dp(14) * (1f - tBot);
            float offY = dp(14) * (1f - tBot);
            float a = tBot * contentFadeOut;
            canvas.save();
            canvas.translate(offX, offY);
            canvas.rotate(-7f * (1f - tBot));
            strokePaint.setColor(Color.argb(Math.round(205f * a), 192, 212, 236));
            float x = -markSize * 0.18f;
            float y = markSize * 0.21f;
            tmpPath.reset();
            tmpRect.set(x - markSize * 0.09f, -y, x + markSize * 0.39f, y);
            tmpPath.arcTo(tmpRect, 90f, -92f, false);
            tmpPath.moveTo(x + markSize * 0.12f, y);
            tmpPath.lineTo(x, y);
            canvas.drawPath(tmpPath, strokePaint);
            canvas.restore();
        }

        // 4c. Quiet inner glowing diamond/pip settling into the center hollow (Wii/PSP calm light)
        float tPip = easeOutQuint(range(p, 0.28f, 0.54f));
        if (tPip > 0.005f) {
            float a = tPip * contentFadeOut;
            float pipPulse = 0.88f + 0.12f * (float) Math.sin(p * Math.PI * 3.0);
            float pipR = markSize * 0.068f * (0.65f + 0.35f * tPip) * pipPulse;
            float px = markSize * 0.02f;
            // Tiny soft halo
            paint.setShader(new RadialGradient(
                px, 0f, pipR * 3.2f,
                new int[] {
                    Color.argb(Math.round(120f * a), 165, 200, 238),
                    Color.TRANSPARENT
                },
                null, Shader.TileMode.CLAMP
            ));
            canvas.drawCircle(px, 0f, pipR * 3.2f, paint);
            paint.setShader(null);

            // Crisp soft rounded diamond
            paint.setColor(Color.argb(Math.round(235f * a), 218, 234, 250));
            tmpPath.reset();
            tmpPath.moveTo(px - pipR * 0.6f, -pipR * 0.9f);
            tmpPath.lineTo(px + pipR * 1.1f, 0f);
            tmpPath.lineTo(px - pipR * 0.6f, pipR * 0.9f);
            tmpPath.close();
            canvas.drawPath(tmpPath, paint);
        }

        // 4d. Single slow, gentle frosted specular sheen across the rounded glass tile
        float sheenT = range(p, 0.38f, 0.60f);
        if (frameA > 0.01f && sheenT > 0.005f && sheenT < 0.995f) {
            canvas.save();
            clipPath.reset();
            glassRect.set(-markHalf, -markHalf, markHalf, markHalf);
            clipPath.addRoundRect(glassRect, corner, corner, Path.Direction.CW);
            canvas.clipPath(clipPath);
            float sx = (-1.3f + sheenT * 2.6f) * markSize;
            float sw = markSize * 0.38f;
            float sheenA = (float) Math.sin(sheenT * Math.PI) * 58f * frameA;
            paint.setShader(new LinearGradient(
                sx - sw, -markHalf, sx + sw, markHalf,
                new int[] { Color.TRANSPARENT, Color.argb(Math.round(sheenA), 232, 242, 255), Color.TRANSPARENT },
                null, Shader.TileMode.CLAMP
            ));
            canvas.drawRect(-markHalf, -markHalf, markHalf, markHalf, paint);
            paint.setShader(null);
            canvas.restore();
        }

        canvas.restore();

        // 5. Understated 2000s-era wordmark & hairline rule
        float textIn = easeOutCubic(range(p, 0.32f, 0.62f));
        float textA = textIn * contentFadeOut;
        if (textA > 0.008f) {
            float titleY = cy - dp(compact ? 14 : 18) + markHalf + dp(compact ? 36 : 44) + (1f - textIn) * dp(10);
            titlePaint.setTextSize(sp(compact ? 21f : 27f));
            titlePaint.setLetterSpacing(0.18f + 0.11f * textIn);
            titlePaint.setColor(Color.argb(Math.round(240f * textA), 234, 240, 248));
            titlePaint.setShadowLayer(dp(10), 0f, 0f, Color.argb(Math.round(62f * textA), 140, 174, 214));
            canvas.drawText("DreamDeck", cx, titleY, titlePaint);
            titlePaint.clearShadowLayer();

            // Delicate horizontal hairline rule
            float lineT = easeOutQuint(range(p, 0.40f, 0.66f));
            float lineW = dp(compact ? 96 : 132) * lineT;
            float lineY = titleY + dp(compact ? 13 : 16);
            if (lineW > 1f) {
                paint.setShader(new LinearGradient(
                    cx - lineW * 0.5f, lineY, cx + lineW * 0.5f, lineY,
                    new int[] {
                        Color.TRANSPARENT,
                        Color.argb(Math.round(92f * textA), 178, 200, 228),
                        Color.TRANSPARENT
                    },
                    new float[] { 0f, 0.5f, 1f },
                    Shader.TileMode.CLAMP
                ));
                canvas.drawRect(cx - lineW * 0.5f, lineY, cx + lineW * 0.5f, lineY + Math.max(1f, dp(0.8f)), paint);
                paint.setShader(null);
            }
        }
    }
}
