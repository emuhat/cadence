package com.theslarty.cadence.media

import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.breakfastquay.minibpm.MiniBpm

class AudioDataExtractor(filename: String, val _needBPM: Boolean, val _needTrackGain: Boolean) {
    private lateinit var _customHandler: Handler
    private lateinit var _handlerThread: HandlerThread
    private lateinit var _mainThreadHandler: Handler

    private var _onGotBPM: ((Float) -> Unit)? = null
    private var _onBPMError: (() -> Unit)? = null
    private var _onGotTrackLoudness: ((Float) -> Unit)? = null
    private var _onTrackLoudnessError: (() -> Unit)? = null
    private var _onAllDone: (() -> Unit)? = null
    private var _filename = filename

    private var _minibpm: MiniBpm? = null
    private var _ebur128Computer: EBUR128Computer? = null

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

    public fun setOnAllDone(onAllDone: () -> Unit) {
        _onAllDone = onAllDone
    }

    private fun reportBPM() {
        if (_minibpm == null) return

        var bpm = _minibpm!!.estimateTempo()
        _minibpm!!.dispose()
        _minibpm = null

        _mainThreadHandler.post(object : Runnable {
            override fun run() {
                if (bpm != null) {
                    _onGotBPM?.let { it(bpm.toFloat()) }
                } else {
                    _onBPMError?.let { it() }
                }
            }
        })
    }

    private fun reportTrackLoudness() {
        if (_ebur128Computer == null) return

        var loudness = _ebur128Computer!!.trackLoudness
        _ebur128Computer!!.dispose()
        _ebur128Computer = null

        _mainThreadHandler.post(object : Runnable {
            override fun run() {
                if (loudness != null) {
                    _onGotTrackLoudness?.let { it(loudness.toFloat()) }
                } else {
                    _onTrackLoudnessError?.let { it() }
                }
            }
        })
    }

    private fun reportAllDone() {
        _mainThreadHandler.post(object : Runnable {
            override fun run() {
                _onAllDone?.let { it() }
            }
        })
    }

    private fun doEstimation() {
        var extractor = SampleExtractor(_filename)
        Log.d("LIZARD", "... sample = " + extractor.sampleRate + " " + extractor.channelCount)

        var channelCount = extractor.channelCount
        var stillDoingBPM = _needBPM

        val nSecondsToEvalForBPM = 60
        var nFramesToEvalForBPM = extractor.sampleRate * nSecondsToEvalForBPM
        var nFramesEvaluated = 0

        if (_needBPM) _minibpm = MiniBpm(extractor.sampleRate)
        if (_needTrackGain) _ebur128Computer = EBUR128Computer(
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

                if (_ebur128Computer != null) {
                    _ebur128Computer!!.process(shortArray, framesRead)
                }

                // schlep it into minibpm, if we're still computing stuff
                if (stillDoingBPM) {
                    _minibpm!!.process(averagedFloats, framesRead)
                }

                nFramesEvaluated += framesRead
                if (stillDoingBPM && nFramesEvaluated > nFramesToEvalForBPM) {
                    stillDoingBPM = false
                    reportBPM()
                }


                if (!stillDoingBPM && !_needTrackGain) break
            }
        }

        reportBPM() // we might not have done this yet, if the track was really short

        reportTrackLoudness()

        reportAllDone()
    }
}

