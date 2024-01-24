package com.theslarty.cadence.media

import android.util.Log
import com.breakfastquay.rubberband.RubberBandStretcher
import com.theslarty.cadence.mp3.MP3Decoder
import com.theslarty.cadence.types.SongSpec
import com.theslarty.cadence.types.TransitionType
import java.nio.ByteBuffer


// https://www.silisoftware.com/tools/db.php
//function Amplitude2dB(amplitude) {
//    return 20 * Math.log(amplitude) / Math.LN10;
//}
//function dB2Amplitude(db) {
//    return Math.pow(10, db / 20);
//}


class StretchySong(playSpec: SongSpec) {

    private val _nFramesToRequestEachIteration = 4410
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

    private val _fadeInPosSec: Double
    private val _fadeInIncPerSample: Double
    private val _fadeOutEndPosSec: Double
    private val _fadeOutIncPerSample: Double

    private val _bypassStretcher = false

    private var _nSamplesExtracted = 0
    private var _nSamplesRequested = 0
    private var _curDecoderTime = 0.0

    private var _finalFrameIndex = 0L

    private var _rubber: RubberBandStretcher

    private var _stretchFactor = 1.0 / playSpec.speedScalar.toDouble()
    private var _needsFrontPadding = true
    private var _nFramesLeftToIgnore = 0
    private var _startPos: Float

    init {
        _decoder = MP3Decoder(playSpec.source)
        _nChannels = _decoder.numChannels

        val nSamplesToRequest = _nFramesToRequestEachIteration * _nChannels
        _framesShortArray = ShortArray(nSamplesToRequest)

        _floatFrames = Array<FloatArray>(_nChannels) {
            FloatArray(_nFramesToRequestEachIteration)
        }

        _rubber = RubberBandStretcher(
            _decoder.sampleRate,
            _nChannels,
            RubberBandStretcher.OptionProcessRealTime or RubberBandStretcher.OptionTransientsCrisp or RubberBandStretcher.OptionThreadingNever,
            _stretchFactor,
            1.0
        )

//        _outputIndexAnchor = _stretcher!!.preferredStartPad() * _nChannels

        var endTimePosSec = playSpec.endOffset + playSpec.postrollLength
        _finalFrameIndex = (endTimePosSec * _decoder.sampleRate.toDouble()).toLong()

        Log.d(
            "LIZARD",
            "endoffset ${playSpec.endOffset} postroll ${playSpec.postrollLength} emdTime $endTimePosSec last frame index $_finalFrameIndex"
        )

        // seek to the right spot in the file to start
        val startPos = if (playSpec.playStartOffset != null) {
            playSpec.playStartOffset
        } else {
            playSpec.startOffset - playSpec.prerollLength
        }

        _nFramesLeftToIgnore = _rubber.startDelay

        Log.d("LIZARD", "startPos $startPos")
        if (startPos > 0.0f) {
            seekTo(startPos)
        }

        _startPos = _playSpec.startOffset - _playSpec.prerollLength
        _fadeInPosSec = playSpec.prerollLength.toDouble()
        _fadeInIncPerSample =
            1.0 / (_decoder.sampleRate.toDouble() * playSpec.prerollLength.toDouble())

        _fadeOutEndPosSec = _playSpec.endOffset + _playSpec.postrollLength.toDouble()
        _fadeOutIncPerSample =
            1.0 / (_decoder.sampleRate.toDouble() * _playSpec.postrollLength.toDouble())

        Log.i("LIZARD", "Hiya!!! fade postroll ${_playSpec.fadePostroll}")
        Log.i("LIZARD", "Hiya!!! _fadeOutEndPosSec ${_fadeOutEndPosSec}")
        Log.i("LIZARD", "Hiya!!! _fadeOutIncPerSample ${_fadeOutIncPerSample}")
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
        transitionType: TransitionType?,
    ) {
        if (fadeScalarBase != null)      // with fade
        {
            val fadeInc =
                if (transitionType == TransitionType.START) _fadeInIncPerSample else _fadeOutIncPerSample
            for (i in 0 until _nFramesToRequestEachIteration) {
                var fadeScalarForSample = fadeScalarBase + i.toDouble() * fadeInc

                // If this is a fade-out, then adjust the scalar to go [1-0] instead of [0-1]
                if (transitionType == TransitionType.END) {
                    fadeScalarForSample = 1.0 - fadeScalarForSample
                }
                for (c in 0 until _nChannels) {
                    val sample = (inputBuffer[i * _nChannels + c].toFloat() / 32767.0f)
                    floatFrames[c][i] = sample * fadeScalarForSample.toFloat()
                }
            }
        } else    // no fade
        {
            for (i in 0 until _nFramesToRequestEachIteration) {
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
            val posAfterStart = Math.max(sampleTime - _startPos, 0.0)
            var transType: TransitionType? = null

            // Are we in a fade?
            if (_playSpec.fadePreroll && posAfterStart >= 0.0 && posAfterStart < _fadeInPosSec) {
                val posAfterFadeStartInFrames = posAfterStart * _decoder.sampleRate.toDouble()
                fadeScalarBase = Math.max(0.0, posAfterFadeStartInFrames * _fadeInIncPerSample)
                transType = TransitionType.START
            } else if (_playSpec.fadePostroll && sampleTime >= _playSpec.endOffset && sampleTime < _fadeOutEndPosSec) {
                val posAfterFadeStartInFrames =
                    (sampleTime - _playSpec.endOffset) * _decoder.sampleRate.toDouble()
                fadeScalarBase = Math.max(0.0, posAfterFadeStartInFrames * _fadeOutIncPerSample)
                transType = TransitionType.END
            }

            _decoder.readSamples(_framesShortArray)

            convertToFloatFrames(_floatFrames, _framesShortArray, fadeScalarBase, transType)

            _nSamplesExtracted += _nFramesToRequestEachIteration

            // Debug mode to skip the stretching altogether
            if (_bypassStretcher) {
                _stretchedFrames = _floatFrames
                _nStretchedFrames = _nFramesToRequestEachIteration
                _stretchedFramesReadIndex = 0
                return Pair(_decoder.finished, sampleTime)
            }

            var nSamplesToFeedToStretcher = _nFramesToRequestEachIteration

            // Try to implement the end logic
            if (curSampleIndex + nSamplesToFeedToStretcher >= _finalFrameIndex) {
                nSamplesToFeedToStretcher = Math.max(0, (_finalFrameIndex - curSampleIndex).toInt())
                finalBlock = true
                Log.d("LIZARD", " end logic triggered!!!!")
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

    fun getFrames(flatFloatBuffer: FloatArray, nRequiredFramesInput: Int): Pair<Boolean, Double> {
        var nHandledFramesSoFar = 0
        var finished = false

        // Make sure nRequiredFrames is at LEAST nFramesLeftToIgnore. This ensures we'll burn through
        // all the frames we need to ignore in this function call.
        var nRequiredFrames = Math.max(nRequiredFramesInput, _nFramesLeftToIgnore)

        _nSamplesRequested += nRequiredFrames

        // Handle frames until we run out of data, or we saturate the buffer
        while (!finished && nHandledFramesSoFar < nRequiredFrames) {

            // num required frames left to write in the buffer
            val nRequiredFramesLeft = nRequiredFrames - nHandledFramesSoFar

            // num source frames left from the stretcher
            val nStretchedFramesLeft = _nStretchedFrames - _stretchedFramesReadIndex

            // Only ask for more frames if we've already handled all we had
            if (!finished && nStretchedFramesLeft <= 0) {
                val (a, b) = getMoreFrames()
                finished = a
                _curDecoderTime = b
            }

            // This is all the frames we'll be "handling" (writing or ignoring) this iteration
            val nFramesToHandleThisIteration = Math.min(nRequiredFramesLeft, nStretchedFramesLeft)

            // This is the number of frames we're ignoring this iteration.
            val nFramesToIgnoreThisIteration =
                Math.min(nFramesToHandleThisIteration, _nFramesLeftToIgnore)

            // Whatever frames we're *not* ignoring, we're writing.
            val nFramesToWriteThisIteration =
                nFramesToHandleThisIteration - nFramesToIgnoreThisIteration

            // If we're writing any frames, then write them into the buffer
            if (nFramesToWriteThisIteration > 0) {
                var writeIndex = nHandledFramesSoFar * _nChannels
                for (i in 0 until nFramesToWriteThisIteration) {
                    val readFrameIndex = _stretchedFramesReadIndex + i

                    for (c in 0 until _nChannels) {
                        val sample = _stretchedFrames[c][readFrameIndex]
                        // this is also where we apply gain/fade...
                        flatFloatBuffer[writeIndex++] += sample
                    }
                }
            }

            _stretchedFramesReadIndex += nFramesToHandleThisIteration
            _nFramesLeftToIgnore -= nFramesToIgnoreThisIteration
            nHandledFramesSoFar += nFramesToHandleThisIteration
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
        _nFramesLeftToIgnore = _rubber.startDelay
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
