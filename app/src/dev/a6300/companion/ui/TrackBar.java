package dev.a6300.companion.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * The transfer track. 暗房 draws a rounded bar, 印相 a square rule and 仪器 a
 * segmented one -- the segmented bar is the clearest of the three at a glance,
 * which is why it is worth its own draw path.
 */
public final class TrackBar extends View {

    private static final int SEGMENTS = 24;

    private final Theme theme;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float fraction;

    public TrackBar(Context c, Theme t) {
        super(c);
        this.theme = t;
        setWillNotDraw(false);
    }

    public void setFraction(float f) {
        float clamped = Math.max(0f, Math.min(1f, f));
        if (Math.abs(clamped - fraction) < 0.001f) return;
        fraction = clamped;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (theme.style.segmented) {
            drawSegments(canvas, w, h);
            return;
        }
        if (theme.style.sketch) {
            drawSketch(canvas, w, h);
            return;
        }
        float r = theme.style.is(Style.Kind.DARKROOM) ? h / 2f : 0f;
        paint.setColor(theme.line);
        canvas.drawRoundRect(0, 0, w, h, r, r, paint);
        if (fraction > 0f) {
            paint.setColor(theme.accent);
            canvas.drawRoundRect(0, 0, Math.max(h, w * fraction), h, r, r, paint);
        }
    }

    /** A pencil line that does not quite reach the ruler. */
    private void drawSketch(Canvas canvas, float w, float h) {
        float stroke = Math.max(1.4f, theme.dp(1.4f));
        float amp = Math.max(0.7f, theme.dp(0.8f));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(stroke);
        paint.setColor(theme.line);
        canvas.drawPath(wavy(w, h, amp), paint);
        if (fraction > 0f) {
            paint.setColor(theme.accent);
            canvas.drawPath(wavy(w * fraction, h, amp), paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private static android.graphics.Path wavy(float w, float h, float amp) {
        android.graphics.Path p = new android.graphics.Path();
        if (w <= 0) return p;
        float mid = h / 2f;
        int n = Math.max(3, (int) (w / 12f));
        p.moveTo(1f, mid);
        for (int i = 1; i <= n; i++) {
            p.lineTo(i * w / n, mid + (float) Math.sin(i * 1.3f) * amp);
        }
        return p;
    }

    private void drawSegments(Canvas canvas, float w, float h) {
        float gap = Math.max(1f, theme.dp(2));
        float seg = (w - gap * (SEGMENTS - 1)) / SEGMENTS;
        if (seg <= 0f) return;
        int lit = (int) Math.ceil(fraction * SEGMENTS - 0.0001f);
        for (int i = 0; i < SEGMENTS; i++) {
            paint.setColor(i < lit ? theme.accent : theme.line);
            float left = i * (seg + gap);
            canvas.drawRect(left, 0, left + seg, h, paint);
        }
    }
}
