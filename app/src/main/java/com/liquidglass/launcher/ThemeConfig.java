package com.liquidglass.launcher;

import android.graphics.Color;

/**
 * Defines all 8 Liquid Glass themes, 10 accent colors, 4 icon rendering styles,
 * 4 icon shapes, 3 clock styles, 5 page transitions, 4 sound packs, and 7 built-in wallpapers.
 */
public class ThemeConfig {

    public static class ThemePreset {
        public final String id;
        public final String name;
        public final int glassFillLight;
        public final int glassFillDark;
        public final int rimColor;
        public final int glowColor;
        public final int defaultAccent;
        public final boolean preferDarkGlass;
        public final boolean rainbowEdge;

        public ThemePreset(String id, String name, int glassFillLight, int glassFillDark,
                           int rimColor, int glowColor, int defaultAccent,
                           boolean preferDarkGlass, boolean rainbowEdge) {
            this.id = id;
            this.name = name;
            this.glassFillLight = glassFillLight;
            this.glassFillDark = glassFillDark;
            this.rimColor = rimColor;
            this.glowColor = glowColor;
            this.defaultAccent = defaultAccent;
            this.preferDarkGlass = preferDarkGlass;
            this.rainbowEdge = rainbowEdge;
        }
    }

    public static final ThemePreset[] THEMES = new ThemePreset[]{
        new ThemePreset("crystal", "Crystal Clear",
                0x52FFFFFF, 0x381E293B, 0xE8FFFFFF, 0x55FFFFFF, 0xFF38BDF8, false, false),
        new ThemePreset("pearl", "Pearl Iridescent",
                0x5EF2F6FF, 0x4224264A, 0xF0FFFFFF, 0x77C4B5FD, 0xFF818CF8, false, true),
        new ThemePreset("aurora", "Aurora Cyan",
                0x46CCF7FF, 0x440D2F45, 0xEEB8F3FF, 0x8822D3EE, 0xFF06B6D4, false, false),
        new ThemePreset("rose", "Rose Quartz",
                0x54FFEAF2, 0x463B1B2E, 0xF0FFE4EF, 0x77F472B6, 0xFFEC4899, false, false),
        new ThemePreset("emerald", "Emerald Mist",
                0x4AD4FFEE, 0x440D332D, 0xEED0FCE9, 0x7734D399, 0xFF10B981, false, false),
        new ThemePreset("solar", "Solar Gold",
                0x50FFF5DD, 0x4838280E, 0xF0FFF0C8, 0x77FBBF24, 0xFFF59E0B, false, false),
        new ThemePreset("violet", "Violet Haze",
                0x4EF0E7FF, 0x48271645, 0xEEF0E4FF, 0x77A855F7, 0xFFA855F7, false, true),
        new ThemePreset("obsidian", "Obsidian Smoke",
                0x6E182032, 0x780A0F1D, 0xB89CC5FF, 0x663B82F6, 0xFF60A5FA, true, false)
    };

    public static final int[] ACCENT_COLORS = new int[]{
        0xFF38BDF8, // Sky Ice
        0xFF06B6D4, // Cyan Glow
        0xFFEC4899, // Magenta Rose
        0xFFFB7185, // Coral Blush
        0xFF10B981, // Mint Jade
        0xFFF59E0B, // Solar Amber
        0xFFA855F7, // Lavender Violet
        0xFFFFFFFF, // Pure Pearl
        0xFF6366F1, // Electric Indigo
        0xFF2DD4BF  // Aqua Teal
    };

    public static final String[] ACCENT_NAMES = new String[]{
        "Ice", "Cyan", "Rose", "Coral", "Mint", "Amber", "Violet", "Pearl", "Indigo", "Aqua"
    };

    public static final int ICON_STYLE_LAYERED = 0;   // Photo 1 exact layered frosted style
    public static final int ICON_STYLE_CRYSTAL = 1;   // Photo 2 & 7 crystal bevel + sparkle
    public static final int ICON_STYLE_3D_CYAN = 2;   // Photo 6 thick 3D depth glass tile
    public static final int ICON_STYLE_PRISMATIC = 3; // Photo 9 & 10 chromatic rainbow edge

    public static final String[] ICON_STYLE_NAMES = new String[]{
        "Layered Frosted", "Crystal Clear", "3D Depth Bevel", "Prismatic Glass"
    };

    public static final int SHAPE_SQUIRCLE = 0;
    public static final int SHAPE_CIRCLE = 1;
    public static final int SHAPE_ROUNDED = 2;
    public static final int SHAPE_PEBBLE = 3;

    public static final String[] SHAPE_NAMES = new String[]{
        "Squircle", "Circle", "Rounded", "Soft Pill"
    };

    public static final int CLOCK_FROSTED = 0;
    public static final int CLOCK_DEPTH_SPLIT = 1;
    public static final int CLOCK_CRYSTAL_RING = 2;

    public static final String[] CLOCK_STYLE_NAMES = new String[]{
        "Frosted Digital", "3D Depth Split", "Crystal Analog"
    };

    public static final int TRANS_GLIDE = 0;
    public static final int TRANS_DEPTH = 1;
    public static final int TRANS_CUBE = 2;
    public static final int TRANS_FLIP = 3;
    public static final int TRANS_SLIDE = 4;

    public static final String[] TRANSITION_NAMES = new String[]{
        "Glass Glide", "Depth Zoom", "3D Cube", "Liquid Flip", "Smooth Slide"
    };

    public static final int SOUND_CRYSTAL = 0;
    public static final int SOUND_FROSTED = 1;
    public static final int SOUND_WATER = 2;
    public static final int SOUND_OFF = 3;

    public static final String[] SOUND_PACK_NAMES = new String[]{
        "Crystal Drop", "Soft Frosted", "Water Chime", "Muted"
    };

    public static final String[] WALLPAPER_IDS = new String[]{
        "wp_pearl_aura",
        "wp_pink_sky",
        "wp_cyan_glass",
        "wp_warm_studio",
        "wp_crystal_mist",
        "wp_emerald_aurora",
        "wp_obsidian_glass",
        "system",
        "custom"
    };

    public static final String[] WALLPAPER_NAMES = new String[]{
        "Pearl Aura",
        "Pink Sky",
        "Cyan Glass",
        "Warm Frost",
        "Crystal Mist",
        "Emerald",
        "Obsidian",
        "System Live",
        "Custom Photo"
    };

    public static ThemePreset getTheme(String id) {
        if (id != null) {
            for (ThemePreset t : THEMES) {
                if (t.id.equals(id)) return t;
            }
        }
        return THEMES[1]; // Default: Pearl Iridescent
    }

    public static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)),
                Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int blend(int c1, int c2, float ratio) {
        float inv = 1f - ratio;
        int a = (int) (Color.alpha(c1) * inv + Color.alpha(c2) * ratio);
        int r = (int) (Color.red(c1) * inv + Color.red(c2) * ratio);
        int g = (int) (Color.green(c1) * inv + Color.green(c2) * ratio);
        int b = (int) (Color.blue(c1) * inv + Color.blue(c2) * ratio);
        return Color.argb(a, r, g, b);
    }

    public static int lighten(int color, float amt) {
        return blend(color, Color.WHITE, amt);
    }

    public static int darken(int color, float amt) {
        return blend(color, Color.BLACK, amt);
    }
}
