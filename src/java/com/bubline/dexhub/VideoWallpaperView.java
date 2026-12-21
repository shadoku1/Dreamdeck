package com.bubline.dexhub;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;

import java.io.File;

public class VideoWallpaperView extends TextureView implements TextureView.SurfaceTextureListener {

    private static final String TAG = "DreamDeckVideo";

    public interface OnVideoErrorListener {
        void onVideoError();
    }

    private MediaPlayer player;
    private Surface surface;
    private String currentPath;
    private boolean wantPlay = false;
    private boolean prepared = false;
    private int videoW = 0;
    private int videoH = 0;
    private OnVideoErrorListener errorListener;

    public VideoWallpaperView(Context context) {
        super(context);
        setOpaque(false);
        setSurfaceTextureListener(this);
    }

    public void setOnVideoErrorListener(OnVideoErrorListener listener) {
        this.errorListener = listener;
    }

    public void setVideoPath(String path) {
        if (path == null) {
            currentPath = null;
            releasePlayer();
            return;
        }
        boolean changed = !path.equals(currentPath);
        currentPath = path;
        if (changed) {
            releasePlayer();
            if (wantPlay && surface != null) {
                prepareAndStart();
            }
        }
    }

    public void setPlaying(boolean play) {
        this.wantPlay = play;
        if (!play) {
            if (player != null && prepared) {
                try {
                    if (player.isPlaying()) player.pause();
                } catch (Throwable ignored) {}
            }
            return;
        }
        if (player != null && prepared) {
            try {
                player.setVolume(0f, 0f);
                if (!player.isPlaying()) player.start();
            } catch (Throwable t) {
                Log.w(TAG, "resume failed, recreating: " + t);
                releasePlayer();
                if (surface != null && currentPath != null) {
                    prepareAndStart();
                }
            }
        } else if (surface != null && currentPath != null) {
            prepareAndStart();
        }
    }

    public void releasePlayer() {
        prepared = false;
        videoW = 0;
        videoH = 0;
        if (player != null) {
            try {
                player.setOnPreparedListener(null);
                player.setOnErrorListener(null);
                player.setOnVideoSizeChangedListener(null);
                player.stop();
            } catch (Throwable ignored) {}
            try {
                player.release();
            } catch (Throwable ignored) {}
            player = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        releasePlayer();
        super.onDetachedFromWindow();
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int width, int height) {
        if (surface != null) {
            try { surface.release(); } catch (Throwable ignored) {}
        }
        surface = new Surface(st);
        if (wantPlay && currentPath != null) {
            prepareAndStart();
        }
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture st, int width, int height) {
        updateCenterCropMatrix(width, height);
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        releasePlayer();
        if (surface != null) {
            try { surface.release(); } catch (Throwable ignored) {}
            surface = null;
        }
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) {
        // No-op
    }

    private void prepareAndStart() {
        if (currentPath == null || surface == null) return;
        File f = new File(currentPath);
        if (!f.exists() || !f.isFile() || f.length() < 50_000L) {
            notifyError();
            return;
        }
        releasePlayer();
        try {
            final MediaPlayer mp = new MediaPlayer();
            player = mp;
            mp.setDataSource(currentPath);
            mp.setSurface(surface);
            mp.setLooping(true);
            mp.setVolume(0f, 0f);
            mp.setOnVideoSizeChangedListener((p, w, h) -> {
                videoW = w;
                videoH = h;
                post(() -> updateCenterCropMatrix(getWidth(), getHeight()));
            });
            mp.setOnPreparedListener(p -> {
                if (p != player) return;
                prepared = true;
                try {
                    p.setVolume(0f, 0f);
                    videoW = p.getVideoWidth();
                    videoH = p.getVideoHeight();
                    updateCenterCropMatrix(getWidth(), getHeight());
                    if (wantPlay) {
                        p.start();
                    }
                } catch (Throwable t) {
                    Log.e(TAG, "onPrepared start error", t);
                    releasePlayer();
                    notifyError();
                }
            });
            mp.setOnErrorListener((p, what, extra) -> {
                Log.e(TAG, "MediaPlayer error what=" + what + " extra=" + extra);
                releasePlayer();
                notifyError();
                return true;
            });
            mp.prepareAsync();
        } catch (Throwable t) {
            Log.e(TAG, "prepareAndStart failed", t);
            releasePlayer();
            notifyError();
        }
    }

    private void notifyError() {
        if (errorListener != null) {
            post(() -> {
                if (errorListener != null) errorListener.onVideoError();
            });
        }
    }

    private void updateCenterCropMatrix(int viewW, int viewH) {
        if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return;
        float viewRatio = (float) viewW / (float) viewH;
        float videoRatio = (float) videoW / (float) videoH;
        float sx = 1f;
        float sy = 1f;
        if (videoRatio > viewRatio) {
            sx = videoRatio / viewRatio;
        } else {
            sy = viewRatio / videoRatio;
        }
        Matrix m = new Matrix();
        m.setScale(sx, sy, viewW * 0.5f, viewH * 0.5f);
        setTransform(m);
    }
}
