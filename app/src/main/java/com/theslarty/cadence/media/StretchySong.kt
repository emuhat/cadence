package com.theslarty.cadence.media

import android.util.Log
import com.breakfastquay.rubberband.RubberBandStretcher
import com.theslarty.cadence.core.VolumeUtils
import com.theslarty.cadence.mp3.MP3Decoder
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.song.SongSpec
import com.theslarty.cadence.types.song.TransitionType

class StretchySong(playSpec: SongSpec, targetBPM: Float?) {

    companion object {
        val unknownLoudness = -10.0f
    }

    class StretchedFramesInfo(
        val songFinished: Boolean,
        val nFramesWritten: Int,
        val curDecoderFrame: Long,
        val nFramesUntilTransition: Long? = null,   // TODO probably kill this
    ) {}

    private val _nFramesToRequestEachIteration = 4410
    private val _secsToRequestEachIteration =
        _nFramesToRequestEachIteration.toDouble() / Settings.supportedSampleRate.toDouble()
    private val _framesShortArray: ShortArray
    private val _floatFrames: Array<FloatArray>
    private var _nChannels: Int

    private var _playSpec = playSpec

    private var _decoder: MP3Decoder

    private var _speedScalar = 1.0f

    private lateinit var _stretchedFrames: Array<FloatArray>
    private var _nStretchedFrames = 0
    private var _stretchedFramesReadIndex = 0

    private val _fadeInPosSec: Double
    private val _fadeInIncPerFrame: Double
    private val _fadeOutEndPosSec: Double
    private val _fadeOutIncPerFrame: Double

    private val _bypassStretcher = false

    private var _nSamplesRequested = 0
    private var _curDecoderFrame = 0L

    private var _transitionFrameIndex = 0L
    private var _finalFrameIndex = 0L

    private var _rubber: RubberBandStretcher

    private var _stretchFactor = 1.0
    private var _needsFrontPadding = true
    private var _nFramesLeftToIgnore = 0
    private var _startPos: Float
    private var _isFinished = false

    private var _loudnessGainScalar = 0.1f

    val finished: Boolean
        get() = _isFinished

    val playSpec = _playSpec

    init {
        _decoder = MP3Decoder(playSpec.source)
        _nChannels = _decoder.numChannels

        val nSamplesToRequest = _nFramesToRequestEachIteration * _nChannels
        _framesShortArray = ShortArray(nSamplesToRequest)

        _floatFrames = Array<FloatArray>(_nChannels) {
            FloatArray(_nFramesToRequestEachIteration)
        }

        if (targetBPM != null && playSpec.songBPM.bpm != null) {
            _stretchFactor = playSpec.songBPM.bpm!!.toDouble() / targetBPM.toDouble()
        }

        _rubber = RubberBandStretcher(
            _decoder.sampleRate,
            _nChannels,
            RubberBandStretcher.OptionProcessRealTime or RubberBandStretcher.OptionTransientsCrisp or RubberBandStretcher.OptionThreadingNever,
            _stretchFactor,
            1.0
        )

//        _outputIndexAnchor = _stretcher!!.preferredStartPad() * _nChannels

        val endTimePosSec = playSpec.endOffset + playSpec.postrollLength / _stretchFactor
        _finalFrameIndex = (endTimePosSec * _decoder.sampleRate.toDouble()).toLong()

        val transitionTimePosSec = playSpec.endOffset
        _transitionFrameIndex = (transitionTimePosSec * _decoder.sampleRate.toDouble()).toLong()

        Log.d(
            "LIZARD",
            "endoffset ${playSpec.endOffset} postroll ${playSpec.postrollLength} emdTime $endTimePosSec last frame index $_finalFrameIndex"
        )

        // seek to the right spot in the file to start
        val startPos = if (playSpec.playStartOffset != null) {
            playSpec.playStartOffset
        } else {
            (playSpec.startOffset - playSpec.prerollLength / _stretchFactor).toFloat()
        }

        _nFramesLeftToIgnore = _rubber.startDelay

        Log.d("LIZARD", "startPos $startPos")
        if (startPos > 0.0f) {
            seekTo(startPos)
        }

        _startPos = (_playSpec.startOffset - _playSpec.prerollLength / _stretchFactor).toFloat()
        _fadeInPosSec = playSpec.prerollLength.toDouble() / _stretchFactor
        val nFadeInFrames = _decoder.sampleRate.toDouble() * _fadeInPosSec
        _fadeInIncPerFrame = 1.0 / nFadeInFrames

        Log.i("LIZARD", "prerollLength ${_playSpec.prerollLength}")
        Log.i("LIZARD", "_startPos $_startPos")
        Log.i("LIZARD", "_fadeInPosSec $_fadeInPosSec")
        Log.i("LIZARD", "nFadeInFrames $nFadeInFrames")
        Log.i("LIZARD", "_fadeOutIncPerFrame $_fadeInIncPerFrame")

        _fadeOutEndPosSec = _playSpec.postrollLength.toDouble() / _stretchFactor
        val nFadeOutFrames = _decoder.sampleRate.toDouble() * _fadeOutEndPosSec
        _fadeOutIncPerFrame = 1.0 / nFadeOutFrames

        Log.i("LIZARD", "_fadeOutEndPosSec $_fadeOutEndPosSec")
        Log.i("LIZARD", "_fadeOutEndPosSec ${_playSpec.postrollLength}")
        Log.i("LIZARD", "nFadeOutFrames $nFadeOutFrames")
        Log.i("LIZARD", "_fadeOutIncPerFrame $_fadeOutIncPerFrame")

        Log.i("LIZARD", "_secsToRequestEachIteration $_secsToRequestEachIteration")

        val trackLoudness =
            if (_playSpec.trackLoudness == null) unknownLoudness else _playSpec.trackLoudness!!
        val trackGain = Settings.targetLoudness - trackLoudness

        // from https://www.silisoftware.com/tools/db.php
        _loudnessGainScalar = Math.pow(10.0, (trackGain / 20.0f).toDouble()).toFloat()
    }

    fun sampleRate(): Int {
        return _decoder.sampleRate
    }

    fun seekTo(seekToPos: Float) {
        reset()
        _decoder.seekTo(seekToPos)
    }

    fun handleSpeedChange(speedScalar: Float) {
        setSpeed(speedScalar)
        _speedScalar = speedScalar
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
                if (transitionType == TransitionType.START) _fadeInIncPerFrame else _fadeOutIncPerFrame

            for (i in 0 until _nFramesToRequestEachIteration) {
                var fadeScalarForFrame = VolumeUtils.toLogarithmicScale(
                    (fadeScalarBase + i.toDouble() * fadeInc).toFloat().coerceIn(0.0f, 1.0f)
                )

                // If this is a fade-out, then adjust the scalar to go [1-0] instead of [0-1]
                if (transitionType == TransitionType.END) {
                    fadeScalarForFrame = 1.0f - fadeScalarForFrame
                }

//                Log.d("LIZARD", "FadeScalar $fadeScalarForFrame")
                for (c in 0 until _nChannels) {
                    val sample = (inputBuffer[i * _nChannels + c].toFloat() / 32767.0f)
                    floatFrames[c][i] = sample * fadeScalarForFrame * _loudnessGainScalar
                }
            }
        } else    // no fade
        {
            for (i in 0 until _nFramesToRequestEachIteration) {
                for (c in 0 until _nChannels) {
                    val sample = (inputBuffer[i * _nChannels + c].toFloat() / 32767.0f)
                    floatFrames[c][i] = sample * _loudnessGainScalar
                }
            }
        }
    }

    private fun getMoreFrames(): StretchedFramesInfo {

        Log.d("LIZARD", "getMoreFrames()!!")

        if (_isFinished) {
            // TODO nFramesUntilTransition is wrong here!
            return StretchedFramesInfo(_isFinished, 0, _decoder.curFramePosition, 0)
        }

        var curDecoderFrame = 0L
        var needMoreSamplesForStretcher = true
        var finalBlock = false
        var nFramesUntilTransition: Long? = null
        while (needMoreSamplesForStretcher && !finalBlock && !_decoder.finished) {



            var fadeScalarBase: Double? = null
            curDecoderFrame = _decoder.curFramePosition



            val sampleTime = curDecoderFrame.toDouble() / _decoder.sampleRate.toDouble()
            val posAfterStart = sampleTime.coerceIn(0.0, _playSpec.duration.toDouble())
            var transType: TransitionType? = null

            Log.d("LIZARD", "  getting samples, curDecoderFrame = $curDecoderFrame, posAfterStart = $posAfterStart")

            // Are we in a preroll fade?
            if (_playSpec.fadePreroll && posAfterStart >= 0.0 && posAfterStart < _fadeInPosSec) {


                val posAfterFadeStartInFrames = posAfterStart * _decoder.sampleRate.toDouble()
                fadeScalarBase = Math.max(0.0, posAfterFadeStartInFrames * _fadeInIncPerFrame)

                Log.d("LIZARD", "    in Preroll fade!! $posAfterFadeStartInFrames = posAfterFadeStartInFrames")


                transType = TransitionType.START
            }

            // What about a postroll fade? This is a little more complex than a preroll fade, because
            // we need to know not only if we're in a *current* fadeout, but if we'll be in a fadeout
            // at *any* point in the next _nFramesToRequestEachIteration.
            else if (_playSpec.fadePostroll && (sampleTime + _secsToRequestEachIteration) >= _playSpec.endOffset) {

                // We're after the end
                val posAfterEndOffset = sampleTime - _playSpec.endOffset
                if (posAfterEndOffset <= _fadeOutEndPosSec) {
                    val posAfterFadeStartInFrames =
                        posAfterEndOffset * _decoder.sampleRate.toDouble()
                    fadeScalarBase = Math.max(0.0, posAfterFadeStartInFrames * _fadeOutIncPerFrame)
                    transType = TransitionType.END
                }
            }

            _decoder.readSamples(_framesShortArray)

            convertToFloatFrames(_floatFrames, _framesShortArray, fadeScalarBase, transType)

            // Debug mode to skip the stretching altogether
            if (_bypassStretcher) {
                _stretchedFrames = _floatFrames
                _nStretchedFrames = _nFramesToRequestEachIteration
                _stretchedFramesReadIndex = 0

                // TODO not sure the count is correct here
                return StretchedFramesInfo(_decoder.finished, _nStretchedFrames, curDecoderFrame)
            }

            var nSamplesToFeedToStretcher = _nFramesToRequestEachIteration

            // Are we about to transition the song?
            if (curDecoderFrame < _transitionFrameIndex && curDecoderFrame + nSamplesToFeedToStretcher >= _transitionFrameIndex) {
//                nSamplesToFeedToStretcher = Math.max(0, (_transitionFrameIndex - curSampleIndex).toInt())

                // This is the number of frames until the transition
                nFramesUntilTransition =
                    (_transitionFrameIndex - curDecoderFrame) + _rubber.startDelay

                Log.d("LIZARD", " transition logic triggered!!!! $nFramesUntilTransition")
            }

            // Are we about to end the song??
            if (curDecoderFrame + nSamplesToFeedToStretcher >= _finalFrameIndex) {
                nSamplesToFeedToStretcher =
                    Math.max(0, (_finalFrameIndex - curDecoderFrame).toInt())
                finalBlock = true
                Log.i("LIZARD", " end logic triggered!!!!")
            }

            // NOT bypassing the stretcher!!
            needMoreSamplesForStretcher =
                addSourceSamples(_floatFrames, nSamplesToFeedToStretcher, finalBlock)
        }

        val (numOutputFrames, stretchedFrames) = getStretchedFrames()
        _stretchedFrames = stretchedFrames
        _nStretchedFrames = numOutputFrames
        _stretchedFramesReadIndex = 0

        _isFinished = finalBlock || _decoder.finished
        return StretchedFramesInfo(
            _isFinished, numOutputFrames, curDecoderFrame, nFramesUntilTransition
        )
    }

    fun getFrames(
        flatFloatBuffer: FloatArray,
        nStartFrame: Int,
        nRequiredFramesInput: Int,
    ): StretchedFramesInfo {
        var nHandledFramesSoFar = 0
        var finished = false
        var nFramesUntilTransition: Long? = null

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
                val info = getMoreFrames()
                finished = info.songFinished
                _curDecoderFrame = info.curDecoderFrame
                if (nFramesUntilTransition == null) {
                    nFramesUntilTransition = info.nFramesUntilTransition
                }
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
                var writeIndex = (nStartFrame + nHandledFramesSoFar) * _nChannels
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

        return StretchedFramesInfo(
            finished, nHandledFramesSoFar, _curDecoderFrame, nFramesUntilTransition
        )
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

        // TODO lots of recreating and copying here
        val outputFloatBuffer = Array<FloatArray>(_nChannels) {
            FloatArray(framesToWrite)
        }
        _rubber.retrieve(outputFloatBuffer)

        return Pair(framesToWrite, outputFloatBuffer)
    }
}
