# -*- coding: utf-8 -*-
"""Generate Android image assets from the licensed source art in tools/assets.

Sources:
  * whale_happy.png / whale_sleep.png / whale_fail.png: DeepSeek Whale Pet
    (https://github.com/chenthreegold/deepseek-whale-pet, MIT, Copyright (c) 2026
    DeepSeek Whale Pet Contributors), pre-cropped 144x176 frames.
  * deepseek_whale_white.png / deepseek_whale_blue.png: DeepSeek whale mark
    rendered from the official favicon SVG (DeepSeek, used for identification).
Run: python tools/generate_assets.py
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "tools" / "assets"
RES = ROOT / "app" / "src" / "main" / "res"
NODPI = RES / "drawable-nodpi"

FONT_BOLD = "C:/Windows/Fonts/msyhbd.ttc"
FONT_REG = "C:/Windows/Fonts/msyh.ttc"


def font(size, bold=True):
    for path in ([FONT_BOLD, FONT_REG] if bold else [FONT_REG, FONT_BOLD]):
        try:
            return ImageFont.truetype(path, size)
        except OSError:
            pass
    return ImageFont.load_default()


def save_mascots():
    NODPI.mkdir(parents=True, exist_ok=True)
    # whale_happy.png / whale_sleep.png are 2-frame strips (288x176); use frame 0 only.
    mapping = {
        "whale_happy.png": "mascot_happy.png",
        "whale_sleep.png": "mascot_sleepy.png",
        "whale_fail.png": "mascot_dizzy.png",
    }
    for src, dst in mapping.items():
        im = Image.open(ASSETS / src).convert("RGBA")
        if im.width == 288 and im.height == 176:
            im = im.crop((0, 0, 144, 176))
        assert im.size == (144, 176), (src, im.size)
        im.save(NODPI / dst)
        print("mascot", NODPI / dst, im.size)
    for old in ("fish_happy.png", "fish_sleepy.png", "fish_dizzy.png"):
        p = NODPI / old
        if p.exists():
            p.unlink()
            print("removed", p)


def rounded_mask(size, radius):
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size - 1, size - 1), radius=radius, fill=255)
    return mask


def vertical_gradient(size, stops):
    """stops: list of (position 0..1, (r, g, b))"""
    w, h = size
    img = Image.new("RGB", size)
    px = img.load()
    for y in range(h):
        t = y / max(1, h - 1)
        for i in range(len(stops) - 1):
            p0, c0 = stops[i]
            p1, c1 = stops[i + 1]
            if p0 <= t <= p1:
                k = (t - p0) / max(1e-6, p1 - p0)
                col = tuple(int(round(c0[j] + (c1[j] - c0[j]) * k)) for j in range(3))
                break
        else:
            col = stops[-1][1]
        for x in range(w):
            px[x, y] = col
    return img


def blue_widget_card():
    """512x512 preview of the default 2x2 widget (must mirror the in-app renderer)."""
    s = 512
    base = vertical_gradient((s, s), [
        (0.0, (0x66, 0x80, 0xFF)),
        (0.45, (0x4D, 0x6B, 0xFE)),
        (1.0, (0x1E, 0x2E, 0x86)),
    ]).convert("RGBA")
    overlay = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)

    # Dot grid, tech texture.
    for y in range(28, s, 42):
        for x in range(28, s, 42):
            od.ellipse((x - 2, y - 2, x + 2, y + 2), fill=(255, 255, 255, 24))

    # Light bloom in the lower-right corner behind the mascot.
    glow = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((s - 270, s - 270, s + 170, s + 170), fill=(130, 155, 255, 130))
    glow = glow.filter(ImageFilter.GaussianBlur(58))
    overlay = Image.alpha_composite(overlay, glow)
    od = ImageDraw.Draw(overlay)

    # Sparkles.
    def sparkle(cx, cy, r, color, alpha=190):
        layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
        d = ImageDraw.Draw(layer)
        d.polygon([(cx, cy - r), (cx + r * 0.26, cy - r * 0.26), (cx + r, cy),
                   (cx + r * 0.26, cy + r * 0.26), (cx, cy + r),
                   (cx - r * 0.26, cy + r * 0.26), (cx - r, cy),
                   (cx - r * 0.26, cy - r * 0.26)], fill=color + (alpha,))
        return Image.alpha_composite(overlay.copy(), layer)

    card = Image.alpha_composite(base, overlay)
    for cx, cy, r, a in ((430, 300, 11, 190), (452, 330, 6, 150), (360, 320, 7, 140)):
        layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
        ImageDraw.Draw(layer).polygon(
            [(cx, cy - r), (cx + r * 0.26, cy - r * 0.26), (cx + r, cy),
             (cx + r * 0.26, cy + r * 0.26), (cx, cy + r),
             (cx - r * 0.26, cy + r * 0.26), (cx - r, cy),
             (cx - r * 0.26, cy - r * 0.26)], fill=(255, 255, 255, a))
        card = Image.alpha_composite(card, layer)

    # Mascot bottom-right, preserving aspect ratio, nearest-neighbour pixels.
    mascot = Image.open(NODPI / "mascot_happy.png").convert("RGBA")
    mh = 176
    mw = round(mh * mascot.width / mascot.height)
    mascot = mascot.resize((mw, mh), Image.Resampling.NEAREST)
    card.alpha_composite(mascot, (s - mw - 16, s - mh - 12))

    d = ImageDraw.Draw(card)
    pad = 30
    d.text((pad, 28), "DeepSeek · 余额", font=font(21, True), fill=(226, 234, 255, 245))
    d.text((pad, 60), "¥ 12.34", font=font(76, True), fill=(255, 255, 255, 255))
    d.text((pad, 168), "今日 1.2万 tokens · ¥1.20", font=font(21, False), fill=(226, 234, 255, 235))
    d.text((pad, 198), "本月 8.6万 tokens · ¥7.80", font=font(21, False), fill=(226, 234, 255, 235))
    d.text((pad, 456), "刚刚更新", font=font(18, False), fill=(226, 234, 255, 200))

    # Refresh button, placed just left of the mascot (widget reserves that space).
    rx = s - mw - 16 - 14 - 42
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    ld = ImageDraw.Draw(layer)
    ld.ellipse((rx, s - 74, rx + 42, s - 32), fill=(255, 255, 255, 46))
    cx, cy, rr = rx + 21, s - 53, 10
    ld.arc((cx - rr, cy - rr, cx + rr, cy + rr), start=-55, end=225, fill=(255, 255, 255, 235), width=3)
    import math
    ex, ey = cx + rr * math.cos(math.radians(225)), cy + rr * math.sin(math.radians(225))
    dx, dy = -math.sin(math.radians(225)), math.cos(math.radians(225))
    px, py = -dy, dx
    ld.polygon([(ex + dx * 5, ey + dy * 5), (ex + px * 5, ey + py * 5), (ex - px * 5, ey - py * 5)],
               fill=(255, 255, 255, 235))
    card = Image.alpha_composite(card, layer)
    d = ImageDraw.Draw(card)

    # Subtle inner border.
    d.rounded_rectangle((1, 1, s - 2, s - 2), radius=58, outline=(255, 255, 255, 64), width=2)

    out = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    out.paste(card, (0, 0), rounded_mask(s, 58))
    path = NODPI / "widget_preview.png"
    out.save(path)
    print("preview", path, out.size)


def inner_gradient_icon(size, round_icon=False):
    big = 4
    s = size * big
    grad = vertical_gradient((s, s), [
        (0.0, (0x6E, 0x88, 0xFF)),
        (0.5, (0x4D, 0x6B, 0xFE)),
        (1.0, (0x1C, 0x2B, 0x7E)),
    ]).convert("RGBA")
    # Soft diagonal sheen.
    sheen = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    ImageDraw.Draw(sheen).ellipse((-s * 0.35, -s * 0.45, s * 0.75, s * 0.45), fill=(255, 255, 255, 34))
    sheen = sheen.filter(ImageFilter.GaussianBlur(s * 0.04))
    grad = Image.alpha_composite(grad, sheen)

    whale = Image.open(ASSETS / "deepseek_whale_white.png").convert("RGBA")
    wsize = int(s * 0.62)
    whale = whale.resize((wsize, wsize), Image.Resampling.LANCZOS)
    # Full-bleed adaptive foregrounds are cropped to ~66% by launchers; keep this within the safe zone.
    grad.alpha_composite(whale, ((s - wsize) // 2, (s - wsize) // 2))
    icon = grad.resize((size, size), Image.Resampling.LANCZOS)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    if round_icon:
        mask = Image.new("L", (size, size), 0)
        ImageDraw.Draw(mask).ellipse((0, 0, size - 1, size - 1), fill=255)
    else:
        mask = rounded_mask(size, int(size * 0.22))
    out.paste(icon, (0, 0), mask)
    return out


def save_icons():
    # Legacy launcher PNGs.
    for name, px in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        folder = RES / ("mipmap-" + name)
        folder.mkdir(parents=True, exist_ok=True)
        inner_gradient_icon(px, False).save(folder / "ic_launcher.png")
        inner_gradient_icon(px, True).save(folder / "ic_launcher_round.png")
    # Adaptive icon foregrounds: 108dp canvas, whale occupies ~56% of the canvas (inside 66dp safe zone).
    for name, dp, scale in (("mdpi", 108, 1), ("hdpi", 108, 1.5), ("xhdpi", 108, 2),
                            ("xxhdpi", 108, 3), ("xxxhdpi", 108, 4)):
        px = int(round(dp * scale))
        layer = Image.new("RGBA", (px, px), (0, 0, 0, 0))
        whale = Image.open(ASSETS / "deepseek_whale_white.png").convert("RGBA")
        wsize = int(px * 0.58)
        whale = whale.resize((wsize, wsize), Image.Resampling.LANCZOS)
        layer.alpha_composite(whale, ((px - wsize) // 2, (px - wsize) // 2))
        folder = RES / ("drawable-" + name)
        folder.mkdir(parents=True, exist_ok=True)
        layer.save(folder / "ic_launcher_foreground.png")

    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    for fname in ("ic_launcher.xml", "ic_launcher_round.xml"):
        (anydpi / fname).write_text(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
            '    <background android:drawable="@drawable/ic_launcher_background" />\n'
            '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
            '</adaptive-icon>\n', encoding="utf-8")
    # In-app blue whale logo.
    logo = Image.open(ASSETS / "deepseek_whale_blue.png").convert("RGBA").resize((512, 512), Image.Resampling.LANCZOS)
    logo.save(NODPI / "deepseek_logo.png")
    print("icons and logo saved")


def main():
    save_mascots()
    blue_widget_card()
    save_icons()


if __name__ == "__main__":
    main()
