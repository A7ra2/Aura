package com.aura.app;
import android.content.Context;
import android.graphics.*;
import android.view.View;
final class Ring extends View {
    private final float frac; private final int color, track;
    Ring(Context c, float frac, int color, int track){super(c);this.frac=Math.max(0,Math.min(1,frac));this.color=color;this.track=track;}
    protected void onDraw(Canvas c){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(18);p.setStrokeCap(Paint.Cap.ROUND);
        RectF r=new RectF(14,14,getWidth()-14,getHeight()-14);
        p.setColor(track);c.drawArc(r,-90,360,false,p);
        p.setColor(color);c.drawArc(r,-90,360*frac,false,p);
    }
}
