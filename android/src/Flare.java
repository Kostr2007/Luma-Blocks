package io.github.kostr2007.luma;

import android.graphics.*;

/** Short vector flourishes. One animation clock per move and no particle allocations. */
final class Flare {
    static final int[] TINT={0,0xff65fff4,0xff78baff,0xffffbf58,0xffff648e,0xffdc9dff,0xffc7ff75,0xffc2cfe7};
    static final float[] PITCH={1,.89f,1,1.12f,1.19f,1.33f,1.5f};
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path shape=new Path();
    Flare(){
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
    }
    void spark(Canvas c,float x,float y,float a){
        shape.rewind();
        shape.moveTo(x,y-a);shape.lineTo(x+a*.2f,y-a*.19f);
        shape.lineTo(x+a*.78f,y);shape.lineTo(x+a*.2f,y+a*.19f);
        shape.lineTo(x,y+a);shape.lineTo(x-a*.2f,y+a*.19f);
        shape.lineTo(x-a*.78f,y);shape.lineTo(x-a*.2f,y-a*.19f);shape.close();
        p.setStyle(Paint.Style.FILL);c.drawPath(shape,p);
    }
    void bloom(Canvas c,int col,float x,float y,float unit,float t){
        if(t<0||t>=1)return;
        c.save();c.translate(x,y);c.scale(unit/44,unit/44);
        float k=1-(1-t)*(1-t),rad=14+22*k;
        int a=(int)(255*(1-t));
        p.setColor(TINT[col]);p.setAlpha(a);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.3f-1.6f*t);
        switch(col){
            case 1:
                c.rotate(-45+k*28);c.drawOval(-rad*1.35f,-rad*.6f,rad*1.35f,rad*.6f,p);
                p.setColor(0xffffffff);p.setAlpha(a);
                spark(c,rad*1.35f*(float)Math.cos(k*6),rad*.6f*(float)Math.sin(k*6),6);
                break;
            case 2:
                c.rotate(k*145);
                for(int n=0;n<5;n++){
                    c.drawArc(-rad,-rad,rad,rad,0,58*(1-t),false,p);
                    c.rotate(72);
                }break;
            case 3:
                for(int n=0;n<3;n++){
                    float dx=rad-9*n;
                    c.drawLine(dx-5,-9,dx+2,0,p);c.drawLine(dx+2,0,dx-5,9,p);
                    c.drawLine(-rad-7,-11+n*11,-rad+8,-11+n*11,p);
                }break;
            case 4:
                for(int n=0;n<2;n++){
                    shape.rewind();shape.moveTo(-2,-13);shape.lineTo(7,-rad*.8f);shape.lineTo(0,-rad*.74f);
                    shape.lineTo(8,-rad*1.43f);c.drawPath(shape,p);c.rotate(180);
                }break;
            case 5:
                c.rotate(23*k);for(int n=0;n<4;n++){spark(c,0,rad,9*(1-t));c.rotate(90);}break;
            case 6:
                for(int n=-2;n<=2;n++){
                    float v=8+10*(float)Math.abs(Math.sin(k*5+n));
                    c.drawLine(n*7,-rad,n*7,-rad-v,p);c.drawLine(n*7,rad,n*7,rad+v*.5f,p);
                }break;
        }
        c.restore();
    }
    void sweep(Canvas c,int col,float x,float y,float u,long ms,int index){
        float t=(ms-27*index)/480f;
        if(t<0||t>1)return;
        p.setColor(TINT[col]);p.setStyle(Paint.Style.FILL);
        p.setAlpha((int)(125*(1-t)*(1-t)));c.drawCircle(x,y,u*(.48f+t*.3f),p);
        c.save();c.translate(x,y);c.rotate(index*57+55*t);
        for(int i=0;i<3;i++){
            p.setColor(i==0?Color.WHITE:TINT[col]);p.setAlpha((int)(255*(1-t)));
            spark(c,0,u*(.15f+t*(1.1f+i*.21f)),u*(.16f-t*.13f));c.rotate(120);
        }
        c.restore();
    }
}
