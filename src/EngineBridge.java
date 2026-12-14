package io.bellbird.tts;

import java.nio.ByteBuffer;

public final class EngineBridge {
    static {
        System.loadLibrary("voice_engine");
        System.loadLibrary("voice_jni");
    }
    public static native int nativeInitFromFd(int fd, long offset, long size, String cache);
    public static native int nativeSetVoicesDir(String path);
    public static native boolean nativeIsHtpActive();
    public static native String nativeCreateVoiceFromPcm(String name, short[] pcm, int rate, String language, long cancel, int[] status);
    public static native long nativeSynthesizeStreamWithControl(String text, String voice, float speed, String style, long cancel, int[] status);
    public static native int nativeReadPcmInto(long stream, ByteBuffer buffer, int[] meta);
    public static native void nativeStreamFree(long stream);
    public static native long nativeCancelTokenNew();
    public static native void nativeCancelTokenFree(long token);
    public static native void nativeCancel(long token);
}
