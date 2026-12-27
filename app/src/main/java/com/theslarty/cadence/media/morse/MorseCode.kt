package com.theslarty.cadence.media.morse

object MorseCode {
    private val CODES = mapOf(
        'a' to ".-", 'b' to "-...", 'c' to "-.-.", 'd' to "-..", 'e' to ".",
        'f' to "..-.", 'g' to "--.", 'h' to "....", 'i' to "..", 'j' to ".---",
        'k' to "-.-", 'l' to ".-..", 'm' to "--", 'n' to "-.", 'o' to "---",
        'p' to ".--.", 'q' to "--.-", 'r' to ".-.", 's' to "...", 't' to "-",
        'u' to "..-", 'v' to "...-", 'w' to ".--", 'x' to "-..-", 'y' to "-.--",
        'z' to "--..",
        '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-",
        '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----.",
        '.' to ".-.-.-", ',' to "--..--", '?' to "..--..",
    )

    fun codeFor(c: Char): String? = CODES[c.lowercaseChar()]
}

/**
 * Element and gap lengths, in seconds, for an overall speed in words per minute.
 *
 * Below MIN_CHARACTER_WPM the characters themselves are still sent at MIN_CHARACTER_WPM and only
 * the gaps between them stretch (Farnsworth timing, using the ARRL formula). That keeps the sound
 * of each letter the same at every speed, instead of slowing down into countable dits and dahs.
 */
class MorseTiming(wpm: Int) {
    val dit: Double
    val dah: Double
    val elementGap: Double
    val characterGap: Double
    val wordGap: Double

    init {
        val overall = wpm.toDouble()
        val character = maxOf(overall, MIN_CHARACTER_WPM)
        dit = 1.2 / character
        dah = 3 * dit
        elementGap = dit

        // Total time for the 19 units of spacing in the standard word "PARIS "
        val spacing = (60.0 * character - 37.2 * overall) / (overall * character)
        characterGap = 3 * spacing / 19
        wordGap = 7 * spacing / 19
    }

    companion object {
        const val MIN_CHARACTER_WPM = 18.0
    }
}
