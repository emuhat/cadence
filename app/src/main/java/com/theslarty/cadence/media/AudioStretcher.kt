package com.theslarty.cadence.media

import com.breakfastquay.rubberband.RubberBandStretcher
import java.nio.ByteBuffer
import java.nio.ByteOrder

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
        _rubber.setTimeRatio((1.0f / speed).toDouble())
    }

    private fun addStartPaddingSamples() {
        val framesRequired = _rubber.preferredStartPad
        val interFloat = Array<FloatArray>(_channelCount) {
            FloatArray(framesRequired)
        }

        // Fill out the floats with zeros
        for (i in 0 until framesRequired) for (c in 0 until _channelCount) {
            interFloat!![c][i] = 0.0f
        }
        _rubber.process(interFloat, false)
        _needsFrontPadding = false
    }

    fun addSourceSamples(byteBuffer: ByteBuffer): Boolean {

        // we might need to pre-pad the input with some samples
        if (_needsFrontPadding) {
            addStartPaddingSamples()
        }

        val samplesRequired = _rubber.samplesRequired

        var shortBuffer = byteBuffer.asShortBuffer()
        val framesRead: Int = shortBuffer.remaining() / _channelCount
        val inputBuffer = ShortArray(framesRead * _channelCount)
        val interFloat = Array<FloatArray>(_channelCount) {
            FloatArray(framesRead)
        }
        shortBuffer.get(inputBuffer)

        // Convert the shorts to floats
        for (i in 0 until framesRead) for (c in 0 until _channelCount) {
            interFloat!![c][i] = (inputBuffer[i * _channelCount + c].toFloat() / 32767.0f)
        }
        _rubber.process(interFloat, false)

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

    fun getStretchedFrames(): Pair<Int, ByteBuffer> {

        var framesToWrite = _rubber.available()

        val outputFloatBuffer = Array<FloatArray>(_channelCount) {
            FloatArray(framesToWrite)
        }

        _rubber.retrieve(outputFloatBuffer)

        var numSamplesForOutputBuffer = framesToWrite * _channelCount
        var numBytesForOutputBuffer = numSamplesForOutputBuffer * 2     // 2 bytes per short sample
        var outputBuffer =
            ByteBuffer.allocateDirect(numBytesForOutputBuffer).order(ByteOrder.nativeOrder())

        var outputShortBuffer = outputBuffer.asShortBuffer()
        for (i in 0 until framesToWrite) {
            for (c in 0 until _channelCount) {
                outputShortBuffer.put(normToShort(outputFloatBuffer[c][i]))
            }
        }

        return Pair(framesToWrite, outputBuffer)
    }

    private fun normToShort(n: Float): Short {
        var n = n
        if (n < -1) n = -1f else if (n > 1) n = 1f
        var f = (n * 32767.0f).toInt()
        return f.coerceIn(-32768, 32767).toShort()
    }

}
