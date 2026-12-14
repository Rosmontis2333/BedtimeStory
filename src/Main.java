package me.rosmontis.bedtime;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;

public class Main extends Activity {
    static final int INK=0xffedeaf9, MUTE=0xffaaa9c6, LILAC=0xffc7bbff, PANEL=0xff25253c;
    Shelf shelf;
    SharedPreferences prefs;
    LinearLayout page;
    TextView state,phrase,clock,toggle;
    MediaPlayer preview;
    int previewId;
    final Handler main=new Handler(Looper.getMainLooper());
    final ExecutorService imports=Executors.newSingleThreadExecutor();
    int tab;
    int px(int dp){return Math.round(dp*getResources().getDisplayMetrics().density);}
    GradientDrawable panel(int color,int radius) {
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(px(radius));
        return shape;
    }
    TextView text(LinearLayout parent,String label,int size,int color) {
        TextView view=new TextView(this);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setLineSpacing(px(3),1);
        view.setPadding(px(6),px(7),px(6),px(7));
        parent.addView(view,new LinearLayout.LayoutParams(-1,-2));
        return view;
    }
    LinearLayout row(LinearLayout parent) {
        LinearLayout row=new LinearLayout(this);
        parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
        return row;
    }
    TextView button(LinearLayout parent,String label,boolean primary,Runnable action) {
        TextView view=text(parent,label,15,primary?0xff201830:INK);
        view.setBackground(panel(primary?LILAC:PANEL,18));
        view.setMinHeight(px(52));
        view.setGravity(Gravity.CENTER);
        view.setOnClickListener(item->action.run());
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(parent.getOrientation()==0?0:-1,-2, parent.getOrientation()==0?1:0);
        params.setMargins(px(3),px(5),px(3),px(5));
        view.setLayoutParams(params);
        return view;
    }
    void toast(String info){Toast.makeText(this,info,Toast.LENGTH_LONG).show();}
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        shelf=new Shelf(this);
        prefs=shelf.prefs;
        try{
            Set<String> files=new HashSet<>(Arrays.asList(getAssets().list("")));
            SharedPreferences.Editor editor=prefs.edit();
            for(int index=1;index<Emotion.names.length;index++){
                String asset="ros"+index+".wav";
                editor.putBoolean("has/"+asset,files.contains(asset));
            }
            editor.apply();
        }catch(IOException error){toast("无法读取内置参考音频");}
        if(!prefs.contains("book"))try{
            shelf.install("海边的灯塔","第一章  晚风\n黄昏时，海面慢慢变成了淡紫色。小船靠在木桥旁边，随着波浪轻轻摇晃。\n灯塔的窗子亮了起来。有人把一杯温牛奶放在窗边，翻开了昨天没有读完的书。\n第二章  星星\n远处的星星一颗接一颗地亮起来。海风吹过白色窗帘，夜晚安静极了。","demo");
        } catch(Exception failure){toast(failure.toString());}
        show(0);
        main.post(new Runnable(){
            public void run(){
                if(tab==2 && state!=null)state.setText(Reader.status);
                if(tab==0 && state!=null){
                    state.setText(Reader.status);
                    if(!Reader.current.isEmpty()) phrase.setText(Reader.current);
                    toggle.setText(Reader.running?"暂停":"▶   继续听");
                    long seconds=Math.max(0,(Reader.until-SystemClock.elapsedRealtime())/1000);
                    clock.setText(seconds>0?String.format(Locale.CHINA,"☾   %02d:%02d",seconds/60,seconds%60):timer());
                }
                main.postDelayed(this,450);
            }
        });
    }
    protected void onDestroy(){
        main.removeCallbacksAndMessages(null);
        if(preview!=null)preview.release();
        imports.shutdown();
        super.onDestroy();
    }
    void show(int section) {
        tab=section;
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(1);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff25243e,0xff10111f,0xff0f101a}));
        root.setOnApplyWindowInsetsListener((view,insets)->{
            Insets edges=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            view.setPadding(edges.left+px(16),edges.top+px(14),edges.right+px(16),edges.bottom+px(8));
            return insets;
        });
        ScrollView scroll=new ScrollView(this);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        page=new LinearLayout(this);
        page.setOrientation(1);
        scroll.addView(page);
        text(page,"☾   枕 边 物 语     /     "+new String[]{"今夜","书架","声音工坊","偏好设置"}[tab],13,LILAC);
        LinearLayout nav=row(root);
        String[] tabs={"今夜","书架","声音","设置"};
        for(int index=0;index<4;index++){
            int next=index;
            button(nav,tabs[index],section==index,()->show(next));
        }
        setContentView(root);
        try {
            if(tab==0)home();
            if(tab==1)library();
            if(tab==2)voices();
            if(tab==3)options();
        }catch(Exception error){text(page,error.toString(),14,MUTE);}
    }
    void send(String command){
        if("stop".equals(command) && !Reader.running)return;
        startForegroundService(new Intent(this,Reader.class).setAction(command));
    }
    void home() throws Exception {
        String sample=prefs.getString("sample","ros.wav");
        File cover=new File(getFilesDir(),"cover-"+sample);
        if(cover.isFile()){
            ImageView portrait=new ImageView(this);
            portrait.setImageBitmap(BitmapFactory.decodeFile(cover.getPath()));
            portrait.setScaleType(ImageView.ScaleType.CENTER_CROP);
            portrait.setColorFilter(Color.argb(prefs.getInt("dim",90),13,14,32));
            portrait.setBackground(panel(PANEL,22));
            portrait.setClipToOutline(true);
            page.addView(portrait,new LinearLayout.LayoutParams(-1,px(195)));
        }else page.addView(new Night(this),new LinearLayout.LayoutParams(-1,px(158)));
        text(page,prefs.getString("title"+shelf.id(),""),26,INK);
        text(page,shelf.index().get(shelf.chapter()).replace("\t","   ·   "),15,MUTE);
        phrase=text(page,shelf.lines(shelf.chapter()).get(shelf.sentence()),19,INK);
        phrase.setGravity(Gravity.CENTER);
        phrase.setMinHeight(px(130));
        phrase.setLineSpacing(px(7),1);
        phrase.setOnClickListener(view->sentences());
        state=text(page,Reader.status,13,MUTE);
        LinearLayout controls=row(page);
        button(controls,"上一章",false,()->move(-1));
        toggle=button(controls,"▶   继续听",true,()->send(Reader.running?"stop":"play"));
        button(controls,"下一章",false,()->move(1));
        LinearLayout tools=row(page);
        button(tools,"目录",false,this::contents);
        clock=button(tools,timer(),false,this::chooseTimer);
        button(tools,prefs.getInt("speed",95)+" %",false,this::speed);
        button(page,"浏览本章  ·  点选任一句续听",false,this::sentences);
        button(page,"昨晚听到哪里了？",false,()->{
            int[] offsets={5,10,15,20,30,45};
            String[] labels={"回退约 5 分钟","回退约 10 分钟","回退约 15 分钟","回退约 20 分钟","回退约 30 分钟","回退约 45 分钟"};
            new AlertDialog.Builder(this).setTitle("按播放记录回退").setItems(labels,(dialog,index)->{
                int slot=(prefs.getInt("slot"+shelf.id(),0)+60-offsets[index])%61;
                String point=prefs.getString("history"+shelf.id()+slot,null);
                if(point==null){toast("暂无这么早的播放记录");return;}
                String[] fields=point.split(",");
                jump(Integer.parseInt(fields[0]),Integer.parseInt(fields[1]));
            }).show();
        });
        button(page,"提前生成 "+prefs.getInt("ahead",120)+" 分钟音频",false,()->send("cache"));
        button(page,"记住此处",false,()->{
            prefs.edit().putInt("markC"+shelf.id(),shelf.chapter()).putInt("markS"+shelf.id(),shelf.sentence()).apply();
            toast("已记录");
        });
        if(prefs.contains("markC"+shelf.id()))button(page,"回到书签",false,()->jump(prefs.getInt("markC"+shelf.id(),0),prefs.getInt("markS"+shelf.id(),0)));
    }
    void jump(int chapter,int line){
        if(Reader.running){send("stop");toast("已请求暂停，暂停后请再次选择");return;}
        Reader.current="";
        shelf.position(chapter,line);
        show(0);
    }
    void move(int delta){
        try{
            int dest=shelf.chapter()+delta;
            if(dest>=0 && dest<shelf.index().size())jump(dest,0);
        }catch(Exception error){toast(error.toString());}
    }
    void contents(){
        try{select("目录",Chapters.labels(shelf.index()),shelf.chapter(),index->jump(index,0));}
        catch(Exception error){toast(error.toString());}
    }
    void sentences(){
        try{select("本章",shelf.lines(shelf.chapter()),shelf.sentence(),index->jump(shelf.chapter(),index));}
        catch(Exception error){toast(error.toString());}
    }
    void select(String title,List<String> entries,int position,java.util.function.IntConsumer choose){
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(1);
        EditText search=new EditText(this);
        search.setHint("搜索标题或原文");
        box.addView(search);
        ListView list=new ListView(this);
        box.addView(list,new LinearLayout.LayoutParams(-1,px(400)));
        ArrayList<Integer> ids=new ArrayList<>();
        Runnable filter=()->{
            ids.clear();
            ArrayList<String> labels=new ArrayList<>();
            for(int index=0;index<entries.size();index++){
                String line=entries.get(index);
                if(line.contains(search.getText().toString().trim())){
                    ids.add(index);
                    labels.add((position==index?"▶ ":"")+(index+1)+"   "+line.replace("\t"," · "));
                }
            }
            list.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,labels));
        };
        filter.run();
        list.setSelection(position);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence value,int start,int count,int after){}
            public void onTextChanged(CharSequence value,int start,int before,int count){filter.run();}
            public void afterTextChanged(android.text.Editable value){}
        });
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title+"  ·  "+entries.size()).setView(box).show();
        list.setOnItemClickListener((parent,view,index,id)->{dialog.dismiss();choose.accept(ids.get(index));});
    }
    void pick(int code){
        if(Reader.running){toast("请先暂停");return;}
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(code==1?"*/*":code==4?"image/*":"audio/*"),code);
    }
    void library(){
        text(page,"今晚读哪一本？",25,INK);
        button(page,"＋   导入 TXT 或 EPUB",true,()->pick(1));
        for(File book:shelf.root.listFiles()){
            String id=book.getName();
            if(!prefs.contains("title"+id))continue;
            button(page,(id.equals(shelf.id())?"●   ":"")+prefs.getString("title"+id,id)+"\n第 "+(prefs.getInt("chapter"+id,0)+1)+" 节",false,()->{
                if(Reader.running){toast("请先暂停");return;}
                prefs.edit().putString("book",id).apply();
                Reader.current="";
                show(0);
            });
        }
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK || data==null)return;
        Uri uri=data.getData();
        String owner=prefs.getString("sample","ros.wav");
        toast("正在本地导入…");
        imports.submit(()->{
            try{
                String name="本地文件";
                try(Cursor cursor=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                    if(cursor!=null && cursor.moveToFirst())name=cursor.getString(0);
                }
                File file=shelf.copy(uri,128L<<20);
                try{
                    String id=UUID.randomUUID().toString();
                    if(request==1) shelf.install(name.replaceFirst("(?i)\\.(txt|epub)$",""),Books.text(file),id);
                    else if(request==4){
                        Bitmap image=ImageDecoder.decodeBitmap(ImageDecoder.createSource(file),(decoder,info,source)->{
                            int width=info.getSize().getWidth(),height=info.getSize().getHeight();
                            decoder.setTargetSampleSize(Math.max(1,(Math.max(width,height)+1599)/1600));
                            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        });
                        File pending=new File(getFilesDir(),"cover-"+owner+".pending");
                        try(FileOutputStream output=new FileOutputStream(pending)){
                            if(!image.compress(Bitmap.CompressFormat.PNG,100,output))throw new IOException("无法保存立绘");
                        }finally{image.recycle();}
                        if(!pending.renameTo(new File(getFilesDir(),"cover-"+owner)))throw new IOException("立绘替换失败");
                    }else if(request==3){
                        new Voice(file,0,8000);
                        Files.move(file.toPath(),new File(getFilesDir(),id).toPath());
                        String old=prefs.getString("background","");
                        prefs.edit().putString("background",id).putBoolean("mix",true).apply();
                        if(!old.isEmpty())new File(getFilesDir(),old).delete();
                    }else {
                        new Voice(file,0,8000);
                        Files.move(file.toPath(),new File(getFilesDir(),id).toPath());
                        prefs.edit().putString("name"+id,name).putString("sample",id).apply();
                    }
                }finally{file.delete();}
                runOnUiThread(()->{Reader.current="";show(request==1 || request==4?0:request);if(request==1)contents();});
            }catch(Exception failure){runOnUiThread(()->toast("导入失败 "+failure.getMessage()));}
        });
    }
    void voices(){
        String sample=prefs.getString("sample","ros.wav");
        text(page,prefs.getString("name"+sample,"迷迭香"),26,INK);
        state=text(page,Reader.status,14,MUTE);
        int fixed=prefs.getInt("fixedStyle",-1);
        LinearLayout modes=row(page);
        button(modes,fixed==-1?"自动判断":"固定 · "+Emotion.names[fixed],false,()->{
            String[] labels=new String[Emotion.names.length+1];
            int[] values=new int[labels.length];
            labels[0]="自动判断";
            values[0]=-1;
            for(int index=1;index<labels.length;index++){
                labels[index]=Emotion.names[index-1];
                values[index]=index-1;
            }
            choose("全书语气", "fixedStyle",values,labels);
        });
        button(modes,"起伏 "+prefs.getInt("strength",35)+"%",false,()->choose("情绪起伏 · 0% 全程温柔", "strength",
            new int[]{0,20,35,60,85,100},new String[]{"0% · 平静","20% · 极轻","35% · 睡前","60% · 自然","85% · 生动","100% · 充分表达"}));
        LinearLayout tests=row(page);
        button(tests,"▷  原音片段",false,()->listen(sample,prefs.getInt("start"+sample,0),prefs.getInt("length"+sample,8000)));
        button(tests,"合成试听",true,()->{
            if(Reader.running){send("stop");return;}
            new AlertDialog.Builder(this).setTitle("用同一段故事试听").setItems(Director.styles,(dialog,index)->{
                if(preview!=null)preview.pause();
                send("preview/"+index);
            }).show();
        });
        button(page,"截取参考片段",false,()->trim(sample));
        button(page,"＋   导入角色录音",false,()->pick(2));
        text(page,"选择主音色",14,MUTE);
        button(page,"迷迭香  ·  闲置",false,()->use("ros.wav"));
        for(String key:prefs.getAll().keySet())if(key.startsWith("name"))button(page,prefs.getString(key,""),false,()->use(key.substring(4)));
        text(page,"VoxCPM2   /   "+Speech.device,14,LILAC);
        text(page,"情绪参考  ·  仅为当前主音色生效",16,INK);
        boolean dynamic=prefs.getBoolean("dynamic/"+sample,true);
        button(page,dynamic?"按情绪切换参考音频  ·  开":"仅用主音色  ·  保留语气变化",false,()->{
            if(Reader.running){toast("请先暂停");return;}
            prefs.edit().putBoolean("dynamic/"+sample,!dynamic).apply();
            show(2);
        });
        text(page,"离线按词语和相邻对白判断，开启 Flash 可结合上下文。点「原音」听素材，点「试读」合成该语气的例句。",13,MUTE);
        for(int style=1;style<Director.styles.length;style++){
            int code=style;
            String ref=Speech.reference(prefs,sample,style);
            String label=sample.equals(ref)?"沿用主音色":prefs.getString("name"+ref,Speech.builtinLabel(ref));
            text(page,Emotion.names[style]+"   /   "+label,16,LILAC);
            text(page,Emotion.examples[style],14,MUTE);
            LinearLayout actions=row(page);
            button(actions,"原音",false,()->listen(ref,prefs.getInt("start"+ref,0),prefs.getInt("length"+ref,8000)));
            button(actions,"试读",false,()->{
                if(Reader.running){send("stop");return;}
                if(preview!=null)preview.pause();
                state.setText("正在准备"+Emotion.names[code]+"例句…");
                send("preview/"+(10+code));
                ((ScrollView)page.getParent()).smoothScrollTo(0,0);
            });
            button(actions,"绑定",false,()->assign(sample,code));
        }
        button(page,"选择角色立绘",false,()->pick(4));
        File image=new File(getFilesDir(),"cover-"+sample);
        if(image.isFile()){
            button(page,"立绘亮度",false,()->choose("立绘亮度","dim",new int[]{170,120,90,45,0},new String[]{"微光","偏暗","柔和","明亮","原图"}));
            button(page,"恢复星夜背景",false,()->{image.delete();show(2);});
        }
    }
    void assign(String owner,int style){
        if(Reader.running){toast("请先暂停");return;}
        List<String> ids=new ArrayList<>(), labels=new ArrayList<>();
        ids.add(owner);
        labels.add("沿用主音色");
        if(owner.equals("ros.wav") && prefs.getBoolean("has/ros"+style+".wav",false)){
            ids.add("ros"+style+".wav");
            labels.add("内置 · "+Emotion.names[style]);
        }
        if(!owner.equals("ros.wav")){ids.add("ros.wav");labels.add("迷迭香 · 闲置");}
        for(String key:prefs.getAll().keySet())if(key.startsWith("name")&&!key.substring(4).equals(owner)){
            ids.add(key.substring(4));
            labels.add(prefs.getString(key,""));
        }
        new AlertDialog.Builder(this).setTitle(Director.styles[style]).setItems(labels.toArray(new String[0]),(dialog,index)->{
            prefs.edit().putString("emotion/"+owner+"/"+style,ids.get(index)).putBoolean("dynamic/"+owner,true).apply();
            show(2);
        }).show();
    }
    File sampleFile(String sample) throws IOException {
        File file=new File(getFilesDir(),sample);
        if(sample.endsWith(".wav"))Speech.extract(this,sample,file);
        return file;
    }
    void listen(String sample,int start,int duration){
        if(Reader.running){toast("请先暂停");return;}
        try{
            int request=++previewId;
            if(preview!=null)preview.release();
            preview=new MediaPlayer();
            preview.setDataSource(sampleFile(sample).getPath());
            preview.prepare();
            preview.setOnSeekCompleteListener(player->{
                if(request!=previewId)return;
                player.start();
                main.postDelayed(()->{if(request==previewId && player.isPlaying())player.pause();},duration);
            });
            preview.seekTo(start,MediaPlayer.SEEK_CLOSEST);
        }catch(Exception error){toast("无法解码这段录音");}
    }
    void trim(String sample){
        if(Reader.running){toast("请先暂停");return;}
        try{
            MediaPlayer player=new MediaPlayer();
            int total;
            try{
                player.setDataSource(sampleFile(sample).getPath());
                player.prepare();
                total=Math.min(600000,player.getDuration());
            }finally{player.release();}
            if(total<2000){toast("录音需至少 2 秒");return;}
            LinearLayout box=new LinearLayout(this);
            box.setOrientation(1);
            TextView info=text(box,"",16,INK);
            SeekBar offset=new SeekBar(this),duration=new SeekBar(this);
            offset.setMax(total-2000);
            offset.setProgress(prefs.getInt("start"+sample,0));
            duration.setMin(2000);
            duration.setMax(Math.min(8000,total-offset.getProgress()));
            duration.setProgress(prefs.getInt("length"+sample,8000));
            text(box,"开始位置",14,MUTE);
            box.addView(offset);
            text(box,"截取时长",14,MUTE);
            box.addView(duration);
            SeekBar.OnSeekBarChangeListener adjust=new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar bar,int value,boolean user){
                    duration.setMax(Math.min(8000,total-offset.getProgress()));
                    info.setText(String.format(Locale.CHINA,"%.2f 秒至 %.2f 秒",offset.getProgress()/1000f,(offset.getProgress()+duration.getProgress())/1000f));
                }
                public void onStartTrackingTouch(SeekBar bar){}
                public void onStopTrackingTouch(SeekBar bar){}
            };
            offset.setOnSeekBarChangeListener(adjust);
            duration.setOnSeekBarChangeListener(adjust);
            adjust.onProgressChanged(offset,0,false);
            button(box,"试听选区",false,()->listen(sample,offset.getProgress(),duration.getProgress()));
            new AlertDialog.Builder(this).setTitle("选取 2 到 8 秒").setView(box).setNegativeButton("取消",null)
                .setPositiveButton("使用片段",(dialog,which)->{
                    int start=offset.getProgress(),length=duration.getProgress();
                    imports.submit(()->{
                        try{
                            new Voice(sampleFile(sample),start,length);
                            prefs.edit().putInt("start"+sample,start).putInt("length"+sample,length).remove("voice"+sample).apply();
                            runOnUiThread(()->toast("已保存选区，下次合成时重建音色"));
                        }catch(Exception failure){runOnUiThread(()->toast("片段不可用，请重新选择"));}
                    });
                }).show();
        }catch(Exception failure){toast("请先导入有效录音");}
    }
    void use(String id){
        if(Reader.running){toast("请先暂停");return;}
        prefs.edit().putString("sample",id).apply();
        show(2);
    }
    String timer(){
        int value=prefs.getInt("minutes",45);
        return value<0?"本章结束":value==0?"不定时":value+" 分钟";
    }
    void chooseTimer(){
        choose("定时 · 下次播放生效","minutes",new int[]{15,30,45,60,90,-1,0},new String[]{"15 分钟","30 分钟","45 分钟","60 分钟","90 分钟","本章结束","关闭"});
    }
    void speed(){choose("语速","speed",new int[]{85,90,95,100,110,120},new String[]{"85%","90%","95%","100%","110%","120%"});}
    void choose(String title,String key,int[] choices,String[] labels){
        new AlertDialog.Builder(this).setTitle(title).setItems(labels,(dialog,index)->{
            prefs.edit().putInt(key,choices[index]).apply();
            show(tab);
        }).show();
    }
    void options(){
        text(page,"睡前偏好",25,INK);
        button(page,"睡眠定时  ·  "+timer(),false,this::chooseTimer);
        button(page,"语速  ·  "+prefs.getInt("speed",95)+"%",false,this::speed);
        button(page,"缓存时长  ·  "+prefs.getInt("ahead",120)+" 分钟",false,()->choose("缓存分钟数","ahead",new int[]{15,30,60,120},new String[]{"15","30","60","120"}));
        button(page,"跳过作者通知  ·  "+(prefs.getBoolean("skip",true)?"开":"关"),false,()->{
            prefs.edit().putBoolean("skip",!prefs.getBoolean("skip",true)).apply();show(3);
        });
        button(page,"导入循环环境音",false,()->pick(3));
        if(prefs.contains("background")){
            button(page,"混合环境音  ·  "+(prefs.getBoolean("mix",false)?"开":"关"),false,()->{
                prefs.edit().putBoolean("mix",!prefs.getBoolean("mix",false)).apply();show(3);
            });
            button(page,"环境音量  ·  "+prefs.getInt("mixLevel",6)+"%",false,()->choose("音量","mixLevel",new int[]{2,4,6,8,10,15},new String[]{"2%","4%","6%","8%","10%","15%"}));
        }
        text(page,"DeepSeek Flash",20,INK);
        text(page,"启用后，播放和预生成会发送当前小说片段及相邻上文到 DeepSeek，可能产生 API 费用。音频只在本机处理。留空保存可移除密钥。",14,MUTE);
        EditText secret=new EditText(this);
        secret.setInputType(129);
        secret.setHint(prefs.contains("secret")?"已保存密钥":"API Key");
        page.addView(secret);
        button(page,"保存密钥",false,()->{
            try{Director.save(prefs,secret.getText().toString().trim());show(3);}
            catch(Exception failure){toast("无法保存");}
        });
        button(page,"联网分析  ·  "+(prefs.getBoolean("ai",false)?"开":"关"),false,()->{
            if(!prefs.contains("secret")){toast("先保存密钥");return;}
            prefs.edit().putBoolean("ai",!prefs.getBoolean("ai",false)).apply();show(3);
        });
        button(page,"清理已生成的音频",false,()->{
            if(Reader.running){toast("请先暂停");return;}
            File[] files=new File(getFilesDir(),"audio").listFiles();
            if(files!=null)imports.submit(()->{for(File file:files)file.delete();runOnUiThread(()->toast("清理完成"));});
        });
    }
}
