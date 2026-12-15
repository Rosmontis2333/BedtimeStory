package me.rosmontis.bedtime;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class Reader extends Service {
    static volatile String status="准备就绪", current="";
    static volatile long until;
    static volatile boolean running;
    static final ExecutorService worker=Executors.newSingleThreadExecutor();
    static final ExecutorService synth=Executors.newSingleThreadExecutor();
    static volatile int generation;
    Shelf shelf;
    SharedPreferences prefs;
    MediaSession session;
    AudioManager manager;
    AudioFocusRequest focus;
    PowerManager.WakeLock lock;
    MediaPlayer ambience;
    long started;
    NotificationManager notifier;
    final Handler main=new Handler(Looper.getMainLooper());
    final BroadcastReceiver unplug=new BroadcastReceiver() {
        public void onReceive(Context context,Intent intent){ stop("耳机已断开"); }
    };
    public IBinder onBind(Intent intent){return null;}
    public void onCreate(){
        super.onCreate();
        shelf=new Shelf(this);
        prefs=shelf.prefs;
        notifier=getSystemService(NotificationManager.class);
        notifier.createNotificationChannel(new NotificationChannel("story","睡前朗读",2));
        session=new MediaSession(this,"story");
        session.setCallback(new MediaSession.Callback(){
            public void onPause(){stop("已暂停");}
            public void onStop(){stop("已停止");}
            public void onPlay(){start("play");}
            public void onSkipToNext(){start("next");}
            public void onSkipToPrevious(){start("back");}
        });
        manager=getSystemService(AudioManager.class);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setOnAudioFocusChangeListener(change->{if(change<0)stop("其他应用正在播放");},main).build();
        lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"bedtime:read");
        lock.setReferenceCounted(false);
        registerReceiver(unplug,new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),Context.RECEIVER_NOT_EXPORTED);
    }
    PendingIntent action(String name) {
        return PendingIntent.getService(this,0,new Intent(this,Reader.class).setAction(name),PendingIntent.FLAG_IMMUTABLE);
    }
    Notification notice() {
        return new Notification.Builder(this,"story").setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(prefs.getString("title"+shelf.id(),"枕边物语")).setContentText(status)
            .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE))
            .addAction(android.R.drawable.ic_media_pause,"暂停",action("stop"))
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0))
            .setOnlyAlertOnce(true).build();
    }
    public int onStartCommand(Intent intent,int flags,int id) {
        start(intent.getAction());
        return START_NOT_STICKY;
    }
    void stop(String reason) {
        generation++;
        running=false;
        Speech.cancel();
        releaseAmbience();
        status=reason;
        until=0;
        main.removeCallbacksAndMessages(null);
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }
    public void onDestroy(){
        releaseAmbience();
        if(lock.isHeld())lock.release();
        manager.abandonAudioFocusRequest(focus);
        session.release();
        unregisterReceiver(unplug);
        super.onDestroy();
    }
    void releaseAmbience(){
        if(ambience!=null){ambience.release();ambience=null;}
    }
    float fade(){
        if(until==0)return 1f;
        long remaining=Math.max(0,until-SystemClock.elapsedRealtime());
        float portion=Math.min(1f,remaining/(float)Math.max(1,until-started));
        return Math.min(1f,remaining/60000f)*(.80f+.20f*portion);
    }
    void startAmbience(int run){
        releaseAmbience();
        String path=prefs.getString("background","");
        if(path.isEmpty() || !prefs.getBoolean("mix",false))return;
        try{
            ambience=new MediaPlayer();
            ambience.setDataSource(new File(getFilesDir(),path).getPath());
            ambience.setLooping(true);
            ambience.setOnPreparedListener(player->{
                if(player!=ambience || generation!=run)return;
                player.setVolume(.05f,.05f);
                player.start();
                main.post(new Runnable(){
                    public void run(){
                        if(run!=generation || player!=ambience)return;
                        float gain=fade()*prefs.getInt("mixLevel",6)/100f;
                        player.setVolume(gain,gain);
                        main.postDelayed(this,500);
                    }
                });
            });
            ambience.prepareAsync();
        }catch(Exception failure){releaseAmbience();}
    }
    void start(String command) {
        if ("stop".equals(command)){stop("已暂停");return;}
        int run=++generation;
        Speech.cancel();
        boolean cache="cache".equals(command);
        running=true;
        status=cache?"准备离线音频":"正在准备声音…";
        startForeground(31,notice());
        if(!cache && manager.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            stop("无法获取音频焦点");return;
        }
        session.setActive(!cache);
        session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING,-1,1)
            .setActions(PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS).build());
        lock.acquire(6*3600000L);
        int minutes=cache?0:prefs.getInt("minutes",45);
        started=SystemClock.elapsedRealtime();
        until=minutes>0?started+minutes*60000L:0;
        main.removeCallbacksAndMessages(null);
        if(!cache)startAmbience(run);else releaseAmbience();
        if(until>0)main.postDelayed(()->{if(run==generation)stop("定时结束");},minutes*60000L);
        worker.submit(()->{
            String result="播放结束";
            try {read(run,command,cache);}
            catch(Throwable failure){
                Throwable cause=failure instanceof ExecutionException?failure.getCause():failure;
                result="未完成 · "+cause.getMessage();
            }
            String message=result;
            main.post(()->{if(run==generation)stop(cache && message.equals("播放结束")?"缓存完成":message);});
        });
    }
    Future<File> make(int run,String line,int rate) {
        return synth.submit(()->{
            if(run!=generation)throw new CancellationException();
            return Speech.produce(shelf,line,rate);
        });
    }
    void read(int run,String command,boolean cache) throws Exception {
        try(Playback playback=new Playback(run)){
            readBook(run,command,cache,playback);
            playback.finish();
        }
    }
    void readBook(int run,String command,boolean cache,Playback playback) throws Exception {
        int rate=prefs.getInt("speed",95);
        if(command.startsWith("preview/")){
            for(String line:new String[]{"窗外的风慢慢静了下来。","今晚，我们再一起读一小段故事吧。"})
                playback.add(make(run,line,rate),()->status="平静朗读 · 试听");
            return;
        }
        List<String> entries=shelf.index();
        int chapter=shelf.chapter(),from=shelf.sentence();
        if("next".equals(command)||"back".equals(command)){
            chapter=Math.max(0,Math.min(entries.size()-1,chapter+("next".equals(command)?1:-1)));
            from=0;
        }
        long cached=0;
        String book=shelf.id();
        for (;chapter<entries.size() && run==generation;chapter++,from=0) {
            if(entries.get(chapter).startsWith("通知\t")&&prefs.getBoolean("skip",true))continue;
            List<String> lines=shelf.lines(chapter);
            for(int index=from;index<lines.size() && run==generation;index++){
                if(!shelf.id().equals(book))return;
                Future<File> audio=make(run,lines.get(index),rate);
                if(cache){
                    cached+=audio.get().length()/48+Calm.GAP_MS;
                    if(run!=generation)return;
                    status="已准备 "+cached/60000+" 分钟 · "+entries.get(chapter);
                    if(cached>=prefs.getInt("ahead",120)*60000L)return;
                    if(getSystemService(PowerManager.class).getCurrentThermalStatus()>=3)throw new IOException("手机温度较高，已停止预生成");
                }else{
                    int part=chapter,line=index,first=from;
                    playback.add(audio,()->position(book,entries,lines,part,line,first));
                }
            }
            if(!cache && prefs.getInt("minutes",45)==-1)return;
        }
    }
    void position(String book,List<String> entries,List<String> lines,int chapter,int index,int from){
                    current=lines.get(index);
                    shelf.position(chapter,index);
                    long minute=System.currentTimeMillis()/60000;
                    if(prefs.getLong("minute"+book,-1)!=minute){
                        int slot=prefs.getInt("slot"+book,0);
                        prefs.edit().putLong("minute"+book,minute).putInt("slot"+book,(slot+1)%61)
                            .putString("history"+book+slot,chapter+","+index).apply();
                    }
                    status="平静朗读 · "+(index+1)+"/"+lines.size();
                    if(index==from) {
                        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,entries.get(chapter)).build());
                        notifier.notify(31,notice());
                    }
    }
    final class Playback implements AutoCloseable {
        final int run;
        final ArrayDeque<Future<File>> queue=new ArrayDeque<>();
        final ArrayDeque<Runnable> updates=new ArrayDeque<>();
        AudioTrack output;
        long frames;
        Playback(int run){this.run=run;}
        void add(Future<File> audio,Runnable update) throws Exception {
            queue.add(audio);
            updates.add(update);
            if(queue.size()>=7)next();
        }
        void next() throws Exception {
            Future<File> audio=queue.remove();
            if(output==null){
                status="平静朗读 · 正在预缓冲…";
                int ahead=0;
                for(Future<File> pending:queue){
                    pending.get();
                    if(++ahead==2)break;
                }
            }
            if(output!=null)write(Calm.GAP);
            if(run!=generation)return;
            byte[] pcm=Calm.trim(java.nio.file.Files.readAllBytes(audio.get().toPath()));
            if(run!=generation)return;
            if(output==null){
                output=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setAudioFormat(new AudioFormat.Builder().setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setSampleRate(24000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(Math.max(9600,AudioTrack.getMinBufferSize(24000,4,2))).build();
                output.play();
            }
            if(run!=generation)return;
            updates.remove().run();
            write(pcm);
        }
        void write(byte[] bytes) throws IOException {
            int sent=0;
            while(sent<bytes.length && run==generation){
                output.setVolume(fade());
                int written=output.write(bytes,sent,Math.min(4800,bytes.length-sent));
                if(written<=0)throw new IOException("播放中断");
                sent+=written;
                frames+=written/2;
            }
        }
        void finish() throws Exception {
            while(run==generation && !queue.isEmpty())next();
            if(output==null)return;
            long deadline=SystemClock.elapsedRealtime()+3000;
            while(run==generation && Integer.toUnsignedLong(output.getPlaybackHeadPosition())<frames && SystemClock.elapsedRealtime()<deadline)Thread.sleep(15);
        }
        public void close(){
            for(Future<File> pending:queue)pending.cancel(false);
            if(output!=null){output.pause();output.flush();output.release();}
        }
    }
}
