package me.rosmontis.bedtime;

import java.util.List;
import java.util.regex.Pattern;

final class Emotion {
    static final String[] names={"温柔","含笑","怀念","紧张","轻声","坚定","羞涩","伤感","好奇"};
    static final String[] styles={
        "温柔自然，轻声讲故事","温柔含笑，语气轻快","轻柔舒缓，略带怀念","平静克制，略带紧张",
        "轻声细语，安静柔和","沉静坚定，语气认真","略带羞涩，含蓄轻柔","温柔低缓，略带伤感","轻声好奇，尾音微扬"
    };
    static final String[] examples={
        "夜风轻轻吹动了窗帘，月光落在摊开的书页上。",
        "她忍不住笑了起来，原来你一直都记得呀。",
        "许多年以前，我们也曾在这棵树下等过第一场雪。",
        "她屏住呼吸，门外忽然响起了脚步声。",
        "她轻声说，晚安，做个好梦吧。",
        "我答应你，一定会把这封信送到的。",
        "她红着脸，小声地说，我才没有等你呢。",
        "她低下头，忍住了眼泪。这一次，是真的要告别了。",
        "咦，那颗星星怎么会在白天出现呢？"
    };
    static final int[] pace={100,102,95,101,94,99,97,93,101};
    static final int[] pause={410,355,610,390,620,470,480,670,480};
    private static final int[] priority={6,7,3,2,5,1,4,8};
    private static final Pattern[] rules={
        null,Pattern.compile("笑了|微笑|笑意|欢喜|欣喜|开心|高兴|笑着|太好了|真棒|雀跃|忍俊不禁|哈哈"),
        Pattern.compile("回忆|当年|曾经|怀念|想起了|小时候|多年以前|那时候|记忆中|往事|从前"),
        Pattern.compile("紧张|危险|害怕|警报|颤抖|惊恐|恐惧|屏住呼吸|快跑|小心|惊慌|倒吸|怒吼|愤怒"),
        Pattern.compile("悄悄|轻声|低声|小声|耳语|喃喃|睡吧|晚安|好梦|安睡|入睡|窃窃私语"),
        Pattern.compile("坚定|郑重|严肃|发誓|绝不|答应你|保证|下定决心|一定会|决心"),
        Pattern.compile("脸红|红着脸|脸颊发烫|羞涩|害羞|不好意思|才没有|羞怯|羞红"),
        Pattern.compile("难过|伤心|哽咽|泪水|眼泪|哭泣|悲伤|悲痛|叹了口气|再也见不到|告别|苦笑|强颜欢笑"),
        Pattern.compile("好奇|疑惑|不解|为什么|怎么会|难道|莫非|咦|究竟|居然|[？?]")
    };
    static int detect(String line){
        for(int id:priority) if(rules[id].matcher(line).find())return id;
        return 0;
    }
    static int[] local(List<String> lines,int position){
        String text=lines.get(position);
        if(Books.chapter(text))return new int[]{0,100,950};
        int id=detect(text);
        if((id==0 || id==8) && text.matches("^[“「『\"].*")){
            for(int offset:new int[]{1,-1}){
                int other=position+offset;
                if(other<0 || other>=lines.size())continue;
                String context=lines.get(other);
                if(context.length()>55 || context.matches("^[“「『\"].*") || Books.chapter(context))continue;
                int found=detect(context);
                if(found>0 && found!=8){id=found;break;}
            }
        }
        return new int[]{id,pace[id],pause[id]};
    }
    static int[] soften(int[] cue,int strength){
        if(strength<=0)return new int[]{0,100, cue[2]>=900?950:410};
        int id=cue[0];
        int percent=Math.min(100,strength);
        int reference=cue[2]>=900?950:410;
        return new int[]{id,100+(cue[1]-100)*percent/100,reference+(cue[2]-reference)*percent/100};
    }
    static String prompt(int style,int strength){
        return style==0?styles[0]:(strength<=35?"略带，":strength<=70?"自然，":"")+styles[style]+"，音量平稳";
    }
}
