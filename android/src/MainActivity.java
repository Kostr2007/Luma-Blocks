package io.github.kostr2007.luma;

import android.app.Activity;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Toast;
import java.io.OutputStream;

public class MainActivity extends Activity implements SensorEventListener {
    LumaView game;
    SensorManager motion;
    int exporting=-1;
    int[] snapshot;
    boolean picker;

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(0x700);
        if(Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
        motion=getSystemService(SensorManager.class);
        game=new LumaView(this);
        setContentView(game);
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::back);
        if(b!=null){
            exporting=b.getInt("export",-1);
            snapshot=b.getIntArray("settings");
            if(exporting>=0){picker=true;game.tone=exporting;game.page=LumaView.LAB;}
        }
    }
    void back(){if(!game.back())moveTaskToBack(true);}
    @Override public void onBackPressed(){back();}
    @Override protected void onResume(){
        super.onResume();
        game.audio.active=true;
        game.motionEnabled=Settings.Global.getFloat(getContentResolver(),"animator_duration_scale",1)>0;
        if(motion!=null&&game.motionEnabled){
            Sensor s=motion.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if(s!=null)motion.registerListener(this,s,SensorManager.SENSOR_DELAY_GAME);
        }
        game.invalidate();
    }
    @Override protected void onPause(){
        if(motion!=null)motion.unregisterListener(this);
        game.suspend(picker);
        super.onPause();
    }
    @Override protected void onDestroy(){game.audio.release();super.onDestroy();}
    @Override public void onSensorChanged(SensorEvent event){
        game.tilt(event.values[0],event.values[1]);
    }
    @Override public void onAccuracyChanged(Sensor sensor,int accuracy){}
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putInt("export",exporting);b.putIntArray("settings",snapshot);
    }
    void export(int id,int[] settings){
        exporting=id;snapshot=settings.clone();
        Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("audio/wav").putExtra(Intent.EXTRA_TITLE,"Luma-"+Glass.ID[id]+".wav");
        try{picker=true;startActivityForResult(save,7);}
        catch(android.content.ActivityNotFoundException e){picker=false;exporting=-1;note("Нет приложения для сохранения файла");}
    }
    void note(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    @Override protected void onActivityResult(int request,int result,Intent intent){
        super.onActivityResult(request,result,intent);
        if(request!=7)return;
        picker=false;
        int id=exporting;int[] values=snapshot;exporting=-1;snapshot=null;
        if(result!=RESULT_OK||intent==null||intent.getData()==null||id<0||values==null)return;
        Uri uri=intent.getData();
        new Thread(()->{
            try(OutputStream stream=getContentResolver().openOutputStream(uri,"wt")){
                stream.write(Glass.wav(Glass.render(id,values)));
            }catch(Exception e){runOnUiThread(()->note("Не удалось сохранить WAV"));return;}
            runOnUiThread(()->{if(!isDestroyed()){note("Звук сохранён");game.audio.play(Glass.NOTICE);}});
        },"WAV export").start();
    }
}
