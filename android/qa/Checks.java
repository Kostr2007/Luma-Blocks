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
