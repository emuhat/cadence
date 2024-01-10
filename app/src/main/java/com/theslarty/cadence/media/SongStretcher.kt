package com.theslarty.cadence.media

import android.util.Log
import com.theslarty.cadence.types.SongPlaySpec
import java.nio.ByteBuffer
import com.theslarty.cadence.mp3.MP3Decoder


// https://www.silisoftware.com/tools/db.php
//function Amplitude2dB(amplitude) {
//    return 20 * Math.log(amplitude) / Math.LN10;
//}
//function dB2Amplitude(db) {
//    return Math.pow(10, db / 20);
//}


class SongStretcher(playSpec: SongPlaySpec) {

    private var _playSpec = playSpec
    private var _stretchy: AudioStretcher? = null

    private var _outputIndexAnchor = 0
    private var _inputSecondsAnchor = 0.0
    private var _nChannels: Int

    private var _sampleExtractor: SampleExtractor
    private var _decoder: MP3Decoder

    private var _speedScalar = 1.0f

    private lateinit var _stretchedFrames: Array<FloatArray>
    private var _nStretchedFrames = 0
    private var _stretchedFramesReadIndex = 0

    private val _fadeTime: Double
    private val _fadeIncPerSample: Double

    private val _bypassStretcher = true

    private var _nSamplesExtracted = 0
    private var _nSamplesRequested = 0

    init {
        _decoder = MP3Decoder(playSpec.source)
        _sampleExtractor = SampleExtractor(playSpec.source)
        _nChannels = _sampleExtractor.channelCount

        _stretchy = AudioStretcher(
            _sampleExtractor.sampleRate, _nChannels, 1.0 / _speedScalar.toDouble()
        )

        // Get the first chunks of audio ready
        _outputIndexAnchor = _stretchy!!.preferredStartPad() * _nChannels

        // seek to the right spot in the file to start
        val startPos = playSpec.startFrom - playSpec.prerollLength
        if (startPos > 0.0f) {
            seekTo(startPos)
        }

        _fadeTime = 0.0 //if (playSpec.fadePreroll) playSpec.prerollLength.toDouble() else 0.0
        _fadeIncPerSample = 1.0 / (_sampleExtractor.sampleRate.toDouble() * _fadeTime)
    }

    fun sampleRate(): Int {
        return _sampleExtractor.sampleRate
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
            (timestamp - _inputSecondsAnchor) * _sampleExtractor.sampleRate.toDouble() / _speedScalar.toDouble()
        val ret = _outputIndexAnchor + markerPoint.toInt()
        Log.d(
            "LIZARD",
            "SOURCE!! ts {$timestamp} speed ${_speedScalar.toDouble()} isa ${_inputSecondsAnchor}, oia ${_outputIndexAnchor} -> ${ret}"
        )
        return ret
    }

    fun seekTo(seekToPos: Float) {
        _stretchy!!.reset()
        _sampleExtractor.seekTo(seekToPos)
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
        _inputSecondsAnchor = _sampleExtractor.sampleTime()


        Log.d("LIZARD", "SETTING isa ${_inputSecondsAnchor} oia ${_outputIndexAnchor}")


//            Log.d(
//                "LIZARD",
//                "Setting speed to " + speedScalar + ", latency=" + _stretchy!!.derp()
//            )

    }

    fun convertToFloatFrames(
        byteBuffer: ByteBuffer,
        fadeScalarBase: Double?,
    ): Pair<Array<FloatArray>, Int> {
        var shortBuffer = byteBuffer.asShortBuffer()
        val framesRead: Int = shortBuffer.remaining() / _nChannels
        val inputBuffer = ShortArray(framesRead * _nChannels)
        val floatFrames = Array<FloatArray>(_nChannels) {
            FloatArray(framesRead)
        }
        shortBuffer.get(inputBuffer)


        // TODO reenable fade
        if (false && fadeScalarBase != null)      // with fade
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

    private fun getMoreFrames(): Boolean {

        var fadeScalarBase: Double? = null
        val posAfterStart =
            _sampleExtractor.sampleTime() - _playSpec.startFrom - _playSpec.prerollLength

        // Are we in a fade?
        if (posAfterStart >= 0.0 && posAfterStart < _fadeTime) {
            val posAfterStartInFrames = posAfterStart * _sampleExtractor.sampleRate.toDouble()
            fadeScalarBase = posAfterStartInFrames * _fadeIncPerSample
        }

        var needMoreSamples = true
        while (needMoreSamples && !_sampleExtractor.finished) {
            var byteBuffer = _sampleExtractor.decode()
            if (byteBuffer == null) {
                break
            }

            val (floaties, framesRead) = convertToFloatFrames(byteBuffer, fadeScalarBase)

            _nSamplesExtracted += framesRead

            if (_bypassStretcher) {

//                Log.d("LIZARD", "  PRODUCED $framesRead")
                _stretchedFrames = floaties
                _nStretchedFrames = framesRead
                _stretchedFramesReadIndex = 0
                return _sampleExtractor.finished
            }

            // NOT bypassing the stretcher!!
            needMoreSamples = _stretchy!!.addSourceSamples(floaties, framesRead)
        }

        val (numOutputFrames, stretchedFrames) = _stretchy!!.getStretchedFrames()
        _stretchedFrames = stretchedFrames
        _nStretchedFrames = numOutputFrames
        _stretchedFramesReadIndex = 0

        return _sampleExtractor.finished
    }

    fun getFrames(flatFloatBuffer: FloatArray, nRequiredFrames: Int): Boolean {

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
                finished = getMoreFrames()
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
            Log.d("LIZARD", "SongStretcher: extracted $_nSamplesExtracted frames " + _nSamplesExtracted.toFloat() / 44100.0f)
//            Log.d("LIZARD", "SongStretcher: requested $_nSamplesRequested frames " + _nSamplesExtracted.toFloat() / 44100.0f)
        }

        return finished
    }


    fun release() {
        _decoder.dispose()

        _stretchy!!.release()
        _stretchy = null

        _sampleExtractor.release()
    }
}
