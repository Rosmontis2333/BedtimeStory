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
    private void checkRemoval(Context app,SharedPreferences prefs) throws Exception {
        Class<?> type=app.getClassLoader().loadClass(app.getPackageName()+".Shelf");
        Constructor<?> constructor=type.getDeclaredConstructor(Context.class);
        constructor.setAccessible(true);
        Object shelf=constructor.newInstance(app);
        Method install=type.getDeclaredMethod("install",String.class,String.class,String.class);
        Method remove=type.getDeclaredMethod("remove",String.class);
        install.setAccessible(true);
        remove.setAccessible(true);
        String id=UUID.randomUUID().toString();
        install.invoke(shelf,"临时书","第一章 测试\n今晚的星光很明亮。",id);
        File plan=new File(app.getFilesDir(),"plan9-"+UUID.randomUUID()+"-"+id+"-0-0");
        if(!plan.createNewFile())throw new AssertionError("Plan collision");
        prefs.edit().putInt("markC"+id,0).putString("history"+id+"60","0,0").apply();
        remove.invoke(shelf,id);
        if(plan.exists() || new File(app.getFilesDir(),"books/"+id).exists() ||
            prefs.contains("markC"+id) || prefs.contains("history"+id+"60") ||
            prefs.contains("title"+id) || !"demo".equals(prefs.getString("book",null)))
            throw new AssertionError("Book removal");
    }
    private void checkKey(Context app,SharedPreferences prefs) throws Exception {
        Class<?> director=app.getClassLoader().loadClass(app.getPackageName()+".Director");
        Method save=director.getDeclaredMethod("save",SharedPreferences.class,String.class,String.class,String.class,boolean.class);
        Method secret=director.getDeclaredMethod("secret",SharedPreferences.class);
        save.setAccessible(true);
        secret.setAccessible(true);
        String url="https://example.org/v1";
        save.invoke(null,prefs,url,"test","dummy",false);
        save.invoke(null,prefs,url+"/","other","",false);
        if(!"dummy".equals(secret.invoke(null,prefs)))throw new AssertionError("Same endpoint lost key");
        prefs.edit().putBoolean("ai",true).apply();
        save.invoke(null,prefs,"https://example.org/v2","other","",false);
        if(prefs.getBoolean("ai",false)||prefs.contains("secret")||prefs.contains("iv"))throw new AssertionError("Cross-endpoint credentials");
        prefs.edit().remove("endpoint").remove("model").apply();
    }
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
            checkKey(app,prefs);
            checkRemoval(app,prefs);
            checkReferences(app,prefs,fixtures);
            File folder=new File(app.getFilesDir(),"audio");
            folder.mkdirs();
            List<String> lines=Files.readAllLines(new File(app.getFilesDir(),"books/demo/0.txt").toPath());
            for(String line:lines){
                String unique="ros.wav/0/8000/平静自然，平铺直叙，语速均匀，语调平稳，音量稳定/95/"+line;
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
            prefs.edit().putInt("minutes",-1).putInt("fixedStyle",7).putInt("strength",100).apply();
            app.startForegroundService(service.setAction("play"));
            started=true;
            long deadline=SystemClock.elapsedRealtime()+10000;
            while(prefs.getInt("linedemo",0)==0 && SystemClock.elapsedRealtime()<deadline)Thread.sleep(80);
            if(prefs.getInt("linedemo",0)!=1)throw new AssertionError("Did not reach second sentence");
            app.startService(service.setAction("stop"));
            Thread.sleep(3200);
            if(prefs.getInt("linedemo",0)!=1 || prefs.getInt("chapterdemo",0)!=0)throw new AssertionError("Pause failed");
            if(!prefs.contains("historydemo0"))throw new AssertionError("Missing sleep history");
            File first=new File(app.getFilesDir(),"books/demo/0.txt");
            File second=new File(app.getFilesDir(),"books/demo/1.txt");
            List<String> original=Files.readAllLines(second.toPath());
            try{
                Files.write(first.toPath(),Collections.nCopies(34,lines.get(0)));
                Files.write(second.toPath(),Collections.nCopies(4,lines.get(0)));
                try(RandomAccessFile clip=new RandomAccessFile(fixtures.get(fixtures.size()-lines.size()),"rw")){
                    clip.setLength(4800);
                }
                prefs.edit().putInt("linedemo",26).putInt("minutes",45).apply();
                app.startForegroundService(service.setAction("play"));
                deadline=SystemClock.elapsedRealtime()+10000;
                while(prefs.getInt("linedemo",0)==26 && SystemClock.elapsedRealtime()<deadline)Thread.sleep(20);
                long start=SystemClock.elapsedRealtime();
                if(prefs.getInt("linedemo",0)!=27)throw new AssertionError("Resume failed");
                while(prefs.getInt("chapterdemo",0)==0 && SystemClock.elapsedRealtime()<deadline)Thread.sleep(20);
                long elapsed=SystemClock.elapsedRealtime()-start;
                app.startService(service.setAction("stop"));
                if(prefs.getInt("chapterdemo",0)!=1 || Math.abs(elapsed-3150)>300)
                    throw new AssertionError("Seven 450 ms intervals took "+elapsed+" ms");
                result.putString("intervals","Seven intervals across sentence 32 and chapter boundary: "+elapsed+" ms");
            }finally{
                Files.write(first.toPath(),lines);
                Files.write(second.toPath(),original);
            }
            result.putString("result","PASS: endpoint keys, book removal, nine reference mappings and decodes, role isolation, fixed mode, cached PCM, next sentence, pause and sleep history");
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
