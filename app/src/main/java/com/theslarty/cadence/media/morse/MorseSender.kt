package com.theslarty.cadence.media.morse

import com.theslarty.cadence.types.Settings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates Morse audio and mixes it over whatever is already in the buffer.
 *
 * [enabled] and [wpm] may be set from any thread. [mixInto] and [nextPassage] run on the audio
 * thread.
 */
class MorseSender(private val nextPassage: () -> String) {

    @Volatile
    var enabled = false

    // Takes effect from the next dit or dah
    @Volatile
    var wpm = DEFAULT_WPM

    private var _text = ""
    private var _charIndex = 0
    private var _elementIndex = 0

    // The element being sent: a tone, followed by the gap after it
    private var _toneFrames = 0
    private var _elementFrames = 0
    private var _framePos = 0

    private var _sending = false
    private var _musicGain = 1.0f

    fun mixInto(buffer: FloatArray, nFrames: Int) {
        val nChannels = Settings.supportedChannelCount
        var sampleIndex = 0

        for (frame in 0 until nFrames) {
            updateState()

            // Ease the music down while sending, and back up afterwards
            _musicGain = if (_sending) {
                maxOf(DUCKED_MUSIC_GAIN, _musicGain - DUCK_STEP)
            } else {
                minOf(1.0f, _musicGain + DUCK_STEP)
            }

            var tone = 0.0f
            if (_sending) {
                if (_framePos < _toneFrames) {
                    tone = toneSample(_framePos)
                }
                _framePos++
            }

            for (c in 0 until nChannels) {
                buffer[sampleIndex] = buffer[sampleIndex] * _musicGain + tone
                sampleIndex++
            }
        }
    }

    private fun updateState() {
        if (_sending) {
            // When switched off, let a tone that's already sounding finish so it doesn't click
            if (!enabled && _framePos >= _toneFrames) {
                _sending = false
            } else if (_framePos >= _elementFrames) {
                startNextElement()
            }
        } else if (enabled) {
            _sending = true
            startNextPassage()
            // Lead in with silence, so the first letter doesn't land on top of the button press
            startElement(0.0, LEAD_IN_SECS)
        }
    }

    private fun startNextPassage() {
        _text = nextPassage()
        _charIndex = 0
        _elementIndex = 0
    }

    private fun startNextElement() {
        // Only at the end of a passage, once its trailing gap has played out
        if (_charIndex >= _text.length) {
            startNextPassage()
        }

        val timing = MorseTiming(wpm)
        val code = MorseCode.codeFor(_text.getOrElse(_charIndex) { ' ' })
        if (code == null) {
            // Spaces are covered by the gap after the previous letter
            _charIndex++
            startElement(0.0, 0.0)
            return
        }

        val toneSecs = if (code[_elementIndex] == '-') timing.dah else timing.dit
        _elementIndex++

        val gapSecs = if (_elementIndex < code.length) {
            timing.elementGap
        } else {
            _elementIndex = 0
            _charIndex++
            when {
                _charIndex >= _text.length -> PASSAGE_GAP_SECS
                _text[_charIndex] == ' ' -> timing.wordGap
                else -> timing.characterGap
            }
        }
        startElement(toneSecs, gapSecs)
    }

    private fun startElement(toneSecs: Double, gapSecs: Double) {
        _framePos = 0
        _toneFrames = (toneSecs * Settings.supportedSampleRate).toInt()
        _elementFrames = _toneFrames + (gapSecs * Settings.supportedSampleRate).toInt()
    }

    private fun toneSample(framePos: Int): Float {
        // Raised-cosine edges, to avoid key clicks
        val framesFromEdge = minOf(framePos, _toneFrames - 1 - framePos)
        val envelope = if (framesFromEdge < RAMP_FRAMES) {
            0.5 - 0.5 * cos(PI * framesFromEdge / RAMP_FRAMES)
        } else {
            1.0
        }
        val phase = 2.0 * PI * TONE_HZ * framePos / Settings.supportedSampleRate
        return (sin(phase) * envelope * TONE_LEVEL).toFloat()
    }

    companion object {
        const val DEFAULT_WPM = 18
        const val MIN_WPM = 5
        const val MAX_WPM = 40

        const val LEAD_IN_SECS = 0.75
        const val PASSAGE_GAP_SECS = 3.0

        private const val TONE_HZ = 650.0
        private const val TONE_LEVEL = 0.3
        private const val DUCKED_MUSIC_GAIN = 0.4f
        private val RAMP_FRAMES = Settings.supportedSampleRate * 5 / 1000
        private val DUCK_STEP = 1.0f / (Settings.supportedSampleRate * 0.4f)
    }
}
