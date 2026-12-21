package com.bubline.dexhub;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

public class BootVideoView extends FrameLayout implements TextureView.SurfaceTextureListener {

    private static final String TAG = "DreamDeckBoot";
    private static final long PREPARE_TIMEOUT_MS = 2500L;
    private static final long FIRST_FRAME_REVEAL_FALLBACK_MS = 200L;
    private static final float BOOT_AUDIO_GAIN = 0.75f;

    private final int rawResId;
    private final boolean playAudio;
    private final Runnable onFinished;
    private final Runnable onFallback;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextureView textureView;

    private MediaPlayer player;
    private Surface surface;
    private int videoW = 0;
    private int videoH = 0;
    private boolean started = false;
    private boolean prepared = false;
    private boolean firstFrameRevealed = false;
    private boolean finished = false;
    private boolean dismissing = false;
    private long startUptimeMs = 0L;

    private final Runnable prepareWatchdog = new Runnable() {
        @Override
        public void run() {
            if (finished || firstFrameRevealed || dismissing) return;
            Log.w(TAG, "Boot video prepare/first-frame timeout after " + PREPARE_TIMEOUT_MS + "ms; falling back");
            triggerFallback();
        }
    };

    private final Runnable revealFallback = new Runnable() {
        @Override
        public void run() {
            revealVideoFrame("fallback");
        }
    };

    private final Runnable completionWatchdog = new Runnable() {
        @Override
        public void run() {
            if (finished || dismissing) return;
            Log.w(TAG, "Boot video completion watchdog fired; fading out");
            fadeOutAndFinish(320L);
        }
    };

    public BootVideoView(Context context, int rawResId, boolean playAudio,
                         Runnable onFinished, Runnable onFallback) {
        super(context);
        this.rawResId = rawResId;
        this.playAudio = playAudio;
        this.onFinished = onFinished;
        this.onFallback = onFallback;

        setBackgroundColor(Color.BLACK);
        setClickable(true);
        setFocusable(false);
        setFocusableInTouchMode(false);
        setDefaultFocusHighlightEnabled(false);

        textureView = new TextureView(context);
        textureView.setOpaque(true);
        textureView.setAlpha(0f);
        textureView.setFocusable(false);
        textureView.setFocusableInTouchMode(false);
        textureView.setDefaultFocusHighlightEnabled(false);
        textureView.setSurfaceTextureListener(this);

        addView(textureView, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ));

        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissFast();
            }
        });
    }

    public void start() {
        if (started || finished) return;
        started = true;
        dismissing = false;
        firstFrameRevealed = false;
        startUptimeMs = SystemClock.uptimeMillis();
        setAlpha(1f);
        setScaleX(1f);
        setScaleY(1f);
        textureView.setAlpha(0f);

        handler.removeCallbacks(prepareWatchdog);
        handler.postDelayed(prepareWatchdog, PREPARE_TIMEOUT_MS);

        if (surface != null) {
            prepareAndStart();
        }
    }

    public void dismissFast() {
        if (dismissing || finished) return;
        dismissing = true;
        handler.removeCallbacksAndMessages(null);
        releasePlayer();
        animate().cancel();
        animate().alpha(0f).setDuration(180L)
            .withEndAction(new Runnable() {
                @Override
                public void run() {
                    finishOnce();
                }
            }).start();
    }

    public void cancelSilently() {
        finished = true;
        dismissing = true;
        handler.removeCallbacksAndMessages(null);
        animate().cancel();
        textureView.animate().cancel();
        releasePlayer();
        releaseSurface();
    }

    private void fadeOutAndFinish(long durationMs) {
        if (dismissing || finished) return;
        dismissing = true;
        handler.removeCallbacksAndMessages(null);
        animate().cancel();
        animate().alpha(0f).scaleX(1.03f).scaleY(1.03f).setDuration(durationMs)
            .withEndAction(new Runnable() {
                @Override
                public void run() {
                    releasePlayer();
                    finishOnce();
                }
            }).start();
    }

    private void finishOnce() {
        if (finished) return;
        finished = true;
        handler.removeCallbacksAndMessages(null);
        releasePlayer();
        if (onFinished != null) {
            onFinished.run();
        }
    }

    private void triggerFallback() {
        if (finished || dismissing) return;
        finished = true;
        dismissing = true;
        handler.removeCallbacksAndMessages(null);
        animate().cancel();
        textureView.animate().cancel();
        releasePlayer();
        releaseSurface();
        if (onFallback != null) {
            onFallback.run();
        }
    }

    private void revealVideoFrame(String source) {
        if (finished || dismissing || firstFrameRevealed) return;
        firstFrameRevealed = true;
        handler.removeCallbacks(prepareWatchdog);
        handler.removeCallbacks(revealFallback);
        long elapsed = SystemClock.uptimeMillis() - startUptimeMs;
        Log.i(TAG, "First frame rendered (" + source + ") in " + elapsed + "ms (" + videoW + "x" + videoH + ")");
        textureView.animate().cancel();
        textureView.animate().alpha(1f).setDuration(120L).start();
    }

    private void prepareAndStart() {
        if (finished || dismissing || surface == null) return;
        releasePlayer();
        AssetFileDescriptor afd = null;
        try {
            afd = getContext().getResources().openRawResourceFd(rawResId);
            if (afd == null) {
                Log.w(TAG, "openRawResourceFd returned null for resId=" + rawResId);
                triggerFallback();
                return;
            }
            final MediaPlayer mp = new MediaPlayer();
            player = mp;
            AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            mp.setAudioAttributes(attrs);
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            mp.setSurface(surface);
            mp.setLooping(false);
            float vol = playAudio ? BOOT_AUDIO_GAIN : 0f;
            mp.setVolume(vol, vol);

            mp.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() {
                @Override
                public void onVideoSizeChanged(MediaPlayer p, int w, int h) {
                    if (p != player) return;
                    videoW = w;
                    videoH = h;
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            updateVideoMatrix(textureView.getWidth(), textureView.getHeight());
                        }
                    });
                }
            });

            mp.setOnInfoListener(new MediaPlayer.OnInfoListener() {
                @Override
                public boolean onInfo(MediaPlayer p, int what, int extra) {
                    if (p != player) return false;
                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                        revealVideoFrame("MEDIA_INFO_VIDEO_RENDERING_START");
                        return true;
                    }
                    return false;
                }
            });

            mp.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer p) {
                    if (p != player || finished || dismissing) return;
                    prepared = true;
                    try {
                        videoW = p.getVideoWidth();
                        videoH = p.getVideoHeight();
                        updateVideoMatrix(textureView.getWidth(), textureView.getHeight());
                        float v = playAudio ? BOOT_AUDIO_GAIN : 0f;
                        p.setVolume(v, v);
                        int durationMs = p.getDuration();
                        Log.i(TAG, "Prepared boot video " + videoW + "x" + videoH
                            + " dur=" + durationMs + "ms audio=" + playAudio);
                        p.start();
                        handler.postDelayed(revealFallback, FIRST_FRAME_REVEAL_FALLBACK_MS);
                        long maxWait = Math.max(7000L, durationMs + 1500L);
                        handler.removeCallbacks(completionWatchdog);
                        handler.postDelayed(completionWatchdog, maxWait);
                    } catch (Throwable t) {
                        Log.w(TAG, "Boot video start failed", t);
                        triggerFallback();
                    }
                }
            });

            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer p) {
                    if (p != player || finished || dismissing) return;
                    long total = SystemClock.uptimeMillis() - startUptimeMs;
                    Log.i(TAG, "Boot video completed in " + total + "ms");
                    fadeOutAndFinish(320L);
                }
            });

            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer p, int what, int extra) {
                    Log.w(TAG, "Boot video MediaPlayer error what=" + what + " extra=" + extra);
                    triggerFallback();
                    return true;
                }
            });

            mp.prepareAsync();
        } catch (Throwable t) {
            Log.w(TAG, "Boot video prepareAndStart failed", t);
            triggerFallback();
        } finally {
            if (afd != null) {
                try { afd.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private void updateVideoMatrix(int viewW, int viewH) {
        if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return;
        float viewRatio = (float) viewW / (float) viewH;
        float videoRatio = (float) videoW / (float) videoH;
        float sx = 1f;
        float sy = 1f;
        if (viewW >= viewH) {
            // Landscape: CENTER_CROP for edge-to-edge 16:9 DeX and 20:9 phone landscape
            if (videoRatio > viewRatio) {
                sx = videoRatio / viewRatio;
            } else {
                sy = viewRatio / videoRatio;
            }
        } else {
            // Portrait: FIT_CENTER against black background so the 16:9 logo is never cropped
            if (videoRatio > viewRatio) {
                sy = viewRatio / videoRatio;
            } else {
                sx = videoRatio / viewRatio;
            }
        }
        Matrix m = new Matrix();
        m.setScale(sx, sy, viewW * 0.5f, viewH * 0.5f);
        textureView.setTransform(m);
    }

    private void releasePlayer() {
        prepared = false;
        if (player != null) {
            final MediaPlayer mp = player;
            player = null;
            try {
                mp.setOnPreparedListener(null);
                mp.setOnInfoListener(null);
                mp.setOnCompletionListener(null);
                mp.setOnErrorListener(null);
                mp.setOnVideoSizeChangedListener(null);
                mp.stop();
            } catch (Throwable ignored) {}
            try {
                mp.release();
            } catch (Throwable ignored) {}
        }
    }

    private void releaseSurface() {
        if (surface != null) {
            try {
                surface.release();
            } catch (Throwable ignored) {}
            surface = null;
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int width, int height) {
        releaseSurface();
        surface = new Surface(st);
        if (started && !finished && !dismissing) {
            prepareAndStart();
        }
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture st, int width, int height) {
        updateVideoMatrix(width, height);
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        handler.removeCallbacksAndMessages(null);
        releasePlayer();
        releaseSurface();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) {
        // No-op
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null);
        releasePlayer();
        releaseSurface();
        super.onDetachedFromWindow();
    }
}
