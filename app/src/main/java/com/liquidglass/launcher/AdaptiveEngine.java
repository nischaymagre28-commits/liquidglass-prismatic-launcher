package com.liquidglass.launcher;

import android.graphics.Bitmap;
import android.graphics.Color;

/**
 * Adaptive Engine:
 * - Samples active wallpaper luminance & vibrant hue.
 * - Dynamically tunes glass frost opacity, text color, rim brightness, and shadow contrast.
 */
public class AdaptiveEngine {
    public float luminance = 0.65f; // 0 = dark, 1 = light
    public int dominantColor = 0xFF38BDF8;
    public boolean isLightWallpaper = true;

    public void analyze(Bitmap bmp) {
        if (bmp == null || bmp.isRecycled()) {
            luminance = 0.55f;
            isLightWallpaper = false;
            dominantColor = 0xFF38BDF8;
            return;
        }
        try {
            Bitmap sample = Bitmap.createScaledBitmap(bmp, 24, 36, false);
            double lumSum = 0;
            int count = 0;
            double rSum = 0, gSum = 0, bSum = 0, satWeight = 0;
            for (int y = 0; y < sample.getHeight(); y++) {
                for (int x = 0; x < sample.getWidth(); x++) {
                    int c = sample.getPixel(x, y);
                    int r = Color.red(c);
                    int g = Color.green(c);
                    int b = Color.blue(c);
                    lumSum += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0;
                    count++;
                    int max = Math.max(r, Math.max(g, b));
                    int min = Math.min(r, Math.min(g, b));
                    double sat = max == 0 ? 0 : (double) (max - min) / max;
                    double w = sat * sat + 0.05;
                    rSum += r * w;
                    gSum += g * w;
                    bSum += b * w;
                    satWeight += w;
                }
            }
            if (sample != bmp) sample.recycle();
            if (count > 0) luminance = (float) (lumSum / count);
            isLightWallpaper = luminance > 0.58f;
            if (satWeight > 0) {
                dominantColor = Color.rgb(
                        (int) Math.min(255, rSum / satWeight),
                        (int) Math.min(255, gSum / satWeight),
                        (int) Math.min(255, bSum / satWeight));
            }
        } catch (Throwable t) {
            luminance = 0.55f;
            isLightWallpaper = false;
        }
    }

    public int resolveLabelTextColor(Prefs prefs, ThemeConfig.ThemePreset theme) {
        int mode = prefs.getTextColorMode();
        if (mode == 1) return Color.WHITE;
        if (mode == 2) return 0xFF0F172A;
        if (prefs.isAdaptiveMode()) {
            return isLightWallpaper ? 0xFF1E293B : 0xFFF8FAFC;
        }
        return theme.preferDarkGlass ? 0xFFF8FAFC : 0xFFFFFFFF;
    }

    public int resolveLabelShadowColor(Prefs prefs, ThemeConfig.ThemePreset theme) {
        int text = resolveLabelTextColor(prefs, theme);
        return Color.red(text) < 100 ? 0x55FFFFFF : 0x99000000;
    }

    public int resolveGlassFill(Prefs prefs, ThemeConfig.ThemePreset theme, boolean boostOpaque) {
        boolean transparentMode = prefs.isLiquidGlassMode();
        int baseAlpha = prefs.getGlassOpacityPct(); // 10..95
        if (transparentMode) {
            baseAlpha = Math.max(12, Math.min(48, baseAlpha));
        }
        if (boostOpaque) {
            baseAlpha = Math.min(82, baseAlpha + 26);
        }
        int alpha = (int) (baseAlpha * 2.55f);
        boolean darkSurface;
        if (prefs.isAdaptiveMode()) {
            darkSurface = !isLightWallpaper || theme.preferDarkGlass;
        } else {
            darkSurface = theme.preferDarkGlass;
        }
        int base = darkSurface ? theme.glassFillDark : theme.glassFillLight;
        if (prefs.isAdaptiveMode() && !transparentMode) {
            base = ThemeConfig.blend(base, dominantColor, 0.14f);
        }
        return ThemeConfig.withAlpha(base, alpha);
    }

    public int resolvePanelTextColor(Prefs prefs, ThemeConfig.ThemePreset theme) {
        if (prefs.isAdaptiveMode()) {
            return (isLightWallpaper && !theme.preferDarkGlass) ? 0xFF0F172A : 0xFFF8FAFC;
        }
        return theme.preferDarkGlass ? 0xFFF8FAFC : 0xFF111827;
    }

    public int resolvePanelSubTextColor(Prefs prefs, ThemeConfig.ThemePreset theme) {
        int main = resolvePanelTextColor(prefs, theme);
        return ThemeConfig.withAlpha(main, 175);
    }
}
