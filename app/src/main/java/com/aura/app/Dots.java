package com.aura.app;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Waiting animation: orbiting dots while thinking, a turning globe while searching. */
final class Dots extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final boolean web;

    Dots(Context c, int color, boolean web) {
        super(c);
        this.web = web;
        paint.setColor(color);
        setContentDescription(web ? "Searching the web" : "Thinking");
    }

    @Override protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) * .8f;
        float t = SystemClock.uptimeMillis() % 100000 / 1000f;
        if (web) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(r * .12f);
            paint.setAlpha(255);
            canvas.drawCircle(cx, cy, r, paint);
            canvas.drawLine(cx - r, cy, cx + r, cy, paint);
            for (int i = 0; i < 2; i++) {
                float w = r * Math.abs((float) Math.cos(t * 2 + i * 1.57));
                oval.set(cx - w, cy - r, cx + w, cy + r);
                canvas.drawOval(oval, paint);
            }
        } else {
            paint.setStyle(Paint.Style.FILL);
            float pulse = (float) (1 + Math.sin(t * 4)) / 2;
            paint.setAlpha(255);
            canvas.drawCircle(cx, cy, r * (.22f + .14f * pulse), paint);
            for (int i = 0; i < 3; i++) {
                double angle = t * 3.2 + i * 2.094;
                paint.setAlpha(110 + i * 70);
                canvas.drawCircle(cx + (float) Math.cos(angle) * r * .8f, cy + (float) Math.sin(angle) * r * .8f, r * .15f, paint);
            }
        }
        postInvalidateOnAnimation();
    }
}
