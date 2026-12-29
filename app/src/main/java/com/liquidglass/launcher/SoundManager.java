package com.liquidglass.launcher;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.HapticFeedbackConstants;
import android.view.View;

/**
 * Low-latency SoundPool engine playing synthesized Liquid Glass WAV sound effects
 * with 4 sound packs (Crystal Drop, Soft Frosted, Water Chime, Muted) and crisp haptics.
 */
public class SoundManager {
    private static SoundManager instance;
    private SoundPool pool;
    private final Prefs prefs;
    private final Vibrator vibrator;
    private boolean released = false;

    private int sTap, sOpen, sSwipe, sFolder, sToggle, sLongPress, sDock, sClear;

    public static synchronized SoundManager getInstance(Context ctx) {
        if (instance == null || instance.released) {
            instance = new SoundManager(ctx.getApplicationContext());
        }
        return instance;
    }

    @SuppressWarnings("deprecation")
    private SoundManager(Context ctx) {
        prefs = new Prefs(ctx);
        vibrator = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build();
                pool = new SoundPool.Builder()
                        .setMaxStreams(4)
                        .setAudioAttributes(attrs)
                        .build();
            } else {
                pool = new SoundPool(4, AudioManager.STREAM_SYSTEM, 0);
            }
            sTap = pool.load(ctx, R.raw.sound_tap, 1);
            sOpen = pool.load(ctx, R.raw.sound_open, 1);
            sSwipe = pool.load(ctx, R.raw.sound_swipe, 1);
            sFolder = pool.load(ctx, R.raw.sound_folder, 1);
            sToggle = pool.load(ctx, R.raw.sound_toggle, 1);
            sLongPress = pool.load(ctx, R.raw.sound_longpress, 1);
            sDock = pool.load(ctx, R.raw.sound_dock, 1);
            sClear = pool.load(ctx, R.raw.sound_clear, 1);
        } catch (Throwable t) {
            pool = null;
        }
    }

    private float getPitch() {
        switch (prefs.getSoundPack()) {
            case ThemeConfig.SOUND_FROSTED: return 0.78f;
            case ThemeConfig.SOUND_WATER: return 1.18f;
            default: return 1.0f;
        }
    }

    private float getVol() {
        if (prefs.getSoundPack() == ThemeConfig.SOUND_OFF) return 0f;
        return Math.max(0f, Math.min(1f, prefs.getSoundVolumePct() / 100f));
    }

    private void play(int soundId, float volScale, float pitchOffset) {
        if (pool == null || soundId == 0) return;
        float v = getVol() * volScale;
        if (v <= 0.01f) return;
        try {
            float rate = Math.max(0.5f, Math.min(2.0f, getPitch() * pitchOffset));
            pool.play(soundId, v, v, 1, 0, rate);
        } catch (Throwable ignored) {
        }
    }

    public void playTap() { play(sTap, 0.78f, 1.0f); }
    public void playDock() { play(sDock, 0.85f, 1.0f); }
    public void playOpen() { play(sOpen, 0.85f, 1.0f); }
    public void playSwipe() { play(sSwipe, 0.45f, 1.0f); }
    public void playFolder(boolean opening) { play(sFolder, 0.80f, opening ? 1.06f : 0.86f); }
    public void playToggle(boolean on) { play(sToggle, 0.72f, on ? 1.12f : 0.86f); }
    public void playLongPress() { play(sLongPress, 0.82f, 1.0f); }
    public void playClearMode() { play(sClear, 0.90f, 1.0f); }

    @SuppressWarnings("deprecation")
    public void haptic(View v, boolean strong) {
        if (!prefs.isHaptics()) return;
        try {
            if (v != null && !strong) {
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK,
                        HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
                return;
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                int ms = strong ? 22 : 10;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(ms, strong ? 140 : 70));
                } else {
                    vibrator.vibrate(ms);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public void release() {
        released = true;
        if (pool != null) {
            try { pool.release(); } catch (Throwable ignored) {}
            pool = null;
        }
    }
}
