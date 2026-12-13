package dev.a6300.companion.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * A strip of sprocket holes -- the rule that separates frames on the contact
 * sheet. Purely decorative: it carries no information the text does not.
 */
public final class Sprocket extends View {

    private final Theme theme;
    private final Paint paint = new Paint();

    public Sprocket(Context c, Theme t) {
        super(c);
        this.theme = t;
        setWillNotDraw(false);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float dash = theme.dp(7);
        float gap = theme.dp(9);
        float thickness = Math.max(1f, theme.dp(1));
        float top = h / 2f - thickness / 2f;
        paint.setColor(theme.alpha(theme.text, 0.22f));
        for (float x = 0; x < w; x += dash + gap) {
            canvas.drawRect(x, top, Math.min(x + dash, w), top + thickness, paint);
        }
    }
}
