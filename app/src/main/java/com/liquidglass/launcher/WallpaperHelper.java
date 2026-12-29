package com.liquidglass.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Loads built-in HD Liquid Glass wallpapers, handles custom photo picking
 * (copied safely into private storage so permissions never expire across Android 5-16),
 * and scales smoothly to fit device RAM tier.
 */
public class WallpaperHelper {

    public static Bitmap loadWallpaperBitmap(Context ctx, Prefs prefs, int ramTier) {
        String id = prefs.getWallpaperId();
        if ("system".equals(id)) {
            return null; // Reveal live system wallpaper behind window
        }
        int maxDim = ramTier == LiquidGlassApp.RAM_2GB ? 960
                : (ramTier == LiquidGlassApp.RAM_4GB ? 1280 : 1600);
        if ("custom".equals(id)) {
            String path = prefs.getCustomWallpaperPath();
            if (path != null && !path.isEmpty()) {
                File f = new File(path);
                if (f.exists()) {
                    return decodeSampledFile(f.getAbsolutePath(), maxDim);
                }
            }
            id = "wp_pearl_aura";
        }
        int resId = resolveDrawableRes(ctx, id);
        if (resId == 0) resId = R.drawable.wp_pearl_aura;
        return decodeSampledRes(ctx, resId, maxDim);
    }

    public static int resolveDrawableRes(Context ctx, String id) {
        if (id == null) return R.drawable.wp_pearl_aura;
        switch (id) {
            case "wp_pearl_aura": return R.drawable.wp_pearl_aura;
            case "wp_pink_sky": return R.drawable.wp_pink_sky;
            case "wp_cyan_glass": return R.drawable.wp_cyan_glass;
            case "wp_warm_studio": return R.drawable.wp_warm_studio;
            case "wp_crystal_mist": return R.drawable.wp_crystal_mist;
            case "wp_emerald_aurora": return R.drawable.wp_emerald_aurora;
            case "wp_obsidian_glass": return R.drawable.wp_obsidian_glass;
            default:
                return ctx.getResources().getIdentifier(id, "drawable", ctx.getPackageName());
        }
    }

    public static String saveCustomWallpaper(Context ctx, Uri uri) {
        if (uri == null) return null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, bounds);
            in.close();
            in = ctx.getContentResolver().openInputStream(uri);
            if (in == null) return null;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, 1600);
            Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
            if (bmp == null) return null;

            File outFile = new File(ctx.getFilesDir(), "custom_wallpaper.jpg");
            out = new FileOutputStream(outFile);
            bmp.compress(Bitmap.CompressFormat.JPEG, 88, out);
            out.flush();
            bmp.recycle();
            return outFile.getAbsolutePath();
        } catch (Throwable t) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
            try { if (out != null) out.close(); } catch (Throwable ignored) {}
        }
    }

    private static Bitmap decodeSampledFile(String path, int maxDim) {
        try {
            BitmapFactory.Options b = new BitmapFactory.Options();
            b.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, b);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeSampleSize(b.outWidth, b.outHeight, maxDim);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(path, opts);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Bitmap decodeSampledRes(Context ctx, int resId, int maxDim) {
        try {
            BitmapFactory.Options b = new BitmapFactory.Options();
            b.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(ctx.getResources(), resId, b);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = computeSampleSize(b.outWidth, b.outHeight, maxDim);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeResource(ctx.getResources(), resId, opts);
        } catch (Throwable t) {
            return null;
        }
    }

    private static int computeSampleSize(int w, int h, int maxDim) {
        int s = 1;
        int longest = Math.max(w, h);
        while (longest / s > maxDim) {
            s *= 2;
        }
        return s;
    }
}
