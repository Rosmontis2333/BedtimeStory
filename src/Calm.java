package me.rosmontis.bedtime;

import java.io.IOException;
import java.util.Arrays;

final class Calm {
    static final String PROMPT="平静自然，平铺直叙，语速均匀，语调平稳，音量稳定";
    static final int GAP_MS=350;
    static final byte[] GAP=new byte[GAP_MS*48];

    static int sample(byte[] pcm,int offset){
        return (short)((pcm[offset]&255) | pcm[offset+1]<<8);
    }
    static boolean quiet(byte[] pcm,int start){
        for(int offset=start;offset<start+480;offset+=2)
            if(Math.abs(sample(pcm,offset))>64)return false;
        return true;
    }
    static byte[] trim(byte[] pcm) throws IOException {
        if((pcm.length&1)!=0)throw new IOException("音频不完整");
        int start=0,end=pcm.length;
        while(end-start>=480 && quiet(pcm,start))start+=480;
        while(end-start>=480 && quiet(pcm,end-480))end-=480;
        if(end-start<480)throw new IOException("未检测到有效语音");
        byte[] result=Arrays.copyOfRange(pcm,start,end);
        for(int frame=0;frame<120;frame++){
            fade(result,frame*2,frame);
            fade(result,result.length-2-frame*2,frame);
        }
        return result;
    }
    static void fade(byte[] pcm,int offset,int frame){
        int value=sample(pcm,offset)*frame/120;
        pcm[offset]=(byte)value;
        pcm[offset+1]=(byte)(value>>8);
    }
}
