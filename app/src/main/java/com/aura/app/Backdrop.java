package com.aura.app;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.Random;

/** Slow moving scenery behind every screen, different for each theme. */
final class Backdrop extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[][] dots = new float[60][3];
    private final RectF oval = new RectF();
    private final int theme, color;
    private final float unit;
    private RadialGradient nebulaA, nebulaB;

    Backdrop(Context c, int theme, int color) {
        super(c);
        this.theme = theme;
        this.color = color;
        unit = c.getResources().getDisplayMetrics().density;
        Random random = new Random(7);
        for (float[] d : dots) for (int i = 0; i < 3; i++) d[i] = random.nextFloat();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        nebulaA = new RadialGradient(w * .15f, h * .25f, Math.max(1, w * .8f), 0x558E44EC, 0x008E44EC, Shader.TileMode.CLAMP);
        nebulaB = new RadialGradient(w * .9f, h * .7f, Math.max(1, w * .9f), 0x337C3AED, 0x007C3AED, Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float t = SystemClock.uptimeMillis() % 600000 / 1000f;
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        boolean galaxy = theme == 7, stars = galaxy || theme == 5 || theme == 6;
        if (galaxy) {
            paint.setColor(Color.BLACK);
            paint.setShader(nebulaA);
            c.drawRect(0, 0, w, h, paint);
            paint.setShader(nebulaB);
            c.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
        }
        if (galaxy) { // flowing cosmic waves + leaf, like the reference
            Path path = new Path();
            paint.setColor(0xFF4C1D95); paint.setAlpha(120);
            path.moveTo(0, 0); path.lineTo(w * .62f, 0);
            path.cubicTo(w * .45f, h * .10f, w * .18f, h * .06f, 0, h * .20f); path.close();
            c.drawPath(path, paint);
            paint.setAlpha(65);
            path.reset(); path.moveTo(0, 0); path.lineTo(w * .80f, 0);
            path.cubicTo(w * .56f, h * .15f, w * .22f, h * .10f, 0, h * .28f); path.close();
            c.drawPath(path, paint);
            paint.setColor(0xFF5B21B6); paint.setAlpha(110);
            path.reset(); path.moveTo(w, h * .56f);
            path.cubicTo(w * .72f, h * .72f, w * .86f, h * .88f, w * .54f, h);
            path.lineTo(w, h); path.close(); c.drawPath(path, paint);
            paint.setColor(0xFF7C3AED); paint.setAlpha(55);
            path.reset(); path.moveTo(w, h * .70f);
            path.cubicTo(w * .80f, h * .82f, w * .90f, h * .92f, w * .68f, h);
            path.lineTo(w, h); path.close(); c.drawPath(path, paint);
            paint.setColor(0xFF3B1470); paint.setAlpha(90);
            path.reset(); path.moveTo(0, h * .84f);
            path.cubicTo(w * .25f, h * .90f, w * .30f, h * .96f, w * .44f, h);
            path.lineTo(0, h); path.close(); c.drawPath(path, paint);
            paint.setAlpha(255);
            leaf(c, w * .99f, h * .64f, w * .30f, -35);
        }
        int count = galaxy ? 45 : stars ? 35 : 18;
        for (int i = 0; i < count; i++) {
            float[] d = dots[i];
            float x = d[0] * w, y = d[1] * h, size = (2 + d[2] * 5) * unit;
            if (stars) {
                paint.setColor(Color.WHITE);
                paint.setAlpha((int) (40 + 150 * Math.abs(Math.sin(t * (.4 + d[2]) + i))));
                c.drawCircle(x, (y + t * d[2] * 4 * unit) % h, size * (theme == 6 ? .2f : .3f), paint);
                continue;
            }
            paint.setColor(color);
            paint.setAlpha(45);
            // ocean and sunset rise, leaves and petals fall
            boolean falls = theme == 2 || theme == 4;
            float travel = (d[1] + t * (.012f + d[2] * .025f)) % 1f;
            y = (falls ? travel : 1 - travel) * (h + 40 * unit) - 20 * unit;
            x += (float) Math.sin(t * .6f + i) * 18 * unit;
            if (falls) {
                c.save();
                c.rotate(t * 25 + i * 40, x, y);
                oval.set(x - size * 1.6f, y - size * .8f, x + size * 1.6f, y + size * .8f);
                c.drawOval(oval, paint);
                c.restore();
            } else {
                if (theme == 0) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(1.5f * unit);
                    paint.setAlpha(80);
                }
                c.drawCircle(x, y, size * (theme == 3 ? 3 : 1.4f), paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
        if (galaxy) { // a shooting star every few seconds
            float p = (t % 6) / 1.2f;
            if (p < 1) {
                float x = w * (.9f - p * .7f), y = h * (.1f + p * .25f);
                paint.setStrokeWidth(2 * unit);
                for (int i = 0; i < 8; i++) {
                    paint.setColor(Color.WHITE);
                    paint.setAlpha((int) ((1 - p) * (200 - i * 24)));
                    c.drawLine(x + i * 9 * unit, y - i * 4 * unit, x + (i + 1) * 9 * unit, y - (i + 1) * 4 * unit, paint);
                }
            }
        }
        postInvalidateDelayed(33);
    }

    private void leaf(Canvas c, float x, float y, float len, float deg) {
        c.save(); c.translate(x, y); c.rotate(deg);
        Path p = new Path();
        p.moveTo(0, 0);
        p.quadTo(len * .45f, -len * .42f, len, 0);
        p.quadTo(len * .45f, len * .42f, 0, 0);
        paint.setStyle(Paint.Style.FILL); paint.setColor(0xFF6D28D9); paint.setAlpha(46);
        c.drawPath(p, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(2 * unit); paint.setAlpha(60);
        c.drawLine(0, 0, len * .92f, 0, paint);
        paint.setStyle(Paint.Style.FILL); paint.setAlpha(255);
        c.restore();
    }
}
