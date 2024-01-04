package com.theslarty.cadence.media

import android.util.Log

class Clicker(bpm: Float?, prerollLen: Float) {

    private var _sampleRate = 44100

    private var _ifreq = 800
    private lateinit var _generatedTickMonoSamples: FloatArray

    private val _nTickFrames = 3603
    private var _nSilenceFrames = 0
    private var _bpm = 150.0f

    private var _remainingPrerollFrames = 0

    private var _totalFramesWritten = 0

    private enum class What {
        TICK, SILENCE
    }

    private var _writingWhat = What.TICK
    private var _nSourceFramesLeftToWrite = 0
    private var _tickReadSampleIndex = 0

    init {

        if (bpm != null) {
            _bpm = bpm
        }

        computeNumSilenceFramesForBPM()

        // Can do this up front, because it never changes
        genTick()

        // on first run, we'll write the tick
        _writingWhat = What.TICK
        _nSourceFramesLeftToWrite = _generatedTickMonoSamples.size
        _tickReadSampleIndex = 0

        _remainingPrerollFrames = (_sampleRate.toDouble() * prerollLen.toDouble()).toInt()

        Log.d("LIZARD", "Remaining preroll frames: $_remainingPrerollFrames")
    }

    fun channelCount(): Int {
        return 2
    }

    fun sampleRate(): Int {
        return 44100
    }

    fun release() {
    }

    private fun computeNumSilenceFramesForBPM() {
        val nFramesInMinute = _sampleRate * 60
        val nFramesInBeat = (nFramesInMinute.toFloat() / _bpm).toInt()
        _nSilenceFrames = nFramesInBeat - _nTickFrames
    }

    fun genTick() {

        // We're generating a single sample for ALL channels, so here, samples == frames
        _generatedTickMonoSamples = FloatArray(_nTickFrames)

        // gen sine wave
        for (i in 0 until _generatedTickMonoSamples.size) {
            val sample = (Math.sin(2 * Math.PI * i / (_sampleRate / _ifreq)) * 0.8f).toFloat()
            _generatedTickMonoSamples[i] = sample
        }
    }

    fun setBPM(newBPM: Float) {
        _bpm = newBPM
        computeNumSilenceFramesForBPM()
    }

    fun getFrames(flatFloatBuffer: FloatArray, nRequiredFrames: Int): Boolean {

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

            if (_remainingPrerollFrames <= 0)
            {
                Log.d("LIZARD", "done with preroll frames $_remainingPrerollFrames -- starting tick at $_totalFramesWritten")
            }
        }

        while (nDestFramesStillNeeded > 0) {

            // We're writing ticks!!!
            if (_writingWhat == What.TICK) {

                // Figure out how many frames need to be written in THIS iteration of the loop
                val nFramesToWriteThisIteration =
                    Math.min(nDestFramesStillNeeded, _nSourceFramesLeftToWrite)
                val switchModesAfterWrite = (_nSourceFramesLeftToWrite <= nDestFramesStillNeeded)

//                Log.d("LIZARD", "     [Tick] _nSourceFramesLeftToWrite=$_nSourceFramesLeftToWrite, nDestFramesStillNeeded=$nDestFramesStillNeeded, nFramesToWriteThisIteration=$nFramesToWriteThisIteration")
                for (i in 0 until nFramesToWriteThisIteration) {

                    // Using the same tick sample for ALL channels
                    val tickSample = _generatedTickMonoSamples[_tickReadSampleIndex]

                    for (c in 0 until nChannels) {
                        flatFloatBuffer[writeSampleIndex++] += tickSample
                    }
                    _tickReadSampleIndex++  // move to the next tick sample
                }

                nDestFramesStillNeeded -= nFramesToWriteThisIteration
                _nSourceFramesLeftToWrite -= nFramesToWriteThisIteration
                _totalFramesWritten += nFramesToWriteThisIteration

                // If we exhausted the tick frames on this pass, then switch modes
                if (switchModesAfterWrite) {
                    _writingWhat = What.SILENCE
                    _nSourceFramesLeftToWrite = _nSilenceFrames
                }

                continue
            }

            // We're "writing" silence!!!
            if (_writingWhat == What.SILENCE) {

                // Figure out how many frames need to be written in THIS iteration of the loop
                val nFramesToWriteThisIteration =
                    Math.min(nDestFramesStillNeeded, _nSourceFramesLeftToWrite)
                val switchModesAfterWrite = (_nSourceFramesLeftToWrite <= nDestFramesStillNeeded)

                // Not actually writing anything here... because it's silence. Advance the writeIndex as if we did write stuff though.
                val nSamplesToWrite = nFramesToWriteThisIteration * nChannels
                writeSampleIndex += nSamplesToWrite

                nDestFramesStillNeeded -= nFramesToWriteThisIteration
                _nSourceFramesLeftToWrite -= nFramesToWriteThisIteration
                _totalFramesWritten += nFramesToWriteThisIteration

                // If we exhausted the silence frames on this pass, then switch modes
                if (switchModesAfterWrite) {
                    _writingWhat = What.TICK
                    _nSourceFramesLeftToWrite = _generatedTickMonoSamples.size
                    _tickReadSampleIndex = 0
                }

                continue
            }
        }

        return false    // never finished
    }
}
