package dev.a6300.companion.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Hand-drawn box for the sketch skins: a flat fill plus a slightly wobbly
 * double ink stroke. Deterministic (same bounds, same line), so nothing
 * shimmers while scrolling. Used by {@link Theme#round} when the skin says
 * {@code sketch}.
 */
public final class SketchBox extends Drawable {

    private final int fillColor;
    private final int strokeColor;
    private final float strokePx;
    private final float radiusPx;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    private Path path;
    private Rect cachedFor;

    public SketchBox(int fillColor, int strokeColor, float strokePx, float radiusPx) {
        this.fillColor = fillColor;
        this.strokeColor = strokeColor;
        this.strokePx = Math.max(0f, strokePx);
        this.radiusPx = Math.max(0f, radiusPx);
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;

        if (Color.alpha(fillColor) != 0) {
            fill.setColor(fillColor);
            float r = Math.min(radiusPx, Math.min(b.width(), b.height()) / 2f);
            box.set(b);
            canvas.drawRoundRect(box, r, r, fill);
        }
        if (Color.alpha(strokeColor) == 0 || strokePx <= 0 || b.width() < 4 || b.height() < 4) {
            return;
        }
        if (path == null || !b.equals(cachedFor)) {
            path = build(b, strokePx);
            cachedFor = new Rect(b);
        }
        if (path == null) return;

        // first pass: the confident line
        ink.setStrokeWidth(strokePx);
        ink.setColor(strokeColor);
        canvas.drawPath(path, ink);

        // second pass: the pencil that did not quite follow, slightly offset
        float offset = Math.max(0.6f, strokePx * 0.55f);
        ink.setStrokeWidth(Math.max(0.8f, strokePx * 0.55f));
        ink.setColor(withAlpha(strokeColor, 0.42f));
        canvas.save();
        canvas.translate(offset, -offset * 0.8f);
        canvas.drawPath(path, ink);
        canvas.restore();
    }

    private static int withAlpha(int color, float f) {
        int a = (int) (Color.alpha(color) * f);
        return (a << 24) | (color & 0x00FFFFFF);
    }

    /** A rounded rectangle whose edges wander by about a pixel. */
    private Path build(Rect b, float stroke) {
        float amp = Math.max(0.7f, stroke * 0.7f);
        float inset = stroke * 0.5f + amp + 1f;
        float l = b.left + inset;
        float t = b.top + inset;
        float r = b.right - inset;
        float bt = b.bottom - inset;
        if (r - l < 2f || bt - t < 2f) return null;

        float rad = Math.min(radiusPx, Math.min(r - l, bt - t) / 2f);
        Path p = new Path();
        p.moveTo(l + rad, t);
        edge(p, l + rad, t, r - rad, t, 0, 1, amp, 0.0f);
        arc(p, r - rad, t + rad, rad, -90, 0, amp, 0.0f);
        edge(p, r, t + rad, r, bt - rad, 1, 0, amp, 1.7f);
        arc(p, r - rad, bt - rad, rad, 0, 90, amp, 1.7f);
        edge(p, r - rad, bt, l + rad, bt, 0, -1, amp, 3.1f);
        arc(p, l + rad, bt - rad, rad, 90, 180, amp, 3.1f);
        edge(p, l, bt - rad, l, t + rad, -1, 0, amp, 4.4f);
        arc(p, l + rad, t + rad, rad, 180, 270, amp, 4.4f);
        p.close();
        return p;
    }

    private static void edge(Path p, float x0, float y0, float x1, float y1,
                             float nx, float ny, float amp, float phase) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = (float) Math.hypot(dx, dy);
        if (len <= 0.5f) return;
        int n = Math.max(1, (int) (len / 16f));
        for (int i = 1; i <= n; i++) {
            float u = i / (float) n;
            // taper at both ends so corners stay where the arcs put them
            float wander = (float) Math.sin(u * len / 24f + phase) * amp
                    * (float) Math.sin(Math.PI * u);
            p.lineTo(x0 + dx * u + nx * wander, y0 + dy * u + ny * wander);
        }
    }

    private static void arc(Path p, float cx, float cy, float rad,
                            float fromDeg, float toDeg, float amp, float phase) {
        int n = 4;
        for (int i = 1; i <= n; i++) {
            double a = Math.toRadians(fromDeg + (toDeg - fromDeg) * i / (double) n);
            float rr = rad + (float) Math.sin(i * 2.1f + phase) * amp;
            p.lineTo(cx + rr * (float) Math.cos(a), cy + rr * (float) Math.sin(a));
        }
    }

    @Override
    public void setAlpha(int alpha) {
        fill.setAlpha(alpha);
        ink.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        fill.setColorFilter(colorFilter);
        ink.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return android.graphics.PixelFormat.TRANSLUCENT;
    }
}
