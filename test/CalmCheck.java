package me.rosmontis.bedtime;

import java.io.IOException;
import java.util.Arrays;

public class CalmCheck {
    public static void main(String[] args) throws Exception {
        if(Calm.GAP.length!=16800 || !Arrays.equals(Calm.GAP,new byte[16800]))
            throw new AssertionError("Expected 350 ms at 24 kHz");
        for(int blocks=0;blocks<100;blocks++){
            int start=blocks*480;
            byte[] input=new byte[start+4800+480*(100-blocks)];
            Arrays.fill(input,start,start+1440,(byte)30);
            Arrays.fill(input,start+3360,start+4800,(byte)30);
            byte[] trimmed=Calm.trim(input);
            if(trimmed.length!=4800 || Calm.sample(trimmed,0)!=0 ||
                Calm.sample(trimmed,4798)!=0 || Calm.sample(trimmed,2400)!=0 ||
                Calm.sample(trimmed,480)!=7710 || Calm.sample(trimmed,4000)!=7710)
                throw new AssertionError("Changed internal speech or pause");
        }
        try {
            Calm.trim(new byte[48000]);
            throw new AssertionError("Silent input accepted");
        }catch(IOException expected){}
        System.out.println("PASS: 100 silence patterns, fades, internal pause, fixed 350 ms gap");
    }
}
