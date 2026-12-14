package me.rosmontis.bedtime;

import android.content.*;
import android.net.Uri;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

final class Shelf {
    final Context app;
    final SharedPreferences prefs;
    final File root;
    Shelf(Context context) {
        app=context.getApplicationContext();
        prefs=app.getSharedPreferences("night",0);
        root=new File(app.getFilesDir(),"books");
        root.mkdirs();
    }
    String id(){return prefs.getString("book","demo");}
    int chapter(){return prefs.getInt("chapter"+id(),0);}
    int sentence(){return prefs.getInt("line"+id(),0);}
    File dir(){return new File(root,id());}
    List<String> index() throws IOException {return Files.readAllLines(new File(dir(),"index").toPath());}
    List<String> lines(int chapter) throws IOException {
        return Files.readAllLines(new File(dir(),chapter+".txt").toPath());
    }
    void position(int chapter,int sentence) {
        prefs.edit().putInt("chapter"+id(),chapter).putInt("line"+id(),sentence).apply();
    }
    synchronized void remove(String book) throws IOException {
        if(!book.equals("demo") && !book.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))
            throw new IOException("无效的书籍编号");
        File folder=new File(root,book);
        if(!prefs.contains("title"+book) || Files.isSymbolicLink(folder.toPath()))
            throw new IOException("书籍目录异常");
        File[] files=folder.listFiles();
        File[] books=root.listFiles();
        File[] plans=app.getFilesDir().listFiles();
        if(files==null || books==null || plans==null)throw new IOException("无法读取书架");
        SharedPreferences.Editor changes=prefs.edit();
        if(book.equals(id())){
            Arrays.sort(books);
            String next="";
            for(File other:books)if(!other.equals(folder) && prefs.contains("title"+other.getName())
                    && new File(other,"index").isFile()){next=other.getName();break;}
            changes.putString("book",next);
        }
        for(String key:new String[]{"title","chapter","line","markC","markS","minute","slot"})
            changes.remove(key+book);
        for(int slot=0;slot<61;slot++)changes.remove("history"+book+slot);
        for(File plan:plans)if(plan.getName().matches("plan[0-9]*-(?:[0-9a-f-]{36}-)?"+book+"-\\d+-\\d+"))
            Files.deleteIfExists(plan.toPath());
        for(File file:files)Files.deleteIfExists(file.toPath());
        Files.delete(folder.toPath());
        changes.apply();
    }
    synchronized void install(String title,String text,String book) throws Exception {
        List<Chapters> chapters=Chapters.parse(text);
        if (chapters.isEmpty()) throw new IOException("没有可读内容");
        File folder=new File(root,book);
        folder.mkdirs();
        List<String> entries=new ArrayList<>();
        for (Chapters part:chapters) {
            List<String> lines=Books.split(part.body.toString());
            if (!part.kind.equals("正文")) lines.add(0,part.title);
            Files.write(new File(folder,entries.size()+".txt").toPath(),lines);
            entries.add(part.kind+"\t"+part.title);
        }
        Files.write(new File(folder,"index").toPath(),entries);
        prefs.edit().putString("title"+book,title).putString("book",book).apply();
    }
    File copy(Uri uri, long limit) throws IOException {
        File file=File.createTempFile("import",".part",app.getCacheDir());
        try (InputStream input=app.getContentResolver().openInputStream(uri); OutputStream out=new FileOutputStream(file)) {
            byte[] buffer=new byte[65536];
            int count;
            long size=0;
            while ((count=input.read(buffer))!=-1) {
                if ((size+=count)>limit) throw new IOException("文件过大");
                out.write(buffer,0,count);
            }
            return file;
        } catch (IOException failure) {file.delete(); throw failure;}
    }
}
