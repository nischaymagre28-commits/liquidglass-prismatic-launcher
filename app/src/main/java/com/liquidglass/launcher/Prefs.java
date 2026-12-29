package com.liquidglass.launcher;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Typed SharedPreferences store for every Liquid Glass Launcher feature.
 */
public class Prefs {
    private static final String NAME = "liquid_glass_prefs";
    private final SharedPreferences sp;

    public Prefs(Context ctx) {
        this.sp = ctx.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    // Master Liquid Glass Transparent Mode
    public boolean isLiquidGlassMode() { return sp.getBoolean("liquid_glass_mode", true); }
    public void setLiquidGlassMode(boolean v) { sp.edit().putBoolean("liquid_glass_mode", v).apply(); }

    // Theme & Color
    public String getThemeId() { return sp.getString("theme_id", "pearl"); }
    public void setThemeId(String v) { sp.edit().putString("theme_id", v).apply(); }

    public int getAccentColor() { return sp.getInt("accent_color", 0xFF38BDF8); }
    public void setAccentColor(int v) { sp.edit().putInt("accent_color", v).apply(); }

    // 0 = Auto adaptive, 1 = White, 2 = Dark
    public int getTextColorMode() { return sp.getInt("text_color_mode", 0); }
    public void setTextColorMode(int v) { sp.edit().putInt("text_color_mode", v).apply(); }

    // Icon Style & Shape & Size
    public int getIconStyle() { return sp.getInt("icon_style", ThemeConfig.ICON_STYLE_LAYERED); }
    public void setIconStyle(int v) { sp.edit().putInt("icon_style", v).apply(); }

    public int getIconShape() { return sp.getInt("icon_shape", ThemeConfig.SHAPE_SQUIRCLE); }
    public void setIconShape(int v) { sp.edit().putInt("icon_shape", v).apply(); }

    // 80..125 percent
    public int getIconSizePct() { return sp.getInt("icon_size_pct", 100); }
    public void setIconSizePct(int v) { sp.edit().putInt("icon_size_pct", v).apply(); }

    public boolean isShowLabels() { return sp.getBoolean("show_labels", true); }
    public void setShowLabels(boolean v) { sp.edit().putBoolean("show_labels", v).apply(); }

    public boolean isShowSparkles() { return sp.getBoolean("show_sparkles", true); }
    public void setShowSparkles(boolean v) { sp.edit().putBoolean("show_sparkles", v).apply(); }

    // Grid (NO app drawer — all apps live on home screens)
    public int getColumns() { return sp.getInt("grid_cols", 4); }
    public void setColumns(int v) { sp.edit().putInt("grid_cols", v).apply(); }

    public int getRows() { return sp.getInt("grid_rows", 5); }
    public void setRows(int v) { sp.edit().putInt("grid_rows", v).apply(); }

    // Depth, 3D & Dynamic Effects
    public boolean isDepthEffect() { return sp.getBoolean("depth_effect", true); }
    public void setDepthEffect(boolean v) { sp.edit().putBoolean("depth_effect", v).apply(); }

    // 0..100
    public int getDepthStrength() { return sp.getInt("depth_strength", 65); }
    public void setDepthStrength(int v) { sp.edit().putInt("depth_strength", v).apply(); }

    public boolean isWallpaperDepth() { return sp.getBoolean("wallpaper_depth", true); }
    public void setWallpaperDepth(boolean v) { sp.edit().putBoolean("wallpaper_depth", v).apply(); }

    public boolean isDynamicEffect() { return sp.getBoolean("dynamic_effect", true); }
    public void setDynamicEffect(boolean v) { sp.edit().putBoolean("dynamic_effect", v).apply(); }

    public boolean isAdaptiveMode() { return sp.getBoolean("adaptive_mode", true); }
    public void setAdaptiveMode(boolean v) { sp.edit().putBoolean("adaptive_mode", v).apply(); }

    // 0 = Auto RAM Detect, 1 = 2GB, 2 = 4GB, 3 = 6GB, 4 = 8GB+
    public int getPerfProfile() { return sp.getInt("perf_profile", 0); }
    public void setPerfProfile(int v) { sp.edit().putInt("perf_profile", v).apply(); }

    // Glass Transparency (10..95)
    public int getGlassOpacityPct() { return sp.getInt("glass_opacity_pct", 34); }
    public void setGlassOpacityPct(int v) { sp.edit().putInt("glass_opacity_pct", v).apply(); }

    // Blur intensity (0..100)
    public int getBlurIntensity() { return sp.getInt("blur_intensity", 62); }
    public void setBlurIntensity(int v) { sp.edit().putInt("blur_intensity", v).apply(); }

    // Transparent Clock Widget
    public boolean isShowClock() { return sp.getBoolean("show_clock", true); }
    public void setShowClock(boolean v) { sp.edit().putBoolean("show_clock", v).apply(); }

    public int getClockStyle() { return sp.getInt("clock_style", ThemeConfig.CLOCK_FROSTED); }
    public void setClockStyle(int v) { sp.edit().putInt("clock_style", v).apply(); }

    public int getClockOpacityPct() { return sp.getInt("clock_opacity_pct", 82); }
    public void setClockOpacityPct(int v) { sp.edit().putInt("clock_opacity_pct", v).apply(); }

    public boolean isClock24h() { return sp.getBoolean("clock_24h", false); }
    public void setClock24h(boolean v) { sp.edit().putBoolean("clock_24h", v).apply(); }

    public boolean isClockShowDate() { return sp.getBoolean("clock_show_date", true); }
    public void setClockShowDate(boolean v) { sp.edit().putBoolean("clock_show_date", v).apply(); }

    // Search Pill & Dock
    public boolean isShowSearchPill() { return sp.getBoolean("show_search_pill", true); }
    public void setShowSearchPill(boolean v) { sp.edit().putBoolean("show_search_pill", v).apply(); }

    public boolean isRainbowSearchPill() { return sp.getBoolean("rainbow_search_pill", true); }
    public void setRainbowSearchPill(boolean v) { sp.edit().putBoolean("rainbow_search_pill", v).apply(); }

    public boolean isShowDock() { return sp.getBoolean("show_dock", true); }
    public void setShowDock(boolean v) { sp.edit().putBoolean("show_dock", v).apply(); }

    public int getDockSize() { return sp.getInt("dock_size", 4); }
    public void setDockSize(int v) { sp.edit().putInt("dock_size", v).apply(); }

    // Wallpaper
    public String getWallpaperId() { return sp.getString("wallpaper_id", "wp_pearl_aura"); }
    public void setWallpaperId(String v) { sp.edit().putString("wallpaper_id", v).apply(); }

    public String getCustomWallpaperPath() { return sp.getString("custom_wallpaper_path", ""); }
    public void setCustomWallpaperPath(String v) { sp.edit().putString("custom_wallpaper_path", v).apply(); }

    // Transitions
    public int getPageTransition() { return sp.getInt("page_transition", ThemeConfig.TRANS_DEPTH); }
    public void setPageTransition(int v) { sp.edit().putInt("page_transition", v).apply(); }

    // Sound & Haptics
    public int getSoundPack() { return sp.getInt("sound_pack", ThemeConfig.SOUND_CRYSTAL); }
    public void setSoundPack(int v) { sp.edit().putInt("sound_pack", v).apply(); }

    public int getSoundVolumePct() { return sp.getInt("sound_volume_pct", 80); }
    public void setSoundVolumePct(int v) { sp.edit().putInt("sound_volume_pct", v).apply(); }

    public boolean isHaptics() { return sp.getBoolean("haptics", true); }
    public void setHaptics(boolean v) { sp.edit().putBoolean("haptics", v).apply(); }

    // Extra Gestures
    public boolean isDoubleTapControl() { return sp.getBoolean("double_tap_control", true); }
    public void setDoubleTapControl(boolean v) { sp.edit().putBoolean("double_tap_control", v).apply(); }

    public boolean isSwipeDownSearch() { return sp.getBoolean("swipe_down_search", true); }
    public void setSwipeDownSearch(boolean v) { sp.edit().putBoolean("swipe_down_search", v).apply(); }

    public boolean isShowBadges() { return sp.getBoolean("show_badges", true); }
    public void setShowBadges(boolean v) { sp.edit().putBoolean("show_badges", v).apply(); }

    // Raw layout JSON
    public String getLayoutJson() { return sp.getString("layout_json", ""); }
    public void setLayoutJson(String v) { sp.edit().putString("layout_json", v).apply(); }

    public void resetAppearance() {
        sp.edit()
                .remove("liquid_glass_mode")
                .remove("theme_id")
                .remove("accent_color")
                .remove("text_color_mode")
                .remove("icon_style")
                .remove("icon_shape")
                .remove("icon_size_pct")
                .remove("show_labels")
                .remove("show_sparkles")
                .remove("depth_effect")
                .remove("depth_strength")
                .remove("wallpaper_depth")
                .remove("dynamic_effect")
                .remove("adaptive_mode")
                .remove("glass_opacity_pct")
                .remove("blur_intensity")
                .remove("show_clock")
                .remove("clock_style")
                .remove("clock_opacity_pct")
                .remove("rainbow_search_pill")
                .remove("page_transition")
                .remove("sound_pack")
                .remove("sound_volume_pct")
                .remove("wallpaper_id")
                .apply();
    }
}
