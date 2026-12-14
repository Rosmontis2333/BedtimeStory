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
    TextView state,phrase,clock,toggle,modelState;
    MediaPlayer preview;
    int previewId;
    final Handler main=new Handler(Looper.getMainLooper());
    final ExecutorService imports=Executors.newSingleThreadExecutor();
    int tab;
    LinearLayout card(LinearLayout parent,boolean active){
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(1);
        GradientDrawable background=panel(active?0xff353253:0xff1e2035,20);
        background.setStroke(px(1),active?0xff9184d1:0xff33354c);
        box.setBackground(background);
        box.setPadding(px(10),px(9),px(10),px(9));
        LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(-1,-2);
        layout.setMargins(px(2),px(6),px(2),px(6));
        parent.addView(box,layout);
        return box;
    }
    SeekBar track(LinearLayout parent,String label,int max,int value){
        SeekBar bar=new SeekBar(this);
        bar.setContentDescription(label);
        bar.setMax(max);
        bar.setProgress(value);
        bar.setThumbTintList(android.content.res.ColorStateList.valueOf(LILAC));
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffaa9cf5));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff484966));
        parent.addView(bar,new LinearLayout.LayoutParams(-1,px(46)));
        return bar;
    }
    void slider(LinearLayout parent,String title,String key,int initial,int low,int high,String unit){
        int value=prefs.getInt(key,initial);
        LinearLayout header=row(parent);
        TextView label=text(header,title,15,INK);
        label.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        TextView readout=text(header,value+unit,15,LILAC);
        readout.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        SeekBar bar=track(parent,title,high-low,value-low);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar control,int progress,boolean user){
                readout.setText((progress+low)+unit);
                if(user)prefs.edit().putInt(key,progress+low).apply();
            }
            public void onStartTrackingTouch(SeekBar control){}
            public void onStopTrackingTouch(SeekBar control){}
        });
    }
    EditText field(LinearLayout parent,String hint,String value,int type){
        EditText input=new EditText(this);
        input.setSingleLine(true);
        input.setInputType(type);
        input.setTextSize(14);
        input.setHint(hint);
        input.setContentDescription(hint);
        input.setText(value);
        input.setTextColor(INK);
        input.setHintTextColor(MUTE);
        input.setBackground(panel(0xff131526,13));
        input.setPadding(px(13),px(12),px(13),px(12));
        input.setMinHeight(px(48));
        parent.addView(input,new LinearLayout.LayoutParams(-1,-2));
        return input;
    }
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
        view.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x448c88ce),
            panel(primary?LILAC:0xff2c2e47,16),null));
        view.setMinHeight(px(48));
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
                if(tab==2 && state!=null){
                    state.setText(Reader.status);
                    modelState.setText(modelInfo());
                }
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
        int restore=page!=null && tab==section?((ScrollView)page.getParent()).getScrollY():0;
        tab=section;
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(1);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff25243e,0xff10111f,0xff0f101a}));
        root.setOnApplyWindowInsetsListener((view,insets)->{
            Insets edges=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            view.setPadding(edges.left+px(16),edges.top+px(14),edges.right+px(16),edges.bottom+px(8));
            return insets;
        });
        ScrollView scroll=new ScrollView(this);
        scroll.setScrollbarFadingEnabled(false);
        scroll.setVerticalScrollbarThumbDrawable(panel(0xff746d98,4));
        scroll.setScrollBarSize(px(3));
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
        state=null;
        try {
            if(tab==0)home();
            if(tab==1)library();
            if(tab==2)voices();
            if(tab==3)options();
        }catch(Exception error){text(page,error.toString(),14,MUTE);}
        if(restore>0)scroll.post(()->scroll.scrollTo(0,restore));
    }
    void send(String command){
        if(Speech.testing && !"stop".equals(command)){toast("正在检测模型，请稍候");return;}
        if("stop".equals(command) && !Reader.running)return;
        startForegroundService(new Intent(this,Reader.class).setAction(command));
    }
    void home() throws Exception {
        if(shelf.id().isEmpty()){
            text(page,"书架还是空的",24,INK);
            button(page,"＋   导入 TXT 或 EPUB",true,()->pick(1));
            return;
        }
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
        box.setPadding(px(14),px(12),px(14),px(10));
        box.setBackgroundColor(0xff191b2d);
        TextView heading=text(box,title,20,INK);
        EditText search=field(box,"搜索标题或原文","",1);
        ListView list=new ListView(this);
        list.setDivider(new ColorDrawable(0x00000000));
        list.setDividerHeight(px(5));
        list.setPadding(0,px(9),0,px(9));
        list.setClipToPadding(false);
        box.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        SeekBar scrub=track(box,"快速定位",Math.max(0,entries.size()-1),position);
        ArrayList<Integer> ids=new ArrayList<>();
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return ids.size();}
            public Integer getItem(int index){return ids.get(index);}
            public long getItemId(int index){return ids.get(index);}
            public View getView(int index,View recycled,ViewGroup parent){
                int number=getItem(index);
                boolean current=number==position;
                LinearLayout item=(LinearLayout)recycled;
                if(item==null){
                    item=new LinearLayout(Main.this);
                    item.setGravity(Gravity.CENTER_VERTICAL);
                    item.setPadding(px(7),px(7),px(8),px(7));
                    item.setMinimumHeight(px(56));
                    TextView badge=text(item,"",13,LILAC);
                    badge.setGravity(Gravity.CENTER);
                    badge.setLayoutParams(new LinearLayout.LayoutParams(px(56),-2));
                    TextView titleView=text(item,"",15,INK);
                    titleView.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
                }
                item.setBackground(panel(current?0xff413960:0xff24263c,14));
                TextView badge=(TextView)item.getChildAt(0);
                TextView caption=(TextView)item.getChildAt(1);
                badge.setText(current?"▶":String.valueOf(number+1));
                badge.setTextColor(current?LILAC:MUTE);
                String value=entries.get(number);
                caption.setText(value.replaceFirst("^(章|正文)\\t","").replace("\t","  ·  "));
                caption.setTextColor(current?0xffe3d9ff:INK);
                return item;
            }
        };
        list.setAdapter(adapter);
        scrub.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){
                if(ids.isEmpty())return;
                heading.setText(title+"    "+(value+1)+" / "+ids.size());
                if(user)list.setSelectionFromTop(value,0);
            }
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
        list.setOnScrollListener(new AbsListView.OnScrollListener(){
            public void onScrollStateChanged(AbsListView view,int mode){}
            public void onScroll(AbsListView view,int first,int visible,int total){
                if(!scrub.isPressed() && total>0)scrub.setProgress(first+visible==total && first>0?total-1:first);
            }
        });
        Runnable filter=()->{
            ids.clear();
            String query=search.getText().toString().trim();
            for(int index=0;index<entries.size();index++){
                if(entries.get(index).contains(query))ids.add(index);
            }
            adapter.notifyDataSetChanged();
            int selected=query.isEmpty()?position:0;
            scrub.setMax(Math.max(0,ids.size()-1));
            scrub.setEnabled(ids.size()>1);
            scrub.setProgress(selected);
            list.setSelection(selected);
            heading.setText(ids.isEmpty()?"没有匹配结果":title+"    "+(selected+1)+" / "+ids.size());
        };
        filter.run();
        list.setSelection(position);
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence value,int start,int count,int after){}
            public void onTextChanged(CharSequence value,int start,int before,int count){filter.run();}
            public void afterTextChanged(android.text.Editable value){}
        });
        Dialog dialog=new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(box);
        Window window=dialog.getWindow();
        window.setBackgroundDrawable(panel(0xff191b2d,22));
        box.setBackground(panel(0xff191b2d,22));
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.show();
        window.setLayout((int)(getResources().getDisplayMetrics().widthPixels*.94),(int)(getResources().getDisplayMetrics().heightPixels*.78));
        list.setOnItemClickListener((parent,view,index,id)->{dialog.dismiss();choose.accept(ids.get(index));});
    }
    void pick(int code){
        if(Reader.running){toast("请先暂停");return;}
        startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(code==1?"*/*":code==4?"image/*":"audio/*"),code);
    }
    void library(){
        text(page,"今晚读哪一本？",25,INK);
        button(page,"＋   导入 TXT 或 EPUB",true,()->pick(1));
        if(shelf.id().isEmpty())text(page,"书架还是空的，导入一本喜欢的小说吧。",15,MUTE);
        File[] books=shelf.root.listFiles();
        if(books==null)return;
        Arrays.sort(books,Comparator.comparing((File book)->!book.getName().equals(shelf.id())).thenComparing(File::getName));
        for(File book:books){
            String id=book.getName();
            if(!prefs.contains("title"+id))continue;
            boolean selected=id.equals(shelf.id());
            LinearLayout entry=card(page,selected);
            int chapter=prefs.getInt("chapter"+id,0);
            text(entry,selected?"正在阅读   •   第 "+(chapter+1)+" 节":"第 "+(chapter+1)+" 节",13,selected?LILAC:MUTE);
            text(entry,prefs.getString("title"+id,id),19,INK).setTypeface(Typeface.DEFAULT_BOLD);
            entry.setOnClickListener(view->{
                if(Reader.running){toast("请先暂停");return;}
                prefs.edit().putString("book",id).apply();
                Reader.current="";
                show(0);
            });
            button(entry,"从书架删除",false,()->confirmRemoval(id)).setTextColor(0xffffb3bb);
        }
    }
    void confirmRemoval(String id){
        new AlertDialog.Builder(this).setTitle("删除《"+prefs.getString("title"+id,id)+"》？")
            .setMessage("将删除应用内副本、进度、书签、历史和情绪标注。保留原文件和共享音频缓存。")
            .setNegativeButton("取消",null).setPositiveButton("删除",(dialog,which)->{
                if(Reader.running){toast("请先暂停播放或缓存");return;}
                Reader.worker.execute(()->{
                    try {
                        if(Reader.running)throw new IOException("请先暂停");
                        boolean current=id.equals(shelf.id());
                        shelf.remove(id);
                        if(current)Reader.current="";
                        runOnUiThread(()->{if(!isDestroyed()){show(tab);toast("已从书架删除");}});
                    }catch(IOException error){runOnUiThread(()->toast("删除失败 · "+error.getMessage()));}
                });
            }).show();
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
    String modelInfo(){
        return "VoxCPM2   /   "+(Build.VERSION.SDK_INT>=31?Build.SOC_MODEL:Build.MODEL)
            +"\n"+Speech.device+(Speech.diagnosis.isEmpty()?"":"\n"+Speech.diagnosis);
    }
    void voices(){
        String sample=prefs.getString("sample","ros.wav");
        text(page,prefs.getString("name"+sample,"迷迭香"),26,INK);
        state=text(page,Reader.status,14,MUTE);
        LinearLayout engine=card(page,false);
        modelState=text(engine,modelInfo(),14,LILAC);
        button(engine,"检测模型 · 静默合成",false,()->{
            if(Reader.running){toast("请先暂停");return;}
            Speech.check(shelf);
        });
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
        slider(page,"情绪起伏","strength",35,0,100,"%");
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
            LinearLayout mood=card(page,false);
            text(mood,Emotion.names[style]+"   ·   "+label,16,LILAC);
            text(mood,Emotion.examples[style],14,INK);
            LinearLayout actions=row(mood);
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
            slider(page,"立绘暗化","dim",90,0,210,"");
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
    void speed(){
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(1);
        box.setPadding(px(16),px(12),px(16),px(12));
        slider(box,"朗读速度","speed",95,70,140,"%");
        AlertDialog dialog=new AlertDialog.Builder(this).setView(box).setPositiveButton("完成",null).create();
        dialog.setOnDismissListener(ignored->show(0));
        dialog.show();
    }
    void choose(String title,String key,int[] choices,String[] labels){
        new AlertDialog.Builder(this).setTitle(title).setItems(labels,(dialog,index)->{
            prefs.edit().putInt(key,choices[index]).apply();
            show(tab);
        }).show();
    }
    void configure(){
        String old=prefs.getString("endpoint",Endpoint.DEFAULT);
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(1);
        form.setPadding(px(17),px(12),px(17),px(16));
        form.setBackgroundColor(0xff202239);
        text(form,"API 地址",15,LILAC);
        EditText url=field(form,"https://example.org/v1",old,17);
        text(form,"可填 HTTPS 基础地址或完整的 /chat/completions 路径。",13,MUTE);
        text(form,"模型名称",15,LILAC);
        EditText model=field(form,"模型 ID",prefs.getString("model",Endpoint.MODEL),1);
        text(form,"API Key",15,LILAC);
        EditText token=field(form,prefs.contains("secret")?"留空保留当前密钥":"输入密钥","",129);
        token.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        text(form,"更换地址会关闭联网分析，旧密钥不会转交给新地址。",13,MUTE);
        button(form,"填入 DeepSeek 默认值",false,()->{
            url.setText(Endpoint.DEFAULT);
            model.setText(Endpoint.MODEL);
            token.setText("");
        });
        ScrollView body=new ScrollView(this);
        body.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(body).setNegativeButton("取消",null)
            .setPositiveButton("保存",null).setNeutralButton("移除密钥",null).create();
        dialog.show();
        dialog.getButton(-3).setOnClickListener(view->{
            try{
                Director.save(prefs,old,prefs.getString("model",Endpoint.MODEL),"",true);
                dialog.dismiss();show(3);
            }catch(Exception failure){toast("移除失败");}
        });
        dialog.getButton(-1).setOnClickListener(view->{
            String address;
            try{address=Endpoint.normalize(url.getText().toString());}
            catch(IllegalArgumentException error){url.setError("请填写 HTTPS 地址，不含账号、参数或片段");url.requestFocus();return;}
            String name=model.getText().toString().trim();
            if(name.isEmpty()){model.setError("请输入模型名称");model.requestFocus();return;}
            try{
                Director.save(prefs,address,name,token.getText().toString().trim(),false);
                dialog.dismiss();show(3);
                toast(old.equals(address)?"配置已保存":"新地址已保存，联网分析已关闭");
            }catch(Exception error){toast("配置保存失败");}
        });
    }
    void options(){
        text(page,"睡前偏好",25,INK);
        LinearLayout playback=card(page,false);
        text(playback,"朗读与休息",17,LILAC);
        slider(playback,"语速","speed",95,70,140,"%");
        slider(playback,"提前缓存","ahead",120,5,180," 分钟");
        int minutes=prefs.getInt("minutes",45);
        if(minutes>0)slider(playback,"睡眠定时","minutes",45,1,180," 分钟");
        button(playback,minutes>0?"定时方式  ·  按分钟":"定时方式  ·  "+timer(),false,this::chooseTimer);
        button(playback,"跳过作者通知  ·  "+(prefs.getBoolean("skip",true)?"开":"关"),false,()->{
            prefs.edit().putBoolean("skip",!prefs.getBoolean("skip",true)).apply();show(3);
        });
        LinearLayout api=card(page,false);
        String address=prefs.getString("endpoint",Endpoint.DEFAULT);
        text(api,"语气分析   ·   "+(prefs.getBoolean("ai",false)?"联网":"离线"),17,LILAC);
        text(api,prefs.getString("model",Endpoint.MODEL),18,INK);
        text(api,address,13,MUTE);
        text(api,"联网后会将小说片段和相邻上下文发送至此地址，可能产生费用。音频仅在本机处理。",13,MUTE);
        LinearLayout actions=row(api);
        button(actions,"配置 API",true,this::configure);
        button(actions,prefs.getBoolean("ai",false)?"关闭联网":"启用联网",false,()->{
            if(!prefs.contains("secret")){toast("请先保存密钥");configure();return;}
            prefs.edit().putBoolean("ai",!prefs.getBoolean("ai",false)).apply();show(3);
        });
        LinearLayout ambience=card(page,false);
        text(ambience,"背景声音",17,LILAC);
        button(ambience,"导入循环环境音",false,()->pick(3));
        if(prefs.contains("background")){
            button(ambience,"混合环境音  ·  "+(prefs.getBoolean("mix",false)?"开":"关"),false,()->{
                prefs.edit().putBoolean("mix",!prefs.getBoolean("mix",false)).apply();show(3);
            });
            slider(ambience,"环境音量","mixLevel",6,0,30,"%");
        }
        button(page,"清理已生成的音频",false,()->{
            if(Reader.running){toast("请先暂停");return;}
            File[] files=new File(getFilesDir(),"audio").listFiles();
            if(files!=null)imports.submit(()->{for(File file:files)file.delete();runOnUiThread(()->toast("清理完成"));});
        });
    }
}
