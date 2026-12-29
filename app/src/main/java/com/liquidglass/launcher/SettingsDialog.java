package com.liquidglass.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Complete Liquid Glass Settings Studio dialog:
 * Master Transparent Mode toggle, 8 Themes, 10 Accent Colors, 4 Icon Styles,
 * 4 Icon Shapes, 3D Depth, Wallpaper Depth, Dynamic Effects, Adaptive Engine,
 * Transparent Clock, Custom/Built-in Wallpapers, Grid & Transitions, Sound FX,
 * RAM Performance Profile (2GB/4GB/6GB/8GB+), and Default Launcher tools.
 */
public class SettingsDialog {
    public interface Listener {
        void onSettingsChanged(boolean reloadWallpaper, boolean rebuildIcons, boolean relayoutGrid);
        void onPickCustomWallpaper();
        void onUnhideAll();
        void onResetLayout();
    }

    public static void show(final Context ctx, final Prefs prefs, final SoundManager sound,
                            final Listener listener, final boolean jumpToWallpaper) {
        final AlertDialog dialog = new AlertDialog.Builder(ctx).create();
        final LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(ctx, 18), dp(ctx, 16), dp(ctx, 18), dp(ctx, 16));
        root.setBackground(new GlassDrawable(dp(ctx, 28), 0xE611192A, 0xECFFFFFF,
                prefs.getAccentColor(), dp(ctx, 1.5f), prefs.isRainbowSearchPill(), true));

        // Header
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(ctx);
        title.setText("LiquidGlass Studio");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView doneBtn = new TextView(ctx);
        doneBtn.setText("Done");
        doneBtn.setTextColor(Color.WHITE);
        doneBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        doneBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        doneBtn.setPadding(dp(ctx, 14), dp(ctx, 7), dp(ctx, 14), dp(ctx, 7));
        doneBtn.setBackground(new GlassDrawable(dp(ctx, 18),
                ThemeConfig.withAlpha(prefs.getAccentColor(), 170), 0xEEFFFFFF,
                prefs.getAccentColor(), dp(ctx, 1f), false, true));
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sound.playTap();
                dialog.dismiss();
            }
        });
        header.addView(doneBtn);
        root.addView(header);

        final ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(ctx);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, dp(ctx, 10), 0, dp(ctx, 12));
        scroll.addView(body);

        int maxH = Math.min(dp(ctx, 500), (int) (ctx.getResources().getDisplayMetrics().heightPixels * 0.68f));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, maxH);
        slp.topMargin = dp(ctx, 8);
        root.addView(scroll, slp);

        // === MASTER MODE ===
        addSection(ctx, body, "LIQUID GLASS MODE");
        addSwitch(ctx, body, "Liquid Glass Transparent Mode",
                "Crystal-clear refractive icons, dock, clock & panels",
                prefs.isLiquidGlassMode(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setLiquidGlassMode(v);
                        sound.playClearMode();
                        listener.onSettingsChanged(false, true, false);
                    }
                });

        addSlider(ctx, body, "Glass Transparency", 10, 90, prefs.getGlassOpacityPct(), "%",
                new IntCb() {
                    @Override public void onChange(int v) {
                        prefs.setGlassOpacityPct(v);
                        listener.onSettingsChanged(false, true, false);
                    }
                });

        addSlider(ctx, body, "Blur Intensity", 0, 100, prefs.getBlurIntensity(), "%",
                new IntCb() {
                    @Override public void onChange(int v) {
                        prefs.setBlurIntensity(v);
                        listener.onSettingsChanged(true, false, false);
                    }
                });

        // === THEMES & COLORS ===
        addSection(ctx, body, "THEMES & COLORS");
        String[] themeIds = new String[ThemeConfig.THEMES.length];
        String[] themeNames = new String[ThemeConfig.THEMES.length];
        int curTheme = 0;
        for (int i = 0; i < ThemeConfig.THEMES.length; i++) {
            themeIds[i] = ThemeConfig.THEMES[i].id;
            themeNames[i] = ThemeConfig.THEMES[i].name;
            if (themeIds[i].equals(prefs.getThemeId())) curTheme = i;
        }
        addChipRow(ctx, body, themeNames, curTheme, prefs, sound, new IntCb() {
            @Override public void onChange(int idx) {
                prefs.setThemeId(ThemeConfig.THEMES[idx].id);
                prefs.setAccentColor(ThemeConfig.THEMES[idx].defaultAccent);
                listener.onSettingsChanged(false, true, false);
            }
        });

        addSubLabel(ctx, body, "Accent Color");
        addColorRow(ctx, body, prefs, sound, new IntCb() {
            @Override public void onChange(int color) {
                prefs.setAccentColor(color);
                listener.onSettingsChanged(false, true, false);
            }
        });

        addSubLabel(ctx, body, "Text Color Mode");
        addChipRow(ctx, body, new String[]{"Auto Adaptive", "Crisp White", "Charcoal Dark"},
                prefs.getTextColorMode(), prefs, sound, new IntCb() {
                    @Override public void onChange(int idx) {
                        prefs.setTextColorMode(idx);
                        listener.onSettingsChanged(false, false, false);
                    }
                });

        // === ICONS ===
        addSection(ctx, body, "ICON STYLE & SHAPE");
        addChipRow(ctx, body, ThemeConfig.ICON_STYLE_NAMES, prefs.getIconStyle(), prefs, sound, new IntCb() {
            @Override public void onChange(int idx) {
                prefs.setIconStyle(idx);
                listener.onSettingsChanged(false, true, false);
            }
        });

        addSubLabel(ctx, body, "Icon Shape");
        addChipRow(ctx, body, ThemeConfig.SHAPE_NAMES, prefs.getIconShape(), prefs, sound, new IntCb() {
            @Override public void onChange(int idx) {
                prefs.setIconShape(idx);
                listener.onSettingsChanged(false, true, false);
            }
        });

        addSlider(ctx, body, "Icon Size", 80, 122, prefs.getIconSizePct(), "%",
                new IntCb() {
                    @Override public void onChange(int v) {
                        prefs.setIconSizePct(v);
                        listener.onSettingsChanged(false, false, true);
                    }
                });

        addSwitch(ctx, body, "Glass Specular Sparkles", "Signature optical corner glints on icons",
                prefs.isShowSparkles(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setShowSparkles(v);
                        listener.onSettingsChanged(false, true, false);
                    }
                });

        addSwitch(ctx, body, "Show App Labels", "Display clean labels beneath home icons",
                prefs.isShowLabels(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setShowLabels(v);
                        listener.onSettingsChanged(false, false, true);
                    }
                });

        // === DEPTH, DYNAMIC & ADAPTIVE ===
        addSection(ctx, body, "3D DEPTH, DYNAMIC & ADAPTIVE");
        addSwitch(ctx, body, "3D Depth Effect", "Gyroscope parallax layering across icons & clock",
                prefs.isDepthEffect(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setDepthEffect(v);
                        listener.onSettingsChanged(false, false, false);
                    }
                });

        addSlider(ctx, body, "3D Depth Strength", 15, 100, prefs.getDepthStrength(), "%",
                new IntCb() {
                    @Override public void onChange(int v) {
                        prefs.setDepthStrength(v);
                        listener.onSettingsChanged(false, false, false);
                    }
                });

        addSwitch(ctx, body, "Wallpaper Depth Effect", "Parallax pan, subtle zoom & bokeh vignette",
                prefs.isWallpaperDepth(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setWallpaperDepth(v);
                        listener.onSettingsChanged(true, false, false);
                    }
                });

        addSwitch(ctx, body, "Dynamic Effect", "Spring touch physics & moving glass shimmer",
                prefs.isDynamicEffect(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setDynamicEffect(v);
                        listener.onSettingsChanged(false, false, false);
                    }
                });

        addSwitch(ctx, body, "Adaptive Mode", "Auto-matches tint & contrast to your wallpaper",
                prefs.isAdaptiveMode(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setAdaptiveMode(v);
                        listener.onSettingsChanged(false, true, false);
                    }
                });

        // === TRANSPARENT CLOCK ===
        addSection(ctx, body, "TRANSPARENT CLOCK");
        addSwitch(ctx, body, "Show Transparent Clock", "Floating glass clock on home screen page 1",
                prefs.isShowClock(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setShowClock(v);
                        listener.onSettingsChanged(false, false, true);
                    }
                });

        addChipRow(ctx, body, ThemeConfig.CLOCK_STYLE_NAMES, prefs.getClockStyle(), prefs, sound, new IntCb() {
            @Override public void onChange(int idx) {
                prefs.setClockStyle(idx);
                listener.onSettingsChanged(false, false, false);
            }
        });

        addSlider(ctx, body, "Clock Transparency", 30, 100, prefs.getClockOpacityPct(), "%",
                new IntCb() {
                    @Override public void onChange(int v) {
                        prefs.setClockOpacityPct(v);
                        listener.onSettingsChanged(false, false, false);
                    }
                });

        addSwitch(ctx, body, "24-Hour Format", "Switch between 12h and 24h clock",
                prefs.isClock24h(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setClock24h(v);
                        listener.onSettingsChanged(false, false, false);
                    }
                });

        // === WALLPAPERS ===
        final TextView wpHeader = addSection(ctx, body, "WALLPAPERS & CUSTOM PHOTO");
        int curWp = 0;
        for (int i = 0; i < ThemeConfig.WALLPAPER_IDS.length; i++) {
            if (ThemeConfig.WALLPAPER_IDS[i].equals(prefs.getWallpaperId())) curWp = i;
        }
        addChipRow(ctx, body, ThemeConfig.WALLPAPER_NAMES, curWp, prefs, sound, new IntCb() {
            @Override public void onChange(int idx) {
                String wid = ThemeConfig.WALLPAPER_IDS[idx];
                if ("custom".equals(wid)) {
                    dialog.dismiss();
                    listener.onPickCustomWallpaper();
                } else {
                    prefs.setWallpaperId(wid);
                    listener.onSettingsChanged(true, true, false);
                }
            }
        });
        addActionButton(ctx, body, "Choose Custom Wallpaper from Gallery", prefs, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sound.playTap();
                dialog.dismiss();
                listener.onPickCustomWallpaper();
            }
        });

        // === HOME LAYOUT (NO APP DRAWER) ===
        addSection(ctx, body, "HOME SCREEN & DOCK (NO APP DRAWER)");
        String[] grids = new String[]{"4 × 5", "4 × 6", "5 × 5", "5 × 6"};
        int gIdx = 0;
        if (prefs.getColumns() == 4 && prefs.getRows() == 6) gIdx = 1;
        else if (prefs.getColumns() == 5 && prefs.getRows() == 5) gIdx = 2;
        else if (prefs.getColumns() == 5 && prefs.getRows() == 6) gIdx = 3;
        addChipRow(ctx, body, grids, gIdx, prefs, sound, new IntCb() {
            @Override public void onChange(int idx) {
                if (idx == 0) { prefs.setColumns(4); prefs.setRows(5); }
                else if (idx == 1) { prefs.setColumns(4); prefs.setRows(6); }
                else if (idx == 2) { prefs.setColumns(5); prefs.setRows(5); }
                else { prefs.setColumns(5); prefs.setRows(6); }
                listener.onSettingsChanged(false, false, true);
            }
        });

        addSwitch(ctx, body, "Show Floating Glass Dock", "Crystal pill dock at the bottom",
                prefs.isShowDock(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setShowDock(v);
                        listener.onSettingsChanged(false, false, true);
                    }
                });

        addSwitch(ctx, body, "Show Search Pill", "Quick Spotlight search bar (not an app drawer)",
                prefs.isShowSearchPill(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setShowSearchPill(v);
                        listener.onSettingsChanged(false, false, true);
                    }
                });

        addSwitch(ctx, body, "Rainbow Prismatic Search Rim", "Signature rainbow glass search pill effect",
                prefs.isRainbowSearchPill(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) {
                        prefs.setRainbowSearchPill(v);
                        listener.onSettingsChanged(false, false, false);
                    }
                });

        addSubLabel(ctx, body, "Page Transition Animation");
        addChipRow(ctx, body, ThemeConfig.TRANSITION_NAMES, prefs.getPageTransition(), prefs, sound, new IntCb() {
            @Override public void onChange(int idx) {
                prefs.setPageTransition(idx);
                listener.onSettingsChanged(false, false, false);
            }
        });

        // === SOUND EFFECTS ===
        addSection(ctx, body, "LIQUID GLASS SOUND FX");
        addChipRow(ctx, body, ThemeConfig.SOUND_PACK_NAMES, prefs.getSoundPack(), prefs, sound, new IntCb() {
            @Override public void onChange(int idx) {
                prefs.setSoundPack(idx);
                if (idx != ThemeConfig.SOUND_OFF) sound.playClearMode();
            }
        });

        addSlider(ctx, body, "Sound Volume", 0, 100, prefs.getSoundVolumePct(), "%",
                new IntCb() {
                    @Override public void onChange(int v) {
                        prefs.setSoundVolumePct(v);
                        sound.playToggle(true);
                    }
                });

        addSwitch(ctx, body, "Haptic Feedback", "Subtle tactile tick on taps & long-press",
                prefs.isHaptics(), prefs, sound, new BoolCb() {
                    @Override public void onChange(boolean v) { prefs.setHaptics(v); }
                });

        // === PERFORMANCE & SYSTEM ===
        addSection(ctx, body, "PERFORMANCE (2GB / 4GB / 6GB / 8GB+ RAM)");
        String ramInfo = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getRamLabel() : "";
        addSubLabel(ctx, body, "Detected: " + ramInfo + "  •  32-bit & 64-bit Universal");
        addChipRow(ctx, body, new String[]{"Auto", "2GB Light", "4GB Bal", "6GB High", "8GB Ultra"},
                prefs.getPerfProfile(), prefs, sound, new IntCb() {
                    @Override public void onChange(int idx) {
                        prefs.setPerfProfile(idx);
                        int tier = LiquidGlassApp.get() != null ? LiquidGlassApp.get().getEffectiveRamTier(prefs) : 1;
                        GlassIconFactory.getInstance(ctx).updateCacheLimit(tier);
                        listener.onSettingsChanged(true, true, false);
                    }
                });

        addSection(ctx, body, "SYSTEM & RECOVERY");
        addActionButton(ctx, body, "Set as Default Home Launcher", prefs, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sound.playTap();
                try {
                    ctx.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
                } catch (Throwable t) {
                    Toast.makeText(ctx, "Open Settings → Apps → Default Home App", Toast.LENGTH_LONG).show();
                }
            }
        });
        addActionButton(ctx, body, "Unhide All Hidden Apps", prefs, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sound.playToggle(true);
                listener.onUnhideAll();
                Toast.makeText(ctx, "All hidden apps restored!", Toast.LENGTH_SHORT).show();
            }
        });
        addActionButton(ctx, body, "Reset Home Layout", prefs, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sound.playToggle(false);
                listener.onResetLayout();
                Toast.makeText(ctx, "Home layout reset!", Toast.LENGTH_SHORT).show();
            }
        });
        addActionButton(ctx, body, "Reset Visual Appearance to Defaults", prefs, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sound.playClearMode();
                prefs.resetAppearance();
                listener.onSettingsChanged(true, true, true);
                dialog.dismiss();
            }
        });

        dialog.setView(root);
        dialog.show();
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        if (jumpToWallpaper) {
            scroll.post(new Runnable() {
                @Override public void run() {
                    scroll.smoothScrollTo(0, wpHeader.getTop());
                }
            });
        }
    }

    private interface BoolCb { void onChange(boolean v); }
    private interface IntCb { void onChange(int v); }

    private static TextView addSection(Context ctx, LinearLayout parent, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(0xB393C5FD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.2f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setLetterSpacing(0.10f);
        tv.setPadding(dp(ctx, 2), dp(ctx, 18), 0, dp(ctx, 6));
        parent.addView(tv);
        return tv;
    }

    private static void addSubLabel(Context ctx, LinearLayout parent, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(0xD8FFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setPadding(dp(ctx, 2), dp(ctx, 8), 0, dp(ctx, 4));
        parent.addView(tv);
    }

    private static void addSwitch(Context ctx, LinearLayout parent, String title, String sub,
                                  boolean initial, Prefs prefs, final SoundManager sound, final BoolCb cb) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10));
        row.setBackground(new GlassDrawable(dp(ctx, 16), 0x20FFFFFF, 0x55FFFFFF, prefs.getAccentColor(), dp(ctx, 0.9f), false, false));

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(ctx);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        texts.addView(t);

        TextView s = new TextView(ctx);
        s.setText(sub);
        s.setTextColor(0xAAFFFFFF);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        texts.addView(s);
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final Switch sw = new Switch(ctx);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                sound.playToggle(isChecked);
                sound.haptic(buttonView, false);
                cb.onChange(isChecked);
            }
        });
        row.addView(sw);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 7);
        parent.addView(row, lp);
    }

    private static void addSlider(Context ctx, LinearLayout parent, final String label,
                                  final int min, int max, int initial, final String unit, final IntCb cb) {
        final LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8));
        box.setBackground(new GlassDrawable(dp(ctx, 16), 0x1AFFFFFF, 0x44FFFFFF, 0xFF38BDF8, dp(ctx, 0.8f), false, false));

        final TextView tv = new TextView(ctx);
        tv.setText(label + ": " + initial + unit);
        tv.setTextColor(0xEEFFFFFF);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        box.addView(tv);

        SeekBar sb = new SeekBar(ctx);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, initial - min)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                int val = min + p;
                tv.setText(label + ": " + val + unit);
                if (fromUser) cb.onChange(val);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        box.addView(sb);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 7);
        parent.addView(box, lp);
    }

    private static void addChipRow(final Context ctx, LinearLayout parent, final String[] labels,
                                   int selected, final Prefs prefs, final SoundManager sound, final IntCb cb) {
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        final LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(ctx, 2), 0, dp(ctx, 6));

        final TextView[] chips = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView chip = new TextView(ctx);
            chip.setText(labels[i]);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.2f);
            chip.setPadding(dp(ctx, 13), dp(ctx, 8), dp(ctx, 13), dp(ctx, 8));
            styleChip(ctx, chip, i == selected, prefs.getAccentColor());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.rightMargin = dp(ctx, 7);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sound.playTap();
                    sound.haptic(v, false);
                    for (int j = 0; j < chips.length; j++) {
                        styleChip(ctx, chips[j], j == idx, prefs.getAccentColor());
                    }
                    cb.onChange(idx);
                }
            });
            chips[i] = chip;
            row.addView(chip, clp);
        }
        hsv.addView(row);
        parent.addView(hsv);
    }

    private static void styleChip(Context ctx, TextView tv, boolean active, int accent) {
        int fill = active ? ThemeConfig.withAlpha(accent, 165) : 0x26FFFFFF;
        tv.setBackground(new GlassDrawable(dp(ctx, 18), fill, active ? 0xFFFFFFFF : 0x66FFFFFF,
                accent, dp(ctx, active ? 1.3f : 0.8f), false, active));
        tv.setTypeface(Typeface.create("sans-serif-medium", active ? Typeface.BOLD : Typeface.NORMAL));
    }

    private static void addColorRow(final Context ctx, LinearLayout parent, final Prefs prefs,
                                    final SoundManager sound, final IntCb cb) {
        HorizontalScrollView hsv = new HorizontalScrollView(ctx);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(ctx, 4), 0, dp(ctx, 8));
        int current = prefs.getAccentColor();
        final View[] dots = new View[ThemeConfig.ACCENT_COLORS.length];
        for (int i = 0; i < ThemeConfig.ACCENT_COLORS.length; i++) {
            final int color = ThemeConfig.ACCENT_COLORS[i];
            final int idx = i;
            FrameLayout wrap = new FrameLayout(ctx);
            View dot = new View(ctx);
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            gd.setColor(color);
            gd.setStroke(dp(ctx, color == current ? 3 : 1), Color.WHITE);
            dot.setBackground(gd);
            wrap.addView(dot, new FrameLayout.LayoutParams(dp(ctx, 32), dp(ctx, 32), Gravity.CENTER));
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(dp(ctx, 38), dp(ctx, 38));
            wlp.rightMargin = dp(ctx, 7);
            wrap.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sound.playTap();
                    for (int j = 0; j < dots.length; j++) {
                        GradientDrawable d = (GradientDrawable) dots[j].getBackground();
                        d.setStroke(dp(ctx, j == idx ? 3 : 1), Color.WHITE);
                    }
                    cb.onChange(color);
                }
            });
            dots[i] = dot;
            row.addView(wrap, wlp);
        }
        hsv.addView(row);
        parent.addView(hsv);
    }

    private static void addActionButton(Context ctx, LinearLayout parent, String label,
                                        Prefs prefs, View.OnClickListener l) {
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setGravity(Gravity.CENTER);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setPadding(dp(ctx, 14), dp(ctx, 11), dp(ctx, 14), dp(ctx, 11));
        btn.setBackground(new GlassDrawable(dp(ctx, 16), 0x2CFFFFFF, 0x88FFFFFF,
                prefs.getAccentColor(), dp(ctx, 1f), false, false));
        btn.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(ctx, 7);
        parent.addView(btn, lp);
    }

    private static int dp(Context ctx, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics());
    }
}
