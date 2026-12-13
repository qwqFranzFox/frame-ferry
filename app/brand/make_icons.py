#!/usr/bin/env python3
"""Draw the Frame Ferry mark and generate the launcher / in-app assets.

The mark is a hand-drawn viewfinder frame with a transfer arrow: four corner
brackets around a frame, and an arrow crossing it from the camera side to the
phone side. It is drawn here, not scanned. The old alpha-6300 scan
(``handwriting.png``) is kept as design history and is no longer used for any
shipping asset.

Run from the repo root:  python3 app/brand/make_icons.py

Outputs (committed):
  app/res/drawable-xxxhdpi/ic_launcher_foreground.png   432x432, ink
  app/res/drawable-xxxhdpi/ic_launcher_monochrome.png   432x432, alpha only
  app/res/drawable-nodpi/brand_mark.png                 full mark, ink
  app/res/drawable-nodpi/brand_mark_small.png           small square mark

Previews (not committed):
  out/design/icon-light.png / icon-dark.png
"""
import math
import os
import random

from PIL import Image, ImageDraw

INK = (27, 23, 18)          # #1B1712, the same ink as the paper skin
CHALK = (240, 235, 223)     # #F0EBDF
SS = 4                      # supersample factor for smooth downscaling

# Full mark: a wide frame + arrow, matching the old brand slot (480x396).
FULL_W, FULL_H = 480, 396
# Small mark: square, for the 26 dp header slot.
SMALL = 192
# Adaptive icon: 108 dp canvas; the mark at 236/432 stays inside the safe zone.
CANVAS = 432
MARK_W = 268
LIFT = 2


def _jitter(points, amp, seed):
    """Resample a polyline with a low-frequency wobble + a little grain."""
    rnd = random.Random(seed)
    out = []
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        dx, dy = x1 - x0, y1 - y0
        length = math.hypot(dx, dy) or 1.0
        px, py = -dy / length, dx / length
        n = max(2, int(length / 6))
        phase = rnd.random() * math.tau
        for i in range(n):
            t = i / n
            off = amp * math.sin(t * math.tau * 1.35 + phase)
            off += rnd.uniform(-amp * 0.30, amp * 0.30)
            out.append((x0 + dx * t + px * off,
                        y0 + dy * t + py * off))
    out.append(points[-1])
    return out


def _stroke(draw, points, width, fill, seed, passes=2):
    """A wobbly, double-passed stroke with round caps."""
    for p in range(passes):
        pts = _jitter(points, width * 0.20, seed + p * 31)
        draw.line(pts, fill=fill, width=width, joint="curve")
        r = width / 2.0
        for x, y in pts[:: max(1, len(pts) // 14)]:
            draw.ellipse([x - r, y - r, x + r, y + r], fill=fill)


def _full_mark(draw, k, color):
    """Draw the frame + arrow in a 480x396 coordinate system, scaled by k."""
    def p(x, y):
        return (x * k, y * k)

    w = 18 * k
    # Four corner brackets: the arrow crosses through the open left/right sides.
    brackets = [
        [(62, 146), (62, 58), (150, 58)],
        [(330, 58), (418, 58), (418, 146)],
        [(62, 250), (62, 338), (150, 338)],
        [(330, 338), (418, 338), (418, 250)],
    ]
    for i, pts in enumerate(brackets):
        _stroke(draw, [p(*q) for q in pts], w, color, seed=11 + i * 7)

    # Transfer arrow: tail dot -> shaft -> head. The shaft stops short of
    # the head so the two do not merge into a blob at small sizes.
    _stroke(draw, [p(120, 198), p(350, 198)], w, color, seed=41)
    _stroke(draw, [p(330, 170), p(368, 198), p(330, 226)], 15 * k, color, seed=47)
    r = 9 * k
    cx, cy = p(120, 198)
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color)


def _small_mark(draw, k, color):
    """A compact square frame + arrow, readable at 26 dp."""
    def p(x, y):
        return (x * k, y * k)

    w = 13 * k
    # Rounded square, drawn as four wobbly sides.
    sides = [
        [(38, 30), (154, 30)],
        [(154, 30), (154, 162)],
        [(154, 162), (38, 162)],
        [(38, 162), (38, 30)],
    ]
    for i, pts in enumerate(sides):
        _stroke(draw, [p(*q) for q in pts], w, color, seed=71 + i * 5)

    _stroke(draw, [p(58, 96), p(136, 96)], w, color, seed=97)
    _stroke(draw, [p(112, 74), p(136, 96), p(112, 118)], w, color, seed=101)
    r = 7 * k
    cx, cy = p(58, 96)
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color)


def _render(draw_fn, w, h, color):
    img = Image.new("RGBA", (w * SS, h * SS), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    draw_fn(draw, SS, color)
    return img.resize((w, h), Image.LANCZOS)


def _launcher(mark, out):
    canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    mh = round(MARK_W * mark.height / mark.width)
    scaled = mark.resize((MARK_W, mh), Image.LANCZOS)
    canvas.alpha_composite(scaled, ((CANVAS - MARK_W) // 2,
                                    (CANVAS - mh) // 2 - LIFT))
    canvas.save(out)


def _preview(mark, bg_top, bg_bottom, out, size=512):
    full = Image.new("RGB", (CANVAS, CANVAS), bg_top)
    d = ImageDraw.Draw(full)
    for y in range(CANVAS):
        t = y / (CANVAS - 1)
        d.line([(0, y), (CANVAS, y)],
               fill=tuple(int(bg_top[i] + (bg_bottom[i] - bg_top[i]) * t)
                          for i in range(3)))
    full = full.convert("RGBA")
    mh = round(MARK_W * mark.height / mark.width)
    scaled = mark.resize((MARK_W, mh), Image.LANCZOS)
    full.alpha_composite(scaled, ((CANVAS - MARK_W) // 2,
                                  (CANVAS - mh) // 2 - LIFT))
    crop = round(CANVAS * 72 / 108)
    left = (CANVAS - crop) // 2
    full = full.crop((left, left, left + crop, left + crop)).resize(
        (size, size), Image.LANCZOS)
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size - 1, size - 1], fill=255)
    full.putalpha(mask)
    full.save(out)


def main():
    full = _render(_full_mark, FULL_W, FULL_H, INK + (255,))
    small = _render(_small_mark, SMALL, SMALL, INK + (255,))

    full.save("app/res/drawable-nodpi/brand_mark.png")
    small.save("app/res/drawable-nodpi/brand_mark_small.png")

    _launcher(full, "app/res/drawable-xxxhdpi/ic_launcher_foreground.png")
    mono = _render(_full_mark, FULL_W, FULL_H, (255, 255, 255, 255))
    _launcher(mono, "app/res/drawable-xxxhdpi/ic_launcher_monochrome.png")

    os.makedirs("out/design", exist_ok=True)
    _preview(full, (247, 242, 231), (233, 225, 210), "out/design/icon-light.png")
    _preview(full, (26, 30, 34), (12, 15, 18), "out/design/icon-dark.png")
    print("icons written")


if __name__ == "__main__":
    main()
