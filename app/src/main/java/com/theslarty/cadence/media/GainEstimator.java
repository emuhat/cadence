package com.theslarty.cadence.media;

public class GainEstimator {

    public GainEstimator(int channelCount, int sampleRate) {
        handle = 0;
//        initialise(sampleRate);
    }

    private long handle;

    static {
        System.loadLibrary("ebur128-jni");
    }
}
