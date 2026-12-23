package io.github.kostr2007.luma;

import java.util.Arrays;

/** The run owns its draft, including the three offers waiting for a choice. */
final class Journey {
    static final int CLASSIC=0, SPRINT=1, RUN=2;
    static final String[] NAMES={"Классика","Спринт","Экспедиция"};
    static final String[] MAP={"Берег","Маяк","Разлом","Зенит","Полюс"};
    static final String[] TITLE={"Орбита","Турбина","Ускорение","Разряд","Вспышка","Ритм"};
    static final String[] INFO={
        "Один раз за сектор спасёт от тупика",
        "Ещё 4 хода в каждом секторе",
        "В каждом новом наборе есть 1×1",
        "За две линии сразу ещё +2 к цели",
        "Первая линия сектора идёт за две",
        "Каждые 2 линии дают ещё один ход"
    };
    int mode,stage,turns,progress,actual,powers,offers;
    boolean rescued;
    Journey(){}
    Journey(int type){
        mode=type;
        if(mode==SPRINT)turns=30;
        if(mode==RUN)draft();
    }
    int goal(){return stage+2;}
    boolean won(){return mode==RUN && stage==4 && progress>=goal();}
    boolean has(int id){return (powers&(1<<id))!=0;}
    void draft(){
        offers=0;
        while(Integer.bitCount(offers)<Math.min(3,6-Integer.bitCount(powers))){
            int id=Game.RANDOM.nextInt(6);
            if(!has(id))offers|=1<<id;
        }
    }
    void choose(Game g,int id){
        if(id<0||id>=6||(offers&(1<<id))==0)return;
        powers|=1<<id;offers=0;
        turns=12+stage*3+(has(1)?4:0);
        progress=actual=g.combo=0;rescued=false;
        Arrays.fill(g.board,0);
        // A fresh asymmetric puzzle, with an opening straight in the first sector.
        int rotation=Game.RANDOM.nextInt(4);
        String seed="00000000"+"02200011"+"02200010"+"00000000"+"33000444"+"30000040"+"30055002"+"00550022";
        for(int i=0;i<64;i++){
            int x=i%8,y=i/8;
            for(int q=0;q<rotation;q++){int t=x;x=7-y;y=t;}
            g.board[y*8+x]=seed.charAt(i)-'0';
        }
        for(int i=0;i<stage*2;i++){
            int pos=Game.RANDOM.nextInt(64);
            if(g.board[pos]==0){
                g.board[pos]=1+Game.RANDOM.nextInt(6);
                boolean row=true,col=true;
                for(int j=0;j<8;j++){
                    row&=g.board[pos/8*8+j]!=0;
                    col&=g.board[pos%8+8*j]!=0;
                }
                if(row||col)g.board[pos]=0;
            }
        }
        g.deal();
        if(stage==0)g.hand[1]=Game.shape(rotation%2==0?"111":"1/1/1");
    }
    void advance(Game g,int count){
        if(mode==CLASSIC)return;
        turns--;
        if(mode==SPRINT)return;
        progress+=count;
        if(count>0&&actual==0&&has(4))progress++;
        if(count>=2&&has(3))progress+=2;
        if(has(5))turns+=(actual+count)/2-actual/2;
        actual+=count;
        if(progress>=goal()){
            if(!won()){stage++;draft();}
        }else if(turns>0&&has(0)&&!rescued&&g.stuck()){
            rescued=true;g.deal();
        }
    }
    String pack(){
        return ","+mode+","+stage+","+turns+","+progress+","+actual+","+powers+","+offers+","+(rescued?1:0);
    }
    boolean read(String[] a){
        mode=Integer.parseInt(a[12]);stage=Integer.parseInt(a[13]);turns=Integer.parseInt(a[14]);
        progress=Integer.parseInt(a[15]);actual=Integer.parseInt(a[16]);powers=Integer.parseInt(a[17]);
        offers=Integer.parseInt(a[18]);rescued=a[19].equals("1");
        return mode>=0&&mode<=2&&stage>=0&&stage<5&&turns>=0&&powers>=0&&powers<64&&offers>=0&&offers<64
            &&(powers&offers)==0&&(mode==RUN?Integer.bitCount(powers)==stage+(offers==0?1:0):offers==0&&powers==0);
    }
}
