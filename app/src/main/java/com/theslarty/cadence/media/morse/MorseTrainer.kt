package com.theslarty.cadence.media.morse

import android.content.Context
import android.os.Handler
import android.os.Looper
import kotlin.random.Random

/**
 * Head-copy practice: what to send, how fast, and starting and stopping it. Remembers its settings
 * and progress between uses. Use from the main thread only.
 */
class MorseTrainer(context: Context) {

    private val _context = context.applicationContext
    private val _prefs = _context.getSharedPreferences("morse", Context.MODE_PRIVATE)
    private val _mainThreadHandler = Handler(Looper.getMainLooper())

    // Text that's dealt from a file, carrying on from the same place next time
    private inner class SavedDeck(asset: String, private val prefix: String) {
        private val _deck = PassageDeck(
            _context.assets.open(asset).bufferedReader().use { it.readLines() }
                .filter { it.isNotBlank() },
            seed = _prefs.getLong(prefix + PREF_SEED, Random.nextLong()),
            position = _prefs.getInt(prefix + PREF_POSITION, 0),
        )

        fun next(): String {
            val text = _deck.next()
            _prefs.edit()
                .putLong(prefix + PREF_SEED, _deck.seed)
                .putInt(prefix + PREF_POSITION, _deck.position)
                .apply()
            return text
        }
    }

    private val _sentences by lazy { SavedDeck("morse_passages.txt", "passage") }
    private val _phrases by lazy { SavedDeck("morse_phrases.txt", "phrase") }

    private val _speaker by lazy { SpokenAnswers(_context) }
    private var _sessionGain = 1.0f

    // The speech engine takes a moment to start, so it's only created once practice begins
    private val _lazySpeaker = object : Speaker {
        override val busy get() = _speaker.busy
        override fun say(text: String) = _speaker.say(text)
        override fun stop() = _speaker.stop()
    }

    val stats = CharacterStats(_prefs.getString(PREF_STATS, "")!!)

    private val _history = object : PracticeHistory {
        override fun load(material: Material) =
            _prefs.getString(PREF_SENT + material.name, "")!!.split('\n').filter { it.isNotEmpty() }

        override fun save(material: Material, sent: List<String>) {
            _prefs.edit().putString(PREF_SENT + material.name, sent.joinToString("\n")).apply()
        }
    }
    private val _practice = Practice(
        stats, { _sentences.next() }, { _phrases.next() }, history = _history
    )

    val sender = MorseSender(
        { _practice.nextItem(material, allCharacters) }, _lazySpeaker, ::onPhase
    )
    private val _player = MorsePlayer(_context, sender) { stop() }

    /** Called when [enabled], [phase] or [answer] changes. */
    var onChange: (() -> Unit)? = null

    /** The answer to the current item, once it's been spoken. */
    var answer: String? = null
        private set

    var phase = Phase.LISTEN
        private set

    val enabled
        get() = sender.enabled

    @Volatile
    var material = Material.values().firstOrNull { it.name == _prefs.getString(PREF_MATERIAL, null) }
        ?: Material.SHORT_WORDS
        set(value) {
            if (field == value) return
            if (enabled) prepare(value)
            field = value
            _prefs.edit().putString(PREF_MATERIAL, value.name).apply()
            sender.request(MorseSender.Request.SKIP)
        }

    /** Whether single characters include numbers, period, ? and /, as well as letters. */
    @Volatile
    var allCharacters = _prefs.getBoolean(PREF_ALL_CHARACTERS, true)
        set(value) {
            field = value
            _prefs.edit().putBoolean(PREF_ALL_CHARACTERS, value).apply()
        }

    val overallWpm
        get() = sender.overallWpm

    val characterWpm
        get() = sender.characterWpm

    init {
        sender.characterWpm =
            _prefs.getInt(PREF_CHARACTER_WPM, MorseSender.DEFAULT_CHARACTER_WPM)
        sender.overallWpm = _prefs.getInt(PREF_OVERALL_WPM, MorseSender.DEFAULT_OVERALL_WPM)
    }

    /** Starts practice, either mixed into the session that's playing or on its own. */
    fun start(overSession: Boolean) {
        if (enabled) return
        _speaker.volume = if (overSession) _sessionGain else 1.0f
        prepare(material)
        if (!overSession && !_player.start()) return
        answer = null
        phase = Phase.LISTEN
        sender.enabled = true
        onChange?.invoke()
    }

    /** [keepService] leaves the foreground service up, for a session that's about to need it. */
    fun stop(keepService: Boolean = false) {
        if (!enabled) return
        sender.enabled = false
        _speaker.stop()
        _player.stop(keepService)
        answer = null
        onChange?.invoke()
    }

    /** The session has ended, taking its audio output with it. */
    fun sessionStopped() {
        if (!_player.playing) stop()
    }

    fun setSessionVolume(gain: Float) {
        _sessionGain = gain
        if (enabled && !_player.playing) _speaker.volume = gain
    }

    fun repeat() = sender.request(MorseSender.Request.REPEAT)

    fun skip() = sender.request(MorseSender.Request.SKIP)

    fun changeOverallSpeed(delta: Int) {
        sender.overallWpm =
            (sender.overallWpm + delta).coerceIn(MorseSender.MIN_WPM, MorseSender.MAX_WPM)
        // The characters can't be slower than the overall speed
        sender.characterWpm = maxOf(sender.characterWpm, sender.overallWpm)
        saveSpeeds()
    }

    fun changeCharacterSpeed(delta: Int) {
        sender.characterWpm = (sender.characterWpm + delta)
            .coerceIn(MorseSender.MIN_CHARACTER_WPM, MorseSender.MAX_WPM)
        sender.overallWpm = minOf(sender.overallWpm, sender.characterWpm)
        saveSpeeds()
    }

    private fun saveSpeeds() {
        _prefs.edit()
            .putInt(PREF_OVERALL_WPM, sender.overallWpm)
            .putInt(PREF_CHARACTER_WPM, sender.characterWpm)
            .apply()
    }

    fun saveStats() {
        _prefs.edit().putString(PREF_STATS, stats.encode()).apply()
    }

    private fun onPhase(newPhase: Phase, shown: String?) {
        _mainThreadHandler.post {
            phase = newPhase
            answer = if (enabled) shown else null
            onChange?.invoke()
        }
    }

    /** Loads any text this needs, so that the audio thread doesn't have to. */
    private fun prepare(material: Material) {
        when (material) {
            Material.SENTENCES -> _sentences
            Material.PHRASES -> _phrases
            else -> {}
        }
    }

    companion object {
        private const val PREF_OVERALL_WPM = "overall_wpm"
        private const val PREF_CHARACTER_WPM = "character_wpm"
        private const val PREF_MATERIAL = "material"
        private const val PREF_ALL_CHARACTERS = "all_characters"
        private const val PREF_STATS = "character_stats"
        private const val PREF_SENT = "sent_"
        private const val PREF_SEED = "_seed"
        private const val PREF_POSITION = "_position"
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
