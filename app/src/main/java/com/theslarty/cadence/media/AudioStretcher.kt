package com.theslarty.cadence.media

import com.breakfastquay.rubberband.RubberBandStretcher
import java.nio.ByteBuffer

class AudioStretcher(sampleRate: Int, channelCount: Int, stretch: Double) {
    private var _rubber: RubberBandStretcher

    private var _sampleRate = sampleRate
    private var _channelCount = channelCount
    private var _stretch = stretch
    private var _needsFrontPadding = true
    private var _ignoreSamples = 0

    init {
        _rubber = RubberBandStretcher(
            _sampleRate,
            _channelCount,
            RubberBandStretcher.OptionProcessRealTime or RubberBandStretcher.OptionTransientsCrisp or RubberBandStretcher.OptionThreadingNever,
            _stretch,
            1.0
        )

        _ignoreSamples = _rubber.startDelay
    }

    fun setSpeed(speed: Float) {
        _rubber.timeRatio = (1.0f / speed).toDouble()
    }

    private fun addStartPaddingSamples() {
        val framesRequired = _rubber.preferredStartPad
        val interFloat = Array<FloatArray>(_channelCount) {
            FloatArray(framesRequired)
        }

        // Fill out the floats with zeros
        for (i in 0 until framesRequired) for (c in 0 until _channelCount) {
            interFloat[c][i] = 0.0f
        }
        _rubber.process(interFloat, false)
        _needsFrontPadding = false
    }

    fun convert(byteBuffer: ByteBuffer): Pair<Array<FloatArray>, Int> {
        var shortBuffer = byteBuffer.asShortBuffer()
        val framesRead: Int = shortBuffer.remaining() / _channelCount
        val inputBuffer = ShortArray(framesRead * _channelCount)
        val interFloat = Array<FloatArray>(_channelCount) {
            FloatArray(framesRead)
        }
        shortBuffer.get(inputBuffer)

        // Convert the shorts to floats
        for (i in 0 until framesRead) for (c in 0 until _channelCount) {
            interFloat[c][i] = (inputBuffer[i * _channelCount + c].toFloat() / 32767.0f)
        }

        return Pair(interFloat, framesRead)
    }

    fun addSourceSamples(floaties: Array<FloatArray>, framesRead: Int): Boolean {
        val samplesRequired = _rubber.samplesRequired

        // we might need to pre-pad the input with some samples
        if (_needsFrontPadding) {
            addStartPaddingSamples()
        }

        val finalBlock = false
        _rubber.process(floaties, finalBlock)

        return framesRead < samplesRequired
    }

    fun release() {
    }

    fun hasSamples(): Boolean {
        return _rubber.available() > 0
    }

    fun derp(): String {
//        Log.d("LIZARD", "derp! " + _rubber.latency + " " + _rubber.getpre)
        return _rubber.latency.toString() + " " + _rubber.preferredStartPad.toString() + " " + _rubber.startDelay.toString()
    }

    fun preferredStartPad(): Int {
        return _rubber.preferredStartPad
    }

    fun startDelay(): Int {
        return _rubber.startDelay
    }

    fun reset() {
//        _rubber.samplesRequired
//        _rubber.startD
        _rubber.reset()
        _needsFrontPadding = true
        _ignoreSamples = _rubber.startDelay
    }

    fun getStretchedFrames(): Pair<Int, Array<FloatArray>> {

        var framesToWrite = _rubber.available()

        val outputFloatBuffer = Array<FloatArray>(_channelCount) {
            FloatArray(framesToWrite)
        }

        _rubber.retrieve(outputFloatBuffer)



        return Pair(framesToWrite, outputFloatBuffer)
    }


}
