#!/usr/bin/env python3
"""Turn the handwritten alpha-6300 scan into app assets.

Source: app/brand/handwriting.png (a photo of the mark on paper).
The paper is removed by turning luminance into alpha; the strokes keep their
grain. Run from the repo root:  python3 app/brand/make_icons.py

Outputs (committed):
  app/res/drawable-xxxhdpi/ic_launcher_foreground.png   432x432, ink
  app/res/drawable-xxxhdpi/ic_launcher_monochrome.png   432x432, alpha only
  app/res/drawable-nodpi/brand_hand.png                 full mark, ink
  app/res/drawable-nodpi/brand_alpha.png                the alpha glyph alone

Previews (not committed):
  out/design/icon-light.png / icon-dark.png
"""
import os

from PIL import Image, ImageDraw

SRC = "app/brand/handwriting.png"
INK = (27, 23, 18)          # #1B1712, the same ink as the paper skin
CHALK = (240, 235, 223)     # #F0EBDF

# Ink bbox in the scan, measured once (x0, y0, x1, y1). Keeping it explicit
# makes the script deterministic even if PIL versions differ.
INK_BOX = (295, 292, 672, 603)
ALPHA_BOX = (397, 292, 546, 443)

# Adaptive icon: 108dp canvas, the mark at 236/432 of it (well inside the
# 72dp safe zone), lifted 4px for optical centring.
CANVAS = 432
MARK_W = 236
LIFT = 4


def ink_alpha(img):
    """White paper -> 0, pencil -> ~1. Luminance, with the core firmed up."""
    grey = img.convert("L")
    alpha = Image.new("L", grey.size)
    gp, ap = grey.load(), alpha.load()
    for y in range(grey.size[1]):
        for x in range(grey.size[0]):
            v = (245 - gp[x, y]) / (245 - 60)
            v = max(0.0, min(1.0, v)) ** 0.85
            ap[x, y] = int(v * 255)
    return alpha


def tinted(alpha, rgb):
    out = Image.new("RGBA", alpha.size, rgb + (0,))
    out.putalpha(alpha)
    return out


def scaled(mark, width):
    h = round(mark.height * width / mark.width)
    return mark.resize((width, h), Image.LANCZOS)


def launcher_foreground(mark_rgba, out):
    canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    canvas.alpha_composite(scaled(mark_rgba, MARK_W),
                           ((CANVAS - MARK_W) // 2, (CANVAS - scaled(mark_rgba, MARK_W).height) // 2 - LIFT))
    canvas.save(out)


def preview(mark_rgba, bg_top, bg_bottom, out, size=512, shape="circle"):
    """What the launcher mask will actually show, on paper / slate."""
    full = Image.new("RGB", (CANVAS, CANVAS), bg_top)
    d = ImageDraw.Draw(full)
    for y in range(CANVAS):
        t = y / (CANVAS - 1)
        d.line([(0, y), (CANVAS, y)],
               fill=tuple(int(bg_top[i] + (bg_bottom[i] - bg_top[i]) * t) for i in range(3)))
    full = full.convert("RGBA")
    mark = scaled(mark_rgba, MARK_W)
    full.alpha_composite(mark, ((CANVAS - mark.width) // 2,
                                (CANVAS - mark.height) // 2 - LIFT))
    crop = round(CANVAS * 72 / 108)
    left = (CANVAS - crop) // 2
    full = full.crop((left, left, left + crop, left + crop)).resize((size, size), Image.LANCZOS)
    mask = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(mask)
    if shape == "circle":
        md.ellipse([0, 0, size - 1, size - 1], fill=255)
    else:
        md.rounded_rectangle([0, 0, size - 1, size - 1], radius=int(size * .28), fill=255)
    full.putalpha(mask)
    full.save(out)


def main():
    src = Image.open(SRC)
    full_alpha = ink_alpha(src.crop(INK_BOX))
    glyph_alpha = ink_alpha(src.crop(ALPHA_BOX))

    hand = tinted(full_alpha, INK)
    glyph = tinted(glyph_alpha, INK)
    # 480/192 px is still >2x the largest in-app use (124 dp), at a fraction
    # of the bytes: these are tiny marks, not wallpapers.
    hand.resize((480, round(480 * hand.height / hand.width)), Image.LANCZOS) \
        .save("app/res/drawable-nodpi/brand_hand.png")
    glyph.resize((192, round(192 * glyph.height / glyph.width)), Image.LANCZOS) \
        .save("app/res/drawable-nodpi/brand_alpha.png")

    launcher_foreground(tinted(full_alpha, INK),
                        "app/res/drawable-xxxhdpi/ic_launcher_foreground.png")
    launcher_foreground(tinted(full_alpha, (0, 0, 0)),
                        "app/res/drawable-xxxhdpi/ic_launcher_monochrome.png")

    os.makedirs("out/design", exist_ok=True)
    preview(tinted(full_alpha, INK), (247, 242, 231), (233, 225, 210),
            "out/design/icon-light.png")
    preview(tinted(full_alpha, CHALK), (26, 30, 34), (12, 15, 18),
            "out/design/icon-dark.png")
    print("icons written")


if __name__ == "__main__":
    main()
