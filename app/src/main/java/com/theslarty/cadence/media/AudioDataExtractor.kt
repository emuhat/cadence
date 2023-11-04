package com.theslarty.cadence.media

import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.breakfastquay.minibpm.MiniBpm

class AudioDataExtractor(filename: String, onGotResult: (Float) -> Unit) {
    private lateinit var _customHandler: Handler
    private lateinit var _handlerThread: HandlerThread
    private lateinit var _mainThreadHandler: Handler

    private var _onGotResult = onGotResult
    private var _filename = filename

    init {

        _mainThreadHandler = Handler()

        _handlerThread = HandlerThread("").apply {
            start()
            _customHandler = Handler(looper)

            val runnable = object : Runnable {
                override fun run() {

                    var estimate = doEstimation()

                    _mainThreadHandler.post(object : Runnable {
                        override fun run() {
                            if (estimate != null) {
                                _onGotResult(estimate.toFloat())
                            } else {
                                _onGotResult(123.45f)
                            }
                        }
                    })

                }
            }

            _customHandler.post(runnable)
        }

    }

    private fun doEstimation(): Float? {
        var extractor = SampleExtractor(_filename)
        Log.d("LIZARD", "... sample = " + extractor.sampleRate + " " + extractor.channelCount)


        var channelCount = extractor.channelCount

        val nSecondsToEval = 60
        var nSamplesToEval = extractor.sampleRate * nSecondsToEval
        var nSamplesEvaluated = 0

        var minibpm = MiniBpm(extractor.sampleRate)
        var gainEstimator = GainEstimator(extractor.channelCount, extractor.sampleRate)

        while (!extractor.finished) {
            var byteBuffer = extractor.decode()
            if (byteBuffer != null) {
                var shortBuffer = byteBuffer.asShortBuffer()
                val framesRead: Int = shortBuffer.remaining() / channelCount
                val inputBuffer = ShortArray(framesRead * channelCount)
                shortBuffer.get(inputBuffer)

                // Average the channels and add it to an array with one entry per frame
                val averagedFloats = FloatArray(framesRead)
                for (i in 0 until framesRead) {
                    var sum = 0.0f
                    for (c in 0 until channelCount) {
                        sum += (inputBuffer[i * channelCount + c].toFloat() / 32767.0f)
                    }
                    averagedFloats[i] = sum / channelCount.toFloat()
                }

                // schlep it into minibpm
                minibpm.process(averagedFloats, framesRead)

                nSamplesEvaluated += framesRead
                if (nSamplesEvaluated > nSamplesToEval)
                {
                    break
                }
            }
        }

        var res2 = minibpm.estimateTempo()
        minibpm.dispose()
        return res2.toFloat()
    }
}

