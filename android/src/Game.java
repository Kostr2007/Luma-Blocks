package io.github.kostr2007.luma;

import java.util.ArrayList;
import java.util.Random;
import java.util.Arrays;

final class Game {
    static final Random RANDOM = new Random();
    static final ArrayList<Piece> PIECES = new ArrayList<>();
    static final String[] FORMS = {"1","11","111","1111","11111","11/11","111/111","111/111/111",
            "10/11","10/10/11","11/10/10","100/100/111","111/010","011/110","110/011"};
    static class Piece {
        final String key;
        final int w,h,id;
        final int[] cells;
        Piece(String key) {
            this.key=key;
            String[] rows=key.split("/");
            w=rows[0].length(); h=rows.length; id=PIECES.size();
            int[] tmp=new int[9]; int n=0;
            for(int y=0;y<h;y++)for(int x=0;x<w;x++)
                if(rows[y].charAt(x)=='1')tmp[n++]=y*8+x;
            cells=Arrays.copyOf(tmp,n);
        }
    }
    static {
        for(String form: FORMS){
            String key=form;
            do {
                Piece p=new Piece(key);
                PIECES.add(p);
                String[] rows=key.split("/");
                StringBuilder next=new StringBuilder();
                for(int x=0;x<p.w;x++){
                    if(x>0)next.append('/');
                    for(int y=p.h-1;y>=0;y--) next.append(rows[y].charAt(x));
                }
                key=next.toString();
            }while(!key.equals(form));
        }
    }
    static Piece shape(String key){
        for(Piece p:PIECES)if(p.key.equals(key))return p;
        throw new IllegalArgumentException(key);
    }
    final int[] board=new int[64],colors=new int[3];
    final Piece[] hand=new Piece[3];
    int score,lines,moves,combo;
    boolean empty;
    Journey run=new Journey();
    Game(int mode,boolean empty){
        this(empty);
        run=new Journey(mode);
    }
    Game(boolean empty){
        this.empty=empty;
        if(empty){deal();return;}
        String seed="00000000"+"02200011"+"02200010"+"00000000"+"33000444"+"30000040"+"30055002"+"00550022";
        for(int i=0;i<64;i++)board[i]=seed.charAt(i)-'0';
        hand[0]=shape("10/10/11"); hand[1]=shape("111"); hand[2]=shape("111/010");
        colors[0]=1; colors[1]=3; colors[2]=5;
    }
    private Game(){}
    boolean fits(Piece p,int x,int y){
        if(p==null||x<0||y<0||x+p.w>8||y+p.h>8)return false;
        for(int offset:p.cells)if(board[8*y+x+offset]!=0)return false;
        return true;
    }
    boolean possible(Piece p){
        if(p==null)return false;
        for(int y=0;y<=8-p.h;y++)for(int x=0;x<=8-p.w;x++)if(fits(p,x,y))return true;
        return false;
    }
    boolean over(){
        return run.offers==0 && (run.won() || run.mode!=0&&run.turns==0 || stuck());
    }
    boolean stuck(){
        for(Piece p:hand)if(possible(p))return false;
        return true;
    }
    void deal(){
        ArrayList<Piece> pool=new ArrayList<>();
        for(Piece p:PIECES)if(possible(p))pool.add(p);
        int mask=run.conditions();
        if((mask&Journey.HEAVY)!=0){
            ArrayList<Piece> big=new ArrayList<>();
            for(Piece p:pool)if(p.cells.length>=4)big.add(p);
            if(!big.isEmpty())pool=big;
        }
        int[] palette={1,2,3,4,5,6};
        for(int i=0;i<3;i++){
            int n=RANDOM.nextInt(pool.size());
            hand[i]=pool.size()>1?pool.remove(n):pool.get(n);
            int k=RANDOM.nextInt(6-i);
            colors[i]=palette[k]; palette[k]=palette[5-i];
        }
        if(run.has(2))hand[0]=shape("1");
        if((mask&Journey.CLAMP)!=0)hand[2]=null;
    }
    static class Result {
        long added,clear;
        int count,gain,stone=-1,energy,blocked,checkpoint,refund,blast;
        boolean phase,tax,rescue,saved;
        boolean perfect;
    }
    Result preview(int k,int x,int y){
        if(k<0||k>2||!fits(hand[k],x,y))return null;
        Result r=new Result();
        for(int offset:hand[k].cells)r.added|=1L<<(y*8+x+offset);
        long bits=r.added;
        for(int i=0;i<64;i++)if(board[i]!=0)bits|=1L<<i;
        for(int i=0;i<8;i++){
            long row=255L<<(8*i),col=0x0101010101010101L<<i;
            if((bits&row)==row){r.count++;r.clear|=row;}
            if((bits&col)==col){r.count++;r.clear|=col;}
        }
        r.perfect=bits==r.clear;
        r.gain=hand[k].cells.length+10*r.count*r.count*(combo+1)+(r.perfect?100:0);
        return r;
    }
    Result move(int k,int x,int y){
        if(run.offers!=0||over())return null;
        Result r=preview(k,x,y);
        if(r==null)return null;
        for(int i=0;i<64;i++){
            if((r.added&(1L<<i))!=0)board[i]=colors[k];
            if((r.clear&(1L<<i))!=0)board[i]=0;
        }
        if(run.mode==0&&r.count==0&&run.charge>0){run.charge=0;r.saved=true;}
        else combo=r.count==0?0:combo+1;
        if(run.mode==0&&r.count>0&&combo>=2)run.charge=1;
        score+=r.gain;lines+=r.count;moves++;
        hand[k]=null;
        if(hand[0]==null&&hand[1]==null&&hand[2]==null)deal();
        run.advance(this,r);
        return r;
    }
    String encode(){
        StringBuilder s=new StringBuilder();
        for(int i:board)s.append(i);
        for(int i=0;i<3;i++)s.append(',').append(hand[i]==null?-1:hand[i].id).append(',').append(colors[i]);
        return s.append(',').append(score).append(',').append(lines).append(',').append(combo)
            .append(',').append(moves).append(',').append(empty?1:0).append(run.pack()).toString();
    }
    static Game read(String data){
        if(data==null)return null;
        try {
            String[] f=data.split(",");
            if((f.length!=12&&f.length!=20&&f.length!=30)||!f[0].matches("[0-7]{64}"))return null;
            Game g=new Game();
            for(int i=0;i<64;i++)g.board[i]=f[0].charAt(i)-'0';
            for(int i=0;i<3;i++){
                int id=Integer.parseInt(f[1+i*2]);
                g.hand[i]=id==-1?null:PIECES.get(id);g.colors[i]=Integer.parseInt(f[2+i*2]);
                if(g.colors[i]<1||g.colors[i]>6)return null;
            }
            g.score=Integer.parseInt(f[7]);g.lines=Integer.parseInt(f[8]);g.combo=Integer.parseInt(f[9]);
            g.moves=Integer.parseInt(f[10]);g.empty=f[11].equals("1");
            if(f.length>=20&&!g.run.read(f))return null;
            g.run.peak=Math.max(g.combo,g.run.peak);
            return g;
        }catch(RuntimeException malformed){return null;}
    }
}
