package me.rosmontis.bedtime;

import static io.bellbird.tts.EngineBridge.*;
import android.content.*;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import org.json.JSONObject;

final class Speech {
    private static boolean ready;
    private static long token;
    static volatile String device="待首次合成 · 原音和缓存无需加载模型";
    static volatile String diagnosis="";
    static volatile boolean testing;

    static void check(Shelf shelf) {
        if(testing || Reader.running)return;
        testing=true;
        diagnosis="正在检测，首次准备需要一些时间…";
        Reader.synth.execute(()->{
            try {
                initialize(shelf);
                diagnosis="正在合成测试句…";
                File output=render(shelf,"晚安，愿你有个好梦。",0,95,true);
                try {
                    if(output.length()<4800)throw new IOException("音频过短");
                    int audible=0;
                    try(BufferedInputStream audio=new BufferedInputStream(new FileInputStream(output))){
                        int low;
                        while((low=audio.read())>=0){
                            int high=audio.read();
                            if(high<0)throw new IOException("音频不完整");
                            if(Math.abs((short)(low | high<<8))>100)audible++;
                        }
                    }
                    if(audible<240)throw new IOException("音频接近静音，请检查参考录音");
                    diagnosis=String.format(Locale.CHINA,"检测通过 · 已合成 %.1f 秒非静音音频",output.length()/48000.0);
                } finally {output.delete();}
            } catch(Exception | LinkageError failure){
                diagnosis=ready?"合成失败 · "+failure.getMessage():"";
            } finally {testing=false;}
        });
    }

    static synchronized void cancel() {
        if (token!=0) nativeCancel(token);
    }
    static synchronized long open() {
        token=nativeCancelTokenNew();
        return token;
    }
    static synchronized void close() {
        if (token!=0) nativeCancelTokenFree(token);
        token=0;
    }
    static void extract(Context app,String key,File target) throws IOException {
        if (target.isFile()) return;
        target.getParentFile().mkdirs();
        File pending=new File(target+".part");
        try (InputStream input=app.getAssets().open(key,2); OutputStream out=new FileOutputStream(pending)) {
            byte[] bytes=new byte[262144];
            int count;
            while ((count=input.read(bytes))!=-1) out.write(bytes,0,count);
        }
        if (!pending.renameTo(target)) throw new IOException("写入失败，请检查空间");
    }
    static void initialize(Shelf shelf) throws Exception {
        if (ready) return;
        device="正在准备本地模型…";
        try {load(shelf);}
        catch(Exception | LinkageError error){
            device="加载失败 · "+error.getMessage();
            throw error;
        }
    }
    private static void load(Shelf shelf) throws Exception {
        File root=new File(shelf.app.getFilesDir(),"v79-1");
        File voices=new File(root,"voices");
        voices.mkdirs();
        File backend=new File(root,"accel/qnn");
        String gen="gen_cba17ceac5c3a0e6";
        for (String name:shelf.app.getAssets().list("graphs"))
            extract(shelf.app,"graphs/"+name,new File(new File(backend,gen),name));
        extract(shelf.app,"backend.txt",new File(backend,".accel_backend_manifest"));
        Files.write(new File(root,".accel_staged_manifest").toPath(),"model-v1\nqnn\n".getBytes("UTF-8"));
        nativeSetVoicesDir(voices.getPath());
        int status;
        try(android.content.res.AssetFileDescriptor model=shelf.app.getAssets().openFd("model.qtts")){
            status=nativeInitFromFd(model.getParcelFileDescriptor().getFd(),model.getStartOffset(),model.getLength(),root.getPath());
        }
        if (status==3) throw new IOException("模型未能启动 (3) · 检查骁龙 8 至尊版 v79 加速支持与模型完整性");
        if (status!=0) throw new IOException("模型初始化失败 "+status);
        if (nativeSetVoicesDir(voices.getPath())!=0) throw new IOException("音色目录不可用");
        device=nativeIsHtpActive()?"NPU · v79":"未启用 NPU";
        ready=true;
    }
    static String voice(Shelf shelf, String sample,long cancel) throws Exception {
        String existing=shelf.prefs.getString("voice"+sample,null);
        if (existing!=null) return existing;
        File file=new File(shelf.app.getFilesDir(),sample);
        if (sample.endsWith(".wav")) extract(shelf.app,sample,file);
        Voice audio=new Voice(file,shelf.prefs.getInt("start"+sample,0),shelf.prefs.getInt("length"+sample,8000));
        int[] status=new int[1];
        String result=nativeCreateVoiceFromPcm(shelf.prefs.getString("name"+sample,builtinLabel(sample)),audio.pcm,audio.rate,"zh-CN",cancel,status);
        if (result==null || status[0]!=0) throw new IOException("音色创建失败 "+status[0]);
        String id=new JSONObject(result).getString("voice_id");
        shelf.prefs.edit().putString("voice"+sample,id).apply();
        return id;
    }
    static String builtinLabel(String sample){
        return sample.matches("ros[1-8]\\.wav")?"迷迭香 · "+Emotion.names[sample.charAt(3)-'0']:"迷迭香";
    }
    static String reference(SharedPreferences prefs,String main,int style){
        if(!prefs.getBoolean("dynamic/"+main,true))return main;
        String asset="ros"+style+".wav";
        String fallback=main.equals("ros.wav") && prefs.getBoolean("has/"+asset,false)?asset:main;
        return prefs.getString("emotion/"+main+"/"+style,fallback);
    }
    static File produce(Shelf shelf,String text,int style,int speed) throws Exception {
        return render(shelf,text,style,speed,false);
    }
    private static File render(Shelf shelf,String text,int style,int speed,boolean test) throws Exception {
        String main=shelf.prefs.getString("sample","ros.wav");
        String sample=reference(shelf.prefs,main,style);
        String prompt=Emotion.prompt(style,shelf.prefs.getInt("strength",35));
        String unique=sample+"/"+shelf.prefs.getInt("start"+sample,0)+"/"+shelf.prefs.getInt("length"+sample,8000)+"/"+prompt+"/"+speed+"/"+text;
        String hash=android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(unique.getBytes("UTF-8")),11);
        File cache=new File(shelf.app.getFilesDir(),"audio");
        cache.mkdirs();
        File file=new File(cache,(test?UUID.randomUUID().toString():hash)+".pcm");
        if (file.length()>0) return file;
        initialize(shelf);
        long cancel=open();
        long stream=0;
        File pending=new File(file+".tmp");
        try {
            String id=voice(shelf,sample,cancel);
            int[] meta=new int[2];
            stream=nativeSynthesizeStreamWithControl(text,id,speed/100f,prompt,cancel,meta);
            if (stream==0) throw new IOException("合成失败 "+meta[0]);
            ByteBuffer buffer=ByteBuffer.allocateDirect(9600);
            try (FileOutputStream out=new FileOutputStream(pending)) {
                do {
                    buffer.clear();
                    int status=nativeReadPcmInto(stream,buffer,meta);
                    if (status!=0) throw new IOException("语音流异常 "+status);
                    buffer.position(0).limit(meta[0]);
                    while (buffer.hasRemaining()) out.getChannel().write(buffer);
                } while (meta[1]==0);
            }
            if (pending.length()==0 || !pending.renameTo(file)) throw new IOException("无法缓存语音");
            return file;
        } finally {
            if (stream!=0) nativeStreamFree(stream);
            close();
            pending.delete();
        }
    }
}
