package com.aura.app;

import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Hollow water ring like the reference: thick track, lavender progress, text inside. */
final class Wave extends View {
    private final MainActivity a;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final float target; final String big, small; long last;
    Wave(MainActivity a, float progress, String big, String small) {
        super(a); this.a = a; target = Math.min(1, progress); this.big = big; this.small = small;
    }
    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(cx, cy) - a.dp(10);
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 16 : Math.min(48, now - last); last = now;
        a.shown += (target - a.shown) * (1 - (float) Math.exp(-dt / 350f));
        RectF rect = new RectF(cx - r, cy - r, cx + r, cy + r);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(a.dp(11)); p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(a.theme == 7 ? 0xFF2A1658 : a.tint());
        c.drawArc(rect, -90, 360, false, p);
        p.setColor(a.theme == 7 ? 0xFFC4A6FF : a.accent());
        c.drawArc(rect, -90, Math.max(4, 360 * a.shown), false, p);
        p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER);
        p.setColor(a.ink()); p.setFakeBoldText(true); p.setTextSize(a.dp(44));
        c.drawText(big, cx, cy + a.dp(6), p);
        p.setFakeBoldText(false); p.setTextSize(a.dp(16)); p.setColor(a.muted());
        c.drawText(small, cx, cy + a.dp(36), p);
        if (Math.abs(target - a.shown) > 0.002f) postInvalidateOnAnimation();
    }
}
