package com.theslarty.cadence.media.morse

import com.theslarty.cadence.types.Settings

/**
 * Plays practice items, mixing the Morse over whatever is already in the buffer.
 *
 * The settings and [request] may be used from any thread. [mixInto], [nextItem] and [onPhase] run
 * on whichever audio thread is playing.
 */
class MorseSender(
    private val nextItem: () -> PracticeItem,
    private val speaker: Speaker,
    // Called with each new phase, and the answer once it's being given away
    private val onPhase: (Phase, String?) -> Unit = { _, _ -> },
) {
    enum class Request { REPEAT, SKIP }

    @Volatile
    var enabled = false

    // Speed changes take effect from the next dit or dah
    @Volatile
    var overallWpm = DEFAULT_OVERALL_WPM

    @Volatile
    var characterWpm = DEFAULT_CHARACTER_WPM

    @Volatile
    private var _request: Request? = null

    private lateinit var _item: PracticeItem
    private var _stepIndex = 0
    private var _charIndex = 0
    private var _elementIndex = 0

    // The element being sent: a tone, followed by the gap after it
    private var _toneFrames = 0
    private var _elementFrames = 0
    private var _framePos = 0

    private var _sending = false
    private var _speaking = false
    private var _blipping = false
    private var _answered = false
    private var _musicGain = 1.0f

    fun request(request: Request) {
        _request = request
    }

    /** Forgets anything half-sent. Call before playing through a new audio output. */
    @Synchronized
    fun reset() {
        _sending = false
        _speaking = false
        _musicGain = 1.0f
    }

    @Synchronized
    fun mixInto(buffer: FloatArray, nFrames: Int) {
        val nChannels = Settings.supportedChannelCount
        var sampleIndex = 0

        for (frame in 0 until nFrames) {
            updateState()

            // Ease the music down while practising, and back up afterwards
            _musicGain = if (_sending) {
                maxOf(DUCKED_MUSIC_GAIN, _musicGain - DUCK_STEP)
            } else {
                minOf(1.0f, _musicGain + DUCK_STEP)
            }

            var tone = 0.0f
            if (_sending) {
                if (_framePos < _toneFrames) {
                    tone = if (_blipping) {
                        MorseTone.blipSample(_framePos, _toneFrames)
                    } else {
                        MorseTone.sample(_framePos, _toneFrames)
                    }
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
        if (!_sending) {
            if (enabled) {
                _sending = true
                _request = null
                startItem(nextItem())
                // Lead in with silence, so the first letter doesn't land on top of the button press
                startElement(0.0, LEAD_IN_SECS)
            }
            return
        }

        // Always let a tone that's already sounding finish, so it doesn't click
        if (_framePos < _toneFrames) {
            return
        }

        if (!enabled) {
            _sending = false
            _speaking = false
            speaker.stop()
            return
        }

        val request = _request
        if (request != null) {
            _request = null
            speaker.stop()
            startItem(if (request == Request.SKIP) nextItem() else _item)
            startElement(0.0, REQUEST_GAP_SECS)
            return
        }

        if (_framePos >= _elementFrames || (_speaking && !speaker.busy)) {
            _speaking = false
            startNextElement()
        }
    }

    private fun startItem(item: PracticeItem) {
        _item = item
        _stepIndex = 0
        _charIndex = 0
        _elementIndex = 0
        _answered = false
        onPhase(Phase.LISTEN, null)
    }

    private fun startNextElement() {
        while (true) {
            if (_stepIndex >= _item.steps.size) {
                startItem(nextItem())
            }

            when (val step = _item.steps[_stepIndex]) {
                is Step.Blip -> {
                    _stepIndex++
                    startElement(BLIP_SECS, BLIP_GAP_SECS)
                    _blipping = true
                    return
                }

                is Step.Pause -> {
                    _stepIndex++
                    if (!_answered) onPhase(Phase.GUESS, null)
                    startElement(0.0, step.secs)
                    return
                }

                is Step.Speak -> {
                    _stepIndex++
                    _answered = true
                    onPhase(Phase.ANSWER, _item.shown)
                    speaker.say(step.text)
                    _speaking = true
                    startElement(0.0, MAX_SPEECH_SECS)
                    return
                }

                is Step.Send -> {
                    if (_charIndex < step.text.length) {
                        if (_answered && _charIndex == 0 && _elementIndex == 0) {
                            onPhase(Phase.AGAIN, _item.shown)
                        }
                        sendElement(step.text)
                        return
                    }
                    _stepIndex++
                    _charIndex = 0
                }
            }
        }
    }

    private fun sendElement(text: String) {
        val timing = MorseTiming(overallWpm, characterWpm)
        val code = MorseCode.codeFor(text[_charIndex])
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
                _charIndex >= text.length -> 0.0     // the next step says how long to wait
                text[_charIndex] == ' ' -> timing.wordGap
                else -> timing.characterGap
            }
        }
        startElement(toneSecs, gapSecs)
    }

    private fun startElement(toneSecs: Double, gapSecs: Double) {
        _framePos = 0
        _blipping = false
        _toneFrames = (toneSecs * Settings.supportedSampleRate).toInt()
        _elementFrames = _toneFrames + (gapSecs * Settings.supportedSampleRate).toInt()
    }

    companion object {
        const val DEFAULT_OVERALL_WPM = 8
        const val DEFAULT_CHARACTER_WPM = 20
        const val MIN_WPM = 5
        const val MIN_CHARACTER_WPM = 15
        const val MAX_WPM = 40

        const val LEAD_IN_SECS = 0.75
        const val REQUEST_GAP_SECS = 0.4
        const val BLIP_SECS = 0.14
        const val BLIP_GAP_SECS = 0.6

        // Only reached if the speech engine never says it has finished
        const val MAX_SPEECH_SECS = 30.0

        private const val DUCKED_MUSIC_GAIN = 0.4f
        private val DUCK_STEP = 1.0f / (Settings.supportedSampleRate * 0.4f)
    }
}
