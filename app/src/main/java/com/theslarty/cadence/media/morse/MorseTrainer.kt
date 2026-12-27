package com.theslarty.cadence.media.morse

import android.content.Context
import kotlin.random.Random

/** Morse practice settings and text, remembered between runs. */
class MorseTrainer(context: Context) {

    private val _context = context.applicationContext
    private val _prefs = _context.getSharedPreferences("morse", Context.MODE_PRIVATE)

    private val _passages by lazy {
        val lines = _context.assets.open(PASSAGES_ASSET).bufferedReader().use { it.readLines() }
        PassageDeck(
            lines.filter { it.isNotBlank() },
            seed = _prefs.getLong(PREF_SEED, Random.nextLong()),
            position = _prefs.getInt(PREF_POSITION, 0),
        )
    }

    val sender = MorseSender(::nextPassage)

    val enabled
        get() = sender.enabled

    val wpm
        get() = sender.wpm

    init {
        sender.wpm = _prefs.getInt(PREF_WPM, MorseSender.DEFAULT_WPM)
    }

    fun setEnabled(value: Boolean) {
        if (value) {
            _passages   // load the text here, rather than on the audio thread
        }
        sender.enabled = value
    }

    fun changeSpeed(delta: Int) {
        sender.wpm = (sender.wpm + delta).coerceIn(MorseSender.MIN_WPM, MorseSender.MAX_WPM)
        _prefs.edit().putInt(PREF_WPM, sender.wpm).apply()
    }

    private fun nextPassage(): String {
        val passage = _passages.next()
        _prefs.edit()
            .putLong(PREF_SEED, _passages.seed)
            .putInt(PREF_POSITION, _passages.position)
            .apply()
        return passage
    }

    companion object {
        private const val PASSAGES_ASSET = "morse_passages.txt"
        private const val PREF_WPM = "wpm"
        private const val PREF_SEED = "passage_seed"
        private const val PREF_POSITION = "passage_position"
    }
}

/**
 * Deals passages in a shuffled order, reshuffling only once they've all been used. The seed and
 * position are enough to carry on from the same place later.
 */
class PassageDeck(private val passages: List<String>, seed: Long, position: Int) {

    var seed = seed
        private set
    var position = position
        private set

    private var _shuffled = passages.shuffled(Random(seed))

    fun next(): String {
        if (position >= _shuffled.size) {
            seed = Random(seed).nextLong()
            position = 0
            _shuffled = passages.shuffled(Random(seed))
        }
        return _shuffled[position++]
    }
}
