#!/usr/bin/env python3
"""Generate synthesized Liquid Glass WAV sound effects, app icons, and procedural HD wallpapers."""
import math
import os
import random
import struct
import wave
from PIL import Image, ImageDraw, ImageFilter

BASE = "/home/antigravity/LiquidGlassLauncher/app/src/main/res"
RAW_DIR = os.path.join(BASE, "raw")
DRAW_DIR = os.path.join(BASE, "drawable-nodpi")
RES_DIR = BASE

os.makedirs(RAW_DIR, exist_ok=True)
os.makedirs(DRAW_DIR, exist_ok=True)

SAMPLE_RATE = 44100


def write_wav(path, samples):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    peak = max((abs(s) for s in samples), default=1.0)
    if peak > 0.92:
        scale = 0.90 / peak
        samples = [s * scale for s in samples]
    with wave.open(path, "w") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SAMPLE_RATE)
        frames = bytearray()
        for s in samples:
            v = int(max(-1.0, min(1.0, s)) * 32767)
            frames.extend(struct.pack("<h", v))
        wf.writeframes(bytes(frames))


def sine_env(t, freq, decay, phase=0.0):
    return math.sin(2.0 * math.pi * freq * t + phase) * math.exp(-decay * t)


def make_sounds():
    print("Synthesizing Liquid Glass sound effects...")

    # 1. Crystal droplet icon tap (crisp, airy, short ~110ms)
    dur = 0.115
    n = int(SAMPLE_RATE * dur)
    s = []
    for i in range(n):
        t = i / SAMPLE_RATE
        attack = min(1.0, t / 0.004)
        # Pitch glides up slightly like a water droplet on glass
        f = 1280.0 + 360.0 * (1.0 - math.exp(-32.0 * t))
        val = (
            0.55 * math.sin(2 * math.pi * f * t) * math.exp(-34 * t)
            + 0.25 * math.sin(2 * math.pi * 2560 * t) * math.exp(-48 * t)
            + 0.12 * math.sin(2 * math.pi * 3840 * t) * math.exp(-62 * t)
        )
        s.append(val * attack * 0.85)
    write_wav(os.path.join(RAW_DIR, "sound_tap.wav"), s)

    # 2. App launch shimmering glass chime (~320ms)
    dur = 0.34
    n = int(SAMPLE_RATE * dur)
    s = []
    for i in range(n):
        t = i / SAMPLE_RATE
        a1 = min(1.0, t / 0.006)
        a2 = min(1.0, max(0.0, t - 0.045) / 0.008) if t > 0.045 else 0.0
        a3 = min(1.0, max(0.0, t - 0.09) / 0.010) if t > 0.09 else 0.0
        val = (
            0.42 * sine_env(t, 783.99, 11.0) * a1           # G5
            + 0.34 * sine_env(max(0, t - 0.045), 1174.66, 9.5) * a2  # D6
            + 0.26 * sine_env(max(0, t - 0.09), 1567.98, 8.5) * a3   # G6
            + 0.12 * sine_env(t, 2349.32, 16.0) * a1
        )
        s.append(val * 0.82)
    write_wav(os.path.join(RAW_DIR, "sound_open.wav"), s)

    # 3. Silky airy glass page swipe (~180ms)
    dur = 0.19
    n = int(SAMPLE_RATE * dur)
    rng = random.Random(42)
    lp = 0.0
    lp2 = 0.0
    s = []
    for i in range(n):
        t = i / SAMPLE_RATE
        env = math.sin(math.pi * (t / dur)) ** 1.4
        noise = rng.uniform(-1.0, 1.0)
        lp = lp * 0.82 + noise * 0.18
        lp2 = lp2 * 0.72 + lp * 0.28
        hp = lp - lp2
        # Soft crystalline whisper harmonic
        freq = 540.0 + 480.0 * (t / dur)
        shimmer = 0.14 * math.sin(2 * math.pi * freq * t)
        s.append((hp * 1.1 + shimmer) * env * 0.65)
    write_wav(os.path.join(RAW_DIR, "sound_swipe.wav"), s)

    # 4. Glass folder open/close bubbly chime (~240ms)
    dur = 0.25
    n = int(SAMPLE_RATE * dur)
    s = []
    for i in range(n):
        t = i / SAMPLE_RATE
        a1 = min(1.0, t / 0.005)
        a2 = min(1.0, max(0, t - 0.055) / 0.006) if t > 0.055 else 0.0
        f1 = 920.0 + 220.0 * (1.0 - math.exp(-26.0 * t))
        t2 = max(0.0, t - 0.055)
        f2 = 1380.0 + 180.0 * (1.0 - math.exp(-24.0 * t2))
        val = (
            0.46 * math.sin(2 * math.pi * f1 * t) * math.exp(-22 * t) * a1
            + 0.42 * math.sin(2 * math.pi * f2 * t2) * math.exp(-16 * t2) * a2
            + 0.12 * math.sin(2 * math.pi * 2760 * t2) * math.exp(-28 * t2) * a2
        )
        s.append(val * 0.80)
    write_wav(os.path.join(RAW_DIR, "sound_folder.wav"), s)

    # 5. Clean water-drop toggle click (~95ms)
    dur = 0.095
    n = int(SAMPLE_RATE * dur)
    s = []
    for i in range(n):
        t = i / SAMPLE_RATE
        a = min(1.0, t / 0.003)
        f = 980.0 + 420.0 * (1.0 - math.exp(-44.0 * t))
        val = (
            0.60 * math.sin(2 * math.pi * f * t) * math.exp(-42 * t)
            + 0.18 * math.sin(2 * math.pi * 1960 * t) * math.exp(-58 * t)
        )
        s.append(val * a * 0.78)
    write_wav(os.path.join(RAW_DIR, "sound_toggle.wav"), s)

    # 6. Long-press resonant frosted glass ping (~200ms)
    dur = 0.21
    n = int(SAMPLE_RATE * dur)
    s = []
    for i in range(n):
        t = i / SAMPLE_RATE
        a = min(1.0, t / 0.008)
        val = (
            0.50 * sine_env(t, 659.25, 14.0)
            + 0.28 * sine_env(t, 1318.51, 20.0)
            + 0.14 * sine_env(t, 1975.53, 28.0)
        )
        s.append(val * a * 0.76)
    write_wav(os.path.join(RAW_DIR, "sound_longpress.wav"), s)

    # 7. Dock glass plink (slightly warmer/deeper ~140ms)
    dur = 0.14
    n = int(SAMPLE_RATE * dur)
    s = []
    for i in range(n):
        t = i / SAMPLE_RATE
        a = min(1.0, t / 0.004)
        f = 840.0 + 260.0 * (1.0 - math.exp(-28.0 * t))
        val = (
            0.58 * math.sin(2 * math.pi * f * t) * math.exp(-28 * t)
            + 0.24 * math.sin(2 * math.pi * 1680 * t) * math.exp(-38 * t)
            + 0.10 * math.sin(2 * math.pi * 2520 * t) * math.exp(-50 * t)
        )
        s.append(val * a * 0.85)
    write_wav(os.path.join(RAW_DIR, "sound_dock.wav"), s)

    # 8. Liquid Glass Transparent Mode activation shimmer (~520ms)
    dur = 0.54
    n = int(SAMPLE_RATE * dur)
    notes = [523.25, 659.25, 783.99, 1046.50, 1318.51]  # C5 E5 G5 C6 E6
    s = [0.0] * n
    for idx, freq in enumerate(notes):
        start = idx * 0.055
        for i in range(int(start * SAMPLE_RATE), n):
            t = i / SAMPLE_RATE - start
            a = min(1.0, t / 0.012)
            s[i] += 0.22 * sine_env(t, freq, 6.2) * a + 0.08 * sine_env(t, freq * 2.0, 12.0) * a
    write_wav(os.path.join(RAW_DIR, "sound_clear.wav"), s)
    print("Done generating 8 WAV sound files.")


def radial_glow(w, h, cx, cy, rx, ry, color, alpha=255):
    layer = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.ellipse((cx - rx, cy - ry, cx + rx, cy + ry), fill=(color[0], color[1], color[2], alpha))
    blur_r = int(max(rx, ry) * 0.52)
    return layer.filter(ImageFilter.GaussianBlur(radius=blur_r))


def lerp_bg(w, h, top_c, mid_c, bot_c):
    img = Image.new("RGB", (w, h))
    px = img.load()
    for y in range(h):
        t = y / float(max(1, h - 1))
        if t < 0.5:
            u = t * 2.0
            r = int(top_c[0] + (mid_c[0] - top_c[0]) * u)
            g = int(top_c[1] + (mid_c[1] - top_c[1]) * u)
            b = int(top_c[2] + (mid_c[2] - top_c[2]) * u)
        else:
            u = (t - 0.5) * 2.0
            r = int(mid_c[0] + (bot_c[0] - mid_c[0]) * u)
            g = int(mid_c[1] + (bot_c[1] - mid_c[1]) * u)
            b = int(mid_c[2] + (bot_c[2] - mid_c[2]) * u)
        for x in range(w):
            px[x, y] = (r, g, b)
    return img.convert("RGBA")


def make_procedural_wallpapers():
    print("Generating procedural HD wallpapers...")
    W, H = 540, 1200  # Ultra smooth gradient upscales crisply & keeps APK tiny!

    # 1. Warm Studio Frost (Photo 4 & Photo 7 inspired)
    wp = lerp_bg(W, H, (226, 217, 206), (205, 190, 174), (168, 148, 128))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 120, 260, 260, 320, (255, 245, 232), 185))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 450, 620, 230, 280, (140, 122, 108), 110))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 260, 1020, 340, 220, (228, 202, 168), 140))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 90, 740, 180, 210, (92, 82, 76), 90))
    # Subtle soft frosted glass planes for depth effect
    d = ImageDraw.Draw(wp, "RGBA")
    d.rounded_rectangle((46, 150, 494, 590), radius=64, fill=(255, 250, 244, 34), outline=(255, 255, 255, 70), width=2)
    d.rounded_rectangle((46, 980, 494, 1125), radius=68, fill=(255, 248, 240, 28), outline=(255, 255, 255, 58), width=2)
    wp.convert("RGB").save(os.path.join(DRAW_DIR, "wp_warm_studio.jpg"), quality=88, optimize=True)

    # 2. Crystal Mist (Photo 1 & Photo 10 inspired)
    wp = lerp_bg(W, H, (238, 242, 248), (222, 229, 240), (206, 215, 230))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 100, 200, 260, 290, (255, 255, 255), 220))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 430, 480, 230, 260, (172, 214, 255), 115))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 150, 820, 250, 260, (226, 198, 255), 100))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 420, 990, 240, 220, (255, 208, 224), 105))
    wp.convert("RGB").save(os.path.join(DRAW_DIR, "wp_crystal_mist.jpg"), quality=88, optimize=True)

    # 3. Emerald Aurora
    wp = lerp_bg(W, H, (14, 34, 48), (18, 66, 78), (12, 28, 44))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 130, 320, 240, 310, (34, 211, 180), 150))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 440, 560, 250, 300, (56, 189, 248), 140))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 220, 920, 280, 260, (99, 102, 241), 135))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 400, 220, 200, 220, (110, 231, 183), 90))
    wp.convert("RGB").save(os.path.join(DRAW_DIR, "wp_emerald_aurora.jpg"), quality=88, optimize=True)

    # 4. Midnight Obsidian (AMOLED-friendly glass glow)
    wp = lerp_bg(W, H, (8, 12, 24), (16, 20, 38), (6, 8, 16))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 140, 340, 220, 270, (59, 130, 246), 120))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 410, 520, 230, 260, (168, 85, 247), 115))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 240, 880, 270, 250, (236, 72, 153), 78))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 380, 200, 170, 180, (34, 211, 238), 85))
    wp.convert("RGB").save(os.path.join(DRAW_DIR, "wp_obsidian_glass.jpg"), quality=88, optimize=True)

    # 5. Deep Cyan Glass Blocks (Photo 6 inspired 3D frosted blocks)
    wp = lerp_bg(W, H, (98, 108, 118), (58, 72, 86), (26, 38, 52))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 150, 380, 220, 280, (56, 189, 248), 115))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 320, 650, 240, 300, (34, 211, 238), 130))
    wp = Image.alpha_composite(wp, radial_glow(W, H, 200, 960, 220, 240, (14, 165, 233), 105))
    # Draw 3 pairs of thick beveled translucent glass blocks
    for row_idx, y0 in enumerate([160, 465, 770]):
        # Rear soft block
        rear = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        rd = ImageDraw.Draw(rear)
        rd.rounded_rectangle((112, y0 + 22, 290, y0 + 286), radius=64,
                             fill=(56, 189, 248, 70 if row_idx != 1 else 108),
                             outline=(186, 230, 253, 145), width=3)
        rear = rear.filter(ImageFilter.GaussianBlur(radius=3))
        wp = Image.alpha_composite(wp, rear)
        # Front thick extruded glass side rim
        side = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        sd = ImageDraw.Draw(side)
        sd.rounded_rectangle((210, y0 - 10, 412, y0 + 264), radius=68,
                             fill=(14, 165, 233, 95 if row_idx < 2 else 45),
                             outline=(125, 211, 252, 200), width=4)
        wp = Image.alpha_composite(wp, side)
        # Front crystal face
        front = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        fd = ImageDraw.Draw(front)
        fd.rounded_rectangle((236, y0 - 12, 424, y0 + 262), radius=68,
                             fill=(210, 244, 255, 118 if row_idx == 0 else (90 if row_idx == 1 else 58)),
                             outline=(255, 255, 255, 195), width=3)
        fd.ellipse((248, y0, 398, y0 + 130), fill=(255, 255, 255, 72))
        wp = Image.alpha_composite(wp, front)
    wp.convert("RGB").save(os.path.join(DRAW_DIR, "wp_cyan_glass.jpg"), quality=88, optimize=True)

    # 6 & 7. Import and optimize photorealistic AI-generated wallpapers
    art_dir = "/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/7c98941b-4fbb-4b8f-bd7b-f3184cb2b2b6"
    ai_map = {
        "wp_pearl_aura_1798509035398.jpg": "wp_pearl_aura.jpg",
        "wp_pink_sky_1798509031891.jpg": "wp_pink_sky.jpg",
    }
    for src_name, dst_name in ai_map.items():
        src_path = os.path.join(art_dir, src_name)
        if os.path.exists(src_path):
            im = Image.open(src_path).convert("RGB")
            im = im.resize((720, 1280), Image.Resampling.LANCZOS)
            im.save(os.path.join(DRAW_DIR, dst_name), quality=86, optimize=True)
            print(f"Optimized {dst_name}")
    print("Done generating all 7 wallpapers.")


def make_launcher_icon():
    print("Generating Liquid Glass app icon...")
    size = 512
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    # Rear glowing ambient aura (soft shadow + cyan/pink pearl)
    bg_glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    gd = ImageDraw.Draw(bg_glow)
    gd.rounded_rectangle((56, 74, 456, 474), radius=120, fill=(38, 124, 218, 95))
    bg_glow = bg_glow.filter(ImageFilter.GaussianBlur(radius=28))
    img = Image.alpha_composite(img, bg_glow)

    # Outer crystal glass squircle body
    mask = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(mask)
    md.rounded_rectangle((52, 52, 460, 460), radius=118, fill=255)

    # Base pearlescent iridescent gradient
    grad = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    gpx = grad.load()
    for y in range(size):
        for x in range(size):
            u = x / float(size - 1)
            v = y / float(size - 1)
            r = int(165 + 75 * (1 - u) * 0.4 + 85 * v * 0.9)
            g = int(208 + 38 * (1 - v) - 28 * u)
            b = int(248 - 18 * (1 - u) * v)
            gpx[x, y] = (min(255, r), min(255, g), min(255, b), 245)

    # Vibrant rear floating shapes inside the glass (Photo 1 style!)
    inner = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    idraw = ImageDraw.Draw(inner)
    idraw.ellipse((238, 118, 392, 272), fill=(56, 189, 248, 225))      # Cyan sphere
    idraw.ellipse((116, 226, 278, 388), fill=(192, 132, 252, 220))     # Lavender sphere
    idraw.ellipse((230, 248, 378, 396), fill=(251, 146, 178, 210))     # Rose pink sphere
    inner = inner.filter(ImageFilter.GaussianBlur(radius=6))

    base_squircle = Image.composite(grad, Image.new("RGBA", (size, size), (0, 0, 0, 0)), mask)
    base_squircle = Image.alpha_composite(base_squircle, Image.composite(inner, Image.new("RGBA", (size, size), (0, 0, 0, 0)), mask))

    # Front frosted glass translucent dome layer (Photo 1 + Photo 2!)
    frost = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    fd = ImageDraw.Draw(frost)
    fd.rounded_rectangle((112, 152, 344, 384), radius=68, fill=(255, 255, 255, 138))
    frost = frost.filter(ImageFilter.GaussianBlur(radius=1))
    fd2 = ImageDraw.Draw(frost)
    fd2.rounded_rectangle((112, 152, 344, 384), radius=68, fill=(255, 255, 255, 42), outline=(255, 255, 255, 215), width=5)

    # Top curved specular glass shine
    shine = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shine)
    sd.ellipse((88, 66, 424, 242), fill=(255, 255, 255, 128))
    shine = shine.filter(ImageFilter.GaussianBlur(radius=14))

    # Outer double refractive bevel border
    rim = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    rd = ImageDraw.Draw(rim)
    rd.rounded_rectangle((56, 56, 456, 456), radius=114, outline=(255, 255, 255, 235), width=8)
    rd.rounded_rectangle((70, 70, 442, 442), radius=100, outline=(125, 211, 252, 135), width=4)

    img = Image.alpha_composite(img, base_squircle)
    img = Image.alpha_composite(img, Image.composite(frost, Image.new("RGBA", (size, size), (0, 0, 0, 0)), mask))
    img = Image.alpha_composite(img, Image.composite(shine, Image.new("RGBA", (size, size), (0, 0, 0, 0)), mask))
    img = Image.alpha_composite(img, rim)

    # Crisp corner sparkle glint (Photo 2!)
    sp = ImageDraw.Draw(img)
    cx, cy = 128, 122
    sp.polygon([(cx, cy - 28), (cx + 6, cy - 6), (cx + 28, cy), (cx + 6, cy + 6),
                (cx, cy + 28), (cx - 6, cy + 6), (cx - 28, cy), (cx - 6, cy - 6)],
               fill=(255, 255, 255, 245))

    densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    for folder, px in densities.items():
        out = os.path.join(RES_DIR, folder)
        os.makedirs(out, exist_ok=True)
        resized = img.resize((px, px), Image.Resampling.LANCZOS)
        resized.save(os.path.join(out, "ic_launcher.png"), optimize=True)
        resized.save(os.path.join(out, "ic_launcher_round.png"), optimize=True)
    print("Done generating launcher icons.")


if __name__ == "__main__":
    make_sounds()
    make_procedural_wallpapers()
    make_launcher_icon()
