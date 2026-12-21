package com.bubline.dexhub;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.SystemClock;
import android.util.Log;
import android.view.TextureView;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

public class LiveBackdropView extends TextureView implements TextureView.SurfaceTextureListener {

    private static final String TAG = "BubXmbWave";

    // Ribbon mesh resolution (smooth 3D cloth folds, tiny vertex count for Adreno 750)
    private static final int RIBBON_COLS = 128;
    private static final int RIBBON_ROWS = 28;

    // Sparkling dust & floating bokeh motes (full-screen coverage)
    private static final int SPARKLE_COUNT = 110;
    private static final int BOKEH_COUNT = 40;
    private static final int PARTICLE_TOTAL = SPARKLE_COUNT + BOKEH_COUNT;

    // Shared GLSL spine function so particles follow the primary silk ribbon seamlessly
    private static final String BG_VERT =
        "attribute vec2 aPos;\n" +
        "varying vec2 vUv;\n" +
        "void main() {\n" +
        "    vUv = aPos * 0.5 + 0.5;\n" +
        "    gl_Position = vec4(aPos, 0.0, 1.0);\n" +
        "}\n";

    public static final int THEME_NOIR = 0;
    public static final int THEME_STEAM_BLUE = 1;
    public static final int THEME_CRIMSON = 2;
    public static final int THEME_EMERALD = 3;
    public static final int THEME_VIOLET = 4;
    public static final int THEME_AUTO = 5;

    public static final String[] THEME_NAMES = {
        "PS3 Noir", "Steam Blue", "Crimson", "Emerald", "Cyber Violet", "Auto-Match"
    };

    private static final String BG_FRAG =
        "precision highp float;\n" +
        "varying vec2 vUv;\n" +
        "uniform float uTime;\n" +
        "uniform vec3 uBgTint;\n" +
        "void main() {\n" +
        "    vec3 voidBlack = vec3(0.0, 0.0, 0.0);\n" +
        "    float floorMask = smoothstep(0.84, 0.0, vUv.y);\n" +
        "    floorMask = floorMask * floorMask * (3.0 - 2.0 * floorMask);\n" +
        "    float diag = 0.80 + 0.20 * sin(vUv.x * 2.5 - vUv.y * 1.4 - uTime * 0.08);\n" +
        "    float edge = 1.0 - abs(vUv.x * 2.0 - 1.0);\n" +
        "    float horiz = 0.68 + 0.32 * pow(max(edge, 0.0001), 0.7);\n" +
        "    vec3 charcoal = uBgTint * floorMask * diag * horiz;\n" +
        "    float bandA = exp(-pow(max(abs(vUv.y - 0.66) * 3.1, 0.0001), 1.8));\n" +
        "    float bandB = exp(-pow(max(abs(vUv.y - 0.32) * 3.0, 0.0001), 1.8));\n" +
        "    charcoal += (uBgTint * 0.388) * (bandA * 0.65 + bandB * 0.85) * horiz;\n" +
        "    gl_FragColor = vec4(voidBlack + charcoal, 1.0);\n" +
        "}\n";

    // 3D twisted silk cloth ribbon shader (finite-difference normals + Fresnel grazing glow)
    private static final String RIBBON_VERT =
        "attribute vec2 aUV;\n" +
        "uniform float uTime;\n" +
        "uniform float uAspect;\n" +
        // uParamsA = (baseY, baseWidth, phase, twistAmp)
        "uniform vec4 uParamsA;\n" +
        // uParamsB = (freq1, freq2, spd1, spd2)
        "uniform vec4 uParamsB;\n" +
        "uniform float uFresnelPow;\n" +
        "varying float vFresnel;\n" +
        "varying float vV;\n" +
        "varying float vDepth;\n" +
        "varying float vEdgeGlow;\n" +
        "varying float vLeftBloom;\n" +
        "vec3 evalRibbon(float u, float v, float t) {\n" +
        "    float baseY = uParamsA.x;\n" +
        "    float baseW = uParamsA.y;\n" +
        "    float phase = uParamsA.z;\n" +
        "    float twistAmp = uParamsA.w;\n" +
        "    float f1 = uParamsB.x;\n" +
        "    float f2 = uParamsB.y;\n" +
        "    float s1 = uParamsB.z;\n" +
        "    float s2 = uParamsB.w;\n" +
        "    float spineY = baseY\n" +
        "        + 0.115 * sin(u * f1 - t * s1 + phase)\n" +
        "        + 0.064 * cos(u * f2 + t * s2 + phase * 1.65)\n" +
        "        + 0.028 * sin(u * 3.15 - t * 0.11 + phase * 0.7)\n" +
        "        + 0.062 * u * u\n" +
        "        - 0.22 * u;\n" +
        "    float aspectScale = clamp(uAspect / 1.35, 0.56, 1.0);\n" +
        "    float wMod = baseW * (0.62 + 0.36 * cos(u * 1.55 - t * 0.12 + phase) + 0.34 * u * u);\n" +
        "    float twist = twistAmp * sin(u * 1.48 - t * 0.21 + phase)\n" +
        "        + 0.52 * cos(u * 2.28 + t * 0.15 + phase * 0.5)\n" +
        "        + 0.58 * u;\n" +
        "    float vCurve = v * wMod * aspectScale;\n" +
        "    float ripple = 0.028 * aspectScale * sin(v * 3.14159 + u * 2.35 - t * 0.26 + phase);\n" +
        "    float yOff = vCurve * cos(twist) + ripple;\n" +
        "    float zOff = vCurve * sin(twist) + 0.055 * cos(v * 2.4 - u * 1.75 + t * 0.18 + phase);\n" +
        "    return vec3(u, spineY + yOff, zOff);\n" +
        "}\n" +
        "void main() {\n" +
        "    float u = aUV.x;\n" +
        "    float v = aUV.y;\n" +
        "    vec3 p = evalRibbon(u, v, uTime);\n" +
        "    vec3 pu = evalRibbon(u + 0.016, v, uTime);\n" +
        "    vec3 pv = evalRibbon(u, v + 0.045, uTime);\n" +
        "    vec3 n = normalize(cross(pu - p, pv - p) + vec3(0.0, 0.0, 0.0001));\n" +
        "    float nz = clamp(abs(n.z), 0.0, 1.0);\n" +
        "    float grazing = clamp(1.0 - nz, 0.0, 1.0);\n" +
        "    vFresnel = pow(max(grazing, 0.0001), uFresnelPow);\n" +
        "    vV = v;\n" +
        "    vDepth = clamp(0.5 + p.z * 2.2, 0.0, 1.0);\n" +
        "    vEdgeGlow = smoothstep(0.58, 0.96, abs(v)) * smoothstep(1.01, 0.93, abs(v));\n" +
        "    vLeftBloom = smoothstep(-0.25, -1.08, u);\n" +
        "    float persp = 1.0 / (1.85 - p.z * 0.62);\n" +
        "    gl_Position = vec4(p.x * persp * 1.85, p.y * persp * 1.85, 0.0, 1.0);\n" +
        "}\n";

    private static final String RIBBON_FRAG =
        "precision highp float;\n" +
        "uniform float uIntensity;\n" +
        "uniform vec3 uSmokeCol;\n" +
        "uniform vec3 uGlowCol;\n" +
        "varying float vFresnel;\n" +
        "varying float vV;\n" +
        "varying float vDepth;\n" +
        "varying float vEdgeGlow;\n" +
        "varying float vLeftBloom;\n" +
        "void main() {\n" +
        "    float edgeSoft = smoothstep(1.0, 0.66, abs(vV));\n" +
        "    float silky = 0.92 + 0.08 * sin(vV * 22.0);\n" +
        "    float foldLight = clamp(vFresnel * 1.12 + vEdgeGlow * 0.34, 0.0, 1.0);\n" +
        "    vec3 col = mix(uSmokeCol, uGlowCol, smoothstep(0.12, 0.85, foldLight));\n" +
        "    float alpha = edgeSoft * silky * uIntensity\n" +
        "        * (0.048 + 0.34 * vFresnel + 0.18 * vFresnel * vFresnel + 0.11 * vEdgeGlow)\n" +
        "        * (0.76 + 0.24 * vDepth)\n" +
        "        * (0.94 + 0.20 * vLeftBloom);\n" +
        "    gl_FragColor = vec4(col, clamp(alpha, 0.0, 0.92));\n" +
        "}\n";

    // Sparkling dust motes + floating bokeh specks shader
    private static final String PART_VERT =
        "attribute vec3 aPosSeed;\n" +   // (x0, yOff, sizePx)
        "attribute vec3 aAnim;\n" +      // (speed, phase, kind: 0=sparkle, 1=bokeh)
        "uniform float uTime;\n" +
        "uniform float uAspect;\n" +
        "varying float vAlpha;\n" +
        "varying float vKind;\n" +
        "float mainSpineY(float u, float t) {\n" +
        "    return 0.02\n" +
        "        + 0.115 * sin(u * 1.48 - t * 0.22)\n" +
        "        + 0.064 * cos(u * 2.55 + t * 0.14)\n" +
        "        + 0.028 * sin(u * 3.15 - t * 0.11)\n" +
        "        + 0.062 * u * u\n" +
        "        - 0.22 * u;\n" +
        "}\n" +
        "void main() {\n" +
        "    float x0 = aPosSeed.x;\n" +
        "    float yOff = aPosSeed.y;\n" +
        "    float baseSize = aPosSeed.z;\n" +
        "    float spd = aAnim.x;\n" +
        "    float ph = aAnim.y;\n" +
        "    float kind = aAnim.z;\n" +
        "    float u = mod(x0 + 1.08 + uTime * spd, 2.16) - 1.08;\n" +
        "    float aspectScale = clamp(uAspect / 1.35, 0.56, 1.0);\n" +
        "    float y;\n" +
        "    float twinkle;\n" +
        "    if (kind < 0.5) {\n" +
        "        float driftY = 0.018 * sin(uTime * 0.55 + ph);\n" +
        "        y = mainSpineY(u, uTime) + yOff * aspectScale + driftY;\n" +
        "        twinkle = 0.28 + 0.72 * (0.5 + 0.5 * sin(uTime * (1.8 + spd * 26.0) + ph * 3.1));\n" +
        "        float edgeFade = smoothstep(1.08, 0.85, abs(u));\n" +
        "        float leftCluster = 1.0 + 0.35 * smoothstep(-0.2, -1.0, u);\n" +
        "        vAlpha = twinkle * edgeFade * leftCluster * 0.88;\n" +
        "    } else {\n" +
        "        float driftY = 0.045 * sin(uTime * 0.22 + ph);\n" +
        "        y = yOff + driftY;\n" +
        "        twinkle = 0.45 + 0.55 * (0.5 + 0.5 * sin(uTime * 0.9 + ph * 2.3));\n" +
        "        float edgeFade = smoothstep(1.08, 0.78, abs(u));\n" +
        "        vAlpha = twinkle * edgeFade * 0.42;\n" +
        "    }\n" +
        "    vKind = kind;\n" +
        "    gl_Position = vec4(u, y, 0.0, 1.0);\n" +
        "    gl_PointSize = baseSize * (0.85 + 0.22 * twinkle);\n" +
        "}\n";

    private static final String PART_FRAG =
        "precision highp float;\n" +
        "uniform vec3 uSparkleCol;\n" +
        "uniform vec3 uBokehCol;\n" +
        "varying float vAlpha;\n" +
        "varying float vKind;\n" +
        "void main() {\n" +
        "    vec2 d = gl_PointCoord - vec2(0.5, 0.5);\n" +
        "    float r2 = dot(d, d);\n" +
        "    if (r2 > 0.25) discard;\n" +
        "    float mask;\n" +
        "    vec3 col;\n" +
        "    if (vKind < 0.5) {\n" +
        "        mask = exp(-r2 * 28.0) + 0.38 * exp(-r2 * 8.0);\n" +
        "        col = uSparkleCol;\n" +
        "    } else {\n" +
        "        mask = smoothstep(0.25, 0.055, r2);\n" +
        "        col = uBokehCol;\n" +
        "    }\n" +
        "    gl_FragColor = vec4(col, clamp(mask * vAlpha, 0.0, 1.0));\n" +
        "}\n";

    private final Object lock = new Object();
    private volatile boolean running = false;
    private volatile boolean opaqueBase = true;
    private volatile int themePreset = THEME_NOIR;
    private volatile int accentColor = 0xFF1A9FFF;
    private final float[] targetBg = { 0.115f, 0.120f, 0.132f };
    private final float[] targetSmoke = { 0.32f, 0.33f, 0.36f };
    private final float[] targetGlow = { 0.95f, 0.97f, 1.00f };
    private final float[] targetSparkle = { 0.96f, 0.98f, 1.00f };
    private final float[] targetBokeh = { 0.84f, 0.87f, 0.92f };
    private boolean destroyed = false;
    private boolean sizeChanged = false;
    private boolean needsSingleFrame = false;
    private int pendingW = 0;
    private int pendingH = 0;
    private SurfaceTexture surfaceTex = null;
    private RenderThread renderThread = null;

    private final float density;
    private final long startMs;

    public LiveBackdropView(Context context) {
        super(context);
        this.density = context.getResources().getDisplayMetrics().density;
        this.startMs = SystemClock.uptimeMillis();
        setOpaque(false);
        setSurfaceTextureListener(this);
    }

    public void setOpaqueBase(boolean opaque) {
        if (this.opaqueBase == opaque) return;
        this.opaqueBase = opaque;
        synchronized (lock) {
            needsSingleFrame = true;
            lock.notifyAll();
        }
    }

    public void setThemePreset(int preset) {
        this.themePreset = preset;
        recomputePalette();
    }

    public void setAccentColor(int argb) {
        this.accentColor = argb;
        if (this.themePreset == THEME_AUTO) {
            recomputePalette();
        }
    }

    private void recomputePalette() {
        float br, bg, bb, sr, sg, sb, gr, gg, gb, pr, pg, pb, kr, kg, kb;
        switch (themePreset) {
            case THEME_STEAM_BLUE:
                br = 0.045f; bg = 0.105f; bb = 0.185f;
                sr = 0.10f;  sg = 0.38f;  sb = 0.68f;
                gr = 0.56f;  gg = 0.84f;  gb = 1.00f;
                pr = 0.78f;  pg = 0.94f;  pb = 1.00f;
                kr = 0.42f;  kg = 0.76f;  kb = 0.98f;
                break;
            case THEME_CRIMSON:
                br = 0.175f; bg = 0.042f; bb = 0.062f;
                sr = 0.58f;  sg = 0.12f;  sb = 0.18f;
                gr = 1.00f;  gg = 0.56f;  gb = 0.52f;
                pr = 1.00f;  pg = 0.84f;  pb = 0.80f;
                kr = 0.95f;  kg = 0.42f;  kb = 0.44f;
                break;
            case THEME_EMERALD:
                br = 0.042f; bg = 0.155f; bb = 0.112f;
                sr = 0.10f;  sg = 0.52f;  sb = 0.36f;
                gr = 0.52f;  gg = 0.98f;  gb = 0.76f;
                pr = 0.82f;  pg = 1.00f;  pb = 0.90f;
                kr = 0.40f;  kg = 0.88f;  kb = 0.68f;
                break;
            case THEME_VIOLET:
                br = 0.118f; bg = 0.052f; bb = 0.195f;
                sr = 0.42f;  sg = 0.18f;  sb = 0.72f;
                gr = 0.84f;  gg = 0.58f;  gb = 1.00f;
                pr = 0.94f;  pg = 0.82f;  pb = 1.00f;
                kr = 0.72f;  kg = 0.48f;  kb = 0.98f;
                break;
            case THEME_AUTO: {
                float r = ((accentColor >> 16) & 0xFF) / 255f;
                float g = ((accentColor >> 8) & 0xFF) / 255f;
                float b = (accentColor & 0xFF) / 255f;
                br = 0.025f + r * 0.155f; bg = 0.028f + g * 0.155f; bb = 0.036f + b * 0.155f;
                sr = 0.10f + r * 0.52f;   sg = 0.10f + g * 0.52f;   sb = 0.12f + b * 0.52f;
                gr = 0.46f + r * 0.54f;   gg = 0.46f + g * 0.54f;   gb = 0.48f + b * 0.52f;
                pr = 0.72f + r * 0.28f;   pg = 0.72f + g * 0.28f;   pb = 0.74f + b * 0.26f;
                kr = 0.36f + r * 0.58f;   kg = 0.36f + g * 0.58f;   kb = 0.38f + b * 0.56f;
                break;
            }
            case THEME_NOIR:
            default:
                br = 0.115f; bg = 0.120f; bb = 0.132f;
                sr = 0.32f;  sg = 0.33f;  sb = 0.36f;
                gr = 0.95f;  gg = 0.97f;  gb = 1.00f;
                pr = 0.96f;  pg = 0.98f;  pb = 1.00f;
                kr = 0.84f;  kg = 0.87f;  kb = 0.92f;
                break;
        }
        synchronized (lock) {
            targetBg[0] = br; targetBg[1] = bg; targetBg[2] = bb;
            targetSmoke[0] = sr; targetSmoke[1] = sg; targetSmoke[2] = sb;
            targetGlow[0] = gr; targetGlow[1] = gg; targetGlow[2] = gb;
            targetSparkle[0] = pr; targetSparkle[1] = pg; targetSparkle[2] = pb;
            targetBokeh[0] = kr; targetBokeh[1] = kg; targetBokeh[2] = kb;
            needsSingleFrame = true;
            lock.notifyAll();
        }
    }

    public void setRunning(boolean run) {
        if (this.running == run) return;
        this.running = run;
        synchronized (lock) {
            if (run) needsSingleFrame = true;
            lock.notifyAll();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        setRunning(false);
        super.onDetachedFromWindow();
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int width, int height) {
        synchronized (lock) {
            surfaceTex = st;
            pendingW = Math.max(1, width);
            pendingH = Math.max(1, height);
            sizeChanged = true;
            destroyed = false;
            needsSingleFrame = true;
            if (renderThread == null) {
                renderThread = new RenderThread();
                renderThread.start();
            } else {
                lock.notifyAll();
            }
        }
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture st, int width, int height) {
        synchronized (lock) {
            pendingW = Math.max(1, width);
            pendingH = Math.max(1, height);
            sizeChanged = true;
            needsSingleFrame = true;
            lock.notifyAll();
        }
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        RenderThread t;
        synchronized (lock) {
            destroyed = true;
            t = renderThread;
            renderThread = null;
            lock.notifyAll();
        }
        if (t != null) {
            try {
                t.join(600L);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        surfaceTex = null;
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) {
        // No-op
    }

    private static int compileShader(int type, String src) {
        int s = GLES20.glCreateShader(type);
        if (s == 0) throw new RuntimeException("glCreateShader failed");
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            String log = GLES20.glGetShaderInfoLog(s);
            GLES20.glDeleteShader(s);
            throw new RuntimeException("Shader compile error: " + log);
        }
        return s;
    }

    private static int linkProgram(String vertSrc, String fragSrc) {
        int vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc);
        int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc);
        int p = GLES20.glCreateProgram();
        if (p == 0) {
            GLES20.glDeleteShader(vs);
            GLES20.glDeleteShader(fs);
            throw new RuntimeException("glCreateProgram failed");
        }
        GLES20.glAttachShader(p, vs);
        GLES20.glAttachShader(p, fs);
        GLES20.glLinkProgram(p);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        GLES20.glDeleteShader(vs);
        GLES20.glDeleteShader(fs);
        if (ok[0] == 0) {
            String log = GLES20.glGetProgramInfoLog(p);
            GLES20.glDeleteProgram(p);
            throw new RuntimeException("Program link error: " + log);
        }
        return p;
    }

    private final class RenderThread extends Thread {

        private EGLDisplay eglDisplay = EGL14.EGL_NO_DISPLAY;
        private EGLContext eglContext = EGL14.EGL_NO_CONTEXT;
        private EGLSurface eglSurface = EGL14.EGL_NO_SURFACE;

        private int bgProg = 0;
        private int bgAPos = -1;
        private int bgUTime = -1;
        private int bgUTint = -1;
        private int bgVbo = 0;

        private int ribProg = 0;
        private int ribAUV = -1;
        private int ribUTime = -1;
        private int ribUAspect = -1;
        private int ribUParamsA = -1;
        private int ribUParamsB = -1;
        private int ribUFresnelPow = -1;
        private int ribUIntensity = -1;
        private int ribUSmokeCol = -1;
        private int ribUGlowCol = -1;
        private int ribVbo = 0;
        private int ribIbo = 0;
        private int ribIndexCount = 0;

        private int partProg = 0;
        private int partAPosSeed = -1;
        private int partAAnim = -1;
        private int partUTime = -1;
        private int partUAspect = -1;
        private int partUSparkleCol = -1;
        private int partUBokehCol = -1;
        private int partVbo = 0;

        private final float[] curBg = { 0.115f, 0.120f, 0.132f };
        private final float[] curSmoke = { 0.32f, 0.33f, 0.36f };
        private final float[] curGlow = { 0.95f, 0.97f, 1.00f };
        private final float[] curSparkle = { 0.96f, 0.98f, 1.00f };
        private final float[] curBokeh = { 0.84f, 0.87f, 0.92f };
        private long lastFrameMs = 0L;

        RenderThread() {
            super("BubXmbWaveGL");
        }

        private void initEgl(SurfaceTexture st) {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                throw new RuntimeException("eglGetDisplay failed");
            }
            int[] ver = new int[2];
            if (!EGL14.eglInitialize(eglDisplay, ver, 0, ver, 1)) {
                throw new RuntimeException("eglInitialize failed");
            }
            int[] cfgAttr = {
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 0,
                EGL14.EGL_STENCIL_SIZE, 0,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_NONE
            };
            EGLConfig[] cfgs = new EGLConfig[1];
            int[] numCfgs = new int[1];
            if (!EGL14.eglChooseConfig(eglDisplay, cfgAttr, 0, cfgs, 0, 1, numCfgs, 0) || numCfgs[0] < 1) {
                throw new RuntimeException("eglChooseConfig failed");
            }
            int[] ctxAttr = { EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE };
            eglContext = EGL14.eglCreateContext(eglDisplay, cfgs[0], EGL14.EGL_NO_CONTEXT, ctxAttr, 0);
            if (eglContext == EGL14.EGL_NO_CONTEXT) {
                throw new RuntimeException("eglCreateContext failed");
            }
            int[] surfAttr = { EGL14.EGL_NONE };
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, cfgs[0], st, surfAttr, 0);
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                throw new RuntimeException("eglCreateWindowSurface failed");
            }
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                throw new RuntimeException("eglMakeCurrent failed");
            }
            EGL14.eglSwapInterval(eglDisplay, 1);
        }

        private void initGl() {
            GLES20.glDisable(GLES20.GL_DEPTH_TEST);
            GLES20.glDisable(GLES20.GL_CULL_FACE);

            // 1. Background fullscreen quad
            bgProg = linkProgram(BG_VERT, BG_FRAG);
            bgAPos = GLES20.glGetAttribLocation(bgProg, "aPos");
            bgUTime = GLES20.glGetUniformLocation(bgProg, "uTime");
            bgUTint = GLES20.glGetUniformLocation(bgProg, "uBgTint");

            float[] quad = {
                -1f, -1f,
                 1f, -1f,
                -1f,  1f,
                 1f,  1f
            };
            FloatBuffer qBuf = ByteBuffer.allocateDirect(quad.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
            qBuf.put(quad).position(0);

            int[] bufs = new int[4];
            GLES20.glGenBuffers(4, bufs, 0);
            bgVbo = bufs[0];
            ribVbo = bufs[1];
            ribIbo = bufs[2];
            partVbo = bufs[3];

            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, bgVbo);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, quad.length * 4, qBuf, GLES20.GL_STATIC_DRAW);

            // 2. 3D silk cloth ribbon grid (COLS x ROWS)
            ribProg = linkProgram(RIBBON_VERT, RIBBON_FRAG);
            ribAUV = GLES20.glGetAttribLocation(ribProg, "aUV");
            ribUTime = GLES20.glGetUniformLocation(ribProg, "uTime");
            ribUAspect = GLES20.glGetUniformLocation(ribProg, "uAspect");
            ribUParamsA = GLES20.glGetUniformLocation(ribProg, "uParamsA");
            ribUParamsB = GLES20.glGetUniformLocation(ribProg, "uParamsB");
            ribUFresnelPow = GLES20.glGetUniformLocation(ribProg, "uFresnelPow");
            ribUIntensity = GLES20.glGetUniformLocation(ribProg, "uIntensity");
            ribUSmokeCol = GLES20.glGetUniformLocation(ribProg, "uSmokeCol");
            ribUGlowCol = GLES20.glGetUniformLocation(ribProg, "uGlowCol");

            int vCols = RIBBON_COLS + 1;
            int vRows = RIBBON_ROWS + 1;
            int vertCount = vCols * vRows;
            float[] ribVerts = new float[vertCount * 2];
            int vi = 0;
            for (int r = 0; r <= RIBBON_ROWS; r++) {
                float v = -1.0f + 2.0f * r / RIBBON_ROWS;
                for (int c = 0; c <= RIBBON_COLS; c++) {
                    float u = -1.18f + 2.36f * c / RIBBON_COLS;
                    ribVerts[vi++] = u;
                    ribVerts[vi++] = v;
                }
            }
            FloatBuffer rvBuf = ByteBuffer.allocateDirect(ribVerts.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
            rvBuf.put(ribVerts).position(0);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ribVbo);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, ribVerts.length * 4, rvBuf, GLES20.GL_STATIC_DRAW);

            ribIndexCount = RIBBON_COLS * RIBBON_ROWS * 6;
            short[] indices = new short[ribIndexCount];
            int ii = 0;
            for (int r = 0; r < RIBBON_ROWS; r++) {
                for (int c = 0; c < RIBBON_COLS; c++) {
                    int i0 = r * vCols + c;
                    int i1 = i0 + 1;
                    int i2 = i0 + vCols;
                    int i3 = i2 + 1;
                    indices[ii++] = (short) i0;
                    indices[ii++] = (short) i2;
                    indices[ii++] = (short) i1;
                    indices[ii++] = (short) i1;
                    indices[ii++] = (short) i2;
                    indices[ii++] = (short) i3;
                }
            }
            ShortBuffer riBuf = ByteBuffer.allocateDirect(indices.length * 2)
                .order(ByteOrder.nativeOrder()).asShortBuffer();
            riBuf.put(indices).position(0);
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ribIbo);
            GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, indices.length * 2, riBuf, GLES20.GL_STATIC_DRAW);

            // 3. Sparkling dust & floating bokeh motes
            partProg = linkProgram(PART_VERT, PART_FRAG);
            partAPosSeed = GLES20.glGetAttribLocation(partProg, "aPosSeed");
            partAAnim = GLES20.glGetAttribLocation(partProg, "aAnim");
            partUTime = GLES20.glGetUniformLocation(partProg, "uTime");
            partUAspect = GLES20.glGetUniformLocation(partProg, "uAspect");
            partUSparkleCol = GLES20.glGetUniformLocation(partProg, "uSparkleCol");
            partUBokehCol = GLES20.glGetUniformLocation(partProg, "uBokehCol");

            // 6 floats per particle: (x0, yOff, sizePx, speed, phase, kind)
            float[] pData = new float[PARTICLE_TOTAL * 6];
            long seed = 8842173L;
            int pi = 0;
            for (int i = 0; i < PARTICLE_TOTAL; i++) {
                boolean isSparkle = i < SPARKLE_COUNT;
                float r1 = nextRand(seed); seed = advance(seed);
                float r2 = nextRand(seed); seed = advance(seed);
                float r3 = nextRand(seed); seed = advance(seed);
                float r4 = nextRand(seed); seed = advance(seed);
                float r5 = nextRand(seed); seed = advance(seed);

                float x0 = -1.08f + r1 * 2.16f;
                float yOff;
                float sizePx;
                float speed;
                if (isSparkle) {
                    float g = (r2 + r5 - 1.0f);
                    yOff = g * 0.42f;
                    sizePx = (2.4f + r3 * 4.0f) * density;
                    speed = 0.011f + r4 * 0.024f;
                } else {
                    yOff = -0.88f + r2 * 1.76f;
                    sizePx = (4.4f + r3 * 7.2f) * density;
                    speed = 0.004f + r4 * 0.009f;
                }
                float phase = r5 * 6.283185f;
                pData[pi++] = x0;
                pData[pi++] = yOff;
                pData[pi++] = sizePx;
                pData[pi++] = speed;
                pData[pi++] = phase;
                pData[pi++] = isSparkle ? 0.0f : 1.0f;
            }
            FloatBuffer pBuf = ByteBuffer.allocateDirect(pData.length * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer();
            pBuf.put(pData).position(0);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, partVbo);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, pData.length * 4, pBuf, GLES20.GL_STATIC_DRAW);

            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0);
        }

        private long advance(long s) {
            return s * 6364136223846793005L + 1442695040888963407L;
        }

        private float nextRand(long s) {
            long x = advance(s);
            return ((x >>> 40) & 0xFFFF) / 65535f;
        }

        private void lerpVec3(float[] cur, float[] tgt, float step) {
            cur[0] += (tgt[0] - cur[0]) * step;
            cur[1] += (tgt[1] - cur[1]) * step;
            cur[2] += (tgt[2] - cur[2]) * step;
        }

        private void drawFrame(float t, float aspect, boolean opaque, float dt) {
            float step = Math.min(1f, Math.max(0.05f, dt * 3.5f));
            synchronized (lock) {
                lerpVec3(curBg, targetBg, step);
                lerpVec3(curSmoke, targetSmoke, step);
                lerpVec3(curGlow, targetGlow, step);
                lerpVec3(curSparkle, targetSparkle, step);
                lerpVec3(curBokeh, targetBokeh, step);
            }

            if (opaque) {
                GLES20.glDisable(GLES20.GL_BLEND);
                GLES20.glUseProgram(bgProg);
                GLES20.glUniform1f(bgUTime, t);
                GLES20.glUniform3f(bgUTint, curBg[0], curBg[1], curBg[2]);
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, bgVbo);
                GLES20.glEnableVertexAttribArray(bgAPos);
                GLES20.glVertexAttribPointer(bgAPos, 2, GLES20.GL_FLOAT, false, 8, 0);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                GLES20.glDisableVertexAttribArray(bgAPos);
            } else {
                GLES20.glClearColor(0f, 0f, 0f, 0f);
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
            }

            // Additive blending creates the iconic luminous overlapping silk-fold glow
            GLES20.glEnable(GLES20.GL_BLEND);
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE);

            GLES20.glUseProgram(ribProg);
            GLES20.glUniform1f(ribUTime, t);
            GLES20.glUniform1f(ribUAspect, aspect);
            GLES20.glUniform3f(ribUSmokeCol, curSmoke[0], curSmoke[1], curSmoke[2]);
            GLES20.glUniform3f(ribUGlowCol, curGlow[0], curGlow[1], curGlow[2]);

            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ribVbo);
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ribIbo);
            GLES20.glEnableVertexAttribArray(ribAUV);
            GLES20.glVertexAttribPointer(ribAUV, 2, GLES20.GL_FLOAT, false, 8, 0);

            // Pass 1: Upper-canvas sweeping silk ribbon (visible above game cards!)
            GLES20.glUniform4f(ribUParamsA, 0.36f, 0.24f, 1.15f, 0.92f);
            GLES20.glUniform4f(ribUParamsB, 1.32f, 2.25f, 0.18f, 0.12f);
            GLES20.glUniform1f(ribUFresnelPow, 1.80f);
            GLES20.glUniform1f(ribUIntensity, 0.86f);
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, ribIndexCount, GLES20.GL_UNSIGNED_SHORT, 0);

            // Pass 2: Broad smoky atmospheric veil filling middle screen
            GLES20.glUniform4f(ribUParamsA, 0.04f, 0.44f, 0.42f, 0.72f);
            GLES20.glUniform4f(ribUParamsB, 1.25f, 2.15f, 0.14f, 0.10f);
            GLES20.glUniform1f(ribUFresnelPow, 1.40f);
            GLES20.glUniform1f(ribUIntensity, 0.44f);
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, ribIndexCount, GLES20.GL_UNSIGNED_SHORT, 0);

            // Pass 3: Primary diagonal hero silk cloth sheet
            GLES20.glUniform4f(ribUParamsA, -0.02f, 0.28f, 0.0f, 1.04f);
            GLES20.glUniform4f(ribUParamsB, 1.48f, 2.55f, 0.22f, 0.14f);
            GLES20.glUniform1f(ribUFresnelPow, 1.92f);
            GLES20.glUniform1f(ribUIntensity, 0.96f);
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, ribIndexCount, GLES20.GL_UNSIGNED_SHORT, 0);

            // Pass 4: Lower counter-flowing silk ribbon behind hero title & bottom third
            GLES20.glUniform4f(ribUParamsA, -0.34f, 0.22f, 2.38f, 1.08f);
            GLES20.glUniform4f(ribUParamsB, 1.72f, 2.88f, -0.18f, 0.15f);
            GLES20.glUniform1f(ribUFresnelPow, 2.05f);
            GLES20.glUniform1f(ribUIntensity, 0.78f);
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, ribIndexCount, GLES20.GL_UNSIGNED_SHORT, 0);

            GLES20.glDisableVertexAttribArray(ribAUV);
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0);

            // Sparkling dust & soft floating bokeh motes
            GLES20.glUseProgram(partProg);
            GLES20.glUniform1f(partUTime, t);
            GLES20.glUniform1f(partUAspect, aspect);
            GLES20.glUniform3f(partUSparkleCol, curSparkle[0], curSparkle[1], curSparkle[2]);
            GLES20.glUniform3f(partUBokehCol, curBokeh[0], curBokeh[1], curBokeh[2]);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, partVbo);
            GLES20.glEnableVertexAttribArray(partAPosSeed);
            GLES20.glEnableVertexAttribArray(partAAnim);
            GLES20.glVertexAttribPointer(partAPosSeed, 3, GLES20.GL_FLOAT, false, 24, 0);
            GLES20.glVertexAttribPointer(partAAnim, 3, GLES20.GL_FLOAT, false, 24, 12);
            GLES20.glDrawArrays(GLES20.GL_POINTS, 0, PARTICLE_TOTAL);
            GLES20.glDisableVertexAttribArray(partAPosSeed);
            GLES20.glDisableVertexAttribArray(partAAnim);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
        }

        private void releaseEgl() {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                try {
                    if (bgProg != 0) GLES20.glDeleteProgram(bgProg);
                    if (ribProg != 0) GLES20.glDeleteProgram(ribProg);
                    if (partProg != 0) GLES20.glDeleteProgram(partProg);
                    int[] bufs = { bgVbo, ribVbo, ribIbo, partVbo };
                    GLES20.glDeleteBuffers(4, bufs, 0);
                } catch (Throwable ignored) {}
                try {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
                    if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface);
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext);
                    EGL14.eglTerminate(eglDisplay);
                } catch (Throwable ignored) {}
            }
            eglSurface = EGL14.EGL_NO_SURFACE;
            eglContext = EGL14.EGL_NO_CONTEXT;
            eglDisplay = EGL14.EGL_NO_DISPLAY;
        }

        @Override
        public void run() {
            SurfaceTexture st;
            int curW;
            int curH;
            synchronized (lock) {
                st = surfaceTex;
                curW = Math.max(1, pendingW);
                curH = Math.max(1, pendingH);
            }
            if (st == null) return;

            try {
                initEgl(st);
                initGl();
                GLES20.glViewport(0, 0, curW, curH);

                while (true) {
                    boolean doOpaque;
                    boolean doResize;
                    synchronized (lock) {
                        while (!destroyed && !running && !needsSingleFrame) {
                            try {
                                lock.wait();
                            } catch (InterruptedException ignored) {
                                if (destroyed) return;
                            }
                        }
                        if (destroyed) break;
                        doOpaque = opaqueBase;
                        doResize = sizeChanged;
                        if (doResize) {
                            curW = Math.max(1, pendingW);
                            curH = Math.max(1, pendingH);
                            sizeChanged = false;
                        }
                        needsSingleFrame = false;
                    }

                    long frameStart = SystemClock.uptimeMillis();
                    float dt = (lastFrameMs > 0L) ? Math.min(0.2f, Math.max(0.001f, (frameStart - lastFrameMs) * 0.001f)) : 0.016f;
                    lastFrameMs = frameStart;
                    if (doResize) {
                        GLES20.glViewport(0, 0, curW, curH);
                    }
                    float t = (frameStart - startMs) * 0.001f;
                    float aspect = (float) curW / Math.max(1f, (float) curH);
                    drawFrame(t, aspect, doOpaque, dt);
                    EGL14.eglSwapBuffers(eglDisplay, eglSurface);

                    long elapsed = SystemClock.uptimeMillis() - frameStart;
                    if (running && elapsed < 8L) {
                        try {
                            Thread.sleep(Math.max(1L, 16L - elapsed));
                        } catch (InterruptedException ignored) {
                            break;
                        }
                    }
                }
            } catch (Throwable t) {
                Log.e(TAG, "PS3 XMB Wave GL error", t);
            } finally {
                releaseEgl();
            }
        }
    }
}
