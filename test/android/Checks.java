package me.rosmontis.bedtime.check;

import android.app.*;
import android.content.*;
import android.os.*;
import android.util.Base64;
import java.io.*;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
import java.lang.reflect.*;

public class Checks extends Instrumentation {
    private void checkReferences(Context app, SharedPreferences prefs, List<File> fixtures) throws Exception {
        String name=app.getPackageName();
        Method reference=app.getClassLoader().loadClass(name+".Speech").getDeclaredMethod("reference",SharedPreferences.class,String.class,int.class);
        reference.setAccessible(true);
        Constructor<?> decoder=app.getClassLoader().loadClass(name+".Voice").getDeclaredConstructor(File.class,int.class,int.class);
        decoder.setAccessible(true);
        for(int style=0;style<9;style++){
            String expected=style==0?"ros.wav":"ros"+style+".wav";
            String actual=(String)reference.invoke(null,prefs,"ros.wav",style);
            if(!expected.equals(actual))throw new AssertionError("Reference "+style);
            if(!"alternate".equals(reference.invoke(null,prefs,"alternate",style)))throw new AssertionError("Role isolation");
            File file=File.createTempFile("voice",".wav",app.getCacheDir());
            fixtures.add(file);
            try(InputStream input=app.getAssets().open(actual);FileOutputStream output=new FileOutputStream(file)){
                byte[] data=new byte[16384];
                int length;
                while((length=input.read(data))>0)output.write(data,0,length);
            }
            decoder.newInstance(file,0,8000);
        }
        prefs.edit().putBoolean("dynamic/ros.wav",false).apply();
        if(!"ros.wav".equals(reference.invoke(null,prefs,"ros.wav",3)))throw new AssertionError("Fixed reference");
        prefs.edit().remove("dynamic/ros.wav").apply();
    }
    public void onCreate(Bundle args){
        super.onCreate(args);
        start();
    }
    public void onStart(){
        Bundle result=new Bundle();
        List<File> fixtures=new ArrayList<>();
        int code=Activity.RESULT_CANCELED;
        Context app=getTargetContext();
        SharedPreferences prefs=app.getSharedPreferences("night",0);
        String name=app.getPackageName();
        Intent service=new Intent().setClassName(name,name+".Reader");
        boolean started=false;
        try{
            if(!"ranchu".equals(Build.HARDWARE) || !prefs.getAll().isEmpty())
                throw new IllegalStateException("Requires a fresh empty emulator installation");
            startActivitySync(new Intent().setClassName(name,name+".Main").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForIdleSync();
            checkReferences(app,prefs,fixtures);
            File folder=new File(app.getFilesDir(),"audio");
            folder.mkdirs();
            List<String> lines=Files.readAllLines(new File(app.getFilesDir(),"books/demo/0.txt").toPath());
            for(String line:lines){
                String unique="ros.wav/0/8000/温柔自然，轻声讲故事/95/"+line;
                String hash=Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(unique.getBytes("UTF-8")),11);
                File file=new File(folder,hash+".pcm");
                if(!file.createNewFile())throw new IOException("Fixture collision");
                fixtures.add(file);
                try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))){
                    for(int sample=0;sample<48000;sample++){
                        short amplitude=(short)(250*Math.sin(sample*2*Math.PI*330/24000));
                        out.writeShort(Short.reverseBytes(amplitude));
                    }
                }
            }
            app.startForegroundService(service.setAction("play"));
            started=true;
            long deadline=SystemClock.elapsedRealtime()+10000;
            while(prefs.getInt("linedemo",0)==0 && SystemClock.elapsedRealtime()<deadline)Thread.sleep(80);
            if(prefs.getInt("linedemo",0)!=1)throw new AssertionError("Did not reach second sentence");
            app.startService(service.setAction("stop"));
            Thread.sleep(3200);
            if(prefs.getInt("linedemo",0)!=1 || prefs.getInt("chapterdemo",0)!=0)throw new AssertionError("Pause failed");
            if(!prefs.contains("historydemo0"))throw new AssertionError("Missing sleep history");
            result.putString("result","PASS: nine reference mappings and decodes, role isolation, fixed mode, cached PCM, next sentence, pause and sleep history");
            code=Activity.RESULT_OK;
        }catch(Throwable error){
            result.putString("error",error.toString());
        }finally{
            if(started)app.stopService(service);
            for(File file:fixtures)file.delete();
            finish(code,result);
        }
    }
}
