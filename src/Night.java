package me.rosmontis.bedtime;

import android.content.Context;
import android.view.View;
import android.graphics.*;
import java.util.Random;

final class Night extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    Night(Context context){super(context);}
    protected void onDraw(Canvas canvas){
        float width=getWidth(),height=getHeight();
        float unit=height/180f;
        float center=width*0.68f;
        paint.setShader(new RadialGradient(center,64*unit,height*0.65f,0x66a8a0fc,0x0034325a, Shader.TileMode.CLAMP));
        canvas.drawRect(0,0,width,height,paint);
        paint.setShader(null);
        Random stars=new Random(33);
        for(int index=0;index<62;index++){
            paint.setColor(index%5==0?0xfff8e8c2:0x88eae3ff);
            canvas.drawCircle(stars.nextFloat()*width,stars.nextFloat()*height*.70f,(.4f+stars.nextFloat()*.85f)*unit,paint);
        }
        paint.setColor(0xffffedcf);
        canvas.drawCircle(center,64*unit,26*unit,paint);
        for(int layer=0;layer<3;layer++){
            paint.setColor(new int[]{0xff504f79,0xff38395b,0xff191b31}[layer]);
            Path ridge=new Path();
            ridge.moveTo(0,height);
            for(int step=0;step<=120;step++){
                double wave=13*Math.sin(step*.071+layer*1.8)+5*Math.cos(step*.18+layer)+2*Math.sin(step*.34);
                ridge.lineTo(step*width/120,(float)(108+layer*18+wave)*unit);
            }
            ridge.lineTo(width,height);
            ridge.close();
            canvas.drawPath(ridge,paint);
        }
        paint.setShader(new LinearGradient(0,height*.8f,0,height,0x00191b31,0xff1c1c32,Shader.TileMode.CLAMP));
        canvas.drawRect(0,height*.8f,width,height,paint);
        paint.setShader(null);
    }
}
