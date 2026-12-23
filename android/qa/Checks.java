package io.github.kostr2007.luma;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;
import java.nio.file.*;

public final class Checks {
    public static void main(String[] args) throws Exception {
        Game g=new Game(false);
        assert g.move(0,1,1)==null&&g.move(1,-1,0)==null&&g.move(1,6,0)==null;
        assert g.move(1,2,4).gain==13&&g.score==13&&g.lines==1;
        // Prior releases used the first 12 fields.
        assert Game.read(String.join(",",Arrays.copyOf(g.encode().split(","),12))).score==13;
        Game sprint=new Game(1,true);
        sprint.run.turns=1;
        sprint.hand[0]=Game.shape("1");
        assert sprint.move(0,0,0)!=null && sprint.over() && sprint.move(1,1,1)==null;
        // A 1.3 save keeps its active goal, even for an already completed route.
        Game old=Game.read(String.join(",",Arrays.copyOf(g.encode().split(","),12))+",2,4,0,6,6,31,0,0");
        assert old.run.won()&&old.run.legacy&&old.over()&&Game.read(old.encode()).run.won();
        for(int run=0;run<100;run++){
            Game trip=new Game(2,false);
            int picks=0;
            for(int stage=0;stage<9;stage++){
                Journey j=trip.run;
                assert stage==j.stage && j.offers!=0 && !trip.over() && trip.move(1,2,4)==null;
                j.reroll();int same=j.offers;j.reroll();assert same==j.offers;
                while(j.offers!=0){
                    assert trip.encode().equals(Game.read(trip.encode()).encode());
                    int offer=Integer.numberOfTrailingZeros(j.offers);
                    int rank=j.ranks[offer];
                    j.choose(trip,offer);picks++;
                    assert j.ranks[offer]==rank+1&&j.ranks[offer]<=3;
                }
                assert !trip.over() && j.turns==j.limit();
                if(j.has(2))assert trip.hand[0].cells.length==1;
                j.turns=1;j.shield=0;
                j.progress=j.goal()-1;
                Arrays.fill(trip.board,0);Arrays.fill(trip.board,0,7,1);
                trip.hand[0]=Game.shape("1");
                assert trip.move(0,7,0).count==1;
                assert trip.over()==(stage==8);
            }
            assert picks==11&&trip.run.won()&&Game.read(trip.encode()).run.won();
        }
        Game chain=new Game(2,false);
        Journey j=chain.run;
        j.offers=0;j.stage=8;j.turns=10;j.powers=62;j.ranks=new int[]{0,1,1,2,1,2};
        chain.hand[0]=Game.shape("1");Arrays.fill(chain.board,0,7,1);
        Game.Result burst=chain.move(0,7,0);
        // Line + flash + spark + discharge = 5, plus 2 Reactor, no infinite feedback.
        assert burst.refund==2&&burst.energy==7&&j.charge==0&&burst.blast>0;
        j.progress=12;j.shield=0;
        Arrays.fill(chain.board,0,7,1);chain.hand[0]=Game.shape("1");
        assert chain.move(0,7,0).phase&&j.conditions()==7;
        j.spent=3;chain.hand[0]=Game.shape("1");
        Game.Result stone=chain.move(0,0,0);
        assert stone.tax&&stone.stone>=0&&chain.board[stone.stone]==7&&Game.read(chain.encode())!=null;
        chain.deal();assert chain.hand[2]==null;
        Game rescue=new Game(2,false);
        rescue.run.offers=0;rescue.run.powers=1;rescue.run.ranks[0]=2;rescue.run.turns=4;
        for(int i=0;i<64;i++)rescue.board[i]=(i+i/8)%2;
        for(int n=1;n<=3;n++){
            Arrays.fill(rescue.hand,Game.shape("111"));
            rescue.run.advance(rescue,new Game.Result());
            assert rescue.run.rescues==Math.min(n,2)&&rescue.stuck()==(n>2);
        }
        Game guard=new Game(true);guard.combo=2;guard.run.charge=1;
        guard.hand[0]=guard.hand[1]=Game.shape("1");
        guard.move(0,0,0);assert guard.combo==2&&guard.run.charge==0;
        guard.move(1,1,1);assert guard.combo==0;
        Game mark=new Game(1,false);mark.moves=9;mark.lines=2;
        assert mark.move(1,2,4).checkpoint==50&&mark.score==63;
        assert g.encode().equals(Game.read(g.encode()).encode());
        Arrays.fill(g.board,0);
        for(int i=0;i<7;i++){g.board[i*8+7]=2;g.board[56+i]=1;}
        g.hand[0]=Game.shape("1");
        Game.Result cross=g.move(0,7,7);
        assert cross.count==2&&Long.bitCount(cross.clear)==15&&cross.perfect&&cross.gain==181;
        Game.RANDOM.setSeed(20261222);
        int total=0;
        for(int round=0;round<200;round++){
            g=new Game(round%2==0);
            for(int t=0;t<200&&!g.over();t++){
                ArrayList<Integer> choices=new ArrayList<>();
                for(int k=0;k<3;k++)for(int i=0;i<64;i++)
                    if(g.fits(g.hand[k],i%8,i/8))choices.add(k*64+i);
                int v=choices.get(Game.RANDOM.nextInt(choices.size()));
                int before=g.score;
                Game.Result r=g.move(v/64,v%8,(v%64)/8);
                assert r!=null&&g.score>before;
                assert g.encode().equals(Game.read(g.encode()).encode());
                for(int i=0;i<8;i++){
                    int a=0,b=0;
                    for(int k=0;k<8;k++){if(g.board[i*8+k]!=0)a++;if(g.board[k*8+i]!=0)b++;}
                    assert a<8&&b<8;
                }
                total++;
            }
        }
        System.out.println("200 games, "+total+" moves, cross & save tests passed");
        HashSet<Integer> unique=new HashSet<>();
        // Reach late sectors through legal placements as well as forced last-turn fixtures.
        Game.RANDOM.setSeed(8123);
        int wins=0;
        for(int trial=0;trial<100;trial++){
            Game bot=new Game(2,false);
            while(!bot.over()){
                while(bot.run.offers!=0){
                    int id=Game.RANDOM.nextInt(6);
                    while((bot.run.offers&(1<<id))==0)id=(id+1)%6;
                    bot.run.choose(bot,id);
                }
                int move=-1;
                double best=-1;
                for(int k=0;k<3;k++)for(int i=0;i<64;i++){
                    Game.Result r=bot.preview(k,i%8,i/8);
                    if(r==null)continue;
                    double rating=20*r.count+2*Long.bitCount(r.added)+Game.RANDOM.nextDouble();
                    for(int offset:bot.hand[k].cells)for(int delta:Journey.OFFSETS){
                        int a=i+offset+delta;
                        if(a<0||a>=64||bot.board[a]!=0)rating++;
                    }
                    if(rating>best){best=rating;move=k*64+i;}
                }
                assert move>=0;
                bot.move(move/64,move%8,(move%64)/8);
                assert bot.moves<500;
                assert Game.read(bot.encode()).encode().equals(bot.encode());
            }
            if(bot.run.won())wins++;
        }
        assert wins>0&&wins<100;
        System.out.println("Expedition victories in 100 simulated routes: "+wins);
        for(int id=0;id<12;id++){
            short[] raw=Glass.render(id,Glass.DEFAULTS);
            byte[] wav=Glass.wav(raw);
            ByteBuffer data=ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
            assert data.getInt(24)==44100&&data.getInt(40)==raw.length*2&&wav.length==44+raw.length*2;
            assert raw[0]==0&&raw[raw.length-1]==0;
            assert unique.add(Arrays.hashCode(raw));
            int peak=0;for(short v:raw)peak=Math.max(peak,Math.abs((int)v));
            assert peak>600&&peak<32000;
            System.out.printf("%s %.2fs %.1fdBFS%n",Glass.ID[id],raw.length/44100.,20*Math.log10(peak/32767.));
            if(args.length>0)Files.write(Paths.get(args[0],Glass.ID[id]+".wav"),wav);
        }
    }
}
