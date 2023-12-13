package com.theslarty.cadence.media

import android.util.Log


// https://www.silisoftware.com/tools/db.php
//function Amplitude2dB(amplitude) {
//    return 20 * Math.log(amplitude) / Math.LN10;
//}
//function dB2Amplitude(db) {
//    return Math.pow(10, db / 20);
//}


class SongMixable(source: String) {

    private var _stretchy: AudioStretcher? = null

    private var _outputIndexAnchor = 0
    private var _inputSecondsAnchor = 0.0

    var _sawOutputEOS = false

    private var _sampleExtractor: SampleExtractor? = null

    private var _speedScalar = 1.0f

    private lateinit var _stretchedFrames: Array<FloatArray>
    private var _nStretchedFrames = 0
    private var _stretchedFramesReadIndex = 0

    init {
        _sampleExtractor = SampleExtractor(source!!)
        _stretchy = AudioStretcher(
            _sampleExtractor!!.sampleRate,
            _sampleExtractor!!.channelCount,
            1.0 / _speedScalar.toDouble()
        )

        // Get the first chunks of audio ready
        _outputIndexAnchor =
            _stretchy!!.preferredStartPad() * _sampleExtractor!!.channelCount
    }

    fun sampleRate(): Int {
        return _sampleExtractor!!.sampleRate
    }

    fun channelCount(): Int {
        return _sampleExtractor!!.channelCount
    }

    fun sawOutputEOS(): Boolean {
        return _sawOutputEOS
    }

    private fun sourceTimestampToAudioTrackPosition(timestamp: Double): Int {

        // mapping FROM position in the original, unstretched source... TO a sample index in the AudioTrack
        // we want to map between:
        //   the position in the INPUT where the time-changed data started, and (seconds, float value)
        //   the position in the OUTPUT where the time-changed data started playing  (a sample-index integer)

        val markerPoint =
            (timestamp - _inputSecondsAnchor) * _sampleExtractor!!.sampleRate.toDouble() / _speedScalar.toDouble()
        val ret = _outputIndexAnchor + markerPoint.toInt()
        Log.d(
            "LIZARD",
            "SOURCE!! ts {$timestamp} speed ${_speedScalar.toDouble()} isa ${_inputSecondsAnchor}, oia ${_outputIndexAnchor} -> ${ret}"
        )
        return ret
    }

    fun seekTo(seekToPos: Float) {
        _stretchy!!.reset()
        _sampleExtractor!!.seekTo(seekToPos)
    }

    fun handleSpeedChange(speedScalar: Float) {
        _stretchy!!.setSpeed(speedScalar)

        _speedScalar = speedScalar

        //                            var framesQueuedButNotPresented =
//                                _numOutputFramesQueued - _audioTrack!!.playbackHeadPosition
//                            framesQueuedButNotPresented.toDouble() / _sampleExtractor!!.sampleRate.toDouble()
//                            private var _outputIndexAnchor = 0
//                            private var _inputSecondsAnchor = 0.0

        // the position in the OUTPUT where the time-changed data started playing  (a sample-index integer)
        // so we want the total number of samples we've already queued, plus the latency
        // TODO man this is broken
        _outputIndexAnchor = 0  //_numOutputFramesQueued// + _stretchy!!.startDelay()


        //   the position in the INPUT where the time-changed data started, and (seconds, float value)
        _inputSecondsAnchor = _sampleExtractor!!.sampleTime()


        Log.d("LIZARD", "SETTING isa ${_inputSecondsAnchor} oia ${_outputIndexAnchor}")


//            Log.d(
//                "LIZARD",
//                "Setting speed to " + speedScalar + ", latency=" + _stretchy!!.derp()
//            )

    }


    private fun getMoreFrames(): Boolean {

        var needMoreSamples = true
        while (needMoreSamples && !_sampleExtractor!!.finished) {
            var byteBuffer = _sampleExtractor!!.decode()
            if (byteBuffer == null) {
                break
            }

            needMoreSamples = _stretchy!!.addSourceSamples(byteBuffer)
        }

        val (numOutputFrames, stretchedFrames) = _stretchy!!.getStretchedFrames()
        _stretchedFrames = stretchedFrames
        _nStretchedFrames = numOutputFrames
        _stretchedFramesReadIndex = 0

        return _sampleExtractor!!.finished
    }


    fun getFrames(nRequiredFrames: Int, flatFloatBuffer: FloatArray): Boolean {

        // TODO deal with ignored frames here too

//        val nRequiredFrames = 153
        val nChannels = _sampleExtractor!!.channelCount
//        var nSamplesForOutputBuffer = nRequiredFrames * nChannels
//        var flatFloatBuffer = FloatArray(nSamplesForOutputBuffer)

        var nDumpedFramesSoFar = 0
        var finished = false

        // Dump frames until we run out of data, or we saturate the buffer
        while (!finished && nDumpedFramesSoFar < nRequiredFrames) {

            // num required frames left to write in the buffer
            val nRequiredFramesLeft = nRequiredFrames - nDumpedFramesSoFar

            // num source frames left from the stretcher
            val nStretchedFramesLeft = _nStretchedFrames - _stretchedFramesReadIndex

            // Only ask for more frames if we've already dumped all we had
            if (!finished && nStretchedFramesLeft <= 0) {
                finished = getMoreFrames()
            }

            val nFramesToDumpThisIteration = Math.min(nRequiredFramesLeft, nStretchedFramesLeft)

            var writeIndex = nDumpedFramesSoFar * nChannels
            for (i in 0 until nFramesToDumpThisIteration) {
                val readFrameIndex = _stretchedFramesReadIndex + i

                for (c in 0 until nChannels) {
                    val sample = _stretchedFrames[c][readFrameIndex]
                    // this is also where we apply gain/fade...
                    flatFloatBuffer[writeIndex++] = sample
                }
            }

            nDumpedFramesSoFar += nFramesToDumpThisIteration
            _stretchedFramesReadIndex += nFramesToDumpThisIteration
        }

        return finished
    }


    fun release() {
        _stretchy!!.release()
        _stretchy = null

        _sampleExtractor!!.release()
        _sampleExtractor = null
    }
}
