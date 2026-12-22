package io.github.kostr2007.luma;

import android.content.SharedPreferences;
import android.graphics.*;
import android.os.Build;
import android.os.SystemClock;
import android.view.*;
import java.util.ArrayList;
import java.util.Locale;

final class LumaView extends View {
    static final int GAME=0,PAUSE=1,HELP=2,RESTART=3,END=4,LAB=5;
    static final int WHITE=0xffffffff,SOFT=0xe6ffffff,ICE=0xffb3f6f0;
    static final int SOUND=10,STOP=11,INFO=12,WAVE=13,UNDO=14,AGAIN=15,
        TRAY=20,RESUME=30,FULL=31,EMPTY=32,RETURN=33,PREV=34,NEXT=35,PLAY=36,EXPORT=37,RESET=38,SLIDE=40;
    static final int[] TOP={0,0xffa4f9e9,0xfface2ff,0xffffdfa1,0xffffbab6,0xffdfcaff,0xffe6f4bc};
    static final int[] LOW={0,0xff46c4b8,0xff5d9de8,0xfff4a664,0xffe87d90,0xffa68be7,0xff94ce7a};
    final MainActivity host;
    final SharedPreferences prefs;
    final SoundBank audio;
    final Backdrop wall;
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    final Typeface thin=Typeface.create("sans-serif-thin",Typeface.NORMAL),
        light=Typeface.create("sans-serif-light",Typeface.NORMAL), normal=Typeface.create("sans-serif",Typeface.NORMAL);
    final Path path=new Path();
    final RectF temp=new RectF();
    final Shader[] tiles=new Shader[7];
    final ArrayList<Hit> hits=new ArrayList<>();
    final RectF[] sliders={new RectF(),new RectF(),new RectF(),new RectF()};
    Shader tint,contrast;
    int left,top,right,bottom;
    boolean wide,motionEnabled=true;
    float scale,ox,oy,w,h,bx,by,side,unit,tiltX,tiltY;
    int page,oldPage,origin,tone,pressed=-1,hover=-1,chosen=-1,tx=-1,ty=-1;
    int best,placingColor,activeId=-1,slideTick=-1;
    boolean drag;
    float sx,sy,fx,fy;
    Game game,previous;
    Game.Result ghost,anim;
    long now,transition=-1000,placed=-1000,playAt=-5000,opened,hoverAt;
    String hint="";
    long until;
    final Runnable finishGame=()->{if(page==GAME&&game.over())to(END);};
    static final class Hit {
        int action;final RectF rect=new RectF();
    }
    int hitCount;
    LumaView(MainActivity host){
        super(host);this.host=host;
        prefs=host.getSharedPreferences("luma",0);
        game=Game.read(prefs.getString("game",null));previous=Game.read(prefs.getString("undo",null));
        if(game==null){game=new Game(false);previous=null;}
        best=Math.max(prefs.getInt("best",0),game.score);
        if(game.over())page=END;
        audio=new SoundBank(host,prefs);audio.update=this::invalidate;
        wall=new Backdrop(host);
        for(int i=1;i<=6;i++)tiles[i]=new LinearGradient(0,0,.4f,1,TOP[i],LOW[i],Shader.TileMode.CLAMP);
        setFocusable(true);setClickable(true);
        setContentDescription("Luma Blocks");
        opened=clock();
    }
    static long clock(){return SystemClock.uptimeMillis();}
    static float clamp(float x,float min,float max){return Math.min(max,Math.max(min,x));}
    static float ease(float t){t=clamp(t,0,1);return 1-(1-t)*(1-t)*(1-t);}
    @Override public WindowInsets onApplyWindowInsets(WindowInsets i){
        if(Build.VERSION.SDK_INT>=30){
            Insets d=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            left=d.left;top=d.top;right=d.right;bottom=d.bottom;
        }else{
            left=i.getSystemWindowInsetLeft();top=i.getSystemWindowInsetTop();
            right=i.getSystemWindowInsetRight();bottom=i.getSystemWindowInsetBottom();
        }
        layoutGame();return i;
    }
    @Override protected void onSizeChanged(int x,int y,int oldX,int oldY){layoutGame();}
    void layoutGame(){
        float aw=getWidth()-left-right,ah=getHeight()-top-bottom;
        if(aw<=0||ah<=0)return;
        wide=aw>ah*1.17f;
        scale=wide?Math.min(aw/740,ah/360):Math.min(aw/390,ah/650);
        scale=Math.min(scale,getResources().getDisplayMetrics().density*1.7f);
        w=wide?Math.min(aw/scale,875):390;
        h=wide?Math.min(ah/scale,455):Math.min(ah/scale,882);
        ox=left+(aw-w*scale)/2;oy=top+(ah-h*scale)/2;
        side=wide?Math.min(390,Math.min(h-24,w-398)):348;
        bx=(w-side)/2;by=wide?(h-side)/2:h*.485f-side/2;unit=side/8;
        contrast=new LinearGradient(0,0,Math.max(1,ox+scale*bx*1.25f),0,0x99091220,0x00091220,Shader.TileMode.CLAMP);
        tint=new LinearGradient(0,0,0,getHeight(),new int[]{0x61091020,0x23152237,0x90101b2c,0xbd081322},
            new float[]{0,.44f,.83f,1},Shader.TileMode.CLAMP);
        cancelSelection();invalidate();
    }
    void tilt(float x,float y){
        float toX=clamp((wide?y:-x)*1.25f,-7,7),toY=clamp((wide?x:y-5)*.8f,-6,6);
        if(Math.abs(toX-tiltX)+Math.abs(toY-tiltY)<.38f)return;
        tiltX+=(toX-tiltX)*.12f;tiltY+=(toY-tiltY)*.12f;
        postInvalidateOnAnimation();
    }
    void brush(int color,float stroke){
        ink.setShader(null);ink.setColor(color);
        ink.setStyle(stroke==0?Paint.Style.FILL:Paint.Style.STROKE);
        ink.setStrokeWidth(stroke);ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
    }
    void text(Canvas c,String s,float x,float y,float size,Typeface face,int color){
        brush(color,0);ink.setTypeface(face);ink.setTextSize(size);ink.setTextAlign(Paint.Align.CENTER);
        c.drawText(s,x,y-(ink.ascent()+ink.descent())*.5f,ink);
    }
    void line(Canvas c,float x,float y,float xx,float yy,int color,float weight){
        brush(color,weight);c.drawLine(x,y,xx,yy,ink);
    }
    void rect(Canvas c,float x,float y,float ww,float hh,float rad,int color,float stroke){
        brush(color,stroke);c.drawRoundRect(x,y,x+ww,y+hh,rad,rad,ink);
    }
    void hit(int action,float x,float y,float ww,float hh){
        if(hitCount==hits.size())hits.add(new Hit());
        Hit area=hits.get(hitCount++);area.action=action;area.rect.set(x-ww/2,y-hh/2,x+ww/2,y+hh/2);
    }
    int actionAt(float x,float y){
        for(int n=hitCount-1;n>=0;n--)if(hits.get(n).rect.contains(x,y))return hits.get(n).action;
        return -1;
    }
    void glyph(Canvas c,int action,float x,float y,float s,int color){
        c.save();c.translate(x,y);c.scale(s,s);brush(color,1.35f);path.rewind();
        switch(action){
            case SOUND:
                path.moveTo(-10,-3);path.lineTo(-6,-3);path.lineTo(-1,-8);path.lineTo(-1,8);
                path.lineTo(-6,3);path.lineTo(-10,3);path.close();
                if(audio.enabled){
                    c.drawArc(-6,-6,6,6,-47,94,false,ink);c.drawArc(-10,-10,10,10,-47,94,false,ink);
                }else{c.drawLine(3,-3,9,3,ink);c.drawLine(3,3,9,-3,ink);}
                break;
            case STOP:ink.setStrokeWidth(2);c.drawLine(-3.5f,-7,-3.5f,7,ink);c.drawLine(3.5f,-7,3.5f,7,ink);break;
            case INFO:text(c,"?",0,0,22,light,color);break;
            case WAVE:
                for(int k=-2;k<=2;k++){float m=k==0?9:(Math.abs(k)==2?3:6);c.drawLine(k*4,-m,k*4,m,ink);}break;
            case UNDO:path.moveTo(-3,-8);path.lineTo(-10,-2);path.lineTo(-3,4);path.moveTo(-10,-2);
                path.lineTo(1,-2);path.quadTo(10,-2,10,7);break;
            case AGAIN:c.drawLine(-8,0,8,0,ink);c.drawLine(0,-8,0,8,ink);break;
            case RESET:c.drawArc(-8,-8,8,8,210,302,false,ink);
                path.moveTo(-8,-10);path.lineTo(-8,-3);path.lineTo(-1,-3);break;
            case RETURN:case PREV:case NEXT:
                if(action==NEXT)c.scale(-1,1);
                path.moveTo(4,-9);path.lineTo(-5,0);path.lineTo(4,9);break;
            case PLAY:path.moveTo(-5,-9);path.lineTo(9,0);path.lineTo(-5,9);path.close();break;
            case 99:path.moveTo(-9,-5);path.lineTo(-5,0);path.lineTo(0,-7);path.lineTo(5,0);
                path.lineTo(9,-5);path.lineTo(7,5);path.lineTo(-7,5);path.close();c.drawLine(-6,8,6,8,ink);break;
        }
        c.drawPath(path,ink);c.restore();
    }
    void control(Canvas c,int action,float x,float y,float r,String label){
        boolean available=action!=UNDO||previous!=null;
        if(available)hit(action,x,y+(label==null?0:8),Math.max(46,2*r+8),label==null?48:64);
        int col=available?SOFT:0x74ffffff;
        if(available&&(pressed==action||hover==action)){brush(0x35ffffff,0);c.drawCircle(x,y,r,ink);}
        brush(col,1.1f);c.drawCircle(x,y,r,ink);
        glyph(c,action,x,y,r/19,col);
        if(label!=null)text(c,label,x,y+r+14,12,normal,col);
    }
    void logo(Canvas c,float x,float y,float s){
        c.save();c.translate(x,y);c.scale(s,s);
        rect(c,0,-10,10,10,1.8f,WHITE,1);rect(c,0,3,10,10,1.8f,WHITE,1);
        rect(c,13,3,10,10,1.8f,WHITE,1);
        c.save();c.rotate(14,19,-7);rect(c,14,-12,10,10,1.8f,WHITE,0);c.restore();
        text(c,"Luma Blocks",105,-.5f,25,light,WHITE);c.restore();
    }
    void tile(Canvas c,int color,float x,float y,float size,float alpha,float zoom){
        if(color==0||alpha<=0||zoom<=0)return;
        c.save();c.translate(x,y);float len=(size-Math.max(2.2f,size*.076f))*zoom;
        c.scale(len,len);
        brush(WHITE,0);ink.setShader(tiles[color]);ink.setAlpha((int)(alpha*229));
        c.drawRoundRect(-.5f,-.5f,.5f,.5f,.087f,.087f,ink);
        brush(Color.argb((int)(alpha*163),255,255,255),.8f/len);
        c.drawRoundRect(-.5f,-.5f,.5f,.5f,.087f,.087f,ink);
        line(c,-.4f,-.48f,.4f,-.48f,Color.argb((int)(alpha*109),255,255,255),.8f/len);
        c.restore();
    }
    void piece(Canvas c,int k,float x,float y,float size,float alpha){
        Game.Piece p=game.hand[k];if(p==null)return;
        for(int offset:p.cells)
            tile(c,game.colors[k],x+(offset%8+.5f-p.w*.5f)*size,y+(offset/8+.5f-p.h*.5f)*size,size,alpha,1);
    }
    void stats(Canvas c,float x,float y,float record){
        long ms=now-placed;
        float pulse=motionEnabled&&ms<280?(float)Math.sin(ms*Math.PI/280)*.04f:0;
        float size=wide?62:clamp(by*.395f,56,84);
        String score=String.valueOf(game.score);
        size=Math.min(size,(wide?bx-18:330)/(.59f*score.length()));
        if(wide)ink.setShadowLayer(7,0,1.5f,0x990a1828);
        text(c,score,x,y,size*(1+pulse),thin,WHITE);
        ink.clearShadowLayer();
        String label="Рекорд  "+best;
        text(c,label,x+12,record,16,light,SOFT);
        glyph(c,99,x-ink.measureText(label)*.5f-7,record,.84f,SOFT);
    }
    void board(Canvas c){
        c.save();path.rewind();temp.set(bx,by,bx+side,by+side);
        path.addRoundRect(temp,9,9,Path.Direction.CW);c.clipPath(path);
        c.save();c.scale(1/scale,1/scale);c.translate(-ox,-oy);wall.draw(c,true,235);c.restore();
        rect(c,bx,by,side,side,9,0x96101e32,0);
        for(int i=1;i<8;i++){
            line(c,bx+unit*i,by,bx+unit*i,by+side,0x4cffffff,.7f);
            line(c,bx,by+unit*i,bx+side,by+unit*i,0x4cffffff,.7f);
        }
        long ms=now-placed;
        for(int i=0;i<64;i++){
            long bit=1L<<i;
            float x=bx+(i%8+.5f)*unit,y=by+(i/8+.5f)*unit;
            float z=1,a=1;
            int color=game.board[i];
            if(ghost!=null&&(ghost.added&bit)!=0){color=game.colors[chosen];a=.55f;}
            if(motionEnabled&&anim!=null&&ms<470){
                if((anim.clear&bit)!=0&&previous!=null){
                    color=previous.board[i]!=0?previous.board[i]:placingColor;
                    float t=clamp((ms-11*(i%8+i/8))/300f,0,1);
                    z=1-t*t;a=1-t;
                }else if((anim.added&bit)!=0)z=.81f+.19f*ease(ms/180f);
            }
            tile(c,color,x,y,unit,a,z);
            if(ghost!=null&&(ghost.clear&bit)!=0)
                rect(c,x-unit*.5f,y-unit*.5f,unit,unit,0,0x78ffffff,0);
            if(ghost!=null&&(ghost.added&bit)!=0)
                rect(c,x-unit*.5f+2,y-unit*.5f+2,unit-4,unit-4,3,WHITE,1);
            if(anim!=null&&motionEnabled&&(anim.clear&bit)!=0&&ms<330){
                float shine=1-Math.abs(ms-110-7*(i%8+i/8))/115f;
                if(shine>0)rect(c,x-unit*.5f,y-unit*.5f,unit,unit,0,Color.argb((int)(210*shine),255,255,255),0);
            }
        }
        if(chosen>=0&&tx>=0&&ghost==null){
            for(int offset:game.hand[chosen].cells)
                rect(c,bx+(tx+offset%8)*unit+1,by+(ty+offset/8)*unit+1,unit-2,unit-2,4,0x64ff6471,0);
        }
        c.restore();
        rect(c,bx,by,side,side,9,0x92ffffff,.85f);
        if(motionEnabled&&anim!=null&&anim.count>0&&ms<900){
            float fade=Math.min(ease(ms/170f),clamp((900-ms)/300f,0,1));
            String label=(anim.perfect?"Чистое поле  ":game.combo>1?"Комбо ×"+game.combo+"  ":"")+"+"+anim.gain;
            ink.setShadowLayer(7,0,2,0xee0d1b2c);
            text(c,label,w/2,by+side*.49f-40*ease(ms/800f),31,light,Color.argb((int)(255*fade),255,255,255));
            ink.clearShadowLayer();
        }
    }
    void main(Canvas c){
        float low=by+side,cy=low+(h-low-(h<710?74:112))*.5f;
        if(wide){
            logo(c,bx*.5f-72,35,.86f);
            control(c,SOUND,bx/2-29,87,18,null);control(c,STOP,bx/2+29,87,18,null);
            stats(c,bx/2,h*.492f,h*.492f+52);
        }else{
            logo(c,21,34,1);control(c,SOUND,296,34,19,null);control(c,STOP,350,34,19,null);
            stats(c,w*.5f,by*.57f,by-Math.max(17,by*.155f));
        }
        board(c);
        float edge=wide?w-bx*.5f:0;
        for(int i=0;i<3;i++){
            float x=wide?edge:bx+side*(i+.5f)/3,y=wide?h*(i+.5f)/3:cy;
            if(i!=0){
                if(wide)line(c,x-36,y-h/6,x+36,y-h/6,0x5effffff,.65f);
                else line(c,x-side/6,y-23,x-side/6,y+23,0x66ffffff,.72f);
            }
            Game.Piece p=game.hand[i];
            if(p==null)continue;
            hit(TRAY+i,x,y,wide?bx:side/3,wide?h/3:Math.min(110,h-low-72));
            float size=Math.min(21,Math.min(99f/p.w,78f/p.h));
            if(chosen==i&&!drag)size*=1.11f;
            piece(c,i,x,y-(chosen==i&&!drag?5:0),size,chosen==i&&drag?.18f:1);
            if(chosen==i&&!drag)line(c,x-20,y+42,x+20,y+42,SOFT,1.3f);
        }
        String label=now<until?hint:chosen>=0?"Коснитесь поля":game.moves==0?"Перетащите фигуру на поле":
            game.combo>1?"Комбо ×"+game.combo:"";
        if(!wide&&h>=710)text(c,label,w*.5f,h-101,14,light,SOFT);
        else if(now<until)text(c,label,wide?w/2:w*.5f,by+side*.5f,16,normal,WHITE);
        int[] actions={INFO,WAVE,UNDO,AGAIN};
        String[] labels={"Правила","Звуки","Отменить","Заново"};
        for(int j=0;j<4;j++)control(c,actions[j],wide?bx*(j+.5f)/4:bx+side*(j+.5f)/4,
            wide?h-40:h-52,wide?16:17,wide?null:labels[j]);
        if(drag&&chosen>=0)piece(c,chosen,fx,fy,unit,ghost==null?.91f:.29f);
    }
    void row(Canvas c,int action,String title,float x,float y,float width,boolean emphasis){
        hit(action,x,y,width,54);
        if(pressed==action||hover==action)rect(c,x-width*.5f,y-27,width,54,0,0x23ffffff,0);
        line(c,x-width*.5f,y-27,x+width*.5f,y-27,0x60ffffff,.6f);
        text(c,title,x,y,19,light,emphasis?ICE:WHITE);
    }
    void panel(Canvas c,int id){
        float x=w/2,y=h*.5f;
        String head=id==PAUSE?"Пауза":id==END?"Ходов нет":id==HELP?"Как играть":"Новая игра";
        if(id==HELP){
            text(c,head,x,y-143,34,light,WHITE);
            String[] lines={"Перенесите фигуру пальцем или","выберите её и коснитесь поля.","Заполните строку или столбец,","чтобы убрать линию. За несколько","линий и серии начисляется бонус.","Три хода открывают новый набор.","Игра заканчивается, если ни одна","из фигур не помещается на поле."};
            for(int i=0;i<lines.length;i++)text(c,lines[i],x,y-94+24*i+(i>=2?8:0)+(i>=5?8:0),16,light,WHITE);
            row(c,RETURN,"Понятно",x,y+141,310,true);return;
        }
        if(id==RESTART){
            text(c,head,x,y-117,36,light,WHITE);
            text(c,game.moves==0?"Выберите начальное поле":"Рекорд сохранится",x,y-68,17,light,SOFT);
            row(c,FULL,"С готовой раскладкой",x,y-7,289,true);
            row(c,EMPTY,"С пустого поля",x,y+47,289,false);
            row(c,RETURN,"Назад",x,y+101,289,false);return;
        }
        boolean end=id==END;
        text(c,head,x,y-142,37,light,WHITE);
        text(c,"Счёт "+game.score+"    ·    Линий "+game.lines+"    ·    Ходов "+game.moves,x,y-91,16,light,SOFT);
        row(c,end?FULL:RESUME,end?"Сыграть ещё":"Продолжить",x,y-28,292,true);
        if(end){
            if(previous!=null)row(c,UNDO,"Отменить ход",x,y+26,292,false);
            row(c,AGAIN,"Выбрать поле",x,y+80,292,false);
        }else{
            row(c,AGAIN,"Новая игра",x,y+26,292,false);
            row(c,WAVE,"Лаборатория звуков",x,y+80,292,false);
            row(c,INFO,"Как играть",x,y+134,292,false);
        }
    }
    void lab(Canvas c){
        float x=wide?w*.251f:w/2,cy=wide?h*.53f:h*.279f;
        control(c,RETURN,35,34,17,null);
        text(c,"Лаборатория звуков",x,34,22,light,WHITE);
        control(c,RESET,(wide?w*.5f:w)-35,34,17,null);
        text(c,String.format(Locale.ROOT,"%02d   /   12",tone+1),x,cy-101,14,normal,SOFT);
        text(c,Glass.LABEL[tone],x,cy-66,26,light,WHITE);
        control(c,PREV,x-148,cy-66,16,null);control(c,NEXT,x+148,cy-66,16,null);
        short[] wave=audio.pcm[tone];
        if(wave!=null){
            float t=(now-playAt)*44.1f/wave.length;
            for(int i=0;i<89;i++){
                int start=i*wave.length/89,end=(i+1)*wave.length/89,peak=0;
                for(int j=start;j<end;j+=4)peak=Math.max(peak,Math.abs((int)wave[j]));
                float a=1+(float)Math.sqrt(peak/32768f)*47;
                float px=x+(i-44)*3.65f;
                line(c,px,cy-a,px,cy+a,i/89f<t&&t<1?ICE:0xd9ffffff,1.55f);
            }
            if(t<1&&motionEnabled)postInvalidateOnAnimation();
        }
        control(c,PLAY,x,cy+74,25,null);
        float center=wide?w*.747f:x;
        float startY=wide?h/2-116:cy+154;
        float gap=wide?Math.min(67,(h-114)/4):(h-startY-122)/3;
        for(int j=0;j<4;j++){
            float y=startY+gap*j;int val=audio.params[tone][j];
            String amount=j==1?String.format(Locale.ROOT,"%+.1f",.12*(val-50)).replace('.',',')+" полут.":val+" %";
            brush(SOFT,0);ink.setTypeface(light);ink.setTextSize(16);ink.setTextAlign(Paint.Align.LEFT);
            c.drawText(Glass.PARAM[j],center-153,y-16,ink);ink.setTextAlign(Paint.Align.RIGHT);
            c.drawText(amount,center+153,y-16,ink);
            float pos=center-153+306*val/100f;
            line(c,center-153,y,center+153,y,0x55ffffff,1.8f);line(c,center-153,y,pos,y,ICE,2);
            brush(WHITE,0);c.drawCircle(pos,y,pressed==SLIDE+j?10:7.7f,ink);
            sliders[j].set(center-153,y-21,center+153,y+21);
            hit(SLIDE+j,center,y-5,335,Math.min(52,gap));
        }
        row(c,EXPORT,"Сохранить WAV",center,h-(wide?34:52),306,true);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(scale==0)return;
        now=clock();hitCount=0;
        wall.position(getWidth(),getHeight(),tiltX*scale,tiltY*scale);wall.draw(c,false,255);
        brush(WHITE,0);ink.setShader(tint);c.drawPaint(ink);ink.setShader(null);
        if(wide){ink.setShader(contrast);c.drawPaint(ink);ink.setShader(null);}
        float t=motionEnabled?ease((now-transition)/260f):1;
        float fade=motionEnabled?ease((now-opened)/320f):1;
        float fog=page==GAME?(oldPage==GAME?0:1-t):oldPage==GAME?t:1;
        if(fog<1){
            c.save();c.translate(ox,oy+scale*(1-fade)*10);c.scale(scale,scale);
            main(c);c.restore();
            if(fade<1)c.drawColor(Color.argb((int)(255*(1-fade)),13,24,39));
        }
        if(fog>0){
            wall.draw(c,true,(int)(255*fog));
            c.drawColor(Color.argb((int)(184*fog),10,23,42));
        }
        if(page!=GAME||fog>0){
            hitCount=0;
            int visible=page==GAME?oldPage:page;
            float alpha=page==GAME?1-t:t;
            c.save();c.translate(ox,oy+(1-alpha)*14*scale);c.scale(scale,scale);
            if(alpha<1)c.saveLayerAlpha(0,0,w,h,(int)(255*alpha));
            if(visible==LAB)lab(c);else panel(c,visible);
            if(alpha<1)c.restore();c.restore();
            if(page==GAME)hitCount=0;
        }
        if(t<1||fade<1||(motionEnabled&&now-placed<900))postInvalidateOnAnimation();
    }
    void save(){
        prefs.edit().putString("game",game.encode()).putString("undo",previous==null?null:previous.encode())
            .putInt("best",best).apply();
    }
    void cancelSelection(){chosen=-1;tx=-1;ty=-1;drag=false;ghost=null;pressed=-1;activeId=-1;until=0;}
    void message(String s){hint=s;until=clock()+1700;postInvalidateDelayed(1710);}
    void to(int id){
        cancelSelection();oldPage=page;page=id;transition=clock();hover=-1;
        if(id==HELP||id==RESTART||id==LAB)origin=oldPage;
        audio.play(id==END?Glass.OVER:id==GAME||oldPage==LAB||oldPage==HELP||oldPage==RESTART?Glass.CLOSE:Glass.OPEN);
        invalidate();
    }
    boolean back(){
        if(pressed>=SLIDE)audio.commit(tone);
        if(page==GAME){
            if(chosen>=0||drag){cancelSelection();invalidate();return true;}
            to(game.over()?END:PAUSE);return true;
        }
        if(page==END)return false;
        to(page==PAUSE?GAME:origin);return true;
    }
    void suspend(boolean picker){
        if(pressed>=SLIDE)audio.commit(tone);
        audio.pause();cancelSelection();
        if(!picker&&page==GAME){page=game.over()?END:PAUSE;transition=-1000;}
        save();
    }
    void aim(float x,float y,boolean moving){
        if(chosen<0)return;
        Game.Piece p=game.hand[chosen];
        if(moving&&!wide)y-=(p.h*.5f+.63f)*unit;
        fx=x;fy=y;
        int oldX=tx,oldY=ty;
        if(x<bx||x>=bx+side||y<by||y>=by+side){tx=-1;ty=-1;ghost=null;return;}
        tx=(int)clamp((float)Math.floor((x-bx)/unit-(moving?(p.w-1)*.5f:0)),0,8-p.w);
        ty=(int)clamp((float)Math.floor((y-by)/unit-(moving?(p.h-1)*.5f:0)),0,8-p.h);
        if(tx!=oldX||ty!=oldY){
            boolean was=ghost!=null&&ghost.count>0;
            ghost=game.preview(chosen,tx,ty);
            if(!was&&ghost!=null&&ghost.count>0&&moving&&clock()-hoverAt>170){
                hoverAt=clock();audio.play(Glass.HOVER);
            }
        }
    }
    void commit(){
        if(ghost==null){
            if(tx>=0){message("Здесь нет места");audio.play(Glass.ERROR);}
            if(drag){chosen=-1;drag=false;}
            tx=-1;ty=-1;return;
        }
        previous=Game.read(game.encode());
        placingColor=game.colors[chosen];anim=game.move(chosen,tx,ty);
        placed=clock();cancelSelection();
        best=Math.max(game.score,best);save();
        audio.play(anim.count==0?Glass.PLACE:game.combo>1||anim.count>1?Glass.COMBO:Glass.CLEAR);
        if(anim.perfect)postDelayed(()->{if(page==GAME&&anim!=null&&anim.perfect)audio.play(Glass.NOTICE);},350);
        if(game.over())postDelayed(finishGame,490);
    }
    void hear(){
        audio.preview(tone);playAt=clock();invalidate();
    }
    void activate(int action){
        switch(action){
            case SOUND:audio.mute();break;
            case STOP:to(PAUSE);break;
            case INFO:to(HELP);break;
            case WAVE:to(LAB);break;
            case AGAIN:to(RESTART);break;
            case UNDO:
                if(previous!=null){
                    game=previous;previous=null;anim=null;removeCallbacks(finishGame);
                    if(page!=GAME)to(GAME);else{cancelSelection();audio.play(Glass.CLOSE);}
                    save();
                }break;
            case FULL:case EMPTY:
                game=new Game(action==EMPTY||(page==END&&game.empty));
                previous=null;anim=null;removeCallbacks(finishGame);save();to(GAME);audio.play(Glass.CONFIRM);break;
            case RESUME:case RETURN:back();break;
            case PREV:case NEXT:tone=(tone+(action==NEXT?1:11))%12;hear();break;
            case PLAY:hear();break;
            case EXPORT:host.export(tone,audio.params[tone]);break;
            case RESET:audio.params[tone]=Glass.DEFAULTS.clone();audio.commit(tone);playAt=clock();break;
            default:
                if(action>=TRAY&&action<TRAY+3){
                    int k=action-TRAY;
                    chosen=chosen==k?-1:k;ghost=null;tx=-1;ty=-1;until=0;
                    if(chosen>=0&&!game.possible(game.hand[chosen]))message("Пока нет места для этой фигуры");
                    audio.play(Glass.TOUCH);
                }else if(page==GAME)cancelSelection();
        }
    }
    void slider(float x){
        int j=pressed-SLIDE;
        RectF r=sliders[j];
        int value=Math.round(clamp((x-r.left)/r.width(),0,1)*100);
        audio.params[tone][j]=value;
        if(slideTick!=value/10){audio.play(Glass.SLIDER);slideTick=value/10;}
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        int a=event.getActionMasked();
        if(a==MotionEvent.ACTION_CANCEL){if(pressed>=SLIDE)audio.commit(tone);cancelSelection();invalidate();return true;}
        if(a==MotionEvent.ACTION_POINTER_DOWN)return true;
        if(a==MotionEvent.ACTION_POINTER_UP){
            if(event.getPointerId(event.getActionIndex())==activeId){cancelSelection();invalidate();}
            return true;
        }
        if(a==MotionEvent.ACTION_DOWN){
            if(page==GAME&&game.over()){to(END);return true;}
            activeId=event.getPointerId(0);
        }
        int index=event.findPointerIndex(activeId);
        if(index<0)return true;
        float x=(event.getX(index)-ox)/scale,y=(event.getY(index)-oy)/scale;
        if(a==MotionEvent.ACTION_DOWN){
            sx=x;sy=y;pressed=actionAt(x,y);
            if(pressed>=SLIDE){slideTick=-1;slider(x);}
            if(page==GAME&&pressed<0&&chosen>=0)aim(x,y,false);
        }else if(a==MotionEvent.ACTION_MOVE||a==MotionEvent.ACTION_UP){
            if(pressed>=SLIDE){
                slider(x);
                if(a==MotionEvent.ACTION_UP){audio.commit(tone);playAt=clock();}
            }else{
                if(pressed>=TRAY&&pressed<TRAY+3&&!drag&&Math.hypot(x-sx,y-sy)>6){
                    drag=true;chosen=pressed-TRAY;tx=-1;ty=-1;ghost=null;audio.play(Glass.TOUCH);
                }
                if(page==GAME&&chosen>=0&&(drag||pressed==-1))aim(x,y,drag);
                if(a==MotionEvent.ACTION_UP){
                    if(drag||(page==GAME&&pressed==-1&&chosen>=0&&tx>=0))commit();
                    else if(actionAt(x,y)==pressed)activate(pressed);
                    else{ghost=null;tx=-1;ty=-1;}
                }
            }
            if(a==MotionEvent.ACTION_UP){pressed=-1;activeId=-1;}
        }
        invalidate();return true;
    }
    @Override public boolean onHoverEvent(MotionEvent e){
        int next=e.getActionMasked()==MotionEvent.ACTION_HOVER_EXIT?-1:actionAt((e.getX()-ox)/scale,(e.getY()-oy)/scale);
        if(hover!=next){hover=next;if(hover>=0)audio.play(Glass.HOVER);invalidate();}
        return true;
    }
}
