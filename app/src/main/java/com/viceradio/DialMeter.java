package com.viceradio;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** An ornamental preset scale, not an RF frequency readout. */
final class DialMeter extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private float needle=.5f;
    private int hue=0xffff6fac;
    private boolean active;
    private ValueAnimator motion;

    DialMeter(Context c) { super(c); density=c.getResources().getDisplayMetrics().density; setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }

    void show(int slot,int count,int color,boolean isActive) {
        hue=color; active=isActive;
        float point=slot<0?.5f:count<2?.5f:.09f+.82f*slot/(count-1f);
        if(Math.abs(point-needle)>.003f) {
            if(motion!=null) motion.cancel();
            motion=ValueAnimator.ofFloat(needle,point); motion.setDuration(370);
            motion.setInterpolator(new DecelerateInterpolator());
            motion.addUpdateListener(a->{needle=(float)a.getAnimatedValue();invalidate();});
            motion.start();
        }
        invalidate();
    }
    @Override protected void onDraw(Canvas c) {
        float d=density, left=2*d, right=getWidth()-2*d, width=right-left;
        if(width<=0) return;
        float baseline=39*d;
        p.setTypeface(Typeface.MONOSPACE);
        p.setTextSize(9*d);
        p.setTextAlign(Paint.Align.CENTER);
        for(int i=0;i<=36;i++) {
            float x=left+(i+1)*width/38;
            boolean mark=i%6==0;
            p.setColor(mark?0xff918ca8:0xff4c435d);
            p.setStrokeWidth(mark?1.2f*d:d);
            c.drawLine(x,baseline-(mark?10:5)*d,x,baseline,p);
            if(mark) c.drawText(String.format(java.util.Locale.ROOT,"%02d",i/6+1),x,baseline+14*d,p);
        }
        p.setColor(0xff514565);p.setStrokeWidth(d);
        c.drawLine(left,baseline,right,baseline,p);
        float pos=left+needle*width;
        p.setColor(hue); p.setAlpha(42); c.drawRoundRect(pos-6*d,18*d,pos+6*d,baseline+4*d,4*d,4*d,p);
        p.setAlpha(255); p.setStrokeWidth(2*d); c.drawLine(pos,15*d,pos,baseline+2*d,p);
        Path triangle=new Path();triangle.moveTo(pos-4*d,13*d);triangle.lineTo(pos+4*d,13*d);triangle.lineTo(pos,18*d);
        triangle.close();c.drawPath(triangle,p);
        double phase=SystemClock.uptimeMillis()/85.0;
        for(int i=0;i<46;i++){
            float x=left+(i+.5f)*width/46;
            float h=(float)((active?Math.abs(Math.sin(i*.49+phase)*Math.cos(.17*i-phase*.43))*8.5:Math.abs(Math.sin(i*.32))*1.4)*d);
            p.setColor(hue);p.setAlpha(active?104:50);p.setStrokeWidth(Math.max(d*.8f,width/94));
            c.drawLine(x,8*d-h*.5f,x,8*d+h*.5f,p);
        }
        p.setAlpha(255);
        if(active && isShown())postInvalidateDelayed(80);
    }
    @Override protected void onDetachedFromWindow(){ if(motion!=null)motion.cancel(); super.onDetachedFromWindow(); }
}
