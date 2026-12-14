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
    void install(String title,String text,String book) throws Exception {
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
