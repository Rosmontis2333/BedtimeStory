package me.rosmontis.bedtime;

import java.util.*;
import java.util.regex.Pattern;

final class Chapters {
    static final Pattern RULE = Pattern.compile("[-—_=＊*─━]{5,}");
    static final Pattern NUMBER = Pattern.compile("第[零〇一二两三四五六七八九十百千万壹贰叁肆伍陆柒捌玖拾\\d０-９]{1,14}[章节卷回幕话部篇集]");
    static final Pattern OTHER = Pattern.compile("(?i)^(序章|序言|楔子|前言|引子|终章|尾声|后记|番外篇?|外传|附录|chapter\\s+\\d+|prologue|epilogue)(?:$|[\\s　:：.、（(\\d一二三四五六七八九十].*)");
    static final Pattern NOTICE = Pattern.compile(".*(感言|请假|请个假|请一天假|停更|更新说明|新书|求月票|致读者|上架通知|单章说明).*");
    static final Pattern NUMERIC = Pattern.compile("^\\d{1,5}[、.． ]\\s*[^\\d].{0,40}$");
    static List<String> labels(List<String> entries) {
        Set<String> numbers=new HashSet<>();
        List<String> result=new ArrayList<>();
        for(String line:entries){
            int cut=line.indexOf('\t');
            String title=line.substring(cut+1);
            java.util.regex.Matcher match=NUMBER.matcher(title);
            if(line.startsWith("卷\t"))numbers.clear();
            if(line.startsWith("章\t") && match.lookingAt() && !numbers.add(match.group()))line="重号\t"+title;
            result.add(line);
        }
        return result;
    }
    final String title, kind;
    final StringBuilder body = new StringBuilder();

    Chapters(String title, String kind) {
        this.title = title;
        this.kind = kind;
    }

    static List<Chapters> parse(String raw) {
        List<Chapters> items = new ArrayList<>();
        Chapters current = new Chapters("正文","正文");
        boolean divider = false;
        String[] rows = raw.replace("\ufeff","").split("\\r\\n?|\\n");
        int numeric = 0;
        for (String row : rows) if (NUMERIC.matcher(row.trim()).matches()) numeric++;
        for (String row : rows) {
            String line = row.trim().replaceFirst("^　+","").trim();
            if (line.isEmpty()) continue;
            if (RULE.matcher(line).matches()) {
                divider = row.equals(line);
                continue;
            }
            String kind = null;
            if (line.length()<=70) {
                java.util.regex.Matcher match = NUMBER.matcher(line);
                if (match.lookingAt() && (divider || match.end()==line.length() ||
                        " 　:：·.、（(【-".indexOf(line.charAt(match.end()))>=0 ||
                        (line.length()<26 && !line.matches(".*[，。；].*")))) {
                    kind = match.group().endsWith("卷")?"卷":"章";
                } else if (OTHER.matcher(line).matches()) kind=line.startsWith("番外")?"番外":"篇";
                else if (divider && line.matches("第.{1,12}章.*")) kind="章号待核";
                else if (divider || (numeric>=3 && NUMERIC.matcher(line).matches())) {
                    kind=NOTICE.matcher(line).matches()?"通知":divider?"未编号":"章";
                }
            }
            divider=false;
            if (kind!=null) {
                if (current.body.length()>0 || !items.isEmpty() || !current.title.equals("正文")) items.add(current);
                current=new Chapters(line,kind);
            } else current.body.append(line).append('\n');
        }
        if (current.body.length()>0 || !current.title.equals("正文")) items.add(current);
        return items;
    }
}
