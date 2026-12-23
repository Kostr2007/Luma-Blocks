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
    final MainActivity host;
    final SharedPreferences prefs;
    final SoundBank audio;
    Backdrop wall;
    final Flare flare=new Flare();
    static final int MODES_PAGE=6,STYLES_PAGE=7,DRAFT=8,PACK=9;
    static final int MODES=16,STYLE=17,TOGGLE=18,ITEMS=19,MODE=50,SKIN=53,PERK=56;
    int skin;
    boolean effects;
    static String key(String name,int mode){return mode==0?name:name+mode;}
    int destination(){return game.run.offers!=0?DRAFT:game.over()?END:GAME;}
    void loadMode(int mode){
        game=Game.read(prefs.getString(key("game",mode),null));
        previous=Game.read(prefs.getString(key("undo",mode),null));
        if(game==null||game.run.mode!=mode){game=new Game(mode,false);previous=null;}
        if(mode==2||previous!=null&&previous.run.mode!=mode)previous=null;
        best=Math.max(prefs.getInt(key("best",mode),0),game.score);
    }
    final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    final Typeface thin=Typeface.create("sans-serif-thin",Typeface.NORMAL),
        light=Typeface.create("sans-serif-light",Typeface.NORMAL), normal=Typeface.create("sans-serif",Typeface.NORMAL);
    final Path path=new Path();

    final Bitmap medals;
    final Rect[] icons=new Rect[7];
    final RectF target=new RectF();
    final Paint sprite=new Paint(Paint.FILTER_BITMAP_FLAG);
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
    Game game,previous,before;
    Game.Result ghost,anim;
    long now,transition=-1000,placed=-1000,playAt=-5000,opened,hoverAt;
    String hint="";
    long until;
    final Runnable finishGame=()->{if(page==GAME&&destination()!=GAME)to(destination());};
    static final class Hit {
        int action;final RectF rect=new RectF();
    }
    int hitCount;
    float opacity=1;
    boolean rebake;
    static final int[] ACTIONS={MODES,WAVE,UNDO,AGAIN};
    static final String[] LABELS={"Режимы","Звуки","Отменить","Заново"};
    LumaView(MainActivity host){
        super(host);this.host=host;
        prefs=host.getSharedPreferences("luma",0);
        loadMode(prefs.getInt("mode",0));
        page=destination();
        skin=prefs.getInt("skin",0);effects=prefs.getBoolean("effects",true);
        audio=new SoundBank(host,prefs);audio.update=this::invalidate;
        wall=new Backdrop(host,skin);
        try(java.io.InputStream stream=host.getAssets().open("medals.webp")){
            medals=BitmapFactory.decodeStream(stream);
        }catch(java.io.IOException e){throw new IllegalStateException(e);}
        int edge=medals.getHeight();
        for(int i=1;i<=6;i++)icons[i]=new Rect((i-1)*edge,0,i*edge,edge);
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
        rebake=true;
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
        ink.setShader(null);ink.setColor(color);if(opacity<1)ink.setAlpha((int)(ink.getAlpha()*opacity));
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
            case ITEMS:
                path.moveTo(0,-10);path.lineTo(3,-3);path.lineTo(10,0);path.lineTo(3,3);
                path.lineTo(0,10);path.lineTo(-3,3);path.lineTo(-10,0);path.lineTo(-3,-3);path.close();break;
            case MODES:
                for(int i=-1;i<=1;i++)c.drawOval(-10,i*5-4,10,i*5+4,ink);break;
            case STYLE:
                c.drawCircle(-3.8f,-2,6,ink);c.drawCircle(3.8f,-2,6,ink);c.drawCircle(0,4.2f,6,ink);break;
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
        if(skin==0){brush(col,1.1f);c.drawCircle(x,y,r,ink);}
        if(skin==1){brush(0x21000000,0);c.drawCircle(x,y,r,ink);}
        if(skin==2){brush(0x994acdfc,1.45f);c.drawArc(x-r,y-r,x+r,y+r,32,296,false,ink);}
        glyph(c,action,x,y,r/19,col);
        if(label!=null)text(c,label,x,y+r+14,12,normal,col);
    }
    void logo(Canvas c,float x,float y,float s){
        c.save();c.translate(x,y);c.scale(s,s);
        rect(c,0,-10,10,10,1.8f,WHITE,1);rect(c,0,3,10,10,1.8f,WHITE,1);
        rect(c,13,3,10,10,1.8f,WHITE,1);
        c.save();c.rotate(14,19,-7);rect(c,14,-12,10,10,1.8f,WHITE,0);c.restore();
        text(c,skin==2?"LUMA BLOCKS":"Luma Blocks",105,-.5f,skin==2?20:24,skin==0?light:normal,WHITE);c.restore();
    }
    void tile(Canvas c,int color,float x,float y,float size,float alpha,float zoom){
        if(color==0||alpha<=0||zoom<=0)return;
        float r=(size-Math.max(1.05f,size*.032f))*zoom*.5f;
        if(color==7){
            rect(c,x-r,y-r,2*r,2*r,4,0xff44516e,0);
            rect(c,x-r+1,y-r+1,2*r-2,2*r-2,4,0xffafc0dd,1);
            for(int i=-1;i<2;i++)line(c,x+r*(-.55f+i*.21f),y+r*(.26f+i*.21f),
                x+r*(.26f+i*.21f),y+r*(-.55f+i*.21f),0xffb5c8e1,2);
            return;
        }
        target.set(x-r,y-r,x+r,y+r);
        sprite.setAlpha(Math.round(alpha*255));
        c.drawBitmap(medals,icons[color],target,sprite);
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
        if(!wide&&h<710&&game.run.mode==2&&game.run.conditions()!=0){size=42;y-=4;}
        String score=String.valueOf(game.score);
        size=Math.min(size,(wide?bx-18:330)/(.59f*score.length()));
        if(wide)ink.setShadowLayer(7,0,1.5f,0x990a1828);
        text(c,score,x,y,size*(1+pulse)*(skin==0?1:.87f),skin==0?thin:skin==1?normal:light,skin==2?0xffabf6ff:WHITE);
        ink.clearShadowLayer();
        Journey j=game.run;
        if(j.mode==0){
            String label="Рекорд  "+best+(game.run.charge>0?"    ·    Защита серии":"");
            text(c,label,x+12,record,16,light,SOFT);
            glyph(c,99,x-ink.measureText(label)*.5f-7,record,.84f,SOFT);
        }else{
            int mark=Math.min(2,game.moves/10);
            String sprint=game.lines+"/"+Journey.MARKS[mark]+" линий к ходу "+((mark+1)*10);
            String info=j.mode==1?sprint+"   ·   Ходов "+j.turns:
                "Сектор "+(j.stage+1)+"/"+(j.legacy?5:9)+"    ·    Цель "+j.progress+"/"+j.goal()+"    ·    Ходов "+j.turns;
            if(wide){
                text(c,j.mode==1?sprint:"Сектор "+(j.stage+1)+"   ·   "+j.progress+"/"+j.goal(),x,record-9,16,light,WHITE);
                text(c,"Ходов  "+j.turns,x,record+13,16,normal,ICE);
                if(j.mode==2)fitted(c,hazards(),x,record+46,bx-16,13,AMBER);
            }else text(c,info,x,record,15,normal,WHITE);
            float len=wide?bx-42:side-6,base=wide?record+31:by-5;
            float value=j.mode==1?j.turns/30f:Math.min(1,j.progress/(float)j.goal());
            line(c,x-len/2,base,x+len/2,base,0x55ffffff,2);
            if(value>0)line(c,x-len/2,base,x-len/2+len*value,base,ICE,2.4f);
        }
    }
    void board(Canvas c){
        if(skin==0)wall.panel(c,bx,by,side,scale,ox,oy);
        if(skin==1){
            rect(c,bx,by+5,side,side,2,0x55031524,0);
            rect(c,bx,by,side,side,2,0xff203746,0);
            for(int i=0;i<64;i++)if((i+i/8)%2==0)rect(c,bx+i%8*unit,by+i/8*unit,unit,unit,0,0x0dffffff,0);
        }
        if(skin==2){
            rect(c,bx,by,side,side,12,0xb5060d2f,0);
            for(int i=0;i<4;i++){
                c.save();c.rotate(i*90,bx+side/2,by+side/2);
                brush(0xff9bfbff,2);
                c.drawArc(bx,by,bx+24,by+24,180,90,false,ink);
                c.drawLine(bx+12,by,bx+40,by,ink);c.drawLine(bx,by+12,bx,by+40,ink);c.restore();
            }
        }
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
            if(effects&&motionEnabled&&anim!=null&&ms<470){
                if((anim.clear&bit)!=0&&before!=null){
                    color=before.board[i]!=0?before.board[i]:placingColor;
                    float t=clamp((ms-11*(i%8+i/8))/300f,0,1);
                    z=1-t*t;a=1-t;
                }else if((anim.added&bit)!=0)z=.81f+.19f*ease(ms/180f);
            }
            tile(c,color,x,y,unit,a,z);
            if(ghost!=null&&(ghost.clear&bit)!=0)
                rect(c,x-unit*.5f,y-unit*.5f,unit,unit,0,0x78ffffff,0);
            if(ghost!=null&&(ghost.added&bit)!=0)
                rect(c,x-unit*.5f+2,y-unit*.5f+2,unit-4,unit-4,3,WHITE,1);
            if(anim!=null&&motionEnabled&&effects&&(anim.clear&bit)!=0&&ms<330){
                float shine=1-Math.abs(ms-110-7*(i%8+i/8))/115f;
                if(shine>0)rect(c,x-unit*.5f,y-unit*.5f,unit,unit,0,Color.argb((int)(210*shine),255,255,255),0);
            }
        }
        if(chosen>=0&&tx>=0&&ghost==null){
            for(int offset:game.hand[chosen].cells)
                rect(c,bx+(tx+offset%8)*unit+1,by+(ty+offset/8)*unit+1,unit-2,unit-2,4,0x64ff6471,0);
        }
        rect(c,bx,by,side,side,skin==1?2:skin==2?12:9,skin==2?0xaa82e9ff:0x92ffffff,.85f);
        if(motionEnabled&&effects&&anim!=null&&ms<900){
            for(int i=0;i<64;i++){
                long bit=1L<<i;
                float px=bx+(i%8+.5f)*unit,py=by+(i/8+.5f)*unit;
                if((anim.added&bit)!=0)flare.bloom(c,placingColor,px,py,unit,ms/425f);
                if((anim.clear&bit)!=0)flare.sweep(c,before.board[i]==0?placingColor:before.board[i],px,py,unit,ms,i%8+i/8);
            }
        }
        if(effects&&motionEnabled&&anim!=null&&anim.blast>0&&ms<530){
            float t=ms/530f;
            brush(Color.argb((int)(220*(1-t)),135,236,255),4-3*t);
            float d=22*t;
            c.drawRoundRect(bx-d,by-d,bx+side+d,by+side+d,12+d,12+d,ink);
        }
        if(effects&&motionEnabled&&anim!=null&&anim.count>0&&ms<900){
            float fade=Math.min(ease(ms/170f),clamp((900-ms)/300f,0,1));
            String label=(anim.perfect?"Чистое поле  ":game.combo>1?"Комбо ×"+game.combo+"  ":"")+"+"+anim.gain;
            ink.setShadowLayer(7,0,2,0xee0d1b2c);
            text(c,label,w/2,by+side*.49f-40*ease(ms/800f),31,light,Color.argb((int)(255*fade),255,255,255));
            ink.clearShadowLayer();
        }
    }
    void main(Canvas c){
        float low=by+side,cy=low+(h-low-(h<710?74:112))*.5f;
        if(skin==1){
            rect(c,-ox/scale,-oy/scale,wide?bx+ox/scale:getWidth()/scale,oy/scale+(wide?62:65),0,0xff006572,0);
            rect(c,-ox/scale,h-79,wide?bx+ox/scale:getWidth()/scale,79+oy/scale,0,0xe8173042,0);
        }
        if(wide){
            logo(c,bx*.5f-72,35,.86f);
            control(c,SOUND,bx/2,87,18,null);control(c,STOP,bx/2+54,87,18,null);control(c,STYLE,bx/2-54,87,18,null);
            stats(c,bx/2,h*.492f,h*.492f+52);
        }else{
            logo(c,21,34,1);control(c,STYLE,242,34,19,null);control(c,SOUND,296,34,19,null);control(c,STOP,350,34,19,null);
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
        if(game.run.mode==2&&now>=until&&!wide&&game.run.conditions()!=0){
            if(h>=710)fitted(c,hazards(),w/2,h-101,340,15,AMBER);
            else fitted(c,hazards(),w/2,by-34,305,11.7f,AMBER);
        }else if(game.run.mode==2&&chosen<0&&now>=until&&h>=710&&!wide){
            int n=0;
            for(int i=0;i<6;i++)if(game.run.has(i)){
                float xx=w/2+(n++-(Integer.bitCount(game.run.powers)-1)*.5f)*26;
                tile(c,i+1,xx,h-101,20,i==0&&game.run.rescues==game.run.ranks[0]?.35f:1,1);
            }
        }else if(!wide&&h>=710)text(c,label,w*.5f,h-101,14,light,SOFT);
        else if(now<until){
            rect(c,w/2-164,by+side*.78f-15,328,30,4,0xe0121c39,0);
            fitted(c,label,w/2,by+side*.78f,318,15,WHITE);
        }

        for(int j=0;j<4;j++){
            boolean bag=j==2&&game.run.mode==2;
            control(c,bag?ITEMS:ACTIONS[j],wide?bx*(j+.5f)/4:bx+side*(j+.5f)/4,
                wide?h-40:h-52,wide?16:17,wide?null:bag?"Усиления":LABELS[j]);
        }
        if(drag&&chosen>=0)piece(c,chosen,fx,fy,unit,ghost==null?.91f:.29f);
    }
    void row(Canvas c,int action,String title,float x,float y,float width,boolean emphasis){
        hit(action,x,y,width,54);
        if(pressed==action||hover==action)rect(c,x-width*.5f,y-27,width,54,0,0x23ffffff,0);
        line(c,x-width*.5f,y-27,x+width*.5f,y-27,0x60ffffff,.6f);
        text(c,title,x,y,19,light,emphasis?ICE:WHITE);
    }
    static final String[] STYLES={"Стекло","Бумага","Аврора"};
    static final String[] DETAILS={"Без лимита, защита серии","30 ходов, бонусы каждые 10","9 секторов, усиления и боссы"};
    static final String[] SKIN_INFO={"Матовое стекло и вечерние огни","Цветные слои и панель действий","Световые волны и звёздное небо"};
    static final int[] PREVIEW={0xfff2c99e,0xffff876d,0xffac9dff};
    void leftText(Canvas c,String label,float x,float y,float size,Typeface face,int color){
        brush(color,0);ink.setTypeface(face);ink.setTextSize(size);ink.setTextAlign(Paint.Align.LEFT);
        c.drawText(label,x,y-(ink.ascent()+ink.descent())*.5f,ink);
    }
    void option(Canvas c,int action,int icon,String title,String subtitle,float cy,float ht,boolean selected){
        float x=w/2-172;
        if(action>0)hit(action,w/2,cy,344,ht);
        if(pressed==action||hover==action||selected)
            rect(c,x,cy-ht/2,344,ht,skin==1?2:0,selected?0x26ffffff:0x18ffffff,0);
        line(c,x,cy-ht/2,x+344,cy-ht/2,0x52ffffff,.7f);
        if(icon>0)tile(c,icon,x+30,cy,39,opacity,1);
        else{
            int i=action-SKIN;
            c.save();c.translate(x+30,cy);
            brush(PREVIEW[i],0);c.drawCircle(0,0,19,ink);
            brush(0xff10263c,1.6f);
            if(i==0){
                c.drawCircle(-3,-3,9,ink);c.drawCircle(3,3,9,ink);
            }else if(i==1){
                c.rotate(-38);rect(c,-11,-7,22,10,1,0xff10263c,0);line(c,-11,7,11,7,0xff10263c,2);
            }else{
                for(int n=0;n<3;n++){
                    path.rewind();path.moveTo(-12,4*n);path.cubicTo(-4,-15+4*n,4,10+4*n,12,-7+4*n);c.drawPath(path,ink);
                }
            }
            c.restore();
        }
        leftText(c,title,x+62,cy-10,19,normal,selected?ICE:WHITE);
        leftText(c,subtitle,x+62,cy+13,13.2f,light,SOFT);
        if(selected){
            line(c,x+317,cy-11,x+322,cy-6,ICE,1.8f);line(c,x+322,cy-6,x+332,cy-17,ICE,1.8f);
        }
    }
    static final int ROLL=62, SWITCH=63, AMBER=0xffffc69a;
    boolean showLinks;
    void route(Canvas c,float x,float y){
        for(int i=0;i<9;i++){
            boolean past=i<game.run.stage;
            float xx=x+(i-4)*36;
            if(i<8)line(c,xx+9,y,xx+27,y,past?ICE:0x61ffffff,1);
            if(i==game.run.stage){
                brush(0x33b3f6f0,0);c.drawCircle(xx,y,12,ink);
                brush(ICE,1.1f);c.drawCircle(xx,y,9,ink);
            }
            int color=past||i==game.run.stage?ICE:0x89ffffff;
            if(i%3==2){
                c.save();c.rotate(45,xx,y);rect(c,xx-4,y-4,8,8,1,past?ICE:AMBER,0);c.restore();
            }else{brush(color,0);c.drawCircle(xx,y,4,ink);}
        }
    }
    void fitted(Canvas c,String label,float x,float y,float max,float size,int color){
        ink.setTextSize(size);ink.setTypeface(normal);
        text(c,label,x,y,size*Math.min(1,max/Math.max(1,ink.measureText(label))),normal,color);
    }
    String hazards(){
        Journey j=game.run;
        int mask=j.conditions();
        String v="";
        for(int i=0;i<5;i++)if((mask&(1<<i))!=0){
            String name=Journey.HAZARD[i];
            if(i==0||i==2)name+=" "+(4-j.spent%4);
            if(i==3)name+=" "+j.shield;
            v+=(v.isEmpty()?"":"  ·  ")+name;
        }
        return v;
    }
    void details(Canvas c,float x,float y,boolean draft){
        Journey j=game.run;
        int mask=j.conditions();
        if(mask==0){
            text(c,draft?"Выберите усиление до конца забега":"Одна линия даёт единицу энергии",x,y,15,light,ICE);
            text(c,"Повторный выбор повышает уровень",x,y+21,14,light,SOFT);
            return;
        }
        int n=0;
        for(int i=0;i<5;i++)if((mask&(1<<i))!=0){
            String rule=Journey.RULE[i];
            if(!draft&&i==3)rule=j.shield==0?"Пробит":"Осталось поглотить "+j.shield+" ед.";
            fitted(c,Journey.HAZARD[i]+"   ·   "+rule,x,y+21*n++,341,14,AMBER);
        }
        if(j.stage==8&&mask==24)fitted(c,"С 13 энергии   ·   Обломки, Тиски и Жар",x,y+21*n,341,14,AMBER);
    }
    void upgrade(Canvas c,int i,float x,float y,float gap){
        Journey j=game.run;
        int rank=j.ranks[i]+1;
        String link=j.unlock(i);
        float left=x-171;
        hit(PERK+i,x,y,342,gap);
        if(pressed==PERK+i||hover==PERK+i)rect(c,left,y-gap/2,342,gap,2,0x21ffffff,0);
        line(c,left,y-gap/2,x+171,y-gap/2,0x56ffffff,.7f);
        tile(c,i+1,left+27,y,42,opacity,1);
        leftText(c,Journey.TITLE[i],left+61,y-20,19,normal,WHITE);
        String mark=rank==1?"I":Journey.LEVEL[rank-1]+"  →  "+Journey.LEVEL[rank];
        text(c,mark,x+136,y-20,15,normal,Flare.TINT[i+1]);
        leftText(c,j.info(i,rank),left+61,y+2,13.4f,light,WHITE);
        String tag=!link.isEmpty()?"Связка  ·  "+link:rank==3?"Максимальный уровень":rank>1?"Усилить эффект":"Новое усиление";
        leftText(c,tag,left+61,y+22,12.7f,normal,link.isEmpty()?0xaaffffff:ICE);
    }
    void draft(Canvas c){
        Journey j=game.run;
        float mid=h/2,x=wide?w*.25f:w/2,xx=wide?w*.75f:w/2;
        float start=mid-(wide?117:254),gap=wide?89:92;
        route(c,x,start);
        String title=Journey.MAP[j.stage];
        text(c,title,x,start+42,33,light,WHITE);
        String stage=(j.stage%3==2?"БОСС  ":"СЕКТОР  ")+(j.stage+1)+"/9";
        text(c,stage+"    ·    Цель "+j.goal()+"    ·    Ходов "+j.limit(),x,start+78,14,normal,ICE);
        details(c,x,start+99,true);
        float y=wide?mid-gap:mid+55-gap;
        int n=0;
        for(int i=0;i<6;i++)if((j.offers&(1<<i))!=0)upgrade(c,i,xx,y+gap*n++,gap);
        boolean canRoll=j.canRoll();
        String label=j.bonus?"Награда за босса  ·  Выберите первое из двух":
            j.rerolled?"Набор обновлён":canRoll?"Одно обновление за сектор":"Все доступные усиления";
        if(wide||j.stage!=8)fitted(c,label,x,start+(wide?183:145),340,14,j.bonus?ICE:SOFT);
        float bottom=wide?mid+128:mid+235;
        row(c,MODES,"Режимы",x-85,bottom,162,false);
        if(canRoll)row(c,ROLL,"Обновить",x+85,bottom,162,true);
        else text(c,j.rerolled?"Использовано":"Нет замены",x+85,bottom,15,light,0x99ffffff);
    }
    void inventory(Canvas c){
        Journey j=game.run;
        float x=wide?w*.25f:w/2,xx=wide?w*.75f:x,mid=h/2;
        float y=mid-(wide?127:278);
        text(c,Journey.MAP[j.stage]+"   ·   "+(j.stage+1)+"/"+(j.legacy?5:9),x,y,27,light,WHITE);
        route(c,x,y+37);details(c,x,y+72,false);
        int n=0;
        float step=wide?54:51;
        int entries=showLinks?6:Integer.bitCount(j.powers);
        float start=mid+(wide?0:18)-(entries-1)*step/2;
        for(int i=0;i<6;i++){
            if(!showLinks&&!j.has(i))continue;
            float cy=start+n++*step;
            line(c,xx-171,cy-step/2,xx+171,cy-step/2,0x54ffffff,.65f);
            if(showLinks){
                int a=Journey.PAIRS[i][0],b=Journey.PAIRS[i][1];
                tile(c,a+1,xx-153,cy,26,opacity*(j.has(a)?1:.28f),1);
                tile(c,b+1,xx-125,cy,26,opacity*(j.has(b)?1:.28f),1);
                leftText(c,Journey.LINKS[i]+(j.active(i)?"   ·   Активна":""),xx-99,cy-10,16,normal,j.active(i)?ICE:SOFT);
                leftText(c,Journey.LINK_INFO[i],xx-99,cy+11,13,light,WHITE);
            }else{
                tile(c,i+1,xx-143,cy,34,opacity,1);
                String title=Journey.TITLE[i]+"  "+Journey.LEVEL[j.ranks[i]];
                if(i==0)title+="   ·   Осталось "+(j.ranks[0]-j.rescues);
                if(i==5)title+="   ·   Заряд "+j.charge+"/"+(5-j.ranks[5]);
                leftText(c,title,xx-110,cy-10,17,normal,Flare.TINT[i+1]);
                leftText(c,j.info(i,j.ranks[i]),xx-110,cy+12,13,light,WHITE);
            }
        }
        float bottom=wide?mid+104:mid+248;
        if(!wide)fitted(c,"От 4 энергии за очистку взрыв убирает до 3 соседних блоков",x,bottom-54,342,13,SOFT);
        else fitted(c,"4 энергии за очистку вызывают взрыв",x,mid+39,341,14,SOFT);
        row(c,SWITCH,showLinks?"Усиления":"Связки",x-85,bottom,160,true);
        row(c,RETURN,"К игре",x+85,bottom,160,false);
    }
    void library(Canvas c,int id){
        boolean styles=id==STYLES_PAGE;
        Journey j=game.run;
        float x=w/2,mid=h/2-(styles?21:0),step=Math.min(90,(h-176)/3);
        float start=mid+9-step;
        String title=styles?"Оформление":"Режимы игры";
        text(c,title,x,start-step/2-64,skin==1?27:32,skin==1?normal:light,WHITE);
        text(c,styles?"Интерфейсы 2014 — 2016":"У каждого режима своя партия",x,start-step/2-24,15,light,SOFT);
        for(int i=0;i<3;i++){
            if(styles)option(c,SKIN+i,0,(2014+i)+"    "+STYLES[i],SKIN_INFO[i],start+i*step,step,skin==i);
            else{
                String slot=key("game",i);
                Game stored=i==j.mode?game:Game.read(prefs.getString(slot,null));
                String status=stored!=null&&stored.moves>0&&!stored.over()?"  ·  "+stored.score:"";
                option(c,MODE+i,i==0?1:i==1?3:5,Journey.NAMES[i]+status,DETAILS[i],start+i*step,step,i==j.mode);
            }
        }
        float last=start+step*2.5f;
        if(styles){
            float xx=x-172;
            line(c,xx,last,xx+344,last,0x56ffffff,.7f);
            hit(TOGGLE,x,last+22,344,44);
            leftText(c,"Эффекты фигур",xx+12,last+22,17,light,WHITE);
            rect(c,x+107,last+10,46,24,12,effects?0xff40bca9:0x56ffffff,0);
            brush(WHITE,0);c.drawCircle(x+(effects?141:119),last+22,10,ink);
            last+=44;
        }
        row(c,RETURN,"Готово",x,last+27,344,true);
    }

    void panel(Canvas c,int id){
        if(id==PACK){inventory(c);return;}
        if(id==DRAFT){draft(c);return;}
        if(id==MODES_PAGE||id==STYLES_PAGE){library(c,id);return;}
        Journey j=game.run;

        float x=w/2,y=h*.5f;
        String head=id==PAUSE?"Пауза":id==END?(j.won()?"Маршрут пройден":j.mode==1&&j.turns==0?"Финиш":j.mode==2?"Забег окончен":"Ходов нет"):id==HELP?"Как играть":"Новая игра";
        if(id==HELP){
            text(c,head,x,y-143,34,light,WHITE);
            String[] lines={"Перенесите фигуру пальцем или","выберите её и коснитесь поля.","Заполните строку или столбец,","чтобы убрать линию. За несколько","линий и серии начисляется бонус.","Три хода открывают новый набор.","Игра заканчивается, если ни одна","из фигур не помещается на поле."};
            if(j.mode==0){lines[6]="Комбо ×2 защищает серию на один";lines[7]="ход без линии. Не оставляйте дыр!";}
            if(j.mode==1)lines=new String[]{"У вас 30 ходов. Собирайте линии.","За 3 линии к ходу 10 получите +50,","за 7 к ходу 20 ещё +100, за 12","к ходу 30 ещё +150 очков.","Линии считаются с начала партии.","Заполняйте строки и столбцы.","Ходы закончатся раньше, если","фигуры не помещаются на поле."};
            if(j.mode==2)lines=new String[]{"Линия даёт 1 единицу энергии.","Достигните цели за отведённые ходы.","Каждый третий сектор охраняет босс.","Одно усиление можно взять трижды.","Пары усилений дают новые эффекты.","Звезда открывает список связок.","Серые обломки уходят с линией.","В забеге нет отмены хода."};
            for(int i=0;i<lines.length;i++)text(c,lines[i],x,y-94+24*i+(i>=2?8:0)+(i>=5?8:0),16,light,WHITE);
            row(c,RETURN,"Понятно",x,y+141,310,true);return;
        }
        if(id==RESTART){
            text(c,head,x,y-117,36,light,WHITE);
            if(j.mode!=0){
                text(c,Journey.NAMES[j.mode]+"   ·   Прогресс будет сброшен",x,y-57,16,light,SOFT);
                row(c,FULL,"Начать заново",x,y+8,289,true);
                row(c,RETURN,"Назад",x,y+62,289,false);return;
            }
            text(c,game.moves==0?"Выберите начальное поле":"Рекорд сохранится",x,y-68,17,light,SOFT);
            row(c,FULL,"С готовой раскладкой",x,y-7,289,true);
            row(c,EMPTY,"С пустого поля",x,y+47,289,false);
            row(c,RETURN,"Назад",x,y+101,289,false);return;
        }
        boolean end=id==END;
        text(c,head,x,y-142,37,light,WHITE);
        text(c,"Счёт "+game.score+"    ·    Линий "+game.lines+"    ·    Ходов "+game.moves,x,y-91,16,light,SOFT);
        if(end){
            String result=j.mode==2?"Сектор "+(j.stage+1)+"   ·   "+(j.won()?"Все цели выполнены":j.turns==0?"Ходы закончились":"Нет места"):"";
            text(c,result,x,y-115,14,light,ICE);
            text(c,"Рекорд   "+best,x,y-67,14,normal,ICE);
        }
        if(!end)text(c,j.mode==2?"Сектор "+(j.stage+1)+"   ·   "+Journey.MAP[j.stage]:"Лучшая серия   ×"+j.peak,x,y-67,14,normal,ICE);
        row(c,end?FULL:RESUME,end?"Сыграть ещё":"Продолжить",x,y-28,292,true);
        if(end){
            if(previous!=null)row(c,UNDO,"Отменить ход",x,y+26,292,false);
            row(c,MODES,"Режимы игры",x,y+80,292,false);
        }else{
            row(c,MODES,"Режимы игры",x,y+26,292,false);
            row(c,STYLE,"Оформление",x,y+80,292,false);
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
        if(rebake){wall.prepare(getWidth(),getHeight(),tint,wide?contrast:null);rebake=false;}
        wall.position(getWidth(),getHeight(),tiltX*scale,tiltY*scale);
        float t=motionEnabled?ease((now-transition)/260f):1;
        float fade=motionEnabled?ease((now-opened)/320f):1;
        float fog=page==GAME?(oldPage==GAME?0:1-t):oldPage==GAME?t:1;
        if(fog<1){
            wall.draw(c,false,255);
            c.save();c.translate(ox,oy+scale*(1-fade)*10);c.scale(scale,scale);
            main(c);c.restore();
            if(fade<1)c.drawColor(Color.argb((int)(255*(1-fade)),13,24,39));
        }
        if(fog>0){
            wall.draw(c,true,(int)(255*fog));

        }
        if(page!=GAME||fog>0){
            hitCount=0;
            int visible=page==GAME?oldPage:page;
            float alpha=page==GAME?1-t:t;
            c.save();c.translate(ox,oy+(1-alpha)*14*scale);c.scale(scale,scale);
            opacity=alpha;
            if(visible==LAB)lab(c);else panel(c,visible);
            opacity=1;c.restore();
            if(page==GAME)hitCount=0;
        }
        if(t<1||fade<1||(motionEnabled&&now-placed<900))postInvalidateOnAnimation();
    }
    void save(){
        int m=game.run.mode;
        prefs.edit().putInt("mode",m).putString(key("game",m),game.encode())
            .putString(key("undo",m),previous==null?null:previous.encode())
            .putInt(key("best",m),best).putInt("skin",skin).putBoolean("effects",effects).apply();
    }
    void cancelSelection(){chosen=-1;tx=-1;ty=-1;drag=false;ghost=null;pressed=-1;activeId=-1;until=0;}
    void message(String s){hint=s;until=clock()+1700;postInvalidateDelayed(1710);}
    void to(int id){
        cancelSelection();hitCount=0;oldPage=page;page=id;transition=clock();hover=-1;
        if(id==PACK||id==HELP||id==RESTART||id==LAB||id==MODES_PAGE||id==STYLES_PAGE)origin=oldPage;
        if(id==END&&game.run.won()){audio.play(Glass.COMBO);invalidate();return;}
        audio.play(id==END?Glass.OVER:id==GAME||oldPage==LAB||oldPage==HELP||oldPage==RESTART?Glass.CLOSE:Glass.OPEN);
        invalidate();
    }
    boolean back(){
        if(pressed>=SLIDE&&pressed<SLIDE+4)audio.commit(tone);
        if(page==GAME){
            if(chosen>=0||drag){cancelSelection();invalidate();return true;}
            to(destination()==GAME?PAUSE:destination());return true;
        }
        if(page==END)return false;
        if(page==DRAFT){to(MODES_PAGE);return true;}
        to(page==PAUSE?GAME:origin);return true;
    }
    void suspend(boolean picker){
        if(pressed>=SLIDE&&pressed<SLIDE+4)audio.commit(tone);
        audio.pause();cancelSelection();
        if(!picker&&page==GAME){page=destination()==GAME?PAUSE:destination();transition=-1000;}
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
        before=Game.read(game.encode());previous=game.run.mode==2?null:before;
        placingColor=game.colors[chosen];anim=game.move(chosen,tx,ty);
        placed=clock();cancelSelection();
        best=Math.max(game.score,best);save();
        if(anim.phase)message("Ядро  ·  Вторая фаза");
        else if(anim.rescue)message("Орбита  ·  Новый набор");
        else if(anim.tax)message("Жар  ·  Потрачено 2 хода");
        else if(anim.saved)message("Серия сохранена");
        else if(anim.checkpoint>0)message("Рубеж  ·  +"+anim.checkpoint+" очков");
        else if(anim.energy>0||anim.blocked>0){
            String note=anim.blast>0?"Взрыв  ·  ":"";
            message(note+"+"+anim.energy+" энергии"+(anim.refund>0?"   ·   Ходы +"+anim.refund:"")+
                (anim.blocked>0?"   ·   Щит −"+anim.blocked:""));
        }
        if(anim.count==0)audio.place(placingColor);else audio.play(game.combo>1||anim.count>1||anim.blast>0?Glass.COMBO:Glass.CLEAR);
        if(anim.perfect)postDelayed(()->{if(page==GAME&&anim!=null&&anim.perfect)audio.play(Glass.NOTICE);},350);
        if(destination()!=GAME)postDelayed(finishGame,game.run.mode==2?1050:730);
    }
    void hear(){
        audio.preview(tone);playAt=clock();invalidate();
    }
    void activate(int action){
        if(action>=MODE&&action<MODE+3){
            save();loadMode(action-MODE);anim=null;removeCallbacks(finishGame);save();to(destination());return;
        }
        if(action>=SKIN&&action<SKIN+3){
            skin=action-SKIN;wall=new Backdrop(host,skin);rebake=true;save();to(GAME);return;
        }
        if(action>=PERK&&action<PERK+6){
            game.run.choose(game,action-PERK);anim=null;save();to(destination());audio.play(Glass.CONFIRM);return;
        }
        switch(action){
            case ITEMS:showLinks=false;to(PACK);break;
            case SWITCH:showLinks=!showLinks;audio.play(Glass.TOUCH);break;
            case ROLL:game.run.reroll();save();audio.play(Glass.SLIDER);break;
            case MODES:to(MODES_PAGE);break;
            case STYLE:to(STYLES_PAGE);break;
            case TOGGLE:effects=!effects;save();audio.play(Glass.TOUCH);break;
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
                game=new Game(game.run.mode,action==EMPTY||(page==END&&game.empty));
                previous=null;anim=null;removeCallbacks(finishGame);save();to(destination());audio.play(Glass.CONFIRM);break;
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
        if(a==MotionEvent.ACTION_CANCEL){if(pressed>=SLIDE&&pressed<SLIDE+4)audio.commit(tone);cancelSelection();invalidate();return true;}
        if(a==MotionEvent.ACTION_POINTER_DOWN)return true;
        if(a==MotionEvent.ACTION_POINTER_UP){
            if(event.getPointerId(event.getActionIndex())==activeId){cancelSelection();invalidate();}
            return true;
        }
        if(a==MotionEvent.ACTION_DOWN){
            if(page==GAME&&destination()!=GAME){to(destination());return true;}
            activeId=event.getPointerId(0);
        }
        int index=event.findPointerIndex(activeId);
        if(index<0)return true;
        float x=(event.getX(index)-ox)/scale,y=(event.getY(index)-oy)/scale;
        if(a==MotionEvent.ACTION_DOWN){
            sx=x;sy=y;pressed=actionAt(x,y);
            if(pressed>=SLIDE&&pressed<SLIDE+4){slideTick=-1;slider(x);}
            if(page==GAME&&pressed<0&&chosen>=0)aim(x,y,false);
        }else if(a==MotionEvent.ACTION_MOVE||a==MotionEvent.ACTION_UP){
            if(pressed>=SLIDE&&pressed<SLIDE+4){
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
