package com.theslarty.cadence.mp3;
import android.util.Log;

public class MP3Decoder {

    private boolean _isValid = false;
    private int _nChannels = 0;
    private int _sampleRate = 0;
    private boolean _finished = false;

    public MP3Decoder(String filename) {
        _isValid = init(filename);

        if (!_isValid) {
            return;
        }

        _sampleRate = getSampleRateInternal();
        _nChannels = getNumChannelsInternal();
        _finished = false;
    }

    public int readSamples(short[] output) {
        int gotSamples = readInternal(output);
        _finished = gotSamples < output.length;
        return gotSamples;
    }

    public boolean getFinished() {
        return _finished;
    }

    public int getNumChannels() {
        return _nChannels;
    }

    public long getCurFramePosition() {
        return getCurSamplePosition() / _nChannels;
    }

    public double getSampleTime() {
        long curframe = getCurFramePosition();
//        Log.d("LIZARD", "sample pos " + getCurSamplePosition());
        return (double)getCurFramePosition() / (double)_sampleRate;
    }

    public int getSampleRate() {
        return _sampleRate;
    }

    public void dispose() {
        _isValid = false;
        disposeInternal();
    }

    public void seekTo(float offsetSec) {
        long sampleOffset = (long)((double)offsetSec * (double)_sampleRate * (double)_nChannels);
        seekToInternal(sampleOffset);
    }

    private native boolean init(String filename);

    private native int getSampleRateInternal();

    private native int getNumChannelsInternal();

    private native void disposeInternal();

    private native long getCurSamplePosition();

    private native int readInternal(short[] output);

    private native void seekToInternal(long sampleOffset);

    private long handle;

    static {
        System.loadLibrary("mp3decoder-jni");
    }
}
