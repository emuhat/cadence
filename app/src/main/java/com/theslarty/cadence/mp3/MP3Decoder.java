package com.theslarty.cadence.mp3;

import android.util.Log;

public class MP3Decoder {

    private boolean _isValid = false;
    private int _nChannels = 0;
    private int _sampleRate = 0;

    public MP3Decoder(String filename) {
        _isValid = init(filename);

        if (!_isValid) {
            return;
        }

        _sampleRate = getSampleRateInternal();
        _nChannels = getNumChannelsInternal();

        int nFramesRequested = 11025;
        int nSamplesRequested = nFramesRequested * _nChannels;
        short[] blam = new short[nSamplesRequested];

        int totalSamplesRead = 0;
        while (true) {

            int nSamplesRead = read(blam);
            totalSamplesRead += nSamplesRead;
            Log.d("LIZARD", "   samples read: " + nSamplesRead + "    total: " + totalSamplesRead);

            if (nSamplesRead != nSamplesRequested) {
                break;
            }
        }
    }

    public native int read(short[] output);

    public void dispose() {
        _isValid = false;
        disposeInternal();
    }

    private native boolean init(String filename);

    private native int getSampleRateInternal();

    private native int getNumChannelsInternal();

    private native void disposeInternal();

    private long handle;

    static {
        System.loadLibrary("mp3decoder-jni");
    }
}
