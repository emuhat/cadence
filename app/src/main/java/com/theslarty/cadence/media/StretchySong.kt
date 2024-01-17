package com.theslarty.cadence.media

import android.util.Log
import com.theslarty.cadence.mp3.MP3Decoder
import com.theslarty.cadence.types.SongPlaySpec


// https://www.silisoftware.com/tools/db.php
//function Amplitude2dB(amplitude) {
//    return 20 * Math.log(amplitude) / Math.LN10;
//}
//function dB2Amplitude(db) {
//    return Math.pow(10, db / 20);
//}


class StretchySong(playSpec: SongPlaySpec) {

    private var _playSpec = playSpec
    private var _stretcher: AudioStretcher? = null

    private var _outputIndexAnchor = 0
    private var _inputSecondsAnchor = 0.0
    private var _nChannels: Int

    private var _decoder: MP3Decoder

    private var _speedScalar = 1.0f

    private lateinit var _stretchedFrames: Array<FloatArray>
    private var _nStretchedFrames = 0
    private var _stretchedFramesReadIndex = 0

    private val _fadeTime: Double
    private val _fadeIncPerSample: Double

    private val _bypassStretcher = false

    private var _nSamplesExtracted = 0
    private var _nSamplesRequested = 0
    private var _curDecoderTime = 0.0

    init {
        _decoder = MP3Decoder(playSpec.source)
        _nChannels = _decoder.numChannels

        _stretcher = AudioStretcher(
            _decoder.sampleRate, _nChannels, 1.0 / _speedScalar.toDouble()
        )

        // Get the first chunks of audio ready
        _outputIndexAnchor = _stretcher!!.preferredStartPad() * _nChannels

        // seek to the right spot in the file to start
        val startPos = playSpec.startFrom - playSpec.prerollLength
        if (startPos > 0.0f) {
            seekTo(startPos)
        }

        _fadeTime = if (playSpec.fadePreroll) playSpec.prerollLength.toDouble() else 0.0

//        Log.d("LIZARD", "FadeTime $_fadeTime")

        _fadeIncPerSample = 1.0 / (_decoder.sampleRate.toDouble() * _fadeTime)
    }

    fun sampleRate(): Int {
        return _decoder.sampleRate
    }

    fun channelCount(): Int {
        return _nChannels
    }

    private fun sourceTimestampToAudioTrackPosition(timestamp: Double): Int {

        // mapping FROM position in the original, unstretched source... TO a sample index in the AudioTrack
        // we want to map between:
        //   the position in the INPUT where the time-changed data started, and (seconds, float value)
        //   the position in the OUTPUT where the time-changed data started playing  (a sample-index integer)

        val markerPoint =
            (timestamp - _inputSecondsAnchor) * _decoder.sampleRate.toDouble() / _speedScalar.toDouble()
        val ret = _outputIndexAnchor + markerPoint.toInt()
        Log.d(
            "LIZARD",
            "SOURCE!! ts {$timestamp} speed ${_speedScalar.toDouble()} isa ${_inputSecondsAnchor}, oia ${_outputIndexAnchor} -> ${ret}"
        )
        return ret
    }

    fun seekTo(seekToPos: Float) {
        _stretcher!!.reset()
        _decoder.seekTo(seekToPos)
    }

    fun handleSpeedChange(speedScalar: Float) {
        _stretcher!!.setSpeed(speedScalar)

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
//        _inputSecondsAnchor = _sampleExtractor.sampleTime()


        Log.d("LIZARD", "SETTING isa ${_inputSecondsAnchor} oia ${_outputIndexAnchor}")


//            Log.d(
//                "LIZARD",
//                "Setting speed to " + speedScalar + ", latency=" + _stretchy!!.derp()
//            )

    }

    fun convertToFloatFrames(
        inputBuffer: ShortArray,
        fadeScalarBase: Double?,
    ): Pair<Array<FloatArray>, Int> {
        val framesRead: Int = inputBuffer.size / _nChannels

        val floatFrames = Array<FloatArray>(_nChannels) {
            FloatArray(framesRead)
        }

        if (fadeScalarBase != null)      // with fade
        {
            for (i in 0 until framesRead) {
                val fadeScalarForSample = fadeScalarBase + i.toDouble() * _fadeIncPerSample
                for (c in 0 until _nChannels) {
                    val sample = (inputBuffer[i * _nChannels + c].toFloat() / 32767.0f)
                    floatFrames[c][i] = sample * fadeScalarForSample.toFloat()
                }
            }
        } else    // no fade
        {
            for (i in 0 until framesRead) {
                for (c in 0 until _nChannels) {
                    val sample = (inputBuffer[i * _nChannels + c].toFloat() / 32767.0f)
                    floatFrames[c][i] = sample
                }
            }
        }

        return Pair(floatFrames, framesRead)
    }

    private fun getMoreFrames(): Pair<Boolean,Double> {

        var fadeScalarBase: Double? = null
        val sampleTime = _decoder.sampleTime
        val startPos = _playSpec.startFrom - _playSpec.prerollLength
        val posAfterStart = Math.max(sampleTime - startPos, 0.0)

        // Are we in a fade?
        if (posAfterStart >= 0.0 && posAfterStart < _fadeTime) {
            val posAfterStartInFrames = posAfterStart * _decoder.sampleRate.toDouble()
            fadeScalarBase = Math.max(0.0, posAfterStartInFrames * _fadeIncPerSample)
        }

        val nFramesRequested = 4410
        val nSamplesRequested = nFramesRequested * 2  // num channels
        val shortArray = ShortArray(nSamplesRequested)

        var needMoreSamples = true
        while (needMoreSamples && !_decoder.finished) {

            _decoder.readSamples(shortArray)

            val (floaties, framesRead) = convertToFloatFrames(shortArray, fadeScalarBase)

            _nSamplesExtracted += framesRead

            if (_bypassStretcher) {

//                Log.d("LIZARD", "  PRODUCED $framesRead")
                _stretchedFrames = floaties
                _nStretchedFrames = framesRead
                _stretchedFramesReadIndex = 0
                return Pair(_decoder.finished, sampleTime)
            }

            // NOT bypassing the stretcher!!
            needMoreSamples = _stretcher!!.addSourceSamples(floaties, framesRead)
        }

        val (numOutputFrames, stretchedFrames) = _stretcher!!.getStretchedFrames()
        _stretchedFrames = stretchedFrames
        _nStretchedFrames = numOutputFrames
        _stretchedFramesReadIndex = 0

        return Pair(_decoder.finished, sampleTime)
    }

    fun getFrames(flatFloatBuffer: FloatArray, nRequiredFrames: Int): Pair<Boolean, Double> {

        // TODO deal with ignored frames here too

        var nDumpedFramesSoFar = 0
        var finished = false

        _nSamplesRequested += nRequiredFrames
//        Log.d("LIZARD", "Stretcher NEEDS $nRequiredFrames")

        // Dump frames until we run out of data, or we saturate the buffer
        while (!finished && nDumpedFramesSoFar < nRequiredFrames) {

            // num required frames left to write in the buffer
            val nRequiredFramesLeft = nRequiredFrames - nDumpedFramesSoFar

            // num source frames left from the stretcher
            val nStretchedFramesLeft = _nStretchedFrames - _stretchedFramesReadIndex

//            Log.d("LIZARD", "   nStretchedFramesLeft = $nStretchedFramesLeft")
//            Log.d("LIZARD", "   nRequiredFramesLeft = $nRequiredFrames")

            // Only ask for more frames if we've already dumped all we had
            if (!finished && nStretchedFramesLeft <= 0) {
                val (a,b) = getMoreFrames()
                finished = a
                _curDecoderTime = b
            }

            val nFramesToDumpThisIteration = Math.min(nRequiredFramesLeft, nStretchedFramesLeft)

//            Log.d("LIZARD", "   nRequiredFramesLeft = $nRequiredFrames")

            var writeIndex = nDumpedFramesSoFar * _nChannels
            for (i in 0 until nFramesToDumpThisIteration) {
                val readFrameIndex = _stretchedFramesReadIndex + i

                for (c in 0 until _nChannels) {
                    val sample = _stretchedFrames[c][readFrameIndex]
                    // this is also where we apply gain/fade...
                    flatFloatBuffer[writeIndex++] += sample
                }
            }

            nDumpedFramesSoFar += nFramesToDumpThisIteration
            _stretchedFramesReadIndex += nFramesToDumpThisIteration
        }

        if (finished) {
            Log.d(
                "LIZARD",
                "SongStretcher: extracted $_nSamplesExtracted frames " + _nSamplesExtracted.toFloat() / 44100.0f
            )
        }

        return Pair(finished, _curDecoderTime)
    }


    fun release() {
        _decoder.dispose()

        _stretcher!!.release()
        _stretcher = null
    }
}
