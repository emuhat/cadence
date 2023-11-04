package com.theslarty.cadence.media;

public class EBUR128Computer {

    public EBUR128Computer(int channelCount, int sampleRate) {
        handle = 0;
        initialise(channelCount, sampleRate);
    }

    private native void initialise(int channelCount, int sampleRate);

    public native void dispose();

    public native double getTrackLoudness();

    public native int process(short[] input, int nsamples);

    private long handle;

    static {
        System.loadLibrary("ebur128-jni");
    }
}
