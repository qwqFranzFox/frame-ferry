package dev.a6300.companion.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * 仪器 skin: a rule-of-thirds grid and corner brackets over the frame. It makes
 * the viewfinder read as an instrument panel; it never intercepts touches.
 */
public final class BracketOverlay extends View {

    private final Theme theme;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public BracketOverlay(Context c, Theme t) {
        super(c);
        this.theme = t;
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float stroke = Math.max(1f, theme.dp(1));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);

        // thirds: barely there, enough to align a horizon
        paint.setColor(theme.alpha(theme.accent, 0.12f));
        for (int i = 1; i <= 2; i++) {
            float x = w * i / 3f;
            float y = h * i / 3f;
            canvas.drawLine(x, 0, x, h, paint);
            canvas.drawLine(0, y, w, y, paint);
        }

        // corner brackets at 45%, inset from the card edge
        paint.setColor(theme.alpha(theme.accent, 0.72f));
        float len = theme.dp(16);
        float in = theme.dp(9);
        float r = w - in;
        float b = h - in;
        canvas.drawLine(in, in, in + len, in, paint);
        canvas.drawLine(in, in, in, in + len, paint);
        canvas.drawLine(r - len, in, r, in, paint);
        canvas.drawLine(r, in, r, in + len, paint);
        canvas.drawLine(in, b - len, in, b, paint);
        canvas.drawLine(in, b, in + len, b, paint);
        canvas.drawLine(r - len, b, r, b, paint);
        canvas.drawLine(r, b - len, r, b, paint);
    }
}
