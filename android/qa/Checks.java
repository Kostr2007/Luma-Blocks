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
        for(int run=0;run<100;run++){
            Game trip=new Game(2,false);
            for(int stage=0;stage<5;stage++){
                Journey j=trip.run;
                assert stage==j.stage && j.offers!=0 && !trip.over() && trip.move(1,2,4)==null;
                assert trip.encode().equals(Game.read(trip.encode()).encode());
                int offer=Integer.numberOfTrailingZeros(j.offers);
                j.choose(trip,offer);
                assert j.has(offer) && !trip.over() && j.turns==12+stage*3+(j.has(1)?4:0);
                if(j.has(2))assert trip.hand[0].cells.length==1;
                j.turns=1;
                j.progress=j.goal()-1;
                Arrays.fill(trip.board,0);
                Arrays.fill(trip.board,0,7,1);
                trip.hand[0]=Game.shape("1");
                assert trip.move(0,7,0).count==1;
                assert trip.over()==(stage==4);
            }
            assert trip.run.won()&&Game.read(trip.encode()).run.won();
        }
        Game rescue=new Game(2,false);
        rescue.run.offers=0;rescue.run.powers=1;rescue.run.turns=3;
        for(int i=0;i<64;i++)rescue.board[i]=(i+i/8)%2;
        Arrays.fill(rescue.hand,Game.shape("111"));
        rescue.run.advance(rescue,0);
        assert rescue.run.rescued&&!rescue.stuck();
        rescue.run.powers=56;rescue.run.advance(rescue,2);
        assert rescue.run.progress==5&&rescue.run.turns==2;
        assert g.encode().equals(Game.read(g.encode()).encode());
        Arrays.fill(g.board,0);
        for(int i=0;i<7;i++){g.board[i*8+7]=2;g.board[56+i]=1;}
        g.hand[0]=Game.shape("1");
        Game.Result cross=g.move(0,7,7);
        assert cross.count==2&&Long.bitCount(cross.clear)==15&&cross.perfect&&cross.gain==181;
        Game.RANDOM.setSeed(20261222);
        int total=0;
        for(int j=0;j<200;j++){
            g=new Game(j%2==0);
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
