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
        (0.0, (0x62, 0x7D, 0xFE)),
        (0.45, (0x4D, 0x6B, 0xFE)),
        (1.0, (0x25, 0x35, 0x89)),
    ]).convert("RGBA")
    overlay = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)

    # Mirrors WidgetRenderer: all geometry derives from a 140-unit virtual square.
    u = s / 140.0
    spacing = 140.0 * 0.085 * u
    dot_r = max(140.0 * 0.0062 * u, 0.6 * u)
    dy = spacing * 0.55
    while dy < s:
        dx = spacing * 0.55
        while dx < s:
            od.ellipse((dx - dot_r, dy - dot_r, dx + dot_r, dy + dot_r), fill=(255, 255, 255, 24))
            dx += spacing
        dy += spacing

    # Mascot rect (same formula as mascotRectFor()).
    mh = min(140.0 * 0.36, 140.0 * 0.55) * u
    mw = mh * (144.0 / 176.0)
    mx1 = s - s * 0.035
    mb = s - s * 0.03
    mx0 = mx1 - mw
    my0 = mb - mh
    mcx, mcy = (mx0 + mx1) / 2.0, (my0 + mb) / 2.0
    glow_r = 140.0 * 0.55 * u

    # Radial glow centred on the mascot: mix(base, white, .55) with alpha 95 -> 0.
    glow = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    grad = Image.radial_gradient("L").resize((int(glow_r * 2), int(glow_r * 2)))
    grad = grad.point(lambda v: int(95 * (255 - v) / 255))
    disc = Image.new("RGBA", grad.size, (175, 188, 254, 0))
    disc.putalpha(grad)
    glow.alpha_composite(disc, (int(mcx - glow_r), int(mcy - glow_r)))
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
    sp1 = 140.0 * 0.034 * u
    sp2 = 140.0 * 0.019 * u
    sparkles = (
        (mx0 + mw * 0.02, my0 - mh * 0.05, sp1, 85),
        (mx0 + mw * 0.62, my0 - mh * 0.18, sp2, 85),
    )
    for cx, cy, r, a in sparkles:
        layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
        ImageDraw.Draw(layer).polygon(
            [(cx, cy - r), (cx + r * 0.26, cy - r * 0.26), (cx + r, cy),
             (cx + r * 0.26, cy + r * 0.26), (cx, cy + r),
             (cx - r * 0.26, cy + r * 0.26), (cx - r, cy),
             (cx - r * 0.26, cy - r * 0.26)], fill=(255, 255, 255, a))
        layer = layer.filter(ImageFilter.GaussianBlur(0.4))
        card = Image.alpha_composite(card, layer)

    # Mascot bottom-right, preserving aspect ratio, nearest-neighbour pixels.
    mascot = Image.open(NODPI / "mascot_happy.png").convert("RGBA")
    mascot_px = mascot.resize((max(1, round(mw)), max(1, round(mh))), Image.Resampling.NEAREST)
    card.alpha_composite(mascot_px, (round(mx0), round(my0)))

    # Text, matching WidgetRenderer's virtual-dp layout and palette.
    text_layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    shadow_layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    td = ImageDraw.Draw(text_layer)
    sd = ImageDraw.Draw(shadow_layer)
    left = 12.0 * u
    items = [
        (9.0, 9.0, "DeepSeek · 余额", True, (247, 250, 255, 217)),
        (24.0, 29.0, "¥ 12.34", True, (247, 250, 255, 255)),
        (62.0, 10.0, "今日 1.2万 tokens · ¥1.20", False, (247, 250, 255, 217)),
        (76.0, 10.0, "本月 8.6万 tokens · ¥7.80", False, (247, 250, 255, 217)),
        (140.0 - 7.0 - 10.8, 9.0, "刚刚更新", False, (247, 250, 255, 179)),
    ]
    for top_dp, size_sp, text, bold, fill in items:
        fnt = font(max(1, round(size_sp * u)), bold)
        x = left
        y = top_dp * u
        sd.text((x, y + 0.8 * u), text, font=fnt, fill=(0, 0, 0, 85))
        td.text((x, y), text, font=fnt, fill=fill)
    shadow_layer = shadow_layer.filter(ImageFilter.GaussianBlur(1.6 * u * 0.5))
    card = Image.alpha_composite(card, shadow_layer)
    card = Image.alpha_composite(card, text_layer)

    # Refresh button, placed just left of the mascot (widget reserves that space).
    footer_reserve = mh * (144.0 / 176.0) + 140.0 * 0.03 * u
    cx = s - (10.0 + footer_reserve / u + 13.0) * u
    cy = s - (7.0 + 13.0) * u
    r = 13.0 * u
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    ld = ImageDraw.Draw(layer)
    ld.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(255, 255, 255, 46))
    rr = r * 0.42
    arc_w = max(1, round(1.9 * u))
    ld.arc((cx - rr, cy - rr, cx + rr, cy + rr), start=-55, end=195, fill=(247, 250, 255, 217), width=arc_w)
    import math
    end_deg = -55.0 + 250.0
    ex = cx + rr * math.cos(math.radians(end_deg))
    ey = cy + rr * math.sin(math.radians(end_deg))
    tx, ty = -math.sin(math.radians(end_deg)), math.cos(math.radians(end_deg))
    rx_, ry_ = math.cos(math.radians(end_deg)), math.sin(math.radians(end_deg))
    head_len, head_half = 2.4 * u, 2.1 * u
    ld.polygon([
        (ex + tx * 1.2 * u, ey + ty * 1.2 * u),
        (ex - tx * head_len + rx_ * head_half, ey - ty * head_len + ry_ * head_half),
        (ex - tx * head_len - rx_ * head_half, ey - ty * head_len - ry_ * head_half),
    ], fill=(247, 250, 255, 217))
    card = Image.alpha_composite(card, layer)
    d = ImageDraw.Draw(card)

    # Subtle inner border (1 virtual dp, white alpha 42).
    radius = 22.0 * u
    inset = 0.5 * u
    d.rounded_rectangle((inset, inset, s - inset, s - inset), radius=radius, outline=(255, 255, 255, 42), width=max(1, round(u)))

    out = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    out.paste(card, (0, 0), rounded_mask(s, round(radius)))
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
