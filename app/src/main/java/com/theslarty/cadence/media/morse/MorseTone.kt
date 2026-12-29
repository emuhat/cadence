package com.theslarty.cadence.media.morse

import com.theslarty.cadence.types.Settings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object MorseTone {
    private const val TONE_HZ = 650.0
    private const val TONE_LEVEL = 0.45
    private val BLIP_HZ = listOf(880.0, 1320.0)
    private const val BLIP_LEVEL = 0.3
    private val RAMP_FRAMES = Settings.supportedSampleRate * 5 / 1000

    /** One sample of a dit or dah that lasts [toneFrames]. */
    fun sample(framePos: Int, toneFrames: Int): Float {
        // Raised-cosine edges, to avoid key clicks
        val framesFromEdge = minOf(framePos, toneFrames - 1 - framePos)
        val envelope = if (framesFromEdge < RAMP_FRAMES) {
            0.5 - 0.5 * cos(PI * framesFromEdge / RAMP_FRAMES)
        } else {
            1.0
        }
        val phase = 2.0 * PI * TONE_HZ * framePos / Settings.supportedSampleRate
        return (sin(phase) * envelope * TONE_LEVEL).toFloat()
    }

    /** One sample of the blip before each new item: two quick rising notes. */
    fun blipSample(framePos: Int, blipFrames: Int): Float {
        val noteFrames = blipFrames / 2
        val note = framePos / noteFrames
        if (note > 1) return 0.0f
        val pos = framePos % noteFrames
        val phase = 2.0 * PI * BLIP_HZ[note] * pos / Settings.supportedSampleRate
        return (sin(phase) * sin(PI * pos / noteFrames) * BLIP_LEVEL).toFloat()
    }

    /** A single character as mono 16-bit audio, ending with its last tone. */
    fun renderCharacter(c: Char, characterWpm: Int): ShortArray {
        val timing = MorseTiming(characterWpm, characterWpm)
        val code = MorseCode.codeFor(c) ?: return ShortArray(0)
        val rate = Settings.supportedSampleRate
        val gapFrames = (timing.elementGap * rate).toInt()
        val tones = code.map { ((if (it == '-') timing.dah else timing.dit) * rate).toInt() }

        val out = ShortArray(tones.sum() + gapFrames * (tones.size - 1))
        var start = 0
        for (toneFrames in tones) {
            for (i in 0 until toneFrames) {
                out[start + i] = (sample(i, toneFrames) * 32767.0f).toInt().toShort()
            }
            start += toneFrames + gapFrames
        }
        return out
    }
}
