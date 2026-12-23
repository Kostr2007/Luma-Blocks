package io.github.kostr2007.luma;

import java.util.Arrays;
import java.util.ArrayList;

/** A single slot contains all the state needed to resume a sector or an upgrade draft. */
final class Journey {
    static final int CLASSIC=0, SPRINT=1, RUN=2;
    static final int DEBRIS=1, CLAMP=2, HEAT=4, ARMOR=8, HEAVY=16;
    static final String[] NAMES={"Классика","Спринт","Экспедиция"};
    static final String[] MAP={"Берег","Маяк","Разлом","Зенит","Полюс","Бастион","Корона","Орбита","Ядро"};
    static final String[] TITLE={"Орбита","Турбина","Ускорение","Разряд","Вспышка","Ритм"};
    static final String[] LEVEL={"","I","II","III"};
    static final int[] GOAL={2,3,5,7,9,12,15,19,26},LIMIT={12,14,17,16,16,17,17,18,19};
    static final int[][] PAIRS={{4,3},{2,4},{2,5},{5,1},{0,1},{0,3}};
    static final String[] LINKS={"Сверхновая","Искра","Синкопа","Реактор","Манёвр","Гроза"};
    static final String[] LINK_INFO={"Вспышка запускает Разряд","Линия блоком 1×1 даёт +1 энергии",
        "Блок 1×1 заряжает Ритм ещё на 1","Возврат хода даёт +1 к цели",
        "Спасение даёт ещё 2 хода","Спасение даёт +2 прямо к цели"};
    static final String[] HAZARD={"Обломки","Тиски","Жар","Щит","Тяжесть"};
    static final String[] RULE={"Каждый 4-й ход падает серый блок","Новые наборы по две фигуры",
        "На каждом 4-м ходу без линии −1 ход","Поглощает первые 2 энергии","Крупные фигуры, пока есть место"};
    static final int[] CYCLE={DEBRIS,HEAT,HEAVY,CLAMP};
    int mode,stage,turns,progress,actual,powers,offers;
    int route,spent,charge,flashes,shield,rescues,peak;
    int[] ranks=new int[6];
    boolean bonus,rerolled,legacy;
    Journey(){}
    Journey(int type){
        mode=type;
        if(mode==SPRINT)turns=30;
        if(mode==RUN){route=Game.RANDOM.nextInt(4);draft(0);}
    }
    int goal(){return legacy?stage+2:GOAL[stage];}
    int limit(){return LIMIT[stage]+ranks[1]*2;}
    boolean won(){return mode==RUN&&offers==0&&stage==(legacy?4:8)&&progress>=goal();}
    boolean has(int id){return ranks[id]>0;}
    boolean active(int i){return has(PAIRS[i][0])&&has(PAIRS[i][1]);}
    int conditions(){
        if(mode!=RUN||legacy||stage==0)return 0;
        if(stage==8)return offers==0&&progress>=13?7:24;
        int a=CYCLE[(route+stage)%4],b=CYCLE[(route+stage+1)%4];
        if(stage==2||stage==5)return ARMOR|a;
        return stage<5?a:a|b;
    }
    String info(int i,int rank){
        switch(i){
            case 0:return "Спасений от тупика за сектор · "+rank;
            case 1:return "+"+rank*2+(rank==3?" ходов":" хода")+" в каждом секторе";
            case 2:return rank==1?"Блок 1×1 в каждом наборе":rank==2?"Линия блоком 1×1 даёт +1 энергии":"Любой ход блоком 1×1 даёт +1 энергии";
            case 3:return rank==3?"Две линии или комбо дают +3 энергии":"За 2+ линии сразу +"+rank+" энергии";
            case 4:return rank==3?"+1 за первые 3 очистки и далее раз в 3":rank==1?"+1 энергии за первую очистку":"+1 энергии за первые 2 очистки";
            default:return "За каждые "+(5-rank)+" ед. энергии +1 ход";
        }
    }
    String unlock(int id){
        if(has(id))return "";
        String names="";
        for(int i=0;i<PAIRS.length;i++){
            int a=PAIRS[i][0],b=PAIRS[i][1];
            if((a==id&&has(b))||(b==id&&has(a)))names+=(names.isEmpty()?"":" + ")+LINKS[i];
        }
        return names;
    }
    void draft(int previous){
        ArrayList<Integer> pool=new ArrayList<>(),known=new ArrayList<>();
        offers=0;
        for(int i=0;i<6;i++)if(ranks[i]<3){
            pool.add(i);if(has(i))known.add(i);
        }
        if(!known.isEmpty()){
            Integer pick=known.get(Game.RANDOM.nextInt(known.size()));
            pool.remove(pick);offers|=1<<pick;
        }
        while(!pool.isEmpty()&&Integer.bitCount(offers)<3){
            ArrayList<Integer> fresh=new ArrayList<>();
            for(Integer i:pool)if((previous&(1<<i))==0)fresh.add(i);
            ArrayList<Integer> options=fresh.isEmpty()?pool:fresh;
            Integer pick=options.get(Game.RANDOM.nextInt(options.size()));
            pool.remove(pick);offers|=1<<pick;
        }
    }
    boolean canRoll(){
        if(rerolled||offers==0)return false;
        for(int i=0;i<6;i++)if(ranks[i]<3&&(offers&(1<<i))==0)return true;
        return false;
    }
    void reroll(){if(canRoll()){rerolled=true;draft(offers);}}
    void choose(Game g,int id){
        if(id<0||id>=6||(offers&(1<<id))==0||ranks[id]>=3)return;
        ranks[id]++;powers|=1<<id;offers=0;
        if(bonus){bonus=false;draft(0);return;}
        turns=limit();legacy=false;
        progress=actual=g.combo=spent=charge=flashes=rescues=0;
        shield=(conditions()&ARMOR)!=0?2:0;
        Arrays.fill(g.board,0);
        // A fresh asymmetric puzzle, with an opening straight in the first sector.
        int rotation=Game.RANDOM.nextInt(4);
        String seed="00000000"+"02200011"+"02200010"+"00000000"+"33000444"+"30000040"+"30055002"+"00550022";
        for(int i=0;i<64;i++){
            int x=i%8,y=i/8;
            for(int q=0;q<rotation;q++){int t=x;x=7-y;y=t;}
            g.board[y*8+x]=seed.charAt(i)-'0';
        }
        for(int i=0;i<Math.min(10,stage*2);i++){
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
    void debris(Game g,Game.Result r){
        int start=Game.RANDOM.nextInt(64);
        for(int n=0;n<64;n++){
            int i=(n+start)%64;
            if(g.board[i]!=0||(r.clear&(1L<<i))!=0)continue;
            g.board[i]=7;
            boolean row=true,col=true;
            for(int j=0;j<8;j++){
                row&=g.board[i/8*8+j]!=0;
                col&=g.board[i%8+8*j]!=0;
            }
            if(row||col)g.board[i]=0;
            else{r.stone=i;return;}
        }
    }
    static final int[] OFFSETS={8,-8,1,-1};
    void blast(Game g,Game.Result r){
        long origin=r.clear;
        for(int pass=0;pass<2;pass++)for(int i=0;i<64;i++)if((origin&(1L<<i))!=0)
            for(int d:OFFSETS){
                int k=i+d;
                if(k<0||k>=64||Math.abs(i%8-k%8)>1||g.board[k]==0||(r.added&(1L<<k))!=0)continue;
                if(pass==0&&g.board[k]!=7)continue;
                g.board[k]=0;r.clear|=1L<<k;
                if(++r.blast==3)return;
            }
    }
    static final int[] MARKS={3,7,12};
    void advance(Game g,Game.Result r){
        peak=Math.max(peak,g.combo);
        if(mode==CLASSIC)return;
        turns--;
        if(mode==SPRINT){
            int n=g.moves/10;
            if(n>=1&&n<=3&&g.moves%10==0&&g.lines>=MARKS[n-1]){
                r.checkpoint=50*n;r.gain+=r.checkpoint;g.score+=r.checkpoint;
            }
            return;
        }
        int count=r.count,hazards=conditions();
        boolean single=Long.bitCount(r.added)==1;
        spent++;
        if((hazards&HEAT)!=0&&spent%4==0&&count==0){turns=Math.max(0,turns-1);r.tax=true;}
        int energy=count;
        boolean flash=count>0&&(flashes<ranks[4]||ranks[4]==3&&flashes%3==0);
        if(flash)energy++;
        if(count>0)flashes++;
        if(single&&((count>0&&ranks[2]>=2)||ranks[2]==3))energy++;
        if(single&&count>0&&active(1))energy++;
        if(count>=2||flash&&active(0)||ranks[3]==3&&g.combo>1)energy+=ranks[3];
        actual+=count;
        if(has(5)){
            int freq=5-ranks[5];
            charge+=energy+(single&&active(2)?1:0);
            r.refund=charge/freq;
            charge%=freq;
            turns+=r.refund;
            // Reactor output goes directly to progress, never back to Rhythm.
            if(active(3))energy+=r.refund;
        }
        if(energy>=4&&count>0)blast(g,r);
        int extra=(energy-count)*5;
        g.score+=extra;r.gain+=extra;
        int was=progress;
        r.blocked=Math.min(shield,energy);shield-=r.blocked;
        progress+=energy-r.blocked;
        if(progress<goal()&&turns>0){
            if((hazards&DEBRIS)!=0&&spent%4==0)debris(g,r);
            if(rescues<ranks[0]&&g.stuck()){
                rescues++;r.rescue=true;g.deal();
                if(active(4))turns+=2;
                if(active(5))progress+=2;
            }
        }
        r.phase=stage==8&&was<13&&progress>=13;
        r.energy=progress-was;
        if(progress>=goal()&&!won()){
            stage++;bonus=stage==3||stage==6;rerolled=false;legacy=false;draft(0);
        }
    }
    String pack(){
        StringBuilder s=new StringBuilder();
        for(int r:ranks)s.append(r);
        return ","+mode+","+stage+","+turns+","+progress+","+actual+","+powers+","+offers+","+rescues+
            ","+s+","+route+","+spent+","+charge+","+flashes+","+shield+","+peak+","+(bonus?1:0)+","+(rerolled?1:0)+","+(legacy?1:0);
    }
    boolean read(String[] a){
        mode=Integer.parseInt(a[12]);stage=Integer.parseInt(a[13]);turns=Integer.parseInt(a[14]);
        progress=Integer.parseInt(a[15]);actual=Integer.parseInt(a[16]);powers=Integer.parseInt(a[17]);
        offers=Integer.parseInt(a[18]);rescues=Integer.parseInt(a[19]);
        if(mode<0||mode>2||stage<0||stage>=9||turns<0||powers<0||powers>=64||offers<0||offers>=64)return false;
        if(a.length==20){
            if(stage>4)return false;
            for(int i=0;i<6;i++)ranks[i]=(powers>>i)&1;
            legacy=mode==RUN&&offers==0;
            flashes=actual>0?1:0;
        }else{
            if(!a[20].matches("[0-3]{6}"))return false;
            for(int i=0;i<6;i++){
                ranks[i]=a[20].charAt(i)-'0';
                if(has(i)!=((powers&(1<<i))!=0)||ranks[i]==3&&(offers&(1<<i))!=0)return false;
            }
            route=Integer.parseInt(a[21]);spent=Integer.parseInt(a[22]);charge=Integer.parseInt(a[23]);
            flashes=Integer.parseInt(a[24]);shield=Integer.parseInt(a[25]);peak=Integer.parseInt(a[26]);
            bonus=a[27].equals("1");rerolled=a[28].equals("1");legacy=a[29].equals("1");
        }
        return (mode==RUN||offers==0&&powers==0)&&route>=0&&route<4&&rescues>=0&&rescues<=ranks[0]
            &&shield>=0&&shield<=2&&Integer.bitCount(offers)<=3;
    }
}
