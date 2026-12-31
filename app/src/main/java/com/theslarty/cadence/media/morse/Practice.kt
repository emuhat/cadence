package com.theslarty.cadence.media.morse

import kotlin.random.Random

enum class Material(val label: String) {
    CHARACTERS("Single characters"),
    SHORT_WORDS("Short words"),
    LONGER_WORDS("Longer words"),
    WORDS("Common words"),
    ON_AIR("On-air words"),
    CALLSIGNS("Callsigns"),
    PHRASES("Phrases"),
    SENTENCES("Sentences"),
}

/** Remembers what has been sent for each kind of material, oldest first. */
interface PracticeHistory {
    fun load(material: Material): List<String>
    fun save(material: Material, sent: List<String>)

    /** For when it doesn't need to outlive the practice. */
    object None : PracticeHistory {
        override fun load(material: Material) = emptyList<String>()
        override fun save(material: Material, sent: List<String>) {}
    }
}

/** Chooses what to send next, favouring whatever uses the characters that need work. */
class Practice(
    private val stats: CharacterStats,
    private val nextSentence: () -> String,
    private val nextPhrase: () -> String,
    private val random: Random = Random.Default,
    private val history: PracticeHistory = PracticeHistory.None,
) {
    private val _ham = HamPhrases(random)
    private val _hand = mutableListOf<String>()
    private val _sent = mutableMapOf<Material, MutableList<String>>()

    fun nextCharacter(allCharacters: Boolean): Char =
        pick(
            Material.CHARACTERS, if (allCharacters) LETTERS + EXTRAS else LETTERS, restShare = 0.0
        )[0]

    fun nextItem(material: Material, allCharacters: Boolean): PracticeItem = when (material) {
        Material.CHARACTERS -> {
            val c = nextCharacter(allCharacters)
            item(c.toString(), spokenCharacter(c), guessSecs = 1.5)
        }

        Material.SHORT_WORDS -> pick(Material.SHORT_WORDS, PracticeText.SHORT_WORDS).let { item(it, it, 2.0) }
        Material.LONGER_WORDS -> pick(Material.LONGER_WORDS, PracticeText.LONGER_WORDS).let {
            item(it, it, 2.0)
        }

        Material.WORDS -> pick(Material.WORDS, PracticeText.WORDS).let { item(it, it, 2.0) }
        Material.ON_AIR -> pick(Material.ON_AIR, ON_AIR_TERMS).let {
            item(it, PracticeText.ON_AIR.getValue(it), 2.0)
        }

        Material.CALLSIGNS -> randomCallsign(random).let { item(it, spellPhonetically(it), 2.5) }
        Material.PHRASES -> choosePhrase().let { item(it.text, it.spoken, 2.5) }

        // Too long to be worth sending twice
        Material.SENTENCES -> nextSentence().let {
            PracticeItem(
                it, listOf(Step.Blip, Step.Send(it), Step.Pause(3.0), Step.Speak(it), Step.Pause(2.0))
            )
        }
    }

    private fun item(text: String, spoken: String, guessSecs: Double) = PracticeItem(
        text, listOf(
            Step.Blip,
            Step.Send(text),
            Step.Pause(guessSecs),
            Step.Speak(spoken),
            Step.Pause(0.5),
            Step.Send(text),
            Step.Pause(1.5),
        )
    )

    /**
     * Picks at random from whatever hasn't been sent lately. Each item rests until [restShare] of
     * the list has gone by, or less if it uses characters that need work.
     */
    private fun pick(
        material: Material, from: List<String>, restShare: Double = REST_SHARE,
    ): String {
        val sent = _sent.getOrPut(material) { history.load(material).toMutableList() }
        val lastSent = sent.withIndex().associate { (i, text) -> text to i }
        // Squared, because averaging over a word flattens out the differences
        val weights = from.associateWith { text -> stats.weight(text).let { it * it } }

        val choices = from.filter { text ->
            val itemsSince = lastSent[text]?.let { sent.size - 1 - it }
            val rest = restShare * from.size / maxOf(1.0, weights.getValue(text))
            itemsSince == null || itemsSince >= maxOf(rest, MIN_REST)
        }.ifEmpty { from }

        var point = random.nextDouble() * choices.sumOf { weights.getValue(it) }
        val picked = choices.firstOrNull { point -= weights.getValue(it); point < 0 }
            ?: choices.last()

        sent.remove(picked)
        sent.add(picked)
        history.save(material, sent)
        return picked
    }

    /** Two in three are everyday phrases, and the rest are ham radio. */
    private fun choosePhrase(): HamPhrases.Phrase = when (random.nextInt(15)) {
        in 0..9 -> HamPhrases.Phrase(everydayPhrase())
        in 10..12 -> _ham.makeUp()
        else -> pick(Material.PHRASES, HAM_SAYINGS).let {
            HamPhrases.Phrase(it, HamPhrases.SAYINGS.getValue(it))
        }
    }

    /** Plays the one from the hand that most needs work, more or less, and deals another. */
    private fun everydayPhrase(): String {
        while (_hand.size < HAND_SIZE) _hand.add(nextPhrase())
        val played = _hand.maxByOrNull { stats.weight(it) * random.nextDouble(0.5, 1.0) }!!
        _hand.remove(played)
        return played
    }

    companion object {
        private const val REST_SHARE = 0.75
        private const val MIN_REST = 2.0
        private const val HAND_SIZE = 5

        val LETTERS = ('a'..'z').map { it.toString() }
        val EXTRAS = ('0'..'9').map { it.toString() } + listOf(".", "?", "/")
        private val HAM_SAYINGS = HamPhrases.SAYINGS.keys.toList()
        private val ON_AIR_TERMS = PracticeText.ON_AIR.keys.toList()

        private val PHONETICS = listOf(
            "alpha", "bravo", "charlie", "delta", "echo", "foxtrot", "golf", "hotel", "india",
            "juliet", "kilo", "lima", "mike", "november", "oscar", "papa", "quebec", "romeo",
            "sierra", "tango", "uniform", "victor", "whiskey", "x-ray", "yankee", "zulu",
        )
        private val DIGITS = listOf(
            "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        )

        private fun phonetic(c: Char): String = when (c) {
            in 'a'..'z' -> PHONETICS[c - 'a']
            in '0'..'9' -> DIGITS[c - '0']
            '.' -> "period"
            '?' -> "question mark"
            '/' -> "slash"
            else -> c.toString()
        }

        fun randomCallsign(random: Random): String {
            val letters = ('a'..'z').toList()
            // Mostly US calls, weighted towards the common 1x2, 1x3 and 2x3 shapes
            val prefix = when (random.nextInt(10)) {
                in 0..5 -> listOf("k", "n", "w").random(random)
                in 6..8 -> listOf("a", "k", "n", "w").random(random).let {
                    it + if (it == "a") ('a'..'g').random(random) else letters.random(random)
                }
                else -> listOf("ve", "va", "g", "m", "dl", "ea", "f", "i", "ja", "on").random(random)
            }
            val suffixLength = if (random.nextInt(4) == 0) 2 else 3
            val suffix = (1..suffixLength).map { letters.random(random) }.joinToString("")
            return prefix + random.nextInt(10) + suffix
        }

        fun spokenCharacter(c: Char): String =
            if (c in 'a'..'z') "${c.uppercaseChar()}, ${phonetic(c)}" else phonetic(c)

        fun spellPhonetically(text: String): String = text.map { phonetic(it) }.joinToString(" ")
    }
}
