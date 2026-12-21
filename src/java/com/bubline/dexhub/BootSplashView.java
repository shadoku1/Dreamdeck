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

public class BootSplashView extends View {

    private static final int TOTAL_MS = 6500;
    private static final int PARTICLE_COUNT = 36;

    private final float density;
    private final float spScale;
    private final String subtitle;
    private final String versionLabel;
    private final Runnable onFinished;

    private ValueAnimator masterAnim;
    private float progress = 0f;
    private boolean finished = false;
    private boolean dismissing = false;

    // Seeded orbital particle data: angle, baseRadiusNorm, speedNorm, sizeDp, phase, isBright
    private final float[] pAngle = new float[PARTICLE_COUNT];
    private final float[] pRadius = new float[PARTICLE_COUNT];
    private final float[] pSpeed = new float[PARTICLE_COUNT];
    private final float[] pSize = new float[PARTICLE_COUNT];
    private final float[] pPhase = new float[PARTICLE_COUNT];
    private final boolean[] pBright = new boolean[PARTICLE_COUNT];

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpRect = new RectF();
    private final RectF clipRect = new RectF();
    private final Path clipPath = new Path();
    private final Path triPath = new Path();
    private final Path dPath = new Path();
    private final Path sheenPath = new Path();

    public BootSplashView(Context context, String subtitle, String versionLabel, Runnable onFinished) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        this.spScale = context.getResources().getDisplayMetrics().scaledDensity;
        this.subtitle = (subtitle != null) ? subtitle : "GAMING MODE";
        this.versionLabel = (versionLabel != null) ? versionLabel : "";
        this.onFinished = onFinished;

        setClickable(true);
        setFocusable(false);
        setFocusableInTouchMode(false);
        setDefaultFocusHighlightEnabled(false);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        textPaint.setTextAlign(Paint.Align.CENTER);

        long seed = 4815162342L;
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            float r1 = nextRand(seed); seed = advance(seed);
            float r2 = nextRand(seed); seed = advance(seed);
            float r3 = nextRand(seed); seed = advance(seed);
            float r4 = nextRand(seed); seed = advance(seed);
            float r5 = nextRand(seed); seed = advance(seed);
            pAngle[i] = r1 * (float) (Math.PI * 2.0);
            pRadius[i] = 0.08f + r2 * 0.24f;
            pSpeed[i] = 0.14f + r3 * 0.34f;
            pSize[i] = 1.6f + r4 * 3.8f;
            pPhase[i] = r5 * (float) (Math.PI * 2.0);
            pBright[i] = (i % 3 == 0);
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

    private static float easeOutCubic(float t) {
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

    private static float easeInOutCubic(float t) {
        return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
    }

    public void start() {
        if (masterAnim != null) masterAnim.cancel();
        finished = false;
        dismissing = false;
        progress = 0f;
        setAlpha(1f);
        setScaleX(1f);
        setScaleY(1f);

        masterAnim = ValueAnimator.ofFloat(0f, 1f);
        masterAnim.setDuration(TOTAL_MS);
        masterAnim.setInterpolator(new LinearInterpolator());
        masterAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                progress = ((Float) animation.getAnimatedValue()).floatValue();
                if (progress >= 0.85f) {
                    float out = easeInOutCubic(range(progress, 0.85f, 1.0f));
                    setAlpha(1f - out);
                    float s = 1f + out * 0.055f;
                    setScaleX(s);
                    setScaleY(s);
                }
                invalidate();
            }
        });
        masterAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                finishOnce();
            }
        });
        masterAnim.start();
    }

    public void dismissFast() {
        if (dismissing || finished) return;
        dismissing = true;
        if (masterAnim != null) masterAnim.cancel();
        animate().alpha(0f).scaleX(1.03f).scaleY(1.03f).setDuration(180L)
            .withEndAction(new Runnable() {
                @Override
                public void run() {
                    finishOnce();
                }
            }).start();
    }

    public void cancelSilently() {
        finished = true;
        if (masterAnim != null) masterAnim.cancel();
        animate().cancel();
    }

    private void finishOnce() {
        if (finished) return;
        finished = true;
        if (onFinished != null) {
            onFinished.run();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (masterAnim != null) {
            masterAnim.cancel();
            masterAnim = null;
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
        float emblemSz = compact ? dp(84) : dp(108);
        float cy = h * 0.43f;
        float p = progress;

        // 1. Deep obsidian base
        canvas.drawColor(Color.parseColor("#FF05080D"));

        // 2. Expanding Steam-Blue + Ice-Cyan radial aurora bloom
        float bloomIn = easeOutCubic(range(p, 0.0f, 0.45f));
        float bloomPulse = 0.90f + 0.10f * (float) Math.sin(p * Math.PI * 5.0);
        float bloomR = minDim * (0.34f + bloomIn * 0.36f) * bloomPulse;
        paint.setShader(new RadialGradient(
            cx, cy, Math.max(1f, bloomR),
            new int[] {
                Color.argb(Math.round(92 * bloomIn), 26, 159, 255),
                Color.argb(Math.round(40 * bloomIn), 102, 192, 244),
                Color.TRANSPARENT
            },
            new float[] { 0f, 0.45f, 1f },
            Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(cx, cy, bloomR, paint);
        paint.setShader(null);

        // 3. 36 Orbital starlight particles drifting outward with gentle twinkle
        float pFade = easeOutCubic(range(p, 0.02f, 0.25f)) * (1f - range(p, 0.78f, 0.98f));
        if (pFade > 0.01f) {
            for (int i = 0; i < PARTICLE_COUNT; i++) {
                float dist = (pRadius[i] + p * pSpeed[i]) * Math.max(w, h) * 0.62f;
                float ang = pAngle[i] + p * (pBright[i] ? 0.35f : -0.22f);
                float px = cx + (float) Math.cos(ang) * dist;
                float py = cy + (float) Math.sin(ang) * dist * 0.78f;
                float twinkle = 0.45f + 0.55f * (float) Math.sin(p * 26f + pPhase[i]);
                int a = Math.round(255f * pFade * twinkle * (pBright[i] ? 0.78f : 0.42f));
                if (a <= 2) continue;
                paint.setColor(pBright[i]
                    ? Color.argb(a, 180, 232, 255)
                    : Color.argb(a, 26, 159, 255));
                canvas.drawCircle(px, py, dp(pSize[i]), paint);
            }
        }

        // 4. Concentric counter-rotating orbital arc sweeps (0.04 -> 0.55)
        float arcDraw = easeOutCubic(range(p, 0.04f, 0.44f));
        float arcFade = 1f - range(p, 0.56f, 0.80f);
        if (arcDraw > 0.01f && arcFade > 0.01f) {
            float rOuter = emblemSz * (0.82f + 0.06f * (1f - arcDraw));
            float rInner = emblemSz * (0.68f + 0.04f * (1f - arcDraw));
            strokePaint.setStrokeWidth(dp(2.4f));
            strokePaint.setColor(Color.argb(Math.round(180 * arcFade), 26, 159, 255));
            tmpRect.set(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter);
            float start1 = -90f + p * 340f;
            canvas.drawArc(tmpRect, start1, 130f * arcDraw, false, strokePaint);
            canvas.drawArc(tmpRect, start1 + 180f, 130f * arcDraw, false, strokePaint);

            strokePaint.setStrokeWidth(dp(1.5f));
            strokePaint.setColor(Color.argb(Math.round(150 * arcFade), 102, 192, 244));
            tmpRect.set(cx - rInner, cy - rInner, cx + rInner, cy + rInner);
            float start2 = 40f - p * 380f;
            canvas.drawArc(tmpRect, start2, 165f * arcDraw, false, strokePaint);
            canvas.drawArc(tmpRect, start2 + 195f, 110f * arcDraw, false, strokePaint);
        }

        // 5. Dual shockwave energy rings bursting on chime hit (0.34 -> 0.74)
        drawShockwave(canvas, cx, cy, minDim, p, 0.34f, 0.72f, 26, 159, 255, 2.8f);
        drawShockwave(canvas, cx, cy, minDim, p, 0.41f, 0.78f, 102, 192, 244, 1.8f);

        // 6. Glowing D▸ emblem card with elastic entrance + specular diagonal sheen
        float embT = range(p, 0.16f, 0.44f);
        if (embT > 0.001f) {
            float embScale = Math.max(0.01f, easeOutBack(embT));
            float embAlpha = clamp01(embT * 2.1f);
            float half = emblemSz * 0.5f;
            float corner = emblemSz * 0.24f;

            canvas.save();
            canvas.translate(cx, cy);
            canvas.scale(embScale, embScale);

            // Soft outer neon halo
            float haloR = emblemSz * 0.92f;
            paint.setShader(new RadialGradient(
                0f, 0f, haloR,
                new int[] {
                    Color.argb(Math.round(115 * embAlpha), 26, 159, 255),
                    Color.TRANSPARENT
                },
                null, Shader.TileMode.CLAMP
            ));
            canvas.drawCircle(0f, 0f, haloR, paint);
            paint.setShader(null);

            // Rounded emblem card gradient
            clipRect.set(-half, -half, half, half);
            paint.setShader(new LinearGradient(
                -half, -half, half, half,
                Color.argb(Math.round(255 * embAlpha), 22, 118, 210),
                Color.argb(Math.round(255 * embAlpha), 14, 34, 62),
                Shader.TileMode.CLAMP
            ));
            canvas.drawRoundRect(clipRect, corner, corner, paint);
            paint.setShader(null);

            // Crisp D▸ vector logo inside card
            float glyphA = Math.round(255 * embAlpha);
            strokePaint.setStrokeWidth(emblemSz * 0.115f);
            strokePaint.setColor(Color.argb((int) glyphA, 255, 255, 255));
            dPath.reset();
            float dx = -emblemSz * 0.22f;
            float dy = emblemSz * 0.24f;
            dPath.moveTo(dx, -dy);
            dPath.lineTo(dx + emblemSz * 0.08f, -dy);
            tmpRect.set(dx - emblemSz * 0.14f, -dy, dx + emblemSz * 0.30f, dy);
            dPath.arcTo(tmpRect, -90f, 180f, false);
            dPath.lineTo(dx, dy);
            dPath.close();
            canvas.drawPath(dPath, strokePaint);

            // Inner ice-cyan play triangle (▸)
            paint.setColor(Color.argb((int) glyphA, 102, 224, 255));
            triPath.reset();
            float tx = emblemSz * 0.02f;
            float th = emblemSz * 0.125f;
            triPath.moveTo(tx - th * 0.55f, -th);
            triPath.lineTo(tx + th * 0.95f, 0f);
            triPath.lineTo(tx - th * 0.55f, th);
            triPath.close();
            canvas.drawPath(triPath, paint);

            // Diagonal specular sheen sweeping across the emblem (primary + secondary gleam)
            float sheenT1 = range(p, 0.42f, 0.62f);
            float sheenT2 = range(p, 0.68f, 0.84f);
            float sheenT = (sheenT1 > 0.001f && sheenT1 < 0.999f) ? sheenT1
                : ((sheenT2 > 0.001f && sheenT2 < 0.999f) ? sheenT2 : 0f);
            int sheenAlpha = (sheenT1 > 0.001f && sheenT1 < 0.999f) ? 145 : 105;
            if (sheenT > 0.001f && sheenT < 0.999f) {
                canvas.save();
                clipPath.reset();
                clipPath.addRoundRect(clipRect, corner, corner, Path.Direction.CW);
                canvas.clipPath(clipPath);
                float sx = (-1.4f + sheenT * 2.8f) * emblemSz;
                float sw = emblemSz * 0.36f;
                sheenPath.reset();
                sheenPath.moveTo(sx, -half * 1.3f);
                sheenPath.lineTo(sx + sw, -half * 1.3f);
                sheenPath.lineTo(sx + sw - emblemSz * 0.45f, half * 1.3f);
                sheenPath.lineTo(sx - emblemSz * 0.45f, half * 1.3f);
                sheenPath.close();
                paint.setShader(new LinearGradient(
                    sx - sw, 0f, sx + sw, 0f,
                    new int[] { Color.TRANSPARENT, Color.argb(sheenAlpha, 255, 255, 255), Color.TRANSPARENT },
                    null, Shader.TileMode.CLAMP
                ));
                canvas.drawPath(sheenPath, paint);
                paint.setShader(null);
                canvas.restore();
            }

            // Crisp luminous border
            strokePaint.setStrokeWidth(dp(1.8f));
            strokePaint.setColor(Color.argb(Math.round(170 * embAlpha), 140, 215, 255));
            canvas.drawRoundRect(clipRect, corner, corner, strokePaint);
            canvas.restore();
        }

        // 7. Typography reveal: DREAMDECK + glowing divider + subtitle + version
        float textT = easeOutCubic(range(p, 0.40f, 0.68f));
        if (textT > 0.01f) {
            float titleY = cy + emblemSz * 0.5f + dp(compact ? 42 : 52) + (1f - textT) * dp(18);
            textPaint.setTextSize(sp(compact ? 25f : 34f));
            textPaint.setLetterSpacing(0.10f + 0.14f * textT);
            textPaint.setColor(Color.argb(Math.round(255 * textT), 255, 255, 255));
            textPaint.setShadowLayer(dp(14), 0f, 0f, Color.argb(Math.round(150 * textT), 26, 159, 255));
            canvas.drawText("DREAMDECK", cx, titleY, textPaint);
            textPaint.clearShadowLayer();

            // Glowing expanding light bar divider
            float barY = titleY + dp(compact ? 14 : 18);
            float barW = dp(compact ? 150 : 210) * easeOutCubic(range(p, 0.46f, 0.72f));
            if (barW > 1f) {
                paint.setShader(new LinearGradient(
                    cx - barW * 0.5f, barY, cx + barW * 0.5f, barY,
                    new int[] {
                        Color.TRANSPARENT,
                        Color.argb(Math.round(230 * textT), 26, 159, 255),
                        Color.argb(Math.round(255 * textT), 180, 232, 255),
                        Color.argb(Math.round(230 * textT), 26, 159, 255),
                        Color.TRANSPARENT
                    },
                    new float[] { 0f, 0.25f, 0.5f, 0.75f, 1f },
                    Shader.TileMode.CLAMP
                ));
                canvas.drawRect(cx - barW * 0.5f, barY, cx + barW * 0.5f, barY + dp(2.0f), paint);
                paint.setShader(null);
            }

            float subT = easeOutCubic(range(p, 0.50f, 0.76f));
            if (subT > 0.01f) {
                float subY = barY + dp(compact ? 22 : 28);
                textPaint.setTextSize(sp(compact ? 10.5f : 12.5f));
                textPaint.setLetterSpacing(0.28f);
                textPaint.setColor(Color.argb(Math.round(230 * subT), 102, 192, 244));
                canvas.drawText(subtitle, cx, subY, textPaint);

                if (!versionLabel.isEmpty()) {
                    textPaint.setTextSize(sp(compact ? 9.5f : 10.5f));
                    textPaint.setLetterSpacing(0.16f);
                    textPaint.setColor(Color.argb(Math.round(145 * subT), 139, 146, 154));
                    canvas.drawText(versionLabel, cx, subY + dp(compact ? 16 : 20), textPaint);
                }
            }
        }
    }

    private void drawShockwave(Canvas canvas, float cx, float cy, float minDim,
                               float p, float a, float b, int r, int g, int bl, float maxWidthDp) {
        float t = range(p, a, b);
        if (t <= 0.001f || t >= 0.999f) return;
        float eased = easeOutCubic(t);
        float radius = minDim * (0.09f + eased * 0.44f);
        float alpha = (1f - eased);
        strokePaint.setStrokeWidth(dp(maxWidthDp * (1f - eased * 0.65f)));
        strokePaint.setColor(Color.argb(Math.round(170 * alpha * alpha), r, g, bl));
        canvas.drawCircle(cx, cy, radius, strokePaint);
    }
}
