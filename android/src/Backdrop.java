package io.github.kostr2007.luma;

import android.content.Context;
import android.graphics.*;
import java.io.InputStream;

/** Two low-resolution, separably blurred copies. Never blur the whole frame on each draw. */
final class Backdrop {
    final Bitmap photo, frost;
    final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    final RectF rect=new RectF();
    Backdrop(Context c,int skin){
        try(InputStream in=c.getAssets().open(skin==0?"dusk.webp":skin==1?"prism.webp":"aurora.webp")){
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=2;
            photo=BitmapFactory.decodeStream(in,null,opts);
        }catch(Exception e){throw new IllegalStateException(e);}
        int w=240,h=Math.round(w*(float)photo.getHeight()/photo.getWidth());
        Bitmap small=Bitmap.createScaledBitmap(photo,w,h,true);
        int[] a=new int[w*h],b=new int[w*h];small.getPixels(a,0,w,0,0,w,h);
        for(int i=0;i<3;i++){pass(a,b,w,h,4);pass(b,a,h,w,4);}
        frost=Bitmap.createBitmap(a,w,h,Bitmap.Config.ARGB_8888);
        small.recycle();
    }
    private static void pass(int[] src,int[] dst,int w,int h,int r){
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int red=0,g=0,b=0,n=2*r+1;
            for(int j=-r;j<=r;j++){
                int c=src[y*w+Math.min(w-1,Math.max(0,x+j))];
                red+=(c>>16)&255;g+=(c>>8)&255;b+=c&255;
            }
            dst[x*h+y]=Color.rgb(red/n,g/n,b/n);
        }
    }
    // Bake static tints at wallpaper resolution. Tilt only changes the destination.
    Bitmap scene,menu,glass;
    Shader glassTexture;
    final Matrix map=new Matrix();
    void prepare(int width,int height,Shader tint,Shader contrast){
        position(width,height,0,0);
        float zoom=Math.min(1,1280f/Math.max(rect.width(),rect.height()));
        int uw=Math.round(rect.width()*zoom),uh=Math.round(rect.height()*zoom);
        scene=Bitmap.createBitmap(uw,uh,Bitmap.Config.ARGB_8888);
        scene.setHasAlpha(false);
        Canvas a=new Canvas(scene);
        paint.setAlpha(255);
        a.drawBitmap(photo,null,new Rect(0,0,uw,uh),paint);
        a.scale(zoom,zoom);a.translate(-rect.left,-rect.top);
        paint.setShader(tint);a.drawPaint(paint);
        if(contrast!=null){paint.setShader(contrast);a.drawPaint(paint);}
        paint.setShader(null);
        menu=frost.copy(Bitmap.Config.ARGB_8888,true);menu.setHasAlpha(false);
        new Canvas(menu).drawColor(0xb80a172a);
        glass=frost.copy(Bitmap.Config.ARGB_8888,true);glass.setHasAlpha(false);
        new Canvas(glass).drawColor(0x9c101e32);
        glassTexture=new BitmapShader(glass,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
    }
    void panel(Canvas c,float x,float y,float side,float scale,float ox,float oy){
        map.setScale(rect.width()/glass.getWidth()/scale,rect.height()/glass.getHeight()/scale);
        map.postTranslate((rect.left-ox)/scale,(rect.top-oy)/scale);
        glassTexture.setLocalMatrix(map);
        paint.setAlpha(255);paint.setShader(glassTexture);
        c.drawRoundRect(x,y,x+side,y+side,9,9,paint);paint.setShader(null);
    }
    void position(int width,int height,float dx,float dy){
        float s=Math.max((float)width/photo.getWidth(),(float)height/photo.getHeight())*1.06f;
        float w=photo.getWidth()*s,h=photo.getHeight()*s;
        float x=(width-w)*(height>width?.375f:.455f)+dx,y=(height-h)*.5f+dy;
        rect.set(x,y,x+w,y+h);
    }
    void draw(Canvas canvas,boolean blur,int alpha){
        paint.setAlpha(alpha);canvas.drawBitmap(blur?menu:scene,null,rect,paint);
    }
}
