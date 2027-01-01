package com.alqaisi9.cachecare;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Chart extends View {
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final long[] values;
    final int[] colors;
    final String center;
    final int ink;
    Chart(Context context,long[] data,int[] palette,String text,int color){
        super(context);
        values=data;colors=palette;center=text;ink=color;
    }
    protected void onDraw(Canvas canvas){
        float w=Math.min(getWidth(),getHeight());
        float r=w*.42f;
        canvas.translate(getWidth()/2f,getHeight()/2f);
        long sum=0;
        for(long v:values)sum+=v;
        float start=-90;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(w*.115f);
        for(int i=0;i<values.length;i++){
            float angle=360f*values[i]/Math.max(1L,sum);
            float gap=angle>=359.99f?0:Math.min(2.6f,angle*.16f);
            paint.setColor(colors[i]);
            canvas.drawArc(-r,-r,r,r,start+gap/2,angle-gap,false,paint);
            start+=angle;
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ink);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create("sans-serif-medium",0));
        paint.setTextSize(w*.18f);
        canvas.drawText(center,0,-(paint.ascent()+paint.descent())/2,paint);
    }
}
