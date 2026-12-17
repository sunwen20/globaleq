# -*- coding: utf-8 -*-
import os
from PIL import Image, ImageDraw, ImageFilter

S = 1024
N = S * 2
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}

BARS = 7
HEIGHTS = [0.36, 0.58, 0.86, 0.52, 1.00, 0.70, 0.44]

BG_TL = (10, 16, 34)
BG_BR = (34, 18, 58)
CYAN = (45, 212, 191)
VIOLET = (139, 92, 246)


def lerp(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def diag_gradient(size, c1, c2):
    img = Image.new("RGB", (1, size))
    d = ImageDraw.Draw(img)
    for y in range(size):
        d.point((0, y), lerp(c1, c2, y / (size - 1.0)))
    return img.resize((size, size), Image.BILINEAR)


def build(out_dir):
    base = diag_gradient(N, BG_TL, BG_BR).convert("RGB")

    tile = int(N * 0.62)
    x0 = (N - tile) // 2
    y0 = (N - tile) // 2
    r = int(tile * 0.26)

    shadow = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    sd.rounded_rectangle([x0 - int(tile * 0.02), y0 + int(tile * 0.05),
                          x0 + tile + int(tile * 0.02), y0 + tile + int(tile * 0.09)],
                         radius=r, fill=(4, 4, 16, 210))
    shadow = shadow.filter(ImageFilter.GaussianBlur(int(tile * 0.05)))
    base = Image.alpha_composite(base.convert("RGBA"), shadow).convert("RGB")

    inner = tile * 0.72
    bx = x0 + (tile - inner) / 2.0
    gapRatio = 0.62
    bw = inner / (BARS + (BARS - 1) * gapRatio)
    gap = bw * gapRatio
    maxh = tile * 0.50
    cy = N / 2.0

    mask = Image.new("L", (N, N), 0)
    md = ImageDraw.Draw(mask)
    for i in range(BARS):
        h = maxh * HEIGHTS[i]
        left = bx + i * (bw + gap)
        md.rounded_rectangle([left, cy - h / 2.0, left + bw, cy + h / 2.0],
                             radius=bw / 2.0, fill=255)

    color = Image.new("RGB", (N, N), (0, 0, 0))
    cd = ImageDraw.Draw(color)
    for i in range(BARS):
        c = lerp(CYAN, VIOLET, i / (BARS - 1.0))
        h = maxh * HEIGHTS[i]
        left = bx + i * (bw + gap)
        cd.rounded_rectangle([left - bw, cy - h / 2.0 - bw, left + 2 * bw, cy + h / 2.0 + bw],
                             radius=bw, fill=c)
    color = color.filter(ImageFilter.GaussianBlur(int(N * 0.0015)))
    glow_col = color.filter(ImageFilter.GaussianBlur(int(N * 0.022)))

    bars = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    bars.paste(color, (0, 0), mask)
    bars.paste(glow_col, (0, 0), mask.filter(ImageFilter.GaussianBlur(int(N * 0.01))))
    base = Image.alpha_composite(base.convert("RGBA"), bars).convert("RGB")

    out = base.resize((S, S), Image.LANCZOS)

    root = os.path.join(out_dir, "app", "src", "main", "res")
    for name, px in SIZES.items():
        d = os.path.join(root, "mipmap-" + name)
        os.makedirs(d, exist_ok=True)
        out.resize((px, px), Image.LANCZOS).save(os.path.join(d, "ic_launcher.png"))
    os.makedirs(os.path.join(out_dir, "out"), exist_ok=True)
    out.save(os.path.join(out_dir, "out", "icon.png"))
    return out


if __name__ == "__main__":
    build(".")
    print("icon ok")
