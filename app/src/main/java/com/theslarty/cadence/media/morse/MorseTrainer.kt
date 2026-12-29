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

    private val _sentences by lazy {
        val lines = _context.assets.open(PASSAGES_ASSET).bufferedReader().use { it.readLines() }
        PassageDeck(
            lines.filter { it.isNotBlank() },
            seed = _prefs.getLong(PREF_SEED, Random.nextLong()),
            position = _prefs.getInt(PREF_POSITION, 0),
        )
    }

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
    private val _practice = Practice(stats, ::nextSentence, history = _history)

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
            field = value
            _prefs.edit().putString(PREF_MATERIAL, value.name).apply()
            sender.request(MorseSender.Request.SKIP)
        }

    /** Whether single characters include numbers, ? and /, as well as letters. */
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
        if (material == Material.SENTENCES) {
            _sentences      // load the text here, rather than on the audio thread
        }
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

    private fun nextSentence(): String {
        val sentence = _sentences.next()
        _prefs.edit()
            .putLong(PREF_SEED, _sentences.seed)
            .putInt(PREF_POSITION, _sentences.position)
            .apply()
        return sentence
    }

    companion object {
        private const val PASSAGES_ASSET = "morse_passages.txt"
        private const val PREF_OVERALL_WPM = "overall_wpm"
        private const val PREF_CHARACTER_WPM = "character_wpm"
        private const val PREF_MATERIAL = "material"
        private const val PREF_ALL_CHARACTERS = "all_characters"
        private const val PREF_STATS = "character_stats"
        private const val PREF_SENT = "sent_"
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
