package com.theslarty.cadence.media

import android.util.Log
import com.breakfastquay.rubberband.RubberBandStretcher
import com.theslarty.cadence.mp3.MP3Decoder
import com.theslarty.cadence.types.SongPlaySpec
import java.nio.ByteBuffer


// https://www.silisoftware.com/tools/db.php
//function Amplitude2dB(amplitude) {
//    return 20 * Math.log(amplitude) / Math.LN10;
//}
//function dB2Amplitude(db) {
//    return Math.pow(10, db / 20);
//}


class StretchySong(playSpec: SongPlaySpec) {

    private val _nFramesToRequest = 4410
    private val _framesShortArray: ShortArray
    private val _floatFrames: Array<FloatArray>

    private var _playSpec = playSpec

    private var _outputIndexAnchor = 0
    private var _inputSecondsAnchor = 0.0
    private var _nChannels: Int

    private var _decoder: MP3Decoder

    private var _speedScalar = 1.0f

    private lateinit var _stretchedFrames: Array<FloatArray>
    private var _nStretchedFrames = 0
    private var _stretchedFramesReadIndex = 0

    private val _fadeInTime: Double
    private val _fadeInIncPerSample: Double

    private val _bypassStretcher = false

    private var _nSamplesExtracted = 0
    private var _nSamplesRequested = 0
    private var _curDecoderTime = 0.0

    private var _finalFrameIndex = 0L

    private var _rubber: RubberBandStretcher

    private var _stretchFactor = 1.0
    private var _needsFrontPadding = true
//    private var _ignoreSamples = 0


    init {
        _decoder = MP3Decoder(playSpec.source)
        _nChannels = _decoder.numChannels

        val nSamplesToRequest = _nFramesToRequest * _nChannels
        _framesShortArray = ShortArray(nSamplesToRequest)

        _floatFrames = Array<FloatArray>(_nChannels) {
            FloatArray(_nFramesToRequest)
        }

        _rubber = RubberBandStretcher(
            _decoder.sampleRate,
            _nChannels,
            RubberBandStretcher.OptionProcessRealTime or RubberBandStretcher.OptionTransientsCrisp or RubberBandStretcher.OptionThreadingNever,
            _stretchFactor,
            1.0
        )

//        _outputIndexAnchor = _stretcher!!.preferredStartPad() * _nChannels

        var endTimePosSec = playSpec.duration - playSpec.endOffset + playSpec.postrollLength
        _finalFrameIndex = (endTimePosSec * _decoder.sampleRate.toDouble()).toLong()

        Log.d("LIZARD", "last frame index $_finalFrameIndex")

        // seek to the right spot in the file to start
        val startPos = if (playSpec.playStartOffset != null) {
            playSpec.playStartOffset
        } else {
            playSpec.startOffset - playSpec.prerollLength
        }

        Log.d("LIZARD", "startPos $startPos")
        if (startPos > 0.0f) {
            seekTo(startPos)
        }

        _fadeInTime = if (playSpec.fadePreroll) playSpec.prerollLength.toDouble() else 0.0

//        Log.d("LIZARD", "FadeTime $_fadeTime")

        _fadeInIncPerSample = 1.0 / (_decoder.sampleRate.toDouble() * _fadeInTime)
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
        reset()
        _decoder.seekTo(seekToPos)
    }

    fun handleSpeedChange(speedScalar: Float) {
        setSpeed(speedScalar)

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

    private fun convertToFloatFrames(
        floatFrames: Array<FloatArray>,
        inputBuffer: ShortArray,
        fadeScalarBase: Double?,
    ) {
        if (fadeScalarBase != null)      // with fade
        {
            for (i in 0 until _nFramesToRequest) {
                val fadeScalarForSample = fadeScalarBase + i.toDouble() * _fadeInIncPerSample
                for (c in 0 until _nChannels) {
                    val sample = (inputBuffer[i * _nChannels + c].toFloat() / 32767.0f)
                    floatFrames[c][i] = sample * fadeScalarForSample.toFloat()
                }
            }
        } else    // no fade
        {
            for (i in 0 until _nFramesToRequest) {
                for (c in 0 until _nChannels) {
                    val sample = (inputBuffer[i * _nChannels + c].toFloat() / 32767.0f)
                    floatFrames[c][i] = sample
                }
            }
        }
    }

    private fun getMoreFrames(): Pair<Boolean, Double> {

        var sampleTime = 0.0
        var needMoreSamplesForStretcher = true
        var finalBlock = false
        while (needMoreSamplesForStretcher && !finalBlock && !_decoder.finished) {

            var fadeScalarBase: Double? = null
            val curSampleIndex = _decoder.curFramePosition
            sampleTime = curSampleIndex.toDouble() / _decoder.sampleRate.toDouble()
            val startPos = _playSpec.startOffset - _playSpec.prerollLength
            val posAfterStart = Math.max(sampleTime - startPos, 0.0)

            // Are we in a fade?
            if (posAfterStart >= 0.0 && posAfterStart < _fadeInTime) {
                val posAfterStartInFrames = posAfterStart * _decoder.sampleRate.toDouble()
                fadeScalarBase = Math.max(0.0, posAfterStartInFrames * _fadeInIncPerSample)
            }

            _decoder.readSamples(_framesShortArray)

            convertToFloatFrames(_floatFrames, _framesShortArray, fadeScalarBase)

            _nSamplesExtracted += _nFramesToRequest

            // Debug mode to skip the stretching altogether
            if (_bypassStretcher) {
                _stretchedFrames = _floatFrames
                _nStretchedFrames = _nFramesToRequest
                _stretchedFramesReadIndex = 0
                return Pair(_decoder.finished, sampleTime)
            }

            var nSamplesToFeedToStretcher = _nFramesToRequest

            // Try to implement the end logic
            if (curSampleIndex + nSamplesToFeedToStretcher >= _finalFrameIndex) {
                nSamplesToFeedToStretcher = Math.max(0, (_finalFrameIndex - curSampleIndex).toInt())
                finalBlock = true
                Log.d("LIZARD", " triggered!!!!")
            }

            // NOT bypassing the stretcher!!
            needMoreSamplesForStretcher =
                addSourceSamples(_floatFrames, nSamplesToFeedToStretcher, finalBlock)
        }

        val (numOutputFrames, stretchedFrames) = getStretchedFrames()
        _stretchedFrames = stretchedFrames
        _nStretchedFrames = numOutputFrames
        _stretchedFramesReadIndex = 0

        return Pair(finalBlock || _decoder.finished, sampleTime)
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
                val (a, b) = getMoreFrames()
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
        _rubber.dispose()
    }

    private fun setSpeed(speed: Float) {
        _rubber.timeRatio = (1.0f / speed).toDouble()
    }


    private fun addStartPaddingSamples() {
        val framesRequired = _rubber.preferredStartPad
        val interFloat = Array<FloatArray>(_nChannels) {
            FloatArray(framesRequired)
        }

        // Fill out the floats with zeros
        for (i in 0 until framesRequired) for (c in 0 until _nChannels) {
            interFloat[c][i] = 0.0f
        }
        _rubber.process(interFloat, false)
        _needsFrontPadding = false
    }

    private fun convertShortsToFloats(byteBuffer: ByteBuffer): Pair<Array<FloatArray>, Int> {
        var shortBuffer = byteBuffer.asShortBuffer()
        val framesRead: Int = shortBuffer.remaining() / _nChannels
        val inputBuffer = ShortArray(framesRead * _nChannels)
        val interFloat = Array<FloatArray>(_nChannels) {
            FloatArray(framesRead)
        }
        shortBuffer.get(inputBuffer)

        // Convert the shorts to floats
        for (i in 0 until framesRead) for (c in 0 until _nChannels) {
            interFloat[c][i] = (inputBuffer[i * _nChannels + c].toFloat() / 32767.0f)
        }

        return Pair(interFloat, framesRead)
    }

    private fun addSourceSamples(
        floaties: Array<FloatArray>,
        framesRead: Int,
        finalBlock: Boolean,
    ): Boolean {
        val samplesRequired = _rubber.samplesRequired

        // we might need to pre-pad the input with some samples
        if (_needsFrontPadding) {
            addStartPaddingSamples()
        }

        _rubber.process(floaties, finalBlock)

        return framesRead < samplesRequired
    }

    fun reset() {
        _rubber.reset()
        _needsFrontPadding = true
//        _ignoreSamples = _rubber.startDelay
    }

    private fun getStretchedFrames(): Pair<Int, Array<FloatArray>> {
        var framesToWrite = _rubber.available()
        val outputFloatBuffer = Array<FloatArray>(_nChannels) {
            FloatArray(framesToWrite)
        }
        _rubber.retrieve(outputFloatBuffer)

        return Pair(framesToWrite, outputFloatBuffer)
    }
}
