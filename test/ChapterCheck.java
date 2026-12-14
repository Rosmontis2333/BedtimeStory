package me.rosmontis.bedtime;

import java.nio.file.*;
import java.util.*;

public class ChapterCheck {
    public static void main(String[] args) throws Exception {
        List<Chapters> demo=Chapters.parse("第一卷 夜\n第一章 雨\n窗外。\n第一章 云\n------------\n第刘百章 月\n番外篇 星");
        if (demo.size()!=5 || !demo.get(3).kind.equals("章号待核")) throw new AssertionError();
        if (args.length==0) return;
        List<Chapters> result=Chapters.parse(Files.readString(Paths.get(args[0])));
        List<String> expected=new ArrayList<>();
        boolean after=false;
        for(String line:Files.readAllLines(Paths.get(args[0]))){
            if(line.equals("------------"))after=true;
            else if(after && !line.isBlank()){expected.add(line.trim());after=false;}
        }
        List<String> entries=new ArrayList<>();
        for(Chapters item:result){
            if(!expected.get(entries.size()).equals(item.title))throw new AssertionError("heading "+entries.size());
            entries.add(item.kind+"\t"+item.title);
        }
        long repeated=Chapters.labels(entries).stream().filter(row->row.startsWith("重号\t")).count();
        if(repeated!=4)throw new AssertionError("duplicates "+repeated);
        Map<String,Integer> counts=new LinkedHashMap<>();
        for (Chapters chapter:result) counts.merge(chapter.kind,1,Integer::sum);
        System.out.println(result.size()+" "+counts);
        if (result.size()!=743 || counts.get("章")!=733 || counts.get("卷")!=2 || counts.get("章号待核")!=1) throw new AssertionError();
    }
}
