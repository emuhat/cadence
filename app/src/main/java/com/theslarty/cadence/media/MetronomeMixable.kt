package com.theslarty.cadence.media

import android.util.Log

class MetronomeMixable : Mixable {

    private var _sampleRate = 44100

    private var _ifreq = 800
    private lateinit var _generatedTickMonoSamples: FloatArray

    private val _nTickFrames = 3603
    private var _nSilenceFrames = 0
    private var _bpm = 150.0f

    private enum class What {
        TICK, SILENCE
    }

    private var _writingWhat = What.TICK
    private var _nSourceFramesLeftToWrite = 0
    private var _tickReadSampleIndex = 0

    init {
        computeNumSilenceFramesForBPM()

        // Can do this up front, because it never changes
        genTick()

        // on first run, we'll write the tick
        _writingWhat = What.TICK
        _nSourceFramesLeftToWrite = _generatedTickMonoSamples.size
        _tickReadSampleIndex = 0

        Log.d("LIZARD", "Starting with TICK, with $_nSourceFramesLeftToWrite frames")
    }

    override fun channelCount(): Int {
        return 2
    }

    override fun sampleRate(): Int {
        return 44100
    }

    override fun release() {
    }

    override fun handleSpeedChange(speedScalar: Float) {
        computeNumSilenceFramesForBPM()
    }

    private fun computeNumSilenceFramesForBPM() {

        val nFramesInMinute = _sampleRate * 60

        val nFramesInBeat = (nFramesInMinute.toFloat() / _bpm).toInt()

        _nSilenceFrames = nFramesInBeat - _nTickFrames
    }

    // noop
    override fun seekTo(pos: Float) {}

    fun genTick() {

        // We're generating a single sample for ALL channels, so here, samples == frames
        _generatedTickMonoSamples = FloatArray(_nTickFrames)

        // gen sine wave
        for (i in 0 until _generatedTickMonoSamples.size) {
            val sample = (Math.sin(2 * Math.PI * i / (_sampleRate / _ifreq)) * 0.8f).toFloat()
            _generatedTickMonoSamples[i] = sample
        }
    }

    override fun getFrames(flatFloatBuffer: FloatArray, nRequiredFrames: Int): Boolean {

        val nChannels = channelCount()
        var nDestFramesStillNeeded = nRequiredFrames
        var writeSampleIndex = 0

        // 1:  2048+1952
        // 2:  480+1952

        Log.d("LIZARD", "   --> GETFRAMES $nRequiredFrames")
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

                // If we exhausted the tick frames on this pass, then switch modes
                if (switchModesAfterWrite) {
                    _writingWhat = What.SILENCE
                    _nSourceFramesLeftToWrite = _nSilenceFrames

//                    Log.d("LIZARD", "Switching to SILENCE, with $_nSourceFramesLeftToWrite source frames left to write")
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

//                Log.d("LIZARD", "     [Slnc] _nSourceFramesLeftToWrite=$_nSourceFramesLeftToWrite, nDestFramesStillNeeded=$nDestFramesStillNeeded, nFramesToWriteThisIteration=$nFramesToWriteThisIteration")

                nDestFramesStillNeeded -= nFramesToWriteThisIteration
                _nSourceFramesLeftToWrite -= nFramesToWriteThisIteration

                // If we exhausted the silence frames on this pass, then switch modes
                if (switchModesAfterWrite) {
                    _writingWhat = What.TICK
                    _nSourceFramesLeftToWrite = _generatedTickMonoSamples.size
                    _tickReadSampleIndex = 0

//                    Log.d("LIZARD", "Switching to TICK, with $_nSourceFramesLeftToWrite source frames left to write")
                }

                continue
            }
        }

        return false    // never finished
    }
}
