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
        if(!prefs.contains("book"))try{
            shelf.install("海边的灯塔","第一章  晚风\n黄昏时，海面慢慢变成了淡紫色。小船靠在木桥旁边，随着波浪轻轻摇晃。\n灯塔的窗子亮了起来。有人把一杯温牛奶放在窗边，翻开了昨天没有读完的书。\n第二章  星星\n远处的星星一颗接一颗地亮起来。海风吹过白色窗帘，夜晚安静极了。","demo");
        } catch(Exception failure){toast(failure.toString());}
        show(0);
        main.post(new Runnable(){
            public void run(){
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
        page.addView(new Night(this),new LinearLayout.LayoutParams(-1,px(158)));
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
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(code==1?"*/*":"audio/*"),code);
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
                    else if(request==3){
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
                runOnUiThread(()->{Reader.current="";show(request==1?0:request);if(request==1)contents();});
            }catch(Exception failure){runOnUiThread(()->toast("导入失败 "+failure.getMessage()));}
        });
    }
    void voices(){
        String sample=prefs.getString("sample","ros.wav");
        text(page,prefs.getString("name"+sample,"迷迭香"),26,INK);
        text(page,"普通话  /  固定音色  /  本机合成",14,MUTE);
        button(page,"▷  试听参考原音",true,()->{
            try{
                File file=new File(getFilesDir(),sample);
                if(sample.equals("ros.wav"))Speech.extract(this,sample,file);
                if(preview!=null)preview.release();
                preview=new MediaPlayer();
                preview.setDataSource(file.getPath());
                preview.prepare();
                preview.start();
            }catch(Exception error){toast("请导入参考音频");}
        });
        button(page,"＋   导入角色录音",false,()->pick(2));
        text(page,"合成时取录音开头最多 8 秒。建议选择背景安静、语调平稳的独白。",14,MUTE);
        button(page,"迷迭香  ·  闲置",false,()->use("ros.wav"));
        for(String key:prefs.getAll().keySet())if(key.startsWith("name"))button(page,prefs.getString(key,""),false,()->use(key.substring(4)));
        text(page,"VoxCPM2   /   "+Speech.device,14,LILAC);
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
