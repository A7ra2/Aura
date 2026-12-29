package com.aura.app;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.widget.TextView;

/** A status line with a light that sweeps across the letters. */
final class Shimmer extends TextView {
    private final Matrix move = new Matrix();
    private final int base, light;
    private LinearGradient sweep;

    Shimmer(Context c, String text, int base, int light) {
        super(c);
        this.base = base;
        this.light = light;
        setText(text);
        setTextSize(14);
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float band = Math.max(1, w / 2f);
        sweep = new LinearGradient(0, 0, band, 0, new int[]{base, light, base}, null, Shader.TileMode.CLAMP);
        getPaint().setShader(sweep);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (sweep != null) {
            float at = SystemClock.uptimeMillis() % 1600 / 1600f;
            move.setTranslate(at * getWidth() * 1.5f - getWidth() / 2f, 0);
            sweep.setLocalMatrix(move);
        }
        super.onDraw(canvas);
        postInvalidateOnAnimation();
    }
}
