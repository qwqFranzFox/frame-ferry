package dev.a6300.companion.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * A hand-drawn rule: a wandering line instead of a hairline. Used for the
 * sketch skins' section headers and the nav underline.
 */
public final class SketchRule extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int color;

    public SketchRule(Context c, int color) {
        super(c);
        this.color = color;
        setWillNotDraw(false);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setColor(int color) {
        if (this.color == color) return;
        this.color = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float stroke = Math.max(1f, getResources().getDisplayMetrics().density * 1.2f);
        float amp = Math.max(0.6f, getResources().getDisplayMetrics().density * 0.9f);
        float mid = h / 2f;
        paint.setStrokeWidth(stroke);
        paint.setColor(color);
        canvas.drawPath(wavy(w, mid, amp, stroke), paint);
        paint.setStrokeWidth(Math.max(0.7f, stroke * 0.55f));
        paint.setColor(withAlpha(color, 0.4f));
        canvas.save();
        canvas.translate(0, stroke * 0.9f);
        canvas.drawPath(wavy(w, mid, amp, stroke), paint);
        canvas.restore();
    }

    private static Path wavy(float w, float y, float amp, float stroke) {
        Path p = new Path();
        int n = Math.max(3, (int) (w / 11f));
        p.moveTo(stroke, y);
        for (int i = 1; i <= n; i++) {
            float x = i * w / n;
            float wobble = (float) Math.sin(i * 1.35f) * amp;
            p.lineTo(x, y + wobble);
        }
        return p;
    }

    private static int withAlpha(int c, float f) {
        return ((int) (android.graphics.Color.alpha(c) * f) << 24) | (c & 0x00FFFFFF);
    }
}
