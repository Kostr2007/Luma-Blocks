package io.github.kostr2007.luma;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Render samples away from the UI thread. Only swap a sound after SoundPool loads it. */
final class SoundBank {
    final int[][] params=new int[12][4];
    final short[][] pcm=new short[12][];
    private final int[] current=new int[12], pending=new int[12], revision=new int[12];
    private final boolean[] requested=new boolean[12];
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final SoundPool pool=new SoundPool.Builder().setMaxStreams(6)
        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
    private final File cache;
    private final SharedPreferences prefs;
    boolean enabled,active=true;
    private boolean closed;
    Runnable update;
    SoundBank(Context c,SharedPreferences prefs){
        this.prefs=prefs;
        enabled=prefs.getBoolean("sound",true);
        cache=c.getCacheDir();
        pool.setOnLoadCompleteListener((sp,sample,status)->{
            if(closed)return;
            for(int i=0;i<12;i++){
                if(pending[i]!=sample)continue;
                pending[i]=0;
                if(status==0){
                    if(current[i]!=0)sp.unload(current[i]);
                    current[i]=sample;
                    if(requested[i]&&active)playNow(i);
                }
                requested[i]=false;return;
            }
            sp.unload(sample);
        });
        for(int i=0;i<12;i++){
            for(int j=0;j<4;j++)params[i][j]=prefs.getInt("s"+i+"."+j,Glass.DEFAULTS[j]);
            render(i,false);
        }
    }
    void commit(int id){
        SharedPreferences.Editor edit=prefs.edit();
        for(int j=0;j<4;j++)edit.putInt("s"+id+"."+j,params[id][j]);
        edit.apply();render(id,true);
    }
    void render(int id,boolean preview){
        int version=++revision[id]; int[] setting=params[id].clone();
        pending[id]=0; requested[id]=preview;
        worker.execute(()->{
            short[] wave=Glass.render(id,setting);
            File file=new File(cache,"luma-"+id+"-"+version+".wav");
            try(FileOutputStream out=new FileOutputStream(file)){out.write(Glass.wav(wave));}
            catch(Exception ignored){return;}
            ui.post(()->{
                if(!closed&&version==revision[id]){
                    pcm[id]=wave;
                    pending[id]=pool.load(file.getPath(),1);
                    if(update!=null)update.run();
                }
                file.delete();
            });
        });
    }
    private void playNow(int id){pool.play(current[id],1,1,1,0,1);}
    void preview(int id){
        if(!active||closed)return;
        if(current[id]==0||pending[id]!=0)requested[id]=true;
        else playNow(id);
    }
    void play(int id){if(enabled)preview(id);}
    void place(int color){
        if(enabled&&active&&current[Glass.PLACE]!=0)pool.play(current[Glass.PLACE],1,1,1,0,Flare.PITCH[color]);
        else play(Glass.PLACE);
    }
    void mute(){
        enabled=!enabled;prefs.edit().putBoolean("sound",enabled).apply();
        if(!enabled)pause();active=true;
        if(enabled)play(Glass.CONFIRM);
    }
    void pause(){active=false;pool.autoPause();java.util.Arrays.fill(requested,false);}
    void release(){closed=true;pool.release();worker.shutdownNow();}
}
