package me.rosmontis.bedtime;

import android.media.*;
import java.io.*;
import java.nio.*;
import java.util.*;

final class Voice {
    final short[] pcm;
    final int rate;
    Voice(File file, int startMs, int durationMs) throws Exception {
        MediaExtractor extractor=new MediaExtractor();
        MediaCodec codec=null;
        try {
            extractor.setDataSource(file.getAbsolutePath());
            int track=0;
            while (track<extractor.getTrackCount() && !extractor.getTrackFormat(track).getString("mime").startsWith("audio/")) track++;
            if (track==extractor.getTrackCount()) throw new IOException("无音轨");
            extractor.selectTrack(track);
            MediaFormat format=extractor.getTrackFormat(track);
            int hz=format.getInteger("sample-rate");
            int channels=format.getInteger("channel-count");
            short[] data=new short[hz*durationMs/1000];
            int used=0, skip=hz*startMs/1000;
            String mime=format.getString("mime");
            boolean raw="audio/raw".equals(mime);
            if (!raw) {
                codec=MediaCodec.createDecoderByType(mime);
                codec.configure(format,null,null,0);
                codec.start();
            }
            ByteBuffer buffer=ByteBuffer.allocate(262144).order(ByteOrder.LITTLE_ENDIAN);
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            boolean end=false;
            long deadline=android.os.SystemClock.elapsedRealtime()+30000;
            while (used<data.length && android.os.SystemClock.elapsedRealtime()<deadline) {
                int output=-1;
                ByteBuffer audio;
                if (raw) {
                    buffer.clear();
                    int size=extractor.readSampleData(buffer,0);
                    if (size<0) break;
                    buffer.position(0).limit(size);
                    audio=buffer;
                    extractor.advance();
                } else {
                    int input=end?-1:codec.dequeueInputBuffer(10000);
                    if (input>=0) {
                        int size=extractor.readSampleData(codec.getInputBuffer(input),0);
                        end=size<0;
                        codec.queueInputBuffer(input,0,Math.max(0,size),end?0:extractor.getSampleTime(),end?4:0);
                        if (!end) extractor.advance();
                    }
                    output=codec.dequeueOutputBuffer(info,10000);
                    if (output==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) channels=codec.getOutputFormat().getInteger("channel-count");
                    if (output<0) continue;
                    audio=codec.getOutputBuffer(output).order(ByteOrder.LITTLE_ENDIAN);
                }
                while (audio.remaining()>=2*channels && used<data.length) {
                    int sum=0;
                    for (int channel=0;channel<channels;channel++) sum+=audio.getShort();
                    if (skip>0) skip--; else data[used++]=(short)(sum/channels);
                }
                if (!raw) {
                    codec.releaseOutputBuffer(output,false);
                    if ((info.flags&4)!=0) break;
                }
            }
            if (used<hz*2) throw new IOException("请选取至少两秒语音");
            rate=hz;
            pcm=Arrays.copyOf(data,used);
            int peak=1;
            for (short value:pcm) peak=Math.max(peak,Math.abs((int)value));
            if (peak<50) throw new IOException("录音过轻");
            float gain=Math.min(4f,26000f/peak);
            for (int index=0;index<used;index++) pcm[index]=(short)(pcm[index]*gain);
        } finally {
            if (codec!=null) codec.release();
            extractor.release();
        }
    }
}
