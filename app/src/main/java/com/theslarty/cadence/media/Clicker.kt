package com.theslarty.cadence.media

import android.util.Log
import com.theslarty.cadence.types.song.ClickerSpec
import com.theslarty.cadence.types.Settings

class Clicker(clickerSpec: ClickerSpec) {

    private var _sampleRate = Settings.supportedSampleRate
    private var _sinScalar = 0.35f

    private var _ifreq = 800
    private lateinit var _generatedClickMonoSamples: FloatArray

    private val _nClickFrames = 3603
    private var _nSilenceFrames = 0
    private var _bpm = clickerSpec.bpm

    private var _remainingPrerollFrames = 0

    private var _totalFramesWritten = 0

    private enum class What {
        CLICK, SILENCE
    }

    private var _clicking = true
    private var _writingWhat = What.CLICK
    private var _nSourceFramesLeftToWrite = 0
    private var _clickReadSampleIndex = 0

    private var _stopAfterFrames: Int? = null

    init {

        if (clickerSpec.playForSec != null) {
            _stopAfterFrames =
                (sampleRate().toDouble() * clickerSpec.playForSec!!.toDouble()).toInt()
        }

        Log.d("LIZARD", "StopAfterFrames: ${clickerSpec.playForSec} -> $_stopAfterFrames")

        _remainingPrerollFrames =
            (_sampleRate.toDouble() * clickerSpec.prerollLength.toDouble()).toInt()

        computeNumSilenceFramesForBPM()

        // Can do this up front, because it never changes
        genClick()

        // on first run, we'll write the click
        _writingWhat = What.CLICK
        _nSourceFramesLeftToWrite = _generatedClickMonoSamples.size
        _clickReadSampleIndex = 0

        Log.d("LIZARD", "Remaining preroll frames: $_remainingPrerollFrames")
    }

    fun channelCount(): Int {
        return Settings.supportedChannelCount
    }

    fun sampleRate(): Int {
        return Settings.supportedSampleRate
    }

    fun release() {
    }

    private fun computeNumSilenceFramesForBPM() {
        val nFramesInMinute = _sampleRate * 60
        val nFramesInBeat = (nFramesInMinute.toFloat() / _bpm).toInt()
        _nSilenceFrames = nFramesInBeat - _nClickFrames
    }

    fun genClick() {

        // We're generating a single sample for ALL channels, so here, samples == frames
        _generatedClickMonoSamples = FloatArray(_nClickFrames)

        // gen sine wave
        for (i in 0 until _generatedClickMonoSamples.size) {
            val sample = (Math.sin(2 * Math.PI * i / (_sampleRate / _ifreq)) * _sinScalar).toFloat()
            _generatedClickMonoSamples[i] = sample
        }
    }

    fun setBPM(newBPM: Float) {
        _bpm = newBPM
        computeNumSilenceFramesForBPM()
    }

    fun getFrames(flatFloatBuffer: FloatArray, nRequiredFrames: Int): Boolean {

        if (!_clicking) {   // If this is set, we're no longer making clicks
            return true
        }

        val nChannels = channelCount()
        var nDestFramesStillNeeded = nRequiredFrames
        var writeSampleIndex = 0

        // If there are preroll frames that need to be written, we burn those down here
        if (_remainingPrerollFrames > 0) {
            val prerollFramesToWrite = Math.min(_remainingPrerollFrames, nDestFramesStillNeeded)

            // Not actually writing anything here... because it's silence. Advance the writeIndex as if we did write stuff though.
            val nSamplesToWrite = prerollFramesToWrite * nChannels
            writeSampleIndex += nSamplesToWrite

            nDestFramesStillNeeded -= prerollFramesToWrite
            _remainingPrerollFrames -= prerollFramesToWrite
            _totalFramesWritten += prerollFramesToWrite

            if (_remainingPrerollFrames <= 0) {
                Log.d(
                    "LIZARD",
                    "done with preroll frames $_remainingPrerollFrames -- starting click at $_totalFramesWritten"
                )
            }
        }

        while (nDestFramesStillNeeded > 0) {

            // Figure out how many frames need to be written in THIS iteration of the loop
            val nFramesToWriteThisIteration =
                Math.min(nDestFramesStillNeeded, _nSourceFramesLeftToWrite)
            val switchModesAfterWrite = (_nSourceFramesLeftToWrite <= nDestFramesStillNeeded)

            // We're writing clicks!!!
            if (_writingWhat == What.CLICK) {

//                Log.d("LIZARD", "     [Click] _nSourceFramesLeftToWrite=$_nSourceFramesLeftToWrite, nDestFramesStillNeeded=$nDestFramesStillNeeded, nFramesToWriteThisIteration=$nFramesToWriteThisIteration")
                for (i in 0 until nFramesToWriteThisIteration) {

                    // Using the same click sample for ALL channels
                    val clickSample = _generatedClickMonoSamples[_clickReadSampleIndex]

                    for (c in 0 until nChannels) {
                        flatFloatBuffer[writeSampleIndex++] += clickSample
                    }
                    _clickReadSampleIndex++  // move to the next click sample
                }

                nDestFramesStillNeeded -= nFramesToWriteThisIteration
                _nSourceFramesLeftToWrite -= nFramesToWriteThisIteration
                _totalFramesWritten += nFramesToWriteThisIteration

                // If we exhausted the click frames on this pass, then switch modes
                if (switchModesAfterWrite) {
                    _writingWhat = What.SILENCE
                    _nSourceFramesLeftToWrite = _nSilenceFrames


                    var thetime = _totalFramesWritten.toDouble() / _sampleRate.toDouble()

                    if (_stopAfterFrames != null) {
//                        Log.d("LIZARD", "   post CLICK: $_totalFramesWritten ($thetime) of $_stopAfterFrames")
                    }
                }

                continue
            }

            // We're "writing" silence!!!
            if (_writingWhat == What.SILENCE) {

                // Not actually writing anything here... because it's silence. Advance the writeIndex as if we did write stuff though.
                val nSamplesToWrite = nFramesToWriteThisIteration * nChannels
                writeSampleIndex += nSamplesToWrite

                nDestFramesStillNeeded -= nFramesToWriteThisIteration
                _nSourceFramesLeftToWrite -= nFramesToWriteThisIteration
                _totalFramesWritten += nFramesToWriteThisIteration

                // If we exhausted the silence frames on this pass, then switch modes
                if (switchModesAfterWrite) {
                    _writingWhat = What.CLICK
                    _nSourceFramesLeftToWrite = _generatedClickMonoSamples.size
                    _clickReadSampleIndex = 0

                    var thetime = _totalFramesWritten.toDouble() / _sampleRate.toDouble()
//                    Log.d("LIZARD", "   post SLNCE: $_totalFramesWritten ($thetime) of $_stopAfterFrames")

                    if (_stopAfterFrames != null && _totalFramesWritten >= _stopAfterFrames!!) {
                        Log.d("LIZARD", "      ding!!!")
                        _clicking = false
                        return true
                    }
                }

                continue
            }
        }

        return false    // never finished
    }
}
