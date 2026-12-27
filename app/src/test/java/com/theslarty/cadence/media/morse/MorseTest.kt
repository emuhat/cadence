package com.theslarty.cadence.media.morse

import com.theslarty.cadence.types.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

class MorseTest {

    private val rate = Settings.supportedSampleRate
    private val block = 2048

    /** Runs the sender over silence for a while and returns one channel. */
    private fun record(sender: MorseSender, secs: Double, music: Float = 0.0f): FloatArray {
        val nBlocks = (secs * rate / block).toInt() + 1
        val out = FloatArray(nBlocks * block)
        for (b in 0 until nBlocks) {
            val buffer = FloatArray(block * Settings.supportedChannelCount) { music }
            sender.mixInto(buffer, block)
            for (i in 0 until block) {
                out[b * block + i] = buffer[i * Settings.supportedChannelCount]
                assertEquals(buffer[i * 2], buffer[i * 2 + 1], 0.0f)
            }
        }
        return out
    }

    /** Lengths in seconds of alternating silence and tone, starting with silence. */
    private fun runs(audio: FloatArray): List<Double> {
        val result = mutableListOf<Double>()
        val window = rate / 500      // 2ms, longer than one cycle of the tone
        var on = false
        var length = 0
        for (start in 0..audio.size - window step window) {
            val loud = (start until start + window).any { abs(audio[it]) > 0.03f }
            if (loud != on) {
                result.add(length * window.toDouble() / rate)
                on = loud
                length = 0
            }
            length++
        }
        return result
    }

    private fun decode(audio: FloatArray, wpm: Int): String {
        val timing = MorseTiming(wpm)
        val letters = ('a'..'z') + ('0'..'9') + listOf('.', ',', '?')
        val byCode = letters.associateBy { MorseCode.codeFor(it)!! }
        val text = StringBuilder()
        var code = ""
        runs(audio).drop(1).forEachIndexed { i, secs ->
            if (i % 2 == 0) {
                code += if (secs > timing.dit * 2) "-" else "."
            } else if (secs > (timing.elementGap + timing.characterGap) / 2) {
                text.append(byCode[code] ?: '#')
                code = ""
                if (secs > (timing.characterGap + timing.wordGap) / 2) text.append(' ')
            }
        }
        return text.toString()
    }

    @Test
    fun parisTakesTheRightTimeAtEverySpeed() {
        // "PARIS " has 10 dits, 4 dahs, 9 element gaps, 4 character gaps and 1 word gap
        for (wpm in MorseSender.MIN_WPM..MorseSender.MAX_WPM) {
            val t = MorseTiming(wpm)
            val secs = 10 * t.dit + 4 * t.dah + 9 * t.elementGap + 4 * t.characterGap + t.wordGap
            assertEquals("at $wpm wpm", 60.0 / wpm, secs, 0.0001)
            assertTrue(t.characterGap > t.elementGap)
        }
    }

    @Test
    fun audioDecodesBackToTheText() {
        val text = "the quick brown fox, 1234567890, jumps over a lazy dog. ok?"
        for (wpm in listOf(5, 12, 18, 25, 40)) {
            val sender = MorseSender { text }
            sender.wpm = wpm
            sender.enabled = true
            val secs = 12.0 * 60 / wpm + 10     // more than one pass through the text
            val decoded = decode(record(sender, secs), wpm)
            assertTrue("at $wpm wpm: $decoded", decoded.startsWith("$text "))
        }
    }

    @Test
    fun speedChangesPartWayThrough() {
        val sender = MorseSender { "eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee" }
        sender.wpm = 18
        sender.enabled = true
        val slow = runs(record(sender, 3.0))
        sender.wpm = 36
        val fast = runs(record(sender, 3.0))
        assertEquals(MorseTiming(18).characterGap, slow[4], 0.01)
        assertEquals(MorseTiming(36).characterGap, fast[4], 0.01)
    }

    @Test
    fun switchingOffFinishesTheToneThenRestoresTheMusic() {
        var passagesUsed = 0
        val sender = MorseSender { passagesUsed++; "ttttttttttttttttttttt" }

        // Off: the music is untouched
        assertTrue(record(sender, 0.5, music = 0.5f).all { it == 0.5f })
        assertEquals(0, passagesUsed)

        sender.enabled = true
        val on = record(sender, 0.7, music = 0.5f)
        assertEquals(0.2f, on.last(), 0.001f)       // ducked during the lead-in

        record(sender, 0.5)
        sender.enabled = false
        val off = record(sender, 1.5)
        val lastSound = off.indexOfLast { it != 0.0f }
        assertTrue(lastSound < MorseTiming(18).dah * rate + 1)
        assertTrue(record(sender, 0.1, music = 0.5f).all { it == 0.5f })

        // On again: something new
        sender.enabled = true
        record(sender, 0.1)
        assertEquals(2, passagesUsed)
    }

    @Test
    fun toneHasNoClicks() {
        val sender = MorseSender { "paris paris paris" }
        sender.enabled = true
        val audio = record(sender, 5.0)
        // The steepest a 650Hz tone at this level gets between two samples is about 0.028
        assertTrue((1 until audio.size).all { abs(audio[it] - audio[it - 1]) < 0.03f })
    }

    @Test
    fun deckUsesEverythingBeforeRepeatingAndCanResume() {
        val passages = (1..50).map { it.toString() }
        val deck = PassageDeck(passages, seed = 7, position = 0)
        val first = List(20) { deck.next() }
        val resumed = PassageDeck(passages, deck.seed, deck.position)
        val rest = List(30) { resumed.next() }
        assertEquals(passages.toSet(), (first + rest).toSet())
        assertNotEquals(first + rest, List(50) { resumed.next() })
    }

    @Test
    fun bundledPassagesCanAllBeSent() {
        val passages = File("src/main/assets/morse_passages.txt").readLines()
        assertTrue(passages.size > 1000)
        assertEquals(passages.size, passages.toSet().size)
        passages.forEach { passage ->
            assertTrue(passage, passage.isNotBlank())
            assertTrue(passage, passage.all { it == ' ' || MorseCode.codeFor(it) != null })
        }
    }
}
