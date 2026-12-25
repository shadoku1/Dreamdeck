package com.bubline.dexhub;

import android.content.Context;
import android.media.SoundPool;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Switchable UI sound effect packs (no ambient music).
 * All synthesized cues are 22050 Hz mono PCM high-passed >= 220 Hz with soft cosine envelopes
 * and peak <= 0.28 for safe playback on portable USB-C monitor speakers (ARZOPA).
 */
public class SoundPackManager {

    private static final String TAG = "DreamDeckSfx";
    private static final int SAMPLE_RATE = 22050;

    public static final String[] PACK_NAMES = {
        "DreamDeck",
        "PS3 XMB",
        "Switch Click",
        "Retro 8-Bit"
    };

    /** Returns { scrollId, launchId, tabId, menuOpenId, menuBackId, menuTickId }. */
    public static int[] loadIntoSoundPool(Context ctx, SoundPool sp, int packId) {
        int[] ids = new int[6];
        if (ctx == null || sp == null) return ids;
        int safePack = Math.max(0, Math.min(PACK_NAMES.length - 1, packId));
        if (safePack == 0) {
            ids[0] = sp.load(ctx, R.raw.sfx_scroll, 1);
            ids[1] = sp.load(ctx, R.raw.sfx_launch, 1);
            ids[2] = sp.load(ctx, R.raw.sfx_tab, 1);
            ids[3] = sp.load(ctx, R.raw.sfx_menu_open, 1);
            ids[4] = sp.load(ctx, R.raw.sfx_menu_back, 1);
            ids[5] = sp.load(ctx, R.raw.sfx_menu_tick, 1);
            return ids;
        }

        File dir = new File(ctx.getCacheDir(), "sfx_pack_v2_" + safePack);
        if (!dir.exists()) dir.mkdirs();
        String[] names = { "scroll.wav", "launch.wav", "tab.wav", "open.wav", "back.wav", "menu_tick.wav" };
        for (int i = 0; i < 6; i++) {
            File f = new File(dir, names[i]);
            if (!f.exists() || f.length() < 64L) {
                try {
                    short[] pcm = synthesize(safePack, i);
                    writeWav(f, pcm);
                } catch (Throwable t) {
                    Log.w(TAG, "Failed to synth " + names[i] + " for pack " + safePack + ": " + t.getMessage());
                }
            }
            if (f.exists() && f.length() >= 64L) {
                ids[i] = sp.load(f.getAbsolutePath(), 1);
            }
        }
        return ids;
    }

    private static short[] synthesize(int pack, int cue) {
        if (pack == 1) {
            // PS3 XMB: glassy crystalline ticks & airy harmonic chimes
            switch (cue) {
                case 0: return toneSeq(new double[]{ 1318.5 }, new int[]{ 52 }, new double[]{ 0.16 }, true, 1.0);
                case 1: return chord(new double[]{ 523.25, 659.25, 987.77, 1318.5 }, 420, 0.24, true);
                case 2: return toneSeq(new double[]{ 987.77, 1480.0 }, new int[]{ 45, 70 }, new double[]{ 0.16, 0.14 }, true, 1.0);
                case 3: return chord(new double[]{ 659.25, 987.77 }, 180, 0.20, true);
                case 5: return toneSeq(new double[]{ 1760.0 }, new int[]{ 38 }, new double[]{ 0.14 }, true, 1.0);
                default: return toneSeq(new double[]{ 880.0, 587.33 }, new int[]{ 60, 100 }, new double[]{ 0.16, 0.12 }, true, 1.0);
            }
        } else if (pack == 2) {
            // Switch Click: tight woody snap-clicks & bright dual-note pops
            switch (cue) {
                case 0: return clickPop(920.0, 540.0, 32, 0.24);
                case 1: return toneSeq(new double[]{ 784.0, 1046.5, 1318.5 }, new int[]{ 55, 60, 180 }, new double[]{ 0.22, 0.22, 0.24 }, false, 1.0);
                case 2: return clickPop(1180.0, 820.0, 46, 0.22);
                case 3: return toneSeq(new double[]{ 659.25, 987.77 }, new int[]{ 45, 90 }, new double[]{ 0.22, 0.20 }, false, 1.0);
                case 5: return clickPop(1380.0, 860.0, 24, 0.20);
                default: return toneSeq(new double[]{ 740.0, 493.88 }, new int[]{ 45, 85 }, new double[]{ 0.20, 0.18 }, false, 1.0);
            }
        } else {
            // Retro 8-Bit: soft band-limited triangle blips (>= 260 Hz)
            switch (cue) {
                case 0: return triSeq(new double[]{ 660.0 }, new int[]{ 38 }, 0.22);
                case 1: return triSeq(new double[]{ 523.25, 659.25, 783.99, 1046.5 }, new int[]{ 55, 55, 55, 150 }, 0.24);
                case 2: return triSeq(new double[]{ 587.33, 880.0 }, new int[]{ 40, 55 }, 0.22);
                case 3: return triSeq(new double[]{ 440.0, 659.25 }, new int[]{ 45, 80 }, 0.22);
                case 5: return triSeq(new double[]{ 880.0 }, new int[]{ 28 }, 0.18);
                default: return triSeq(new double[]{ 659.25, 440.0 }, new int[]{ 45, 80 }, 0.20);
            }
        }
    }

    private static short[] toneSeq(double[] freqs, int[] ms, double[] amps, boolean glassy, double decayPow) {
        int total = 0;
        for (int m : ms) total += (SAMPLE_RATE * m) / 1000;
        double[] buf = new double[total];
        int pos = 0;
        for (int s = 0; s < freqs.length; s++) {
            int len = (SAMPLE_RATE * ms[s]) / 1000;
            double f = freqs[s];
            double amp = amps[s];
            for (int i = 0; i < len; i++) {
                double t = i / (double) SAMPLE_RATE;
                double norm = i / (double) Math.max(1, len - 1);
                double env = Math.sin(Math.min(1.0, norm * 8.0) * (Math.PI * 0.5)) * Math.pow(1.0 - norm, 1.8 * decayPow);
                double v = Math.sin(2.0 * Math.PI * f * t);
                if (glassy) v = v * 0.72 + Math.sin(2.0 * Math.PI * (f * 2.0) * t) * 0.22 + Math.sin(2.0 * Math.PI * (f * 3.0) * t) * 0.06;
                buf[pos + i] += v * env * amp;
            }
            pos += len;
        }
        return highPassAndClamp(buf);
    }

    private static short[] chord(double[] freqs, int ms, double amp, boolean glassy) {
        int len = (SAMPLE_RATE * ms) / 1000;
        double[] buf = new double[len];
        for (int k = 0; k < freqs.length; k++) {
            double f = freqs[k];
            int delay = k * (SAMPLE_RATE / 45);
            for (int i = delay; i < len; i++) {
                double t = (i - delay) / (double) SAMPLE_RATE;
                double norm = (i - delay) / (double) Math.max(1, len - delay - 1);
                double env = Math.sin(Math.min(1.0, norm * 10.0) * (Math.PI * 0.5)) * Math.pow(1.0 - norm, 2.2);
                double v = Math.sin(2.0 * Math.PI * f * t);
                if (glassy) v = v * 0.75 + Math.sin(2.0 * Math.PI * f * 2.0 * t) * 0.25;
                buf[i] += v * env * (amp / Math.sqrt(freqs.length));
            }
        }
        return highPassAndClamp(buf);
    }

    private static short[] clickPop(double fStart, double fEnd, int ms, double amp) {
        int len = (SAMPLE_RATE * ms) / 1000;
        double[] buf = new double[len];
        double phase = 0.0;
        for (int i = 0; i < len; i++) {
            double norm = i / (double) Math.max(1, len - 1);
            double f = fStart + (fEnd - fStart) * norm;
            phase += 2.0 * Math.PI * f / SAMPLE_RATE;
            double env = Math.sin(Math.min(1.0, norm * 14.0) * (Math.PI * 0.5)) * Math.pow(1.0 - norm, 3.0);
            buf[i] = Math.sin(phase) * env * amp;
        }
        return highPassAndClamp(buf);
    }

    private static short[] triSeq(double[] freqs, int[] ms, double amp) {
        int total = 0;
        for (int m : ms) total += (SAMPLE_RATE * m) / 1000;
        double[] buf = new double[total];
        int pos = 0;
        for (int s = 0; s < freqs.length; s++) {
            int len = (SAMPLE_RATE * ms[s]) / 1000;
            double f = freqs[s];
            for (int i = 0; i < len; i++) {
                double t = i / (double) SAMPLE_RATE;
                double norm = i / (double) Math.max(1, len - 1);
                double p = (f * t) % 1.0;
                double tri = 4.0 * Math.abs(p - 0.5) - 1.0;
                double env = Math.sin(Math.min(1.0, norm * 12.0) * (Math.PI * 0.5)) * Math.pow(1.0 - norm, 1.4);
                buf[pos + i] += tri * env * amp;
            }
            pos += len;
        }
        return highPassAndClamp(buf);
    }

    // Simple 1-pole high-pass ~220 Hz + soft clamp <= 0.28 peak
    private static short[] highPassAndClamp(double[] buf) {
        double rc = 1.0 / (2.0 * Math.PI * 220.0);
        double dt = 1.0 / SAMPLE_RATE;
        double alpha = rc / (rc + dt);
        double prevIn = 0.0, prevOut = 0.0;
        double peak = 0.0;
        double[] hp = new double[buf.length];
        for (int i = 0; i < buf.length; i++) {
            double y = alpha * (prevOut + buf[i] - prevIn);
            prevIn = buf[i];
            prevOut = y;
            hp[i] = y;
            double a = Math.abs(y);
            if (a > peak) peak = a;
        }
        double scale = (peak > 0.28) ? (0.28 / peak) : 1.0;
        short[] out = new short[hp.length];
        for (int i = 0; i < hp.length; i++) {
            double v = Math.max(-1.0, Math.min(1.0, hp[i] * scale));
            out[i] = (short) Math.round(v * 32767.0);
        }
        return out;
    }

    private static void writeWav(File file, short[] pcm) throws Exception {
        int dataBytes = pcm.length * 2;
        ByteBuffer bb = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN);
        bb.put(new byte[]{ 'R', 'I', 'F', 'F' });
        bb.putInt(36 + dataBytes);
        bb.put(new byte[]{ 'W', 'A', 'V', 'E', 'f', 'm', 't', ' ' });
        bb.putInt(16);
        bb.putShort((short) 1); // PCM
        bb.putShort((short) 1); // Mono
        bb.putInt(SAMPLE_RATE);
        bb.putInt(SAMPLE_RATE * 2);
        bb.putShort((short) 2);
        bb.putShort((short) 16);
        bb.put(new byte[]{ 'd', 'a', 't', 'a' });
        bb.putInt(dataBytes);
        for (short s : pcm) bb.putShort(s);
        FileOutputStream fos = new FileOutputStream(file);
        try {
            fos.write(bb.array());
        } finally {
            fos.close();
        }
    }
}
