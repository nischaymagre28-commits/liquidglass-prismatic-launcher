package com.liquidglass.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

import java.util.List;

/**
 * Renders optical Liquid Glass icons matching ALL 10 reference photos:
 * - Style 0: Layered Frosted (Photo 1 exact style — custom vector frosted glass artwork for 24+ apps
 *            + automatic color-extracted layered frosted icons for every other app!)
 * - Style 1: Crystal Clear (Photo 2 & 7 — thick clear bevel glass squircle with specular dome & sparkle)
 * - Style 2: 3D Depth Bevel (Photo 6 — double-layer extruded cyan/theme beveled glass tile)
 * - Style 3: Prismatic Glass (Photo 9 & 10 — rainbow chromatic dispersion rim + glowing shadow)
 * - Folder icons: Photo 4 frosted glass container showing mini glass previews
 */
public class GlassIconFactory {
    private static GlassIconFactory instance;
    private final Context ctx;
    private final PackageManager pm;
    private LruCache<String, Bitmap> cache;
    private int currentCacheLimit;

    public static synchronized GlassIconFactory getInstance(Context ctx) {
        if (instance == null) {
            instance = new GlassIconFactory(ctx.getApplicationContext());
        }
        return instance;
    }

    private GlassIconFactory(Context ctx) {
        this.ctx = ctx;
        this.pm = ctx.getPackageManager();
        int tier = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getDetectedRamTier() : LiquidGlassApp.RAM_4GB;
        currentCacheLimit = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getIconCacheLimitBytes(tier) : 16 * 1024 * 1024;
        cache = createCache(currentCacheLimit);
    }

    private LruCache<String, Bitmap> createCache(int maxBytes) {
        return new LruCache<String, Bitmap>(maxBytes) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    public void updateCacheLimit(int tier) {
        int want = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getIconCacheLimitBytes(tier) : 16 * 1024 * 1024;
        if (want != currentCacheLimit) {
            currentCacheLimit = want;
            cache.evictAll();
            cache = createCache(want);
        }
    }

    public void clearCache() {
        if (cache != null) cache.evictAll();
    }

    public void trim(boolean aggressive) {
        if (cache == null) return;
        if (aggressive) cache.evictAll();
        else cache.trimToSize(Math.max(2 * 1024 * 1024, currentCacheLimit / 2));
    }

    public Bitmap getIcon(AppItem item, Prefs prefs, ThemeConfig.ThemePreset theme,
                          AdaptiveEngine adaptive, int ramTier) {
        int size = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getIconRenderPx(ramTier) : 144;
        String key = item.id + "|" + prefs.getIconStyle() + "|" + prefs.getIconShape()
                + "|" + (prefs.isLiquidGlassMode() ? 1 : 0)
                + "|" + (prefs.isShowSparkles() ? 1 : 0)
                + "|" + theme.id + "|" + prefs.getAccentColor()
                + "|" + (adaptive.isLightWallpaper ? "L" : "D")
                + "|" + size + "|" + item.children.size();
        Bitmap hit = cache.get(key);
        if (hit != null && !hit.isRecycled()) return hit;

        Bitmap built;
        try {
            if (item.isFolder()) {
                built = renderFolderIcon(item, size, prefs, theme, adaptive, ramTier);
            } else {
                built = renderAppIcon(item, size, prefs, theme, adaptive);
            }
        } catch (Throwable t) {
            built = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        }
        if (built != null) {
            cache.put(key, built);
        }
        return built;
    }

    private Bitmap renderFolderIcon(AppItem folder, int size, Prefs prefs,
                                    ThemeConfig.ThemePreset theme, AdaptiveEngine adaptive, int ramTier) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        float pad = size * 0.08f;
        RectF bounds = new RectF(pad, pad, size - pad, size - pad);
        Path shape = buildShapePath(bounds, prefs.getIconShape());

        // Soft ambient drop shadow
        drawSoftShadow(c, bounds, shape, 0x3A000000, size * 0.045f, size * 0.028f);

        // Frosted liquid glass body
        boolean transparent = prefs.isLiquidGlassMode();
        int fill = adaptive.resolveGlassFill(prefs, theme, !transparent);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(ThemeConfig.withAlpha(fill, transparent ? 78 : 118));
        c.drawPath(shape, bg);

        // Inner mini app previews (2x2 grid)
        int max = Math.min(4, folder.children.size());
        float innerPad = size * 0.20f;
        float gap = size * 0.06f;
        float cell = (size - innerPad * 2 - gap) / 2f;
        for (int i = 0; i < max; i++) {
            int col = i % 2;
            int row = i / 2;
            float x = innerPad + col * (cell + gap);
            float y = innerPad + row * (cell + gap);
            AppItem child = folder.children.get(i);
            Bitmap mini = renderAppIcon(child, Math.max(48, (int) cell), prefs, theme, adaptive);
            if (mini != null) {
                RectF dst = new RectF(x, y, x + cell, y + cell);
                c.drawBitmap(mini, null, dst, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
                mini.recycle();
            }
        }

        drawGlassSpecularAndRim(c, bounds, shape, theme, prefs.getAccentColor(),
                prefs.getIconStyle() == ThemeConfig.ICON_STYLE_PRISMATIC || theme.rainbowEdge,
                transparent, prefs.isShowSparkles(), size);
        return out;
    }

    private Bitmap renderAppIcon(AppItem item, int size, Prefs prefs,
                                 ThemeConfig.ThemePreset theme, AdaptiveEngine adaptive) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);

        String cat = classifyApp(item.packageName, item.label);
        Drawable rawDrawable = loadRawAppIcon(item);
        Bitmap rawBmp = rawDrawable != null ? drawableToBitmap(rawDrawable, (int) (size * 0.85f)) : null;
        int vibrant = rawBmp != null ? extractVibrantColor(rawBmp, theme.defaultAccent) : theme.defaultAccent;

        int style = prefs.getIconStyle();
        boolean transparentMode = prefs.isLiquidGlassMode();
        float pad = size * 0.09f;
        RectF bounds = new RectF(pad, pad, size - pad, size - pad);
        Path shape = buildShapePath(bounds, prefs.getIconShape());

        if (style == ThemeConfig.ICON_STYLE_LAYERED && !cat.isEmpty() && !transparentMode) {
            // Exact Photo 1 aesthetic: floating layered frosted glass icon directly over soft shadow!
            drawLayeredCustomIcon(c, cat, size, theme, prefs.isShowSparkles());
            if (rawBmp != null) rawBmp.recycle();
            return out;
        }

        if (style == ThemeConfig.ICON_STYLE_LAYERED && !cat.isEmpty() && transparentMode) {
            // Liquid Glass Transparent Mode + Photo 1 artwork: super crystal clear glass container!
            drawSoftShadow(c, bounds, shape, ThemeConfig.withAlpha(vibrant, 68), size * 0.045f, size * 0.028f);
            drawCrystalTileBase(c, bounds, shape, theme, vibrant, adaptive, true, false, size);
            c.save();
            c.scale(0.84f, 0.84f, size * 0.5f, size * 0.5f);
            drawLayeredCustomIcon(c, cat, size, theme, false);
            c.restore();
            drawGlassSpecularAndRim(c, bounds, shape, theme, prefs.getAccentColor(),
                    theme.rainbowEdge, true, prefs.isShowSparkles(), size);
            if (rawBmp != null) rawBmp.recycle();
            return out;
        }

        if (style == ThemeConfig.ICON_STYLE_3D_CYAN) {
            // Photo 6: thick 3D extruded beveled glass block with rear frosted offset layer!
            RectF rear = new RectF(bounds.left - size * 0.032f, bounds.top + size * 0.028f,
                    bounds.right - size * 0.032f, bounds.bottom + size * 0.028f);
            Path rearShape = buildShapePath(rear, prefs.getIconShape());
            int depthColor = ThemeConfig.blend(0xFF0EA5E9, prefs.getAccentColor(), 0.42f);
            drawSoftShadow(c, rear, rearShape, ThemeConfig.withAlpha(depthColor, 95), size * 0.05f, size * 0.02f);

            Paint rearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            rearPaint.setShader(new LinearGradient(rear.left, rear.top, rear.right, rear.bottom,
                    new int[]{ThemeConfig.withAlpha(depthColor, 145), ThemeConfig.withAlpha(depthColor, 58)},
                    null, Shader.TileMode.CLAMP));
            c.drawPath(rearShape, rearPaint);
            Paint rearRim = new Paint(Paint.ANTI_ALIAS_FLAG);
            rearRim.setStyle(Paint.Style.STROKE);
            rearRim.setStrokeWidth(Math.max(1.5f, size * 0.016f));
            rearRim.setColor(0xA8CCF5FF);
            c.drawPath(rearShape, rearRim);

            RectF front = new RectF(bounds.left + size * 0.02f, bounds.top - size * 0.012f,
                    bounds.right + size * 0.02f, bounds.bottom - size * 0.012f);
            Path frontShape = buildShapePath(front, prefs.getIconShape());
            drawCrystalTileBase(c, front, frontShape, theme, depthColor, adaptive, transparentMode, false, size);
            drawCenteredAppGraphic(c, cat, rawBmp, front, size, theme, transparentMode);
            drawGlassSpecularAndRim(c, front, frontShape, theme, depthColor, false,
                    transparentMode, prefs.isShowSparkles(), size);
            if (rawBmp != null) rawBmp.recycle();
            return out;
        }

        if (style == ThemeConfig.ICON_STYLE_PRISMATIC) {
            // Photos 9 & 10: rainbow chromatic dispersion edge + glowing colored shadow
            drawSoftShadow(c, bounds, shape, ThemeConfig.withAlpha(vibrant, 72), size * 0.06f, size * 0.03f);
            drawCrystalTileBase(c, bounds, shape, theme, vibrant, adaptive, transparentMode, true, size);
            drawCenteredAppGraphic(c, cat, rawBmp, bounds, size, theme, transparentMode);
            drawGlassSpecularAndRim(c, bounds, shape, theme, prefs.getAccentColor(), true,
                    transparentMode, prefs.isShowSparkles(), size);
            if (rawBmp != null) rawBmp.recycle();
            return out;
        }

        // Default / Crystal Clear (Photos 2 & 7) + Layered auto-generated fallback
        boolean isLayeredAuto = (style == ThemeConfig.ICON_STYLE_LAYERED);
        drawSoftShadow(c, bounds, shape,
                transparentMode ? 0x36000000 : ThemeConfig.withAlpha(vibrant, 68),
                size * 0.05f, size * 0.03f);

        if (isLayeredAuto && !transparentMode) {
            // Auto Photo 1 style for ANY installed app: vibrant rear glow shape + frosted white front glass!
            Paint rear = new Paint(Paint.ANTI_ALIAS_FLAG);
            rear.setShader(new RadialGradient(
                    bounds.right - bounds.width() * 0.25f,
                    bounds.top + bounds.height() * 0.28f,
                    bounds.width() * 0.62f,
                    new int[]{ThemeConfig.lighten(vibrant, 0.22f), vibrant, ThemeConfig.darken(vibrant, 0.12f)},
                    new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(bounds.right - bounds.width() * 0.26f, bounds.top + bounds.height() * 0.28f,
                    bounds.width() * 0.34f, rear);
        }

        drawCrystalTileBase(c, bounds, shape, theme, vibrant, adaptive, transparentMode, false, size);
        drawCenteredAppGraphic(c, cat, rawBmp, bounds, size, theme, transparentMode);
        drawGlassSpecularAndRim(c, bounds, shape, theme, prefs.getAccentColor(),
                theme.rainbowEdge, transparentMode, prefs.isShowSparkles(), size);

        if (rawBmp != null) rawBmp.recycle();
        return out;
    }

    private void drawCenteredAppGraphic(Canvas c, String cat, Bitmap rawBmp, RectF bounds,
                                        int size, ThemeConfig.ThemePreset theme, boolean transparent) {
        if (!cat.isEmpty() && rawBmp == null) {
            c.save();
            c.scale(0.76f, 0.76f, bounds.centerX(), bounds.centerY());
            drawLayeredCustomIcon(c, cat, size, theme, false);
            c.restore();
            return;
        }
        if (rawBmp != null) {
            float inset = bounds.width() * (transparent ? 0.19f : 0.16f);
            RectF dst = new RectF(bounds.left + inset, bounds.top + inset,
                    bounds.right - inset, bounds.bottom - inset);
            Path innerClip = buildShapePath(dst, ThemeConfig.SHAPE_ROUNDED);
            c.save();
            c.clipPath(innerClip);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setAlpha(transparent ? 215 : 242);
            c.drawBitmap(rawBmp, null, dst, p);
            // Subtle liquid gloss over icon artwork
            Paint gloss = new Paint(Paint.ANTI_ALIAS_FLAG);
            gloss.setShader(new LinearGradient(dst.left, dst.top, dst.left, dst.centerY(),
                    0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(dst, gloss);
            c.restore();
        }
    }

    private void drawCrystalTileBase(Canvas c, RectF bounds, Path shape,
                                     ThemeConfig.ThemePreset theme, int vibrant,
                                     AdaptiveEngine adaptive, boolean transparent,
                                     boolean prismatic, int size) {
        c.save();
        c.clipPath(shape);

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (transparent) {
            // Photo 7 ultra-clear optical liquid glass!
            int topC = adaptive.isLightWallpaper ? 0x62FFFFFF : 0x42FFFFFF;
            int midC = adaptive.isLightWallpaper ? 0x22FFFFFF : 0x16FFFFFF;
            int botC = adaptive.isLightWallpaper ? 0x46E6F2FF : 0x2E98C8FF;
            fill.setShader(new LinearGradient(bounds.left, bounds.top, bounds.right, bounds.bottom,
                    new int[]{topC, midC, botC}, new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        } else {
            int topC = ThemeConfig.withAlpha(ThemeConfig.lighten(theme.glassFillLight, 0.35f), 205);
            int botC = ThemeConfig.withAlpha(ThemeConfig.blend(0xFFEAF2FF, vibrant, prismatic ? 0.22f : 0.14f), 178);
            if (theme.preferDarkGlass) {
                topC = ThemeConfig.withAlpha(0xFF28344B, 185);
                botC = ThemeConfig.withAlpha(ThemeConfig.blend(0xFF0E1626, vibrant, 0.22f), 205);
            }
            fill.setShader(new LinearGradient(bounds.left, bounds.top, bounds.right, bounds.bottom,
                    new int[]{topC, botC}, null, Shader.TileMode.CLAMP));
        }
        c.drawRect(bounds, fill);

        // Soft internal caustic glow blob (Photo 3 & 9)
        Paint caustic = new Paint(Paint.ANTI_ALIAS_FLAG);
        caustic.setShader(new RadialGradient(
                bounds.centerX() + bounds.width() * 0.20f,
                bounds.centerY() + bounds.height() * 0.22f,
                bounds.width() * 0.56f,
                new int[]{ThemeConfig.withAlpha(vibrant, transparent ? 54 : 84), 0x00FFFFFF},
                null, Shader.TileMode.CLAMP));
        c.drawRect(bounds, caustic);
        c.restore();
    }

    private void drawGlassSpecularAndRim(Canvas c, RectF bounds, Path shape,
                                         ThemeConfig.ThemePreset theme, int accent,
                                         boolean prismatic, boolean transparent,
                                         boolean sparkles, int size) {
        c.save();
        c.clipPath(shape);

        // Curved glossy upper dome specular highlight (Photo 2!)
        Paint dome = new Paint(Paint.ANTI_ALIAS_FLAG);
        dome.setShader(new LinearGradient(
                bounds.left, bounds.top, bounds.left, bounds.top + bounds.height() * 0.55f,
                new int[]{transparent ? 0x86FFFFFF : 0x9EFFFFFF, 0x16FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        RectF oval = new RectF(bounds.left - bounds.width() * 0.08f, bounds.top - bounds.height() * 0.16f,
                bounds.right + bounds.width() * 0.08f, bounds.top + bounds.height() * 0.48f);
        c.drawOval(oval, dome);

        // Inner thickness refraction bevel (Photo 7!)
        RectF inner = new RectF(bounds);
        float inset = Math.max(2f, size * 0.032f);
        inner.inset(inset, inset);
        Path innerPath = buildShapePath(inner, ThemeConfig.SHAPE_SQUIRCLE);
        Paint innerRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerRim.setStyle(Paint.Style.STROKE);
        innerRim.setStrokeWidth(Math.max(1.2f, size * 0.016f));
        innerRim.setShader(new LinearGradient(
                bounds.left, bounds.top, bounds.right, bounds.bottom,
                new int[]{0x9EFFFFFF, 0x16FFFFFF, 0x62FFFFFF},
                new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
        c.drawPath(innerPath, innerRim);
        c.restore();

        // Outer crisp refractive rim OR rainbow chromatic dispersion rim (Photo 9 & 10!)
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1.8f, size * (prismatic ? 0.026f : 0.020f)));
        if (prismatic) {
            int[] rainbow = new int[]{
                0xEEFF8AB8, 0xEEFFD18A, 0xEED9FF9E, 0xEE7CEBFF,
                0xEE9BB4FF, 0xEEE3A3FF, 0xEEFF8AB8
            };
            rim.setShader(new SweepGradient(bounds.centerX(), bounds.centerY(), rainbow, null));
        } else {
            rim.setShader(new LinearGradient(
                    bounds.left, bounds.top, bounds.right, bounds.bottom,
                    new int[]{0xF4FFFFFF, 0x45FFFFFF, ThemeConfig.withAlpha(accent, 140), 0xD8FFFFFF},
                    new float[]{0f, 0.42f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        }
        c.drawPath(shape, rim);

        // Signature Photo 2 corner specular glint sparkles!
        if (sparkles) {
            drawSparkle(c, bounds.left + bounds.width() * 0.17f, bounds.top + bounds.height() * 0.17f,
                    size * 0.056f, 0xF5FFFFFF);
            drawSparkle(c, bounds.right - bounds.width() * 0.16f, bounds.bottom - bounds.height() * 0.16f,
                    size * 0.036f, 0xB8FFFFFF);
        }
    }

    private void drawSparkle(Canvas c, float cx, float cy, float r, int color) {
        Path p = new Path();
        float inner = r * 0.22f;
        p.moveTo(cx, cy - r);
        p.lineTo(cx + inner, cy - inner);
        p.lineTo(cx + r, cy);
        p.lineTo(cx + inner, cy + inner);
        p.lineTo(cx, cy + r);
        p.lineTo(cx - inner, cy + inner);
        p.lineTo(cx - r, cy);
        p.lineTo(cx - inner, cy - inner);
        p.close();
        Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        pt.setColor(color);
        c.drawPath(p, pt);
    }

    private void drawSoftShadow(Canvas c, RectF bounds, Path shape, int color, float blur, float dy) {
        c.save();
        c.translate(0f, dy);
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setColor(color);
        if (blur > 1f) {
            sp.setMaskFilter(new BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL));
        }
        c.drawPath(shape, sp);
        c.restore();
    }

    private Path buildShapePath(RectF b, int shapeType) {
        Path p = new Path();
        float w = b.width(), h = b.height();
        float r;
        switch (shapeType) {
            case ThemeConfig.SHAPE_CIRCLE:
                r = Math.min(w, h) * 0.5f;
                p.addRoundRect(b, r, r, Path.Direction.CW);
                break;
            case ThemeConfig.SHAPE_ROUNDED:
                r = Math.min(w, h) * 0.22f;
                p.addRoundRect(b, r, r, Path.Direction.CW);
                break;
            case ThemeConfig.SHAPE_PEBBLE:
                float rx = w * 0.44f, ry = h * 0.36f;
                p.addRoundRect(b, rx, ry, Path.Direction.CW);
                break;
            default: // Squircle (iOS / Photo 7)
                r = Math.min(w, h) * 0.285f;
                p.addRoundRect(b, r, r, Path.Direction.CW);
                break;
        }
        return p;
    }

    /**
     * Exact handcrafted Photo 1 layered frosted glass icons!
     * Each icon pairs a vibrant offset rear shape with a translucent frosted white glass front layer.
     */
    private void drawLayeredCustomIcon(Canvas c, String cat, int size, ThemeConfig.ThemePreset theme, boolean sparkle) {
        float s = size;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint frost = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1.5f, s * 0.018f));
        rim.setColor(0xD8FFFFFF);

        // Helper shadow underneath center
        Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
        sh.setColor(0x28000000);
        sh.setMaskFilter(new BlurMaskFilter(Math.max(2f, s * 0.065f), BlurMaskFilter.Blur.NORMAL));
        c.drawOval(new RectF(s * 0.16f, s * 0.62f, s * 0.84f, s * 0.88f), sh);

        switch (cat) {
            case "files": {
                // Rear blue folder tab (exact Photo 1!)
                p.setShader(new LinearGradient(s * 0.15f, s * 0.18f, s * 0.85f, s * 0.65f,
                        0xFF38BDF8, 0xFF2563EB, Shader.TileMode.CLAMP));
                Path tab = new Path();
                tab.addRoundRect(new RectF(s * 0.16f, s * 0.22f, s * 0.84f, s * 0.72f), s * 0.08f, s * 0.08f, Path.Direction.CW);
                tab.addRoundRect(new RectF(s * 0.16f, s * 0.16f, s * 0.48f, s * 0.34f), s * 0.07f, s * 0.07f, Path.Direction.CW);
                c.drawPath(tab, p);
                // Front frosted translucent blue-white glass pocket
                RectF front = new RectF(s * 0.15f, s * 0.34f, s * 0.85f, s * 0.79f);
                frost.setShader(new LinearGradient(front.left, front.top, front.left, front.bottom,
                        0xB893D5FF, 0xE8EAF4FF, Shader.TileMode.CLAMP));
                c.drawRoundRect(front, s * 0.09f, s * 0.09f, frost);
                c.drawRoundRect(front, s * 0.09f, s * 0.09f, rim);
                break;
            }
            case "gallery": {
                // Photo 1 exact Gallery: orange-pink mountain + sun behind frosted white mountain!
                p.setShader(new LinearGradient(s * 0.42f, s * 0.32f, s * 0.88f, s * 0.78f,
                        0xFFFB923C, 0xFFF43F5E, Shader.TileMode.CLAMP));
                Path m2 = trianglePath(s * 0.34f, s * 0.78f, s * 0.64f, s * 0.31f, s * 0.90f, s * 0.78f, s * 0.06f);
                c.drawPath(m2, p);
                p.setShader(new LinearGradient(s * 0.50f, s * 0.16f, s * 0.68f, s * 0.34f,
                        0xFFFBBF24, 0xFFFB923C, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.56f, s * 0.25f, s * 0.085f, p);
                // Frosted white front peak with soft pink bleed
                Path m1 = trianglePath(s * 0.10f, s * 0.79f, s * 0.38f, s * 0.23f, s * 0.68f, s * 0.79f, s * 0.07f);
                frost.setShader(new LinearGradient(s * 0.12f, s * 0.24f, s * 0.64f, s * 0.79f,
                        0xF2FFFFFF, 0xD2FFE4E6, Shader.TileMode.CLAMP));
                c.drawPath(m1, frost);
                c.drawPath(m1, rim);
                break;
            }
            case "contacts": {
                // Photo 1 exact Contacts: bright blue back person + frosted white front person!
                p.setShader(new LinearGradient(s * 0.50f, s * 0.26f, s * 0.88f, s * 0.76f,
                        0xFF38BDF8, 0xFF1D4ED8, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.66f, s * 0.37f, s * 0.11f, p);
                c.drawRoundRect(new RectF(s * 0.48f, s * 0.50f, s * 0.88f, s * 0.77f), s * 0.16f, s * 0.16f, p);
                // Front frosted glass person
                frost.setShader(new LinearGradient(s * 0.12f, s * 0.18f, s * 0.62f, s * 0.79f,
                        0xF4FFFFFF, 0xC8DBEAFE, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.38f, s * 0.33f, s * 0.135f, frost);
                c.drawCircle(s * 0.38f, s * 0.33f, s * 0.135f, rim);
                RectF body = new RectF(s * 0.14f, s * 0.49f, s * 0.62f, s * 0.80f);
                c.drawRoundRect(body, s * 0.18f, s * 0.18f, frost);
                c.drawRoundRect(body, s * 0.18f, s * 0.18f, rim);
                break;
            }
            case "messages": {
                // Photo 1 exact Messages: vibrant magenta-pink circle behind frosted white envelope!
                p.setShader(new LinearGradient(s * 0.46f, s * 0.14f, s * 0.88f, s * 0.58f,
                        0xFFF472B6, 0xFFA855F7, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.67f, s * 0.36f, s * 0.21f, p);
                RectF env = new RectF(s * 0.13f, s * 0.33f, s * 0.79f, s * 0.77f);
                frost.setShader(new LinearGradient(env.left, env.top, env.right, env.bottom,
                        0xE6FFFFFF, 0xC8F3E8FF, Shader.TileMode.CLAMP));
                c.drawRoundRect(env, s * 0.08f, s * 0.08f, frost);
                c.drawRoundRect(env, s * 0.08f, s * 0.08f, rim);
                Path flap = new Path();
                flap.moveTo(env.left + s * 0.04f, env.top + s * 0.05f);
                flap.lineTo(env.centerX(), env.centerY() + s * 0.03f);
                flap.lineTo(env.right - s * 0.04f, env.top + s * 0.05f);
                Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
                fp.setStyle(Paint.Style.STROKE);
                fp.setStrokeWidth(Math.max(2f, s * 0.025f));
                fp.setStrokeCap(Paint.Cap.ROUND);
                fp.setStrokeJoin(Paint.Join.ROUND);
                fp.setColor(0xD8FFFFFF);
                c.drawPath(flap, fp);
                break;
            }
            case "location": {
                // Photo 1 exact Location: emerald green circle behind frosted glass map pin!
                p.setShader(new LinearGradient(s * 0.46f, s * 0.14f, s * 0.88f, s * 0.56f,
                        0xFF34D399, 0xFF059669, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.64f, s * 0.33f, s * 0.18f, p);
                Path pin = new Path();
                pin.addCircle(s * 0.46f, s * 0.41f, s * 0.23f, Path.Direction.CW);
                pin.moveTo(s * 0.26f, s * 0.52f);
                pin.lineTo(s * 0.46f, s * 0.82f);
                pin.lineTo(s * 0.66f, s * 0.52f);
                pin.close();
                frost.setShader(new LinearGradient(s * 0.24f, s * 0.18f, s * 0.68f, s * 0.82f,
                        0xEEFFFFFF, 0xCCD1FAE5, Shader.TileMode.CLAMP));
                c.drawPath(pin, frost);
                c.drawPath(pin, rim);
                Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG);
                hole.setColor(0xFFFFFFFF);
                c.drawCircle(s * 0.46f, s * 0.41f, s * 0.095f, hole);
                break;
            }
            case "docs": {
                // Photo 1 exact Document: warm orange-red rear page + frosted front glass sheet!
                p.setShader(new LinearGradient(s * 0.34f, s * 0.14f, s * 0.78f, s * 0.70f,
                        0xFFFB923C, 0xFFEF4444, Shader.TileMode.CLAMP));
                c.drawRoundRect(new RectF(s * 0.34f, s * 0.14f, s * 0.77f, s * 0.70f), s * 0.045f, s * 0.045f, p);
                RectF sheet = new RectF(s * 0.23f, s * 0.24f, s * 0.67f, s * 0.82f);
                frost.setShader(new LinearGradient(sheet.left, sheet.top, sheet.right, sheet.bottom,
                        0xE8FFFFFF, 0xD2FEE2E2, Shader.TileMode.CLAMP));
                c.drawRoundRect(sheet, s * 0.045f, s * 0.045f, frost);
                c.drawRoundRect(sheet, s * 0.045f, s * 0.045f, rim);
                Paint ln = new Paint(Paint.ANTI_ALIAS_FLAG);
                ln.setColor(0xE8FFFFFF);
                ln.setStrokeWidth(Math.max(2f, s * 0.030f));
                ln.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(s * 0.31f, s * 0.38f, s * 0.57f, s * 0.38f, ln);
                c.drawLine(s * 0.31f, s * 0.48f, s * 0.57f, s * 0.48f, ln);
                c.drawLine(s * 0.31f, s * 0.58f, s * 0.50f, s * 0.58f, ln);
                break;
            }
            case "phone": {
                p.setShader(new LinearGradient(s * 0.25f, s * 0.2f, s * 0.85f, s * 0.8f,
                        0xFF34D399, 0xFF059669, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.58f, s * 0.42f, s * 0.23f, p);
                RectF pill = new RectF(s * 0.20f, s * 0.22f, s * 0.78f, s * 0.78f);
                frost.setShader(new LinearGradient(pill.left, pill.top, pill.right, pill.bottom,
                        0xE8FFFFFF, 0xC8D1FAE5, Shader.TileMode.CLAMP));
                c.drawRoundRect(pill, s * 0.20f, s * 0.20f, frost);
                c.drawRoundRect(pill, s * 0.20f, s * 0.20f, rim);
                // Crisp phone receiver curve
                Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
                gp.setStyle(Paint.Style.STROKE);
                gp.setStrokeWidth(Math.max(3f, s * 0.075f));
                gp.setStrokeCap(Paint.Cap.ROUND);
                gp.setColor(0xFFFFFFFF);
                Path arc = new Path();
                arc.moveTo(s * 0.36f, s * 0.37f);
                arc.quadTo(s * 0.42f, s * 0.61f, s * 0.64f, s * 0.63f);
                c.drawPath(arc, gp);
                break;
            }
            case "camera": {
                p.setShader(new LinearGradient(s * 0.35f, s * 0.18f, s * 0.85f, s * 0.72f,
                        0xFF38BDF8, 0xFF6366F1, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.60f, s * 0.44f, s * 0.22f, p);
                RectF body = new RectF(s * 0.14f, s * 0.30f, s * 0.86f, s * 0.76f);
                frost.setShader(new LinearGradient(body.left, body.top, body.right, body.bottom,
                        0xEEFFFFFF, 0xCCE0F2FE, Shader.TileMode.CLAMP));
                c.drawRoundRect(body, s * 0.11f, s * 0.11f, frost);
                c.drawRoundRect(body, s * 0.11f, s * 0.11f, rim);
                Paint lens = new Paint(Paint.ANTI_ALIAS_FLAG);
                lens.setShader(new RadialGradient(s * 0.50f, s * 0.53f, s * 0.16f,
                        new int[]{0xFF38BDF8, 0xFF1E3A8A}, null, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.50f, s * 0.53f, s * 0.15f, lens);
                c.drawCircle(s * 0.50f, s * 0.53f, s * 0.15f, rim);
                c.drawCircle(s * 0.45f, s * 0.48f, s * 0.04f, new Paint(Paint.ANTI_ALIAS_FLAG) {{ setColor(0xE8FFFFFF); }});
                break;
            }
            case "settings": {
                p.setShader(new LinearGradient(s * 0.2f, s * 0.2f, s * 0.8f, s * 0.8f,
                        0xFF64748B, 0xFF0EA5E9, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.58f, s * 0.40f, s * 0.22f, p);
                frost.setShader(new LinearGradient(s * 0.18f, s * 0.20f, s * 0.80f, s * 0.80f,
                        0xF0FFFFFF, 0xD0E2E8F0, Shader.TileMode.CLAMP));
                // 8-tooth gear
                for (int i = 0; i < 8; i++) {
                    c.save();
                    c.rotate(i * 45f, s * 0.48f, s * 0.50f);
                    c.drawRoundRect(new RectF(s * 0.42f, s * 0.19f, s * 0.54f, s * 0.34f), s * 0.03f, s * 0.03f, frost);
                    c.restore();
                }
                c.drawCircle(s * 0.48f, s * 0.50f, s * 0.24f, frost);
                c.drawCircle(s * 0.48f, s * 0.50f, s * 0.24f, rim);
                Paint center = new Paint(Paint.ANTI_ALIAS_FLAG);
                center.setShader(new LinearGradient(s * 0.38f, s * 0.40f, s * 0.58f, s * 0.60f, 0xFF38BDF8, 0xFF6366F1, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.48f, s * 0.50f, s * 0.105f, center);
                break;
            }
            case "clock": {
                p.setShader(new LinearGradient(s * 0.40f, s * 0.16f, s * 0.86f, s * 0.62f,
                        0xFF38BDF8, 0xFF6366F1, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.60f, s * 0.36f, s * 0.21f, p);
                frost.setShader(new LinearGradient(s * 0.18f, s * 0.20f, s * 0.78f, s * 0.82f,
                        0xF0FFFFFF, 0xCCE0E7FF, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.47f, s * 0.52f, s * 0.29f, frost);
                c.drawCircle(s * 0.47f, s * 0.52f, s * 0.29f, rim);
                Paint hand = new Paint(Paint.ANTI_ALIAS_FLAG);
                hand.setColor(0xFF3B82F6);
                hand.setStrokeWidth(Math.max(2f, s * 0.036f));
                hand.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(s * 0.47f, s * 0.52f, s * 0.47f, s * 0.34f, hand);
                c.drawLine(s * 0.47f, s * 0.52f, s * 0.61f, s * 0.56f, hand);
                break;
            }
            case "music": {
                p.setShader(new LinearGradient(s * 0.42f, s * 0.16f, s * 0.88f, s * 0.72f,
                        0xFFEC4899, 0xFFA855F7, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.60f, s * 0.42f, s * 0.24f, p);
                RectF card = new RectF(s * 0.18f, s * 0.24f, s * 0.76f, s * 0.80f);
                frost.setShader(new LinearGradient(card.left, card.top, card.right, card.bottom,
                        0xEEFFFFFF, 0xCCFCE7F3, Shader.TileMode.CLAMP));
                c.drawRoundRect(card, s * 0.16f, s * 0.16f, frost);
                c.drawRoundRect(card, s * 0.16f, s * 0.16f, rim);
                Paint note = new Paint(Paint.ANTI_ALIAS_FLAG);
                note.setColor(0xFFEC4899);
                c.drawCircle(s * 0.39f, s * 0.61f, s * 0.075f, note);
                c.drawCircle(s * 0.58f, s * 0.57f, s * 0.075f, note);
                note.setStrokeWidth(Math.max(2f, s * 0.04f));
                c.drawLine(s * 0.45f, s * 0.61f, s * 0.45f, s * 0.37f, note);
                c.drawLine(s * 0.64f, s * 0.57f, s * 0.64f, s * 0.34f, note);
                c.drawLine(s * 0.45f, s * 0.37f, s * 0.64f, s * 0.34f, note);
                break;
            }
            case "browser": {
                p.setShader(new SweepGradient(s * 0.54f, s * 0.44f,
                        new int[]{0xFF38BDF8, 0xFF34D399, 0xFFFBBF24, 0xFFFB7185, 0xFF38BDF8}, null));
                c.drawCircle(s * 0.56f, s * 0.44f, s * 0.27f, p);
                frost.setShader(new LinearGradient(s * 0.16f, s * 0.22f, s * 0.78f, s * 0.80f,
                        0xECFFFFFF, 0xC8E0F2FE, Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.46f, s * 0.52f, s * 0.28f, frost);
                c.drawCircle(s * 0.46f, s * 0.52f, s * 0.28f, rim);
                Paint globe = new Paint(Paint.ANTI_ALIAS_FLAG);
                globe.setStyle(Paint.Style.STROKE);
                globe.setStrokeWidth(Math.max(1.5f, s * 0.025f));
                globe.setColor(0xFFFFFFFF);
                c.drawOval(new RectF(s * 0.34f, s * 0.24f, s * 0.58f, s * 0.80f), globe);
                c.drawLine(s * 0.18f, s * 0.52f, s * 0.74f, s * 0.52f, globe);
                break;
            }
            default: {
                // Stylish generic frosted glass card with accent orb behind
                p.setShader(new LinearGradient(s * 0.40f, s * 0.16f, s * 0.86f, s * 0.62f,
                        theme.defaultAccent, ThemeConfig.lighten(theme.defaultAccent, 0.32f), Shader.TileMode.CLAMP));
                c.drawCircle(s * 0.62f, s * 0.36f, s * 0.22f, p);
                RectF card = new RectF(s * 0.16f, s * 0.24f, s * 0.80f, s * 0.80f);
                frost.setShader(new LinearGradient(card.left, card.top, card.right, card.bottom,
                        0xEEFFFFFF, 0xCCF1F5F9, Shader.TileMode.CLAMP));
                c.drawRoundRect(card, s * 0.15f, s * 0.15f, frost);
                c.drawRoundRect(card, s * 0.15f, s * 0.15f, rim);
                break;
            }
        }
        if (sparkle) {
            drawSparkle(c, s * 0.22f, s * 0.24f, s * 0.048f, 0xF0FFFFFF);
        }
    }

    private Path trianglePath(float x1, float y1, float x2, float y2, float x3, float y3, float cornerR) {
        Path p = new Path();
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        p.lineTo(x3, y3);
        p.close();
        return p;
    }

    private String classifyApp(String pkg, String label) {
        String safePkg = pkg != null ? pkg : "";
        String safeLabel = label != null ? label : "";
        String s = (safePkg + " " + safeLabel).toLowerCase();
        if (s.contains("filemanager") || s.contains("documentsui") || s.contains("myfiles") || safeLabel.equalsIgnoreCase("files")) return "files";
        if (s.contains("gallery") || s.contains("photos") || s.contains("media.album")) return "gallery";
        if (s.contains("contacts") || s.contains("people")) return "contacts";
        if (s.contains("mms") || s.contains("messaging") || s.contains("messages") || s.contains("sms")) return "messages";
        if (s.contains("maps") || s.contains("location") || s.contains("navigation")) return "location";
        if (s.contains("notes") || s.contains("keep") || s.contains("docs") || s.contains("document")) return "docs";
        if (s.contains("dialer") || s.contains("telecom") || safeLabel.equalsIgnoreCase("phone")) return "phone";
        if (s.contains("camera")) return "camera";
        if (s.contains("settings")) return "settings";
        if (s.contains("deskclock") || s.contains("alarmclock") || safeLabel.equalsIgnoreCase("clock")) return "clock";
        if (s.contains("music") || s.contains("spotify") || s.contains("audio")) return "music";
        if (s.contains("chrome") || s.contains("browser") || s.contains("firefox")) return "browser";
        return "";
    }

    private Drawable loadRawAppIcon(AppItem item) {
        if (item == null || item.packageName.isEmpty()) return null;
        try {
            ComponentName cn = new ComponentName(item.packageName, item.className);
            return pm.getActivityIcon(cn);
        } catch (Throwable t) {
            try {
                return pm.getApplicationIcon(item.packageName);
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private Bitmap drawableToBitmap(Drawable d, int size) {
        try {
            Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            d.setBounds(0, 0, size, size);
            d.draw(c);
            return b;
        } catch (Throwable t) {
            return null;
        }
    }

    private int extractVibrantColor(Bitmap bmp, int fallback) {
        try {
            Bitmap s = Bitmap.createScaledBitmap(bmp, 12, 12, false);
            double rSum = 0, gSum = 0, bSum = 0, wSum = 0;
            for (int y = 0; y < 12; y++) {
                for (int x = 0; x < 12; x++) {
                    int c = s.getPixel(x, y);
                    if (Color.alpha(c) < 128) continue;
                    int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
                    int max = Math.max(r, Math.max(g, b));
                    int min = Math.min(r, Math.min(g, b));
                    double sat = max == 0 ? 0 : (double) (max - min) / max;
                    double w = sat * sat + 0.04;
                    rSum += r * w;
                    gSum += g * w;
                    bSum += b * w;
                    wSum += w;
                }
            }
            if (s != bmp) s.recycle();
            if (wSum > 0.2) {
                return Color.rgb(
                        (int) Math.min(255, rSum / wSum),
                        (int) Math.min(255, gSum / wSum),
                        (int) Math.min(255, bSum / wSum));
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    public static List<ResolveInfo> queryLauncherApps(Context ctx) {
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        return ctx.getPackageManager().queryIntentActivities(main, 0);
    }
}
