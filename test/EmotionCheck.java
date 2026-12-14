package me.rosmontis.bedtime;

import java.util.*;

public class EmotionCheck {
    public static void main(String[] args){
        for(int id=0;id<Emotion.examples.length;id++){
            int[] cue=Emotion.local(Collections.singletonList(Emotion.examples[id]),0);
            if(cue[0]!=id)throw new AssertionError("example "+id+" classified "+cue[0]);
            if(Emotion.soften(cue,0)[0]!=0)throw new AssertionError("flat");
            if(!Arrays.equals(cue,Emotion.soften(cue,100)))throw new AssertionError("full strength");
            for(int level:new int[]{0,20,35,60,85,100}){
                if(Emotion.prompt(id,level).length()>24)throw new AssertionError("prompt too long");
            }
        }
        if(Emotion.local(Arrays.asList("“为什么？”","她红着脸，小声地问。"),0)[0]!=6)throw new AssertionError("dialogue");
        if(Emotion.detect("她苦笑了一声。")!=7)throw new AssertionError("bittersweet");
        if(Emotion.local(Collections.singletonList("第一章 失去的眼泪"),0)[0]!=0)throw new AssertionError("chapter");
        System.out.println("PASS: 9 examples, strength, prompt bounds, dialogue, conflict, chapter");
    }
}
