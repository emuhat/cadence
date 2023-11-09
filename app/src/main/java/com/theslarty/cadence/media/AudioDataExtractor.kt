package com.theslarty.cadence.media

import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.breakfastquay.minibpm.MiniBpm

class AudioDataExtractor(filename: String) {
    private lateinit var _customHandler: Handler
    private lateinit var _handlerThread: HandlerThread
    private lateinit var _mainThreadHandler: Handler

    private var _onGotBPM: ((Float) -> Unit)? = null
    private var _onBPMError: (() -> Unit)? = null
    private var _onGotTrackLoudness: ((Float) -> Unit)? = null
    private var _onTrackLoudnessError: (() -> Unit)? = null
    private var _filename = filename

    init {

        _mainThreadHandler = Handler()

        _handlerThread = HandlerThread("").apply {
            start()
            _customHandler = Handler(looper)

            val runnable = object : Runnable {
                override fun run() {

                    doEstimation()


                }
            }

            _customHandler.post(runnable)
        }

    }

    public fun setOnGotBPM(onGotBPM: (Float) -> Unit) {
        _onGotBPM = onGotBPM
    }

    public fun setOnBPMError(onBPMError: () -> Unit) {
        _onBPMError = onBPMError
    }

    public fun setOnGotTrackLoudness(onGotTrackLoudness: (Float) -> Unit) {
        _onGotTrackLoudness = onGotTrackLoudness
    }

    public fun setOnTrackLoudnessError(onTrackLoudnessError: () -> Unit) {
        _onTrackLoudnessError = onTrackLoudnessError
    }

    private fun reportBPM(bpm: Float?) {
        _mainThreadHandler.post(object : Runnable {
            override fun run() {
                if (bpm != null) {
                    _onGotBPM?.let { it(bpm) }
                } else {
                    _onBPMError?.let { it() }
                }
            }
        })
    }

    private fun reportTrackLoudness(loudness: Float?) {
        _mainThreadHandler.post(object : Runnable {
            override fun run() {
                if (loudness != null) {
                    _onGotTrackLoudness?.let { it(loudness) }
                } else {
                    _onTrackLoudnessError?.let { it() }
                }
            }
        })
    }

    private fun doEstimation() {
        var extractor = SampleExtractor(_filename)
        Log.d("LIZARD", "... sample = " + extractor.sampleRate + " " + extractor.channelCount)


        var channelCount = extractor.channelCount
        var stillDoingBPM = true

        val nSecondsToEval = 60
        var nSamplesToEval = extractor.sampleRate * nSecondsToEval
        var nSamplesEvaluated = 0

        var minibpm = MiniBpm(extractor.sampleRate)
        var ebur128Computer = EBUR128Computer(
            extractor.channelCount,
            extractor.sampleRate
        )

        while (!extractor.finished) {
            var byteBuffer = extractor.decode()
            if (byteBuffer != null) {
                var shortBuffer = byteBuffer.asShortBuffer()
                val framesRead: Int = shortBuffer.remaining() / channelCount
                val shortArray = ShortArray(framesRead * channelCount)
                shortBuffer.get(shortArray)

                // Average the channels and add it to an array with one entry per frame
                val averagedFloats = FloatArray(framesRead)
                for (i in 0 until framesRead) {
                    var sum = 0.0f
                    for (c in 0 until channelCount) {
                        sum += (shortArray[i * channelCount + c].toFloat() / 32767.0f)
                    }
                    averagedFloats[i] = sum / channelCount.toFloat()
                }

                ebur128Computer.process(shortArray, framesRead)

                // schlep it into minibpm, if we're still computing stuff
                if (stillDoingBPM) {
                    minibpm.process(averagedFloats, framesRead)
                }

                nSamplesEvaluated += framesRead
                if (stillDoingBPM && nSamplesEvaluated > nSamplesToEval) {
                    stillDoingBPM = false
                    var res2 = minibpm.estimateTempo()
                    minibpm.dispose()
                    reportBPM(res2.toFloat())
                }
            }
        }

        var loudness = ebur128Computer.trackLoudness;
        Log.d("LIZARD", "loudness " + loudness)



        ebur128Computer.dispose()

        reportTrackLoudness(loudness.toFloat())

    }
}

