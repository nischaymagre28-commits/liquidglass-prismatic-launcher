package com.liquidglass.launcher;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.drawable.Drawable;

/**
 * Reusable Liquid Glass optical surface drawable:
 * - Translucent frosted/crystal interior
 * - Double optical refraction bevel rim (Photos 2, 5, 7)
 * - Soft upper specular dome highlight
 * - Optional prismatic rainbow edge dispersion (Photos 9 & 10)
 */
public class GlassDrawable extends Drawable {
    private float cornerRadius;
    private int fillColor;
    private int rimColor;
    private int accentColor;
    private float strokeWidth;
    private boolean rainbowEdge;
    private boolean ultraCrystal;
    private float specularShift = 0f;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF innerRect = new RectF();

    public GlassDrawable(float cornerRadius, int fillColor, int rimColor, int accentColor,
                         float strokeWidth, boolean rainbowEdge, boolean ultraCrystal) {
        this.cornerRadius = cornerRadius;
        this.fillColor = fillColor;
        this.rimColor = rimColor;
        this.accentColor = accentColor;
        this.strokeWidth = strokeWidth;
        this.rainbowEdge = rainbowEdge;
        this.ultraCrystal = ultraCrystal;

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(strokeWidth);
        innerRimPaint.setStyle(Paint.Style.STROKE);
        innerRimPaint.setStrokeWidth(Math.max(1f, strokeWidth * 0.72f));
        glowPaint.setStyle(Paint.Style.STROKE);
    }

    private boolean shaderDirty = true;

    public void updateStyle(int fillColor, int rimColor, int accentColor, boolean rainbowEdge, boolean ultraCrystal) {
        this.fillColor = fillColor;
        this.rimColor = rimColor;
        this.accentColor = accentColor;
        this.rainbowEdge = rainbowEdge;
        this.ultraCrystal = ultraCrystal;
        this.shaderDirty = true;
        invalidateSelf();
    }

    public void setSpecularShift(float shift) {
        float clamped = Math.max(-1f, Math.min(1f, shift));
        if (Math.abs(clamped - this.specularShift) > 0.01f) {
            this.specularShift = clamped;
            this.shaderDirty = true;
            invalidateSelf();
        }
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        shaderDirty = true;
    }

    private void updateShaders(Rect b) {
        if (b.width() <= 0 || b.height() <= 0) return;
        float pad = strokeWidth * 0.6f;
        rect.set(b.left + pad, b.top + pad, b.right - pad, b.bottom - pad);
        float inset = strokeWidth * 1.45f;
        innerRect.set(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset);

        float cx = b.exactCenterX();
        float cy = b.exactCenterY();
        float sx = specularShift * b.width() * 0.14f;

        if (rainbowEdge) {
            int[] rainbow = new int[]{
                0xE8FF8AB8, 0xE8FFD18A, 0xE8D9FF9E, 0xE87CEBFF,
                0xE89BB4FF, 0xE8E3A3FF, 0xE8FF8AB8
            };
            rimPaint.setShader(new SweepGradient(cx, cy, rainbow, null));
            glowPaint.setShader(new SweepGradient(cx, cy, new int[]{
                0x48FF8AB8, 0x48FFD18A, 0x48B5FF9E, 0x4860EFFF,
                0x48818CF8, 0x48D8B4FE, 0x48FF8AB8
            }, null));
        } else {
            int bright = ThemeConfig.withAlpha(rimColor, ultraCrystal ? 245 : 210);
            int soft = ThemeConfig.withAlpha(rimColor, ultraCrystal ? 95 : 58);
            int edgeTint = ThemeConfig.withAlpha(ThemeConfig.blend(rimColor, accentColor, 0.35f), ultraCrystal ? 185 : 130);
            rimPaint.setShader(new LinearGradient(
                    b.left + sx, b.top, b.right + sx, b.bottom,
                    new int[]{bright, soft, edgeTint, bright},
                    new float[]{0f, 0.42f, 0.72f, 1f},
                    Shader.TileMode.CLAMP));
        }

        // Curved glossy specular wash inside top half
        int shineTop = ultraCrystal ? 0x62FFFFFF : 0x3EFFFFFF;
        int shineMid = ultraCrystal ? 0x16FFFFFF : 0x0CFFFFFF;
        shinePaint.setShader(new LinearGradient(
                b.left + sx, b.top, b.left + sx * 0.4f, b.bottom * 0.75f,
                new int[]{shineTop, shineMid, 0x00FFFFFF},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP));

        innerRimPaint.setShader(new LinearGradient(
                b.left, b.bottom, b.right, b.top,
                new int[]{0x58FFFFFF, 0x12FFFFFF, 0x42FFFFFF},
                new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP));
        shaderDirty = false;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) return;
        if (shaderDirty) {
            updateShaders(b);
        }
        float r = Math.min(cornerRadius, Math.min(rect.width(), rect.height()) * 0.5f);

        if (rainbowEdge) {
            glowPaint.setStrokeWidth(strokeWidth * 3.8f);
            canvas.drawRoundRect(rect, r, r, glowPaint);
        }

        // Base frosted translucent fill
        fillPaint.setColor(fillColor);
        canvas.drawRoundRect(rect, r, r, fillPaint);

        // Specular dome wash
        canvas.drawRoundRect(rect, r, r, shinePaint);

        // Inner bevel refraction rim
        float ir = Math.max(0f, r - strokeWidth * 1.4f);
        canvas.drawRoundRect(innerRect, ir, ir, innerRimPaint);

        // Crisp outer specular/prismatic rim
        canvas.drawRoundRect(rect, r, r, rimPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        fillPaint.setAlpha(alpha);
        rimPaint.setAlpha(alpha);
        shinePaint.setAlpha(alpha);
        innerRimPaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        fillPaint.setColorFilter(colorFilter);
        rimPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
