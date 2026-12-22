package io.github.kostr2007.luma;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Deterministic mono PCM, shared by playback, oscilloscope and WAV export. */
final class Glass {
    static final int TOUCH=0,HOVER=1,OPEN=2,CLOSE=3,CONFIRM=4,ERROR=5,NOTICE=6,
        SLIDER=7,PLACE=8,CLEAR=9,COMBO=10,OVER=11, RATE=44100;
    static final String[] LABEL={"Касание","Наведение","Открытие","Закрытие","Подтверждение","Ошибка",
        "Уведомление","Ползунок","Установка блока","Линия","Комбо","Конец игры"};
    static final String[] ID={"touch","hover","open","close","confirm","error","notice","slider","place","clear","combo","over"};
    static final String[] PARAM={"Громкость","Высота","Длина","Пространство"};
    static final int[] DEFAULTS={68,50,45,32};
    static final double[][] NOTES={{740},{1046},{330,494,659},{587,440,294},{523,784},{220,207.65},
        {880,1174},{988},{294,587},{523,659,784},{523,784,988,1174},{440,370,294,220}};
    static final double[] STEP={0,0,.044,.038,.057,.083,.086,0,.012,.057,.058,.138};
    static final double[] TAU={.021,.014,.082,.069,.069,.047,.12,.016,.047,.105,.115,.172};
    static final double[] LEVEL={.30,.16,.22,.21,.23,.22,.20,.21,.34,.23,.22,.23};
    static final double TWO_PI=Math.PI*2;
    static short[] render(int id,int[] settings){
        double vol=settings[0]/100., pitch=Math.pow(2,(settings[1]-50)/100.);
        double decay=TAU[id]*(.45+settings[2]*.0122),room=settings[3]/100.;
        double[] notes=NOTES[id];
        int len=(int)((STEP[id]*(notes.length-1)+decay*6+.15*room+.012)*RATE);
        float[] dry=new float[len];
        for(int note=0;note<notes.length;note++){
            double f=notes[note]*pitch,phase=0,attack=id==OPEN||id==CLOSE||id==OVER?.012:.002;
            int offset=(int)(note*STEP[id]*RATE);
            double bend=id==OPEN?-.13:id==CLOSE?.12:id==PLACE?.19:.019;
            double e=1,a=1,b=1,rel=Math.exp(-1/(RATE*decay)),atk=Math.exp(-1/(RATE*attack)),gliss=Math.exp(-1./(RATE*.013));
            for(int j=offset;j<len&&e>.001;j++){
                phase+=TWO_PI*f*(1+bend*b)/RATE;
                double harmonics=Math.sin(phase)+(.20*Math.sin(2.012*phase)+.083*Math.sin(3.026*phase))*e;
                if(id==PLACE||id==OVER)harmonics+=.45*Math.sin(.5*phase);
                dry[j]+=(float)((1-a)*e*harmonics*LEVEL[id]);
                e*=rel;a*=atk;b*=gliss;
            }
        }
        // Three short, damped reflections, with a slow fade on the tail.
        short[] output=new short[len];float[] wet=new float[len];double smooth=0;
        for(int n=0;n<len;n++){
            double echo=(n>=797?wet[n-797]*.28:0)+(n>=1193?wet[n-1193]*.21:0)+(n>=1777?wet[n-1777]*.17:0);
            wet[n]=(float)(dry[n]+echo*.76);
            smooth+=.39*(dry[n]+room*echo-smooth);
            double v=vol*Math.tanh(smooth*1.35)*Math.min(1,(len-1-n)/440.);
            output[n]=(short)Math.round(v*32767);
        }
        return output;
    }
    static byte[] wav(short[] pcm){
        int n=pcm.length*2;
        ByteBuffer w=ByteBuffer.allocate(44+n).order(ByteOrder.LITTLE_ENDIAN);
        w.putInt(0x46464952).putInt(n+36).putInt(0x45564157).putInt(0x20746d66).putInt(16)
            .putShort((short)1).putShort((short)1).putInt(RATE).putInt(RATE*2)
            .putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(n);
        for(short v:pcm)w.putShort(v);
        return w.array();
    }
}
