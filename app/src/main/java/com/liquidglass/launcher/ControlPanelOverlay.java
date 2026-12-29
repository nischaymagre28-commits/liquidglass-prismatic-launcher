package com.liquidglass.launcher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Photo 5 inspired frosted Liquid Glass quick Control Panel overlay.
 * Gives one-tap access to Liquid Glass Transparent Mode, 3D Depth, Sound FX,
 * Adaptive Mode, Wallpaper Picker, Settings, and live RAM / Battery telemetry.
 */
public class ControlPanelOverlay extends FrameLayout {
    public interface Callbacks {
        void onToggleLiquidGlass();
        void onToggleDepth();
        void onToggleAdaptive();
        void onCycleSound();
        void onOpenWallpaper();
        void onOpenSettings();
        void onDismiss();
    }

    private final Prefs prefs;
    private final Callbacks cb;
    private final LinearLayout card;
    private final TextView pillGlass, pillDepth, pillAdaptive, pillSound;
    private final TextView infoLine;
    private final TextView titleView, subView;

    public ControlPanelOverlay(Context ctx, Prefs prefs, Callbacks cb) {
        super(ctx);
        this.prefs = prefs;
        this.cb = cb;

        setBackgroundColor(0x55000000);
        setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { cb.onDismiss(); }
        });

        card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(20));
        card.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { /* swallow */ }
        });

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        clp.setMargins(dp(22), 0, dp(22), 0);
        addView(card, clp);

        titleView = new TextView(ctx);
        titleView.setText("Liquid Glass Controls");
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        card.addView(titleView);

        subView = new TextView(ctx);
        subView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        subView.setPadding(0, dp(2), 0, dp(14));
        card.addView(subView);

        // 2x2 quick toggle glass pills
        LinearLayout row1 = makeRow(ctx);
        pillGlass = makeToggleTile(ctx, new OnClickListener() {
            @Override public void onClick(View v) { cb.onToggleLiquidGlass(); }
        });
        pillDepth = makeToggleTile(ctx, new OnClickListener() {
            @Override public void onClick(View v) { cb.onToggleDepth(); }
        });
        row1.addView(pillGlass, weighted());
        row1.addView(spacer(ctx, 10));
        row1.addView(pillDepth, weighted());
        card.addView(row1);

        card.addView(vSpacer(ctx, 10));

        LinearLayout row2 = makeRow(ctx);
        pillAdaptive = makeToggleTile(ctx, new OnClickListener() {
            @Override public void onClick(View v) { cb.onToggleAdaptive(); }
        });
        pillSound = makeToggleTile(ctx, new OnClickListener() {
            @Override public void onClick(View v) { cb.onCycleSound(); }
        });
        row2.addView(pillAdaptive, weighted());
        row2.addView(spacer(ctx, 10));
        row2.addView(pillSound, weighted());
        card.addView(row2);

        card.addView(vSpacer(ctx, 14));

        // Action row (Wallpaper + Settings)
        LinearLayout row3 = makeRow(ctx);
        TextView btnWp = makeActionBtn(ctx, "Wallpapers", new OnClickListener() {
            @Override public void onClick(View v) { cb.onDismiss(); cb.onOpenWallpaper(); }
        });
        TextView btnSet = makeActionBtn(ctx, "All Settings", new OnClickListener() {
            @Override public void onClick(View v) { cb.onDismiss(); cb.onOpenSettings(); }
        });
        row3.addView(btnWp, weighted());
        row3.addView(spacer(ctx, 10));
        row3.addView(btnSet, weighted());
        card.addView(row3);

        card.addView(vSpacer(ctx, 12));

        infoLine = new TextView(ctx);
        infoLine.setGravity(Gravity.CENTER);
        infoLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        card.addView(infoLine);
    }

    public void refresh(ThemeConfig.ThemePreset theme, AdaptiveEngine adaptive) {
        int textColor = Color.WHITE;
        int subColor = 0xCCFFFFFF;
        boolean darkBg = !adaptive.isLightWallpaper || theme.preferDarkGlass;
        int fill = darkBg ? 0x99111827 : 0x7A2B3648;
        card.setBackground(new GlassDrawable(dp(30), fill, 0xF0FFFFFF, prefs.getAccentColor(),
                dp(1.6f), theme.rainbowEdge || prefs.isRainbowSearchPill(), prefs.isLiquidGlassMode()));

        titleView.setTextColor(textColor);
        subView.setTextColor(subColor);
        int tier = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getEffectiveRamTier(prefs) : 1;
        String tierName = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getTierName(tier) : "Balanced";
        subView.setText("Theme: " + theme.name + "  •  " + tierName);

        styleTile(pillGlass, "Liquid Glass\n" + (prefs.isLiquidGlassMode() ? "ON" : "OFF"),
                prefs.isLiquidGlassMode());
        styleTile(pillDepth, "3D Depth\n" + (prefs.isDepthEffect() ? "ON" : "OFF"),
                prefs.isDepthEffect());
        styleTile(pillAdaptive, "Adaptive\n" + (prefs.isAdaptiveMode() ? "ON" : "OFF"),
                prefs.isAdaptiveMode());
        styleTile(pillSound, "Sound FX\n" + ThemeConfig.SOUND_PACK_NAMES[Math.min(3, prefs.getSoundPack())],
                prefs.getSoundPack() != ThemeConfig.SOUND_OFF);

        infoLine.setTextColor(0xBBFFFFFF);
        infoLine.setText(getTelemetryText());
    }

    private String getTelemetryText() {
        int bat = -1;
        long freeMb = 0, totalMb = 0;
        try {
            Intent i = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i != null) bat = (i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100) / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
            ActivityManager am = (ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                freeMb = mi.availMem / (1024 * 1024);
                totalMb = mi.totalMem / (1024 * 1024);
            }
        } catch (Throwable ignored) {}
        return String.format("Battery %d%%   •   RAM %.1f / %.1f GB Free   •   No App Drawer",
                Math.max(0, bat), freeMb / 1024f, totalMb / 1024f);
    }

    private void styleTile(TextView tv, String text, boolean active) {
        tv.setText(text);
        int fill = active ? ThemeConfig.withAlpha(prefs.getAccentColor(), 138) : 0x2EFFFFFF;
        tv.setBackground(new GlassDrawable(dp(20), fill, 0xEEFFFFFF, prefs.getAccentColor(),
                dp(1.2f), false, active));
        tv.setTextColor(Color.WHITE);
    }

    private TextView makeToggleTile(Context ctx, OnClickListener l) {
        TextView tv = new TextView(ctx);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setPadding(dp(12), dp(14), dp(12), dp(14));
        tv.setOnClickListener(l);
        return tv;
    }

    private TextView makeActionBtn(Context ctx, String label, OnClickListener l) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setPadding(dp(12), dp(13), dp(12), dp(13));
        tv.setBackground(new GlassDrawable(dp(24), 0x38FFFFFF, 0xF0FFFFFF, prefs.getAccentColor(),
                dp(1.2f), false, true));
        tv.setOnClickListener(l);
        return tv;
    }

    private LinearLayout makeRow(Context ctx) {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.HORIZONTAL);
        return ll;
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
    }

    private View spacer(Context ctx, int w) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(w), 1));
        return v;
    }

    private View vSpacer(Context ctx, int h) {
        View v = new View(ctx);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(h)));
        return v;
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }
}
