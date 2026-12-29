package com.liquidglass.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.util.TypedValue;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Transparent Liquid Glass Clock Widget with 3 distinct optical styles:
 * - Frosted Digital: large translucent glass time + date & battery pill
 * - 3D Depth Split: stacked parallax hours/minutes with depth shadow
 * - Crystal Analog: transparent circular glass dial with luminous hands
 */
public class ClockWidgetView extends View {
    private Prefs prefs;
    private ThemeConfig.ThemePreset theme = ThemeConfig.THEMES[1];
    private AdaptiveEngine adaptive = new AdaptiveEngine();
    private float tiltX = 0f, tiltY = 0f;

    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint panelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pillRect = new RectF();

    public ClockWidgetView(Context context) {
        super(context);
        rimPaint.setStyle(Paint.Style.STROKE);
        handPaint.setStrokeCap(Paint.Cap.ROUND);
        textPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        subPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    public void configure(Prefs prefs, ThemeConfig.ThemePreset theme, AdaptiveEngine adaptive) {
        this.prefs = prefs;
        this.theme = theme;
        this.adaptive = adaptive;
        invalidate();
    }

    public void setTilt(float tx, float ty) {
        this.tiltX = tx;
        this.tiltY = ty;
        invalidate();
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private int getBatteryPct() {
        try {
            Intent i = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i != null) {
                int lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (lvl >= 0 && scale > 0) return (lvl * 100) / scale;
            }
        } catch (Throwable ignored) {
        }
        return 85;
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (prefs == null) return;
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        int style = prefs.getClockStyle();
        boolean lightText = !adaptive.isLightWallpaper || theme.preferDarkGlass;
        if (prefs.getTextColorMode() == 1) lightText = true;
        else if (prefs.getTextColorMode() == 2) lightText = false;

        int alpha = (int) (Math.max(25, Math.min(100, prefs.getClockOpacityPct())) * 2.55f);
        int baseText = lightText ? Color.WHITE : 0xFF0F172A;
        int mainColor = ThemeConfig.withAlpha(baseText, alpha);
        int subColor = ThemeConfig.withAlpha(baseText, (int) (alpha * 0.80f));

        Date now = new Date();
        String timeFmt = prefs.isClock24h() ? "HH:mm" : "h:mm";
        String timeStr = new SimpleDateFormat(timeFmt, Locale.getDefault()).format(now);
        String dateStr = new SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now);
        int bat = getBatteryPct();

        float depthPx = prefs.isDepthEffect() ? (prefs.getDepthStrength() / 100f) * dp(10) : 0f;
        float ox = tiltX * depthPx;
        float oy = tiltY * depthPx;

        // Optional subtle translucent glass backing card when in Liquid Glass mode
        if (prefs.isLiquidGlassMode() && style != ThemeConfig.CLOCK_CRYSTAL_RING) {
            RectF card = new RectF(dp(20), dp(4), w - dp(20), h - dp(4));
            panelPaint.setShader(new LinearGradient(card.left, card.top, card.right, card.bottom,
                    new int[]{lightText ? 0x2AFFFFFF : 0x42FFFFFF, 0x0CFFFFFF,
                            ThemeConfig.withAlpha(prefs.getAccentColor(), 26)},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawRoundRect(card, dp(28), dp(28), panelPaint);
            rimPaint.setStrokeWidth(dp(1.2f));
            rimPaint.setColor(lightText ? 0x58FFFFFF : 0x92FFFFFF);
            c.drawRoundRect(card, dp(28), dp(28), rimPaint);
        }

        if (style == ThemeConfig.CLOCK_CRYSTAL_RING) {
            drawAnalogClock(c, w * 0.5f + ox * 0.5f, h * 0.44f + oy * 0.5f,
                    Math.min(w, h) * 0.36f, lightText, alpha, dateStr, bat, mainColor, subColor);
            return;
        }

        if (style == ThemeConfig.CLOCK_DEPTH_SPLIT) {
            String hh = new SimpleDateFormat(prefs.isClock24h() ? "HH" : "hh", Locale.getDefault()).format(now);
            String mm = new SimpleDateFormat("mm", Locale.getDefault()).format(now);
            textPaint.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
            textPaint.setTextSize(Math.min(h * 0.46f, dp(66)));
            textPaint.setTextAlign(Paint.Align.CENTER);

            // Rear depth ghost shadow
            textPaint.setColor(ThemeConfig.withAlpha(prefs.getAccentColor(), 55));
            c.drawText(hh + ":" + mm, w * 0.5f - ox * 0.8f, h * 0.58f - oy * 0.8f, textPaint);

            // Crisp translucent glass foreground digits
            textPaint.setShader(new LinearGradient(0, dp(8), 0, h * 0.72f,
                    new int[]{mainColor, ThemeConfig.withAlpha(mainColor, (int) (alpha * 0.48f))},
                    null, Shader.TileMode.CLAMP));
            c.drawText(hh + ":" + mm, w * 0.5f + ox * 0.6f, h * 0.56f + oy * 0.6f, textPaint);
            textPaint.setShader(null);

            // Subtle outline glass rim around text
            textPaint.setStyle(Paint.Style.STROKE);
            textPaint.setStrokeWidth(dp(1.1f));
            textPaint.setColor(lightText ? 0x99FFFFFF : 0x77FFFFFF);
            c.drawText(hh + ":" + mm, w * 0.5f + ox * 0.6f, h * 0.56f + oy * 0.6f, textPaint);
            textPaint.setStyle(Paint.Style.FILL);
        } else {
            // Frosted Glass Digital
            textPaint.setTypeface(Typeface.create("sans-serif-thin", Typeface.BOLD));
            textPaint.setTextSize(Math.min(h * 0.54f, dp(72)));
            textPaint.setTextAlign(Paint.Align.CENTER);
            // Soft shadow
            textPaint.setColor(lightText ? 0x38000000 : 0x33FFFFFF);
            c.drawText(timeStr, w * 0.5f + ox * 0.4f, h * 0.58f + oy * 0.4f + dp(2), textPaint);
            // Translucent glass gradient fill
            textPaint.setShader(new LinearGradient(0, dp(10), 0, h * 0.70f,
                    new int[]{mainColor, ThemeConfig.withAlpha(baseText, (int) (alpha * 0.62f))},
                    null, Shader.TileMode.CLAMP));
            c.drawText(timeStr, w * 0.5f + ox * 0.55f, h * 0.58f + oy * 0.55f, textPaint);
            textPaint.setShader(null);
        }

        if (prefs.isClockShowDate()) {
            String meta = dateStr + "  •  " + bat + "%";
            subPaint.setTextSize(dp(13));
            subPaint.setTextAlign(Paint.Align.CENTER);
            float tw = subPaint.measureText(meta);
            float pw = tw + dp(26);
            float ph = dp(24);
            float px = (w - pw) * 0.5f + ox * 0.8f;
            float py = h * 0.68f + oy * 0.8f;
            pillRect.set(px, py, px + pw, py + ph);
            panelPaint.setShader(null);
            panelPaint.setColor(lightText ? 0x26FFFFFF : 0x38FFFFFF);
            c.drawRoundRect(pillRect, ph * 0.5f, ph * 0.5f, panelPaint);
            rimPaint.setStrokeWidth(dp(1));
            rimPaint.setColor(lightText ? 0x62FFFFFF : 0x88FFFFFF);
            c.drawRoundRect(pillRect, ph * 0.5f, ph * 0.5f, rimPaint);
            subPaint.setColor(subColor);
            c.drawText(meta, pillRect.centerX(), pillRect.centerY() + dp(4.5f), subPaint);
        }
    }

    private void drawAnalogClock(Canvas c, float cx, float cy, float r, boolean lightText,
                                 int alpha, String dateStr, int bat, int mainColor, int subColor) {
        panelPaint.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
                new int[]{lightText ? 0x3EFFFFFF : 0x58FFFFFF, 0x10FFFFFF},
                null, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, panelPaint);
        rimPaint.setStrokeWidth(dp(1.8f));
        rimPaint.setColor(lightText ? 0xAAFFFFFF : 0xCCFFFFFF);
        c.drawCircle(cx, cy, r, rimPaint);

        // Hour ticks
        handPaint.setColor(ThemeConfig.withAlpha(mainColor, 160));
        handPaint.setStrokeWidth(dp(1.5f));
        for (int i = 0; i < 12; i++) {
            double ang = Math.toRadians(i * 30 - 90);
            float r1 = r * (i % 3 == 0 ? 0.78f : 0.86f);
            float r2 = r * 0.92f;
            c.drawLine(cx + (float) Math.cos(ang) * r1, cy + (float) Math.sin(ang) * r1,
                    cx + (float) Math.cos(ang) * r2, cy + (float) Math.sin(ang) * r2, handPaint);
        }

        Calendar cal = Calendar.getInstance();
        float hr = cal.get(Calendar.HOUR) + cal.get(Calendar.MINUTE) / 60f;
        float mn = cal.get(Calendar.MINUTE);
        double ha = Math.toRadians(hr * 30 - 90);
        double ma = Math.toRadians(mn * 6 - 90);

        handPaint.setColor(mainColor);
        handPaint.setStrokeWidth(dp(3.4f));
        c.drawLine(cx, cy, cx + (float) Math.cos(ha) * r * 0.48f, cy + (float) Math.sin(ha) * r * 0.48f, handPaint);
        handPaint.setStrokeWidth(dp(2.4f));
        c.drawLine(cx, cy, cx + (float) Math.cos(ma) * r * 0.68f, cy + (float) Math.sin(ma) * r * 0.68f, handPaint);
        handPaint.setColor(prefs.getAccentColor());
        c.drawCircle(cx, cy, dp(3.5f), handPaint);

        if (prefs.isClockShowDate()) {
            subPaint.setTextSize(dp(12));
            subPaint.setTextAlign(Paint.Align.CENTER);
            subPaint.setColor(subColor);
            c.drawText(dateStr + "  •  " + bat + "%", cx, cy + r + dp(16), subPaint);
        }
    }
}
