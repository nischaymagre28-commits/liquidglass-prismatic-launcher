package com.liquidglass.launcher;

import android.app.ActivityManager;
import android.app.Application;
import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Date;

/**
 * Application entry point:
 * - Detects device RAM tier (2GB / 4GB / 6GB / 8GB+) for adaptive performance.
 * - Installs a crash-safe handler that logs errors instead of causing boot loops.
 * - Broadcasts memory trim signals to caches.
 */
public class LiquidGlassApp extends Application {
    public static final int RAM_2GB = 0;
    public static final int RAM_4GB = 1;
    public static final int RAM_6GB = 2;
    public static final int RAM_8GB = 3;

    private static LiquidGlassApp instance;
    private int detectedRamTier = RAM_4GB;
    private long totalRamMb = 4096;

    public static LiquidGlassApp get() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        detectRam();
        installCrashShield();
    }

    private void detectRam() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                totalRamMb = mi.totalMem / (1024L * 1024L);
                if (totalRamMb <= 2650 || am.isLowRamDevice()) {
                    detectedRamTier = RAM_2GB;
                } else if (totalRamMb <= 4700) {
                    detectedRamTier = RAM_4GB;
                } else if (totalRamMb <= 6800) {
                    detectedRamTier = RAM_6GB;
                } else {
                    detectedRamTier = RAM_8GB;
                }
            }
        } catch (Throwable t) {
            detectedRamTier = RAM_4GB;
        }
    }

    public int getDetectedRamTier() {
        return detectedRamTier;
    }

    public long getTotalRamMb() {
        return totalRamMb;
    }

    public int getEffectiveRamTier(Prefs prefs) {
        int override = prefs.getPerfProfile();
        if (override >= 1 && override <= 4) {
            return override - 1;
        }
        return detectedRamTier;
    }

    public String getRamLabel() {
        double gb = totalRamMb / 1024.0;
        if (gb < 1.0) gb = 2.0;
        return String.format("%.1f GB RAM", gb);
    }

    public String getTierName(int tier) {
        switch (tier) {
            case RAM_2GB: return "2GB Ultra-Light";
            case RAM_4GB: return "4GB Balanced";
            case RAM_6GB: return "6GB Smooth";
            default: return "8GB+ Ultra Glass";
        }
    }

    public int getIconCacheLimitBytes(int tier) {
        switch (tier) {
            case RAM_2GB: return 8 * 1024 * 1024;
            case RAM_4GB: return 16 * 1024 * 1024;
            case RAM_6GB: return 28 * 1024 * 1024;
            default: return 44 * 1024 * 1024;
        }
    }

    public int getIconRenderPx(int tier) {
        switch (tier) {
            case RAM_2GB: return 112;
            case RAM_4GB: return 144;
            case RAM_6GB: return 176;
            default: return 192;
        }
    }

    public int getBlurDownscale(int tier) {
        switch (tier) {
            case RAM_2GB: return 12;
            case RAM_4GB: return 9;
            case RAM_6GB: return 7;
            default: return 5;
        }
    }

    public int getBlurRadius(int tier) {
        switch (tier) {
            case RAM_2GB: return 6;
            case RAM_4GB: return 10;
            case RAM_6GB: return 13;
            default: return 16;
        }
    }

    private void installCrashShield() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    StringWriter sw = new StringWriter();
                    e.printStackTrace(new PrintWriter(sw));
                    String log = new Date().toString() + "\n" + sw.toString() + "\n---\n";
                    File f = new File(getFilesDir(), "crash_shield.log");
                    FileOutputStream fos = new FileOutputStream(f, false);
                    fos.write(log.getBytes());
                    fos.close();
                    Log.e("LiquidGlassShield", "Caught crash safely", e);
                } catch (Throwable ignored) {
                }
                if (previous != null) {
                    previous.uncaughtException(t, e);
                }
            }
        });
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_RUNNING_MODERATE) {
            GlassIconFactory.getInstance(this).trim(level >= TRIM_MEMORY_RUNNING_LOW);
        }
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        GlassIconFactory.getInstance(this).trim(true);
    }
}
