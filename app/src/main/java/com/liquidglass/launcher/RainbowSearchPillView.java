package com.liquidglass.launcher;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.TypedValue;
import android.view.View;

/**
 * Exact Photo 10 iconic Rainbow Prismatic Liquid Glass Search Pill!
 * Features soft colored glow shadow underneath, crystal frosted body,
 * iridescent rainbow inner rim refraction (or clear crystal mode), and crisp magnifying glass icon.
 */
public class RainbowSearchPillView extends View {
    private boolean rainbow = true;
    private boolean lightBg = true;
    private int accent = 0xFF38BDF8;
    private float tiltShift = 0f;

    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outerRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pill = new RectF();
    private final RectF inner = new RectF();

    public RainbowSearchPillView(Context context) {
        super(context);
        rimPaint.setStyle(Paint.Style.STROKE);
        outerRimPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        setLayerType(LAYER_TYPE_SOFTWARE, null); // enables crisp rainbow BlurMaskFilter shadow
    }

    public void configure(boolean rainbow, boolean lightBg, int accent) {
        this.rainbow = rainbow;
        this.lightBg = lightBg;
        this.accent = accent;
        invalidate();
    }

    public void setTiltShift(float shift) {
        this.tiltShift = shift;
        invalidate();
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        float padX = dp(10);
        float padY = dp(8);
        pill.set(padX, padY, w - padX, h - padY);
        float r = pill.height() * 0.5f;

        // Soft diffused prismatic shadow glow beneath the pill (Photo 10!)
        if (rainbow) {
            int[] glowColors = new int[]{
                0x66FF8A80, 0x66FFD180, 0x66C6FF80, 0x6664FFDA,
                0x6640C4FF, 0x667C4DFF, 0x66EA80FC, 0x66FF8A80
            };
            glowPaint.setStrokeWidth(dp(6));
            glowPaint.setShader(new SweepGradient(pill.centerX() + tiltShift * dp(12), pill.centerY(), glowColors, null));
            glowPaint.setMaskFilter(new BlurMaskFilter(dp(7), BlurMaskFilter.Blur.NORMAL));
            c.save();
            c.translate(0, dp(3.5f));
            c.drawRoundRect(pill, r, r, glowPaint);
            c.restore();
            glowPaint.setMaskFilter(null);
        }

        // Translucent crystal interior
        fillPaint.setShader(new LinearGradient(pill.left, pill.top, pill.left, pill.bottom,
                new int[]{lightBg ? 0x68FFFFFF : 0x42FFFFFF, lightBg ? 0x36FFFFFF : 0x1E1E293B},
                null, Shader.TileMode.CLAMP));
        c.drawRoundRect(pill, r, r, fillPaint);

        // Top curved specular sheen
        shinePaint.setShader(new LinearGradient(pill.left, pill.top, pill.left, pill.centerY(),
                new int[]{0x77FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(pill, r, r, shinePaint);

        // Inner prismatic rainbow refraction rim (Photo 10!)
        inner.set(pill);
        inner.inset(dp(2), dp(2));
        rimPaint.setStrokeWidth(dp(rainbow ? 2.6f : 1.4f));
        if (rainbow) {
            int[] colors = new int[]{
                0xF2FF6B8A, 0xF2FFB86C, 0xF2F7FF7A, 0xF25EFCE8,
                0xF260A5FA, 0xF2C084FC, 0xF2FF6B8A
            };
            rimPaint.setShader(new SweepGradient(pill.centerX() + tiltShift * dp(18), pill.centerY(), colors, null));
        } else {
            rimPaint.setShader(new LinearGradient(pill.left, pill.top, pill.right, pill.bottom,
                    new int[]{0xCCFFFFFF, 0x30FFFFFF, ThemeConfig.withAlpha(accent, 175), 0xB8FFFFFF},
                    new float[]{0f, 0.4f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        }
        c.drawRoundRect(inner, inner.height() * 0.5f, inner.height() * 0.5f, rimPaint);

        // Hairline outer crystal highlight edge
        outerRimPaint.setStrokeWidth(dp(1.1f));
        outerRimPaint.setColor(0xD8FFFFFF);
        c.drawRoundRect(pill, r, r, outerRimPaint);

        // Minimal crisp white magnifying glass centered (exact Photo 10!)
        float cx = pill.centerX();
        float cy = pill.centerY();
        float gr = dp(6.2f);
        iconPaint.setStrokeWidth(dp(2.0f));
        iconPaint.setColor(lightBg ? 0xE6334155 : 0xF2FFFFFF);
        c.drawCircle(cx - dp(1.5f), cy - dp(1.5f), gr, iconPaint);
        c.drawLine(cx + dp(3.0f), cy + dp(3.0f), cx + dp(7.6f), cy + dp(7.6f), iconPaint);
    }
}
