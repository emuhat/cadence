package com.theslarty.cadence.media.morse

import com.theslarty.cadence.types.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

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

    private fun decode(audio: FloatArray, overall: Int, character: Int): String {
        val timing = MorseTiming(overall, character)
        val letters = ('a'..'z') + ('0'..'9') + listOf('.', ',', '?', '/')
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

    /** Speaks for as many polls of [busy] as asked: one per audio frame while it's waiting. */
    private class FakeSpeaker(private val frames: Int = 0) : Speaker {
        val said = mutableListOf<String>()
        var stops = 0
        private var _left = 0
        override val busy: Boolean
            get() = _left-- > 0

        override fun say(text: String) {
            said.add(text)
            _left = frames
        }

        override fun stop() {
            stops++
            _left = 0
        }
    }

    private fun sendOnly(text: String) =
        PracticeItem(text, listOf(Step.Send(text), Step.Pause(3.0)))

    private val phrases = File("src/main/assets/morse_phrases.txt").readLines()

    @Test
    fun parisTakesTheRightTimeAtEverySpeed() {
        // "PARIS " has 10 dits, 4 dahs, 9 element gaps, 4 character gaps and 1 word gap
        for (character in MorseSender.MIN_CHARACTER_WPM..MorseSender.MAX_WPM) {
            for (overall in MorseSender.MIN_WPM..character) {
                val t = MorseTiming(overall, character)
                val secs =
                    10 * t.dit + 4 * t.dah + 9 * t.elementGap + 4 * t.characterGap + t.wordGap
                assertEquals("$character/$overall wpm", 60.0 / overall, secs, 0.0001)
                assertEquals(1.2 / character, t.dit, 0.0001)
                assertTrue(t.characterGap > t.elementGap * 2.9)
            }
        }
    }

    @Test
    fun audioDecodesBackToTheText() {
        val text = "the quick brown fox, 1234567890, jumps over a lazy dog. ok? k1abc/p"
        for ((overall, character) in listOf(5 to 20, 8 to 20, 18 to 18, 12 to 25, 40 to 40)) {
            val sender = MorseSender({ sendOnly(text) }, FakeSpeaker())
            sender.overallWpm = overall
            sender.characterWpm = character
            sender.enabled = true
            val decoded = decode(record(sender, 16.0 * 60 / overall + 10), overall, character)
            assertTrue("$character/$overall wpm: $decoded", decoded.startsWith("$text "))
        }
    }

    @Test
    fun speedChangesPartWayThrough() {
        val sender = MorseSender({ sendOnly("e".repeat(50)) }, FakeSpeaker())
        sender.overallWpm = 18
        sender.characterWpm = 18
        sender.enabled = true
        val slow = runs(record(sender, 3.0))
        sender.overallWpm = 36
        val fast = runs(record(sender, 3.0))
        assertEquals(MorseTiming(18, 18).characterGap, slow[4], 0.01)
        assertEquals(MorseTiming(36, 18).characterGap, fast[4], 0.01)
    }

    @Test
    fun sendsThenPausesThenSpeaksThenSendsAgain() {
        val speaker = FakeSpeaker(frames = rate)     // one second of speech
        val phases = mutableListOf<Pair<Phase, String?>>()
        val item = PracticeItem(
            "t", listOf(
                Step.Send("t"), Step.Pause(2.0), Step.Speak("tango"), Step.Pause(0.5),
                Step.Send("t"), Step.Pause(1.5),
            )
        )
        val sender = MorseSender({ item }, speaker, { phase, shown -> phases.add(phase to shown) })
        sender.enabled = true
        val lengths = runs(record(sender, 7.0))

        val dah = MorseTiming(8, 20).dah
        assertEquals(MorseSender.LEAD_IN_SECS, lengths[0], 0.01)
        assertEquals(dah, lengths[1], 0.01)
        assertEquals(2.0 + 1.0 + 0.5, lengths[2], 0.02)     // the guess, the answer, the gap
        assertEquals(dah, lengths[3], 0.01)
        assertEquals(1.5, lengths[4], 0.02)
        assertEquals("tango", speaker.said[0])
        assertEquals(
            listOf(
                Phase.LISTEN to null, Phase.GUESS to null, Phase.ANSWER to "t",
                Phase.AGAIN to "t", Phase.LISTEN to null,
            ), phases.take(5)
        )
    }

    @Test
    fun everyNewItemStartsWithABlip() {
        val item = PracticeItem("t", listOf(Step.Blip, Step.Send("t"), Step.Pause(1.0)))
        val sender = MorseSender({ item }, FakeSpeaker())
        sender.enabled = true
        val audio = record(sender, 4.0)
        // Two notes that dip to silence between them, then a gap, then the Morse
        val lengths = runs(audio).filter { it > 0.01 }
        assertEquals(MorseSender.LEAD_IN_SECS, lengths[0], 0.02)
        assertTrue(lengths[1] < 0.075 && lengths[2] < 0.075)
        assertEquals(MorseSender.BLIP_GAP_SECS, lengths[3], 0.03)
        assertEquals(MorseTiming(8, 20).dah, lengths[4], 0.01)
        assertTrue((1 until audio.size).all { abs(audio[it] - audio[it - 1]) < 0.06f })

        val practice = Practice(CharacterStats(), { "a sentence." }, { "a phrase" })
        Material.values().forEach {
            assertEquals(Step.Blip, practice.nextItem(it, true).steps.first())
        }
    }

    @Test
    fun repeatAndSkip() {
        val texts = ArrayDeque(listOf("tttt", "eeee", "iiii"))
        val sender = MorseSender({ sendOnly(texts.removeFirst()) }, FakeSpeaker())
        sender.overallWpm = 20
        sender.enabled = true
        fun firstCharacter() = decode(record(sender, 1.6), 20, 20).first()

        assertEquals('t', firstCharacter())
        sender.request(MorseSender.Request.REPEAT)
        record(sender, 0.2)
        assertEquals('t', firstCharacter())
        assertEquals(2, texts.size)
        sender.request(MorseSender.Request.SKIP)
        record(sender, 0.2)
        assertEquals('e', firstCharacter())
        assertEquals(1, texts.size)
    }

    @Test
    fun switchingOffFinishesTheToneThenRestoresTheMusic() {
        var itemsUsed = 0
        val speaker = FakeSpeaker()
        val sender = MorseSender({ itemsUsed++; sendOnly("t".repeat(30)) }, speaker)
        sender.overallWpm = 20

        // Off: the music is untouched
        assertTrue(record(sender, 0.5, music = 0.5f).all { it == 0.5f })
        assertEquals(0, itemsUsed)

        sender.enabled = true
        val on = record(sender, 0.7, music = 0.5f)
        assertEquals(0.2f, on.last(), 0.001f)       // ducked during the lead-in

        record(sender, 0.5)
        sender.enabled = false
        val off = record(sender, 1.5)
        val lastSound = off.indexOfLast { it != 0.0f }
        assertTrue(lastSound < MorseTiming(20, 20).dah * rate + 1)
        assertEquals(1, speaker.stops)
        assertTrue(record(sender, 0.1, music = 0.5f).all { it == 0.5f })

        // On again: something new
        sender.enabled = true
        record(sender, 0.1)
        assertEquals(2, itemsUsed)
    }

    @Test
    fun toneHasNoClicks() {
        val sender = MorseSender({ sendOnly("paris paris paris") }, FakeSpeaker())
        sender.enabled = true
        val audio = record(sender, 5.0)
        // The steepest a 650Hz tone at this level gets between two samples is about 0.042
        assertTrue((1 until audio.size).all { abs(audio[it] - audio[it - 1]) < 0.045f })
    }

    @Test
    fun drillCharactersDecode() {
        for (c in ('a'..'z') + ('0'..'9') + listOf('.', '?', '/')) {
            val samples = MorseTone.renderCharacter(c, 20)
            val audio = FloatArray(samples.size + rate) {
                if (it < samples.size) samples[it] / 32767.0f else 0.0f
            }
            val padded = FloatArray(rate / 10) + audio
            val lengths = runs(padded).drop(1)
            val timing = MorseTiming(20, 20)
            val code = lengths.filterIndexed { i, _ -> i % 2 == 0 }
                .joinToString("") { if (it > timing.dit * 2) "-" else "." }
            assertEquals(MorseCode.codeFor(c), code)
        }
    }

    @Test
    fun slowAndMissedCharactersComeUpMoreOften() {
        val stats = CharacterStats()
        for (c in 'a'..'z') repeat(4) { stats.recordRight(c, if (c == 'q') 1600 else 500) }
        repeat(3) { stats.recordMiss('y') }
        assertTrue(stats.weight('q') > 3 * stats.weight('a'))
        assertTrue(stats.weight('y') > 2 * stats.weight('a'))
        assertEquals(setOf('q', 'y'), stats.weakest(2).map { it.first }.toSet())

        val practice = Practice(stats, { "" }, { "a phrase" }, Random(1))
        val counts = List(5000) { practice.nextCharacter(false) }.groupingBy { it }.eachCount()
        assertEquals(26, counts.size)       // nothing is left out altogether
        assertTrue(counts['q']!! > 3 * counts['a']!!)

        // Words that use them are favoured too
        val words = List(5000) { practice.nextItem(Material.WORDS, false).shown }
        val withWeak = words.count { 'q' in it || 'y' in it } / 5000.0
        val expected = PracticeText.WORDS.count { 'q' in it || 'y' in it } /
                PracticeText.WORDS.size.toDouble()
        assertTrue("$withWeak vs $expected", withWeak > 1.5 * expected)
    }

    @Test
    fun wordsRarelyRepeatEvenAcrossRuns() {
        val saved = mutableMapOf<Material, List<String>>()
        val history = object : PracticeHistory {
            override fun load(material: Material) = saved[material] ?: emptyList()
            override fun save(material: Material, sent: List<String>) {
                saved[material] = sent.toList()
            }
        }
        val size = PracticeText.SHORT_WORDS.size
        assertTrue("only $size words", size >= 600)

        // Three runs, each starting afresh from what was saved
        val heard = (1..3).flatMap { run ->
            val practice = Practice(CharacterStats(), { "" }, { "a phrase" }, Random(run), history)
            List(250) { practice.nextItem(Material.SHORT_WORDS, true).shown }
        }
        val gaps = heard.indices.mapNotNull { i ->
            heard.subList(0, i).lastIndexOf(heard[i]).takeIf { it >= 0 }?.let { i - it }
        }
        // An item sent again is taken out of the history, so gaps can run slightly short
        assertTrue("shortest gap ${gaps.minOrNull()}", gaps.all { it >= 0.7 * size })
    }

    @Test
    fun wordsWithWeakLettersComeBackSooner() {
        val stats = CharacterStats()
        for (c in 'a'..'z') repeat(4) { stats.recordRight(c, if (c in "qzjx") 3000 else 500) }
        val practice = Practice(stats, { "" }, { "a phrase" }, Random(3))
        val heard = List(3000) { practice.nextItem(Material.SHORT_WORDS, true).shown }
        val counts = heard.groupingBy { it }.eachCount()
        fun average(words: List<String>) = words.sumOf { counts[it] ?: 0 }.toDouble() / words.size
        val (weak, others) = PracticeText.SHORT_WORDS.partition { w -> w.any { it in "qzjx" } }
        assertTrue("${average(weak)} vs ${average(others)}", average(weak) > 1.5 * average(others))
        assertTrue(others.count { it in counts } > 0.95 * others.size)
    }

    @Test
    fun phrasesKeepComingUpNew() {
        assertTrue("only ${phrases.size}", phrases.size > 5000)
        assertEquals(phrases.size, phrases.toSet().size)
        val deck = PassageDeck(phrases, seed = 5, position = 0)
        val practice = Practice(CharacterStats(), { "" }, { deck.next() }, Random(5))
        val items = List(2000) { practice.nextItem(Material.PHRASES, true) }
        val texts = items.map { it.shown }
        val everyday = texts.filter { it in phrases }
        val calls = texts.count { t -> Regex("\\b[a-z]{1,2}[0-9][a-z]{2,3}\\b") in t }
        val heard = mutableSetOf<String>()
        val repeats = texts.take(300).count { !heard.add(it) }
        println("PHRASES ${everyday.size} everyday, $calls callsigns, of 2000; $repeats repeats in 300")
        println("  " + items.takeLast(40).joinToString("\n  ") {
            "${it.shown}  =>  ${it.steps.filterIsInstance<Step.Speak>().first().text}"
        })
        assertEquals(everyday.size, everyday.toSet().size)      // never the same one twice
        assertTrue("$repeats repeats", repeats < 10)
        assertTrue("$calls callsigns", calls in 80..240)
    }

    @Test
    fun someCqsAreSentInFull() {
        val ham = HamPhrases(Random(7))
        val cqs = List(3000) { ham.makeUp() }.filter { it.text.startsWith("cq ") }
        val full = cqs.filter { Regex(" (\\S+) \\1( k)?$") in it.text }
        println("CQS ${full.size} in full of ${cqs.size}")
        cqs.take(14).forEach { println("  ${it.text}  =>  ${it.spoken}") }
        assertTrue("${full.size} of ${cqs.size}", full.size in cqs.size / 3..cqs.size * 2 / 3)
        full.forEach {
            assertEquals(it.text, "test" !in it.text, it.text.endsWith(" k"))
            assertEquals(it.text, "test" !in it.text, it.spoken.endsWith(", go ahead"))
        }
    }

    @Test
    fun pickingAWordIsQuickEnoughForTheAudioThread() {
        val stats = CharacterStats()
        for (c in ('a'..'z') + ('0'..'9')) repeat(4) { stats.recordRight(c, 500L + c.code) }
        val practice = Practice(stats, { "" }, { "a phrase" }, Random(4))
        val times = List(1500) {
            val start = System.nanoTime()
            practice.nextItem(Material.WORDS, true)
            (System.nanoTime() - start) / 1e6
        }.drop(500).sorted()
        println("PICK median ${times[500]} ms, 99% ${times[990]} ms")
        // One audio buffer is about 23ms, and a phone is several times slower than this
        assertTrue("median ${times[500]} ms", times[500] < 1.0)
    }

    @Test
    fun statsSurviveSavingAndIgnoreJunk() {
        val stats = CharacterStats()
        stats.recordRight('q', 1234)
        stats.recordRight('q', 1300)
        stats.recordMiss('?')
        stats.recordMiss('?')
        val loaded = CharacterStats(stats.encode())
        assertEquals(stats.weakest(5), loaded.weakest(5))
        assertEquals(listOf('?' to null), loaded.weakest(1))
        assertEquals(emptyList<Any>(), CharacterStats("junk : a:b:c:d x:1").weakest(5))
    }

    @Test
    fun everyMaterialCanBeSentAndSpoken() {
        val practice = Practice(CharacterStats(), { "a sentence." }, { "a phrase" }, Random(2))
        for (material in Material.values()) {
            repeat(2000) {
                val item = practice.nextItem(material, true)
                val sent = item.steps.filterIsInstance<Step.Send>()
                assertTrue(sent.isNotEmpty())
                sent.forEach { step ->
                    assertTrue(step.text, step.text.isNotBlank())
                    assertTrue(
                        step.text, step.text.all { it == ' ' || MorseCode.codeFor(it) != null })
                }
                assertEquals(1, item.steps.count { it is Step.Speak })
            }
        }
        (HamPhrases.SAYINGS.keys + phrases).forEach { text ->
            assertTrue(text, text.isNotBlank() && text.trim() == text)
            assertTrue(text, text.all { it == ' ' || MorseCode.codeFor(it) != null })
        }
        assertTrue("only ${PracticeText.LONGER_WORDS.size}", PracticeText.LONGER_WORDS.size > 500)
        assertTrue(PracticeText.LONGER_WORDS.all { it.length in 5..8 })
        assertTrue(PracticeText.WORDS.containsAll(PracticeText.SHORT_WORDS))
        assertEquals("period", Practice.spokenCharacter('.'))
        assertEquals("kilo one alpha bravo charlie", Practice.spellPhonetically("k1abc"))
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
