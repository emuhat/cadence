package com.theslarty.cadence.ui.headcopy

import android.content.res.ColorStateList
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.databinding.ActivityDrillBinding
import com.theslarty.cadence.media.morse.MorseTone
import com.theslarty.cadence.media.morse.Practice
import com.theslarty.cadence.types.Settings

/** Plays one character at a time and measures how long it takes to tap the right key. */
class DrillActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDrillBinding
    private val trainer get() = DataManager.shared.sessionPlayer.morse
    // Not the trainer's own, which belongs to the audio thread
    private val _practice by lazy { Practice(trainer.stats, { "" }) }
    private val _handler = Handler(Looper.getMainLooper())
    private val _keys = mutableMapOf<Char, Button>()

    private var _running = false
    private var _track: AudioTrack? = null

    // The character waiting for an answer, or null between characters
    private var _waitingFor: Char? = null
    private var _soundEndsAt = 0L
    private var _timeoutsInARow = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DataManager.initIfNeeded(this)
        binding = ActivityDrillBinding.inflate(layoutInflater)
        setContentView(binding.root)

        buildKeys()
        binding.drillStartStop.setOnClickListener { if (_running) stop() else start() }
        stop()
    }

    override fun onStop() {
        stop()
        super.onStop()
    }

    private fun buildKeys() {
        val rows = if (trainer.allCharacters) {
            listOf("1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnm?/")
        } else {
            listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        }
        val density = resources.displayMetrics.density
        for (row in rows) {
            val rowView = LinearLayout(this)
            rowView.weightSum = 10f
            rowView.gravity = android.view.Gravity.CENTER
            for (c in row) {
                val key = Button(this)
                key.text = c.uppercase()
                key.textSize = 20f
                key.setTextColor(ContextCompat.getColor(this, R.color.white))
                key.minWidth = 0
                key.minimumWidth = 0
                key.setPadding(0, 0, 0, 0)
                key.setOnClickListener { answered(c) }
                val params = LinearLayout.LayoutParams(0, (64 * density).toInt(), 1f)
                val margin = (2 * density).toInt()
                params.setMargins(margin, 0, margin, 0)
                rowView.addView(key, params)
                _keys[c] = key
            }
            binding.drillKeys.addView(rowView)
        }
    }

    private fun start() {
        _running = true
        _timeoutsInARow = 0
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        binding.drillStartStop.text = "Stop"
        binding.drillResult.text = ""
        updateStats()
        _handler.postDelayed({ playNext() }, NEXT_DELAY_MS)
    }

    private fun stop() {
        _running = false
        _waitingFor = null
        _handler.removeCallbacksAndMessages(null)
        releaseTrack()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        colorKeys()
        binding.drillStartStop.text = "Start"
        binding.drillResult.text = "Tap what you hear"
        updateStats()
    }

    private fun playNext() {
        colorKeys()
        binding.drillResult.text = ""
        val c = _practice.nextCharacter(trainer.allCharacters)
        _waitingFor = c
        _soundEndsAt = SystemClock.elapsedRealtime() + play(c)
        _handler.postDelayed({ timedOut() }, _soundEndsAt - SystemClock.elapsedRealtime() + TIMEOUT_MS)
    }

    private fun answered(tapped: Char) {
        val c = _waitingFor ?: return
        _timeoutsInARow = 0
        if (tapped != c) {
            missed(c, tapped)
            return
        }

        // Answering before the last dit has finished counts as instant
        val ms = (SystemClock.elapsedRealtime() - _soundEndsAt).coerceAtLeast(0)
        trainer.stats.recordRight(c, ms)
        finishCharacter()
        colorKey(c, R.color.npc_green)
        binding.drillResult.text = "${c.uppercase()}  ${formatSecs(ms)}"
        _handler.postDelayed({ playNext() }, NEXT_DELAY_MS)
    }

    private fun timedOut() {
        val c = _waitingFor ?: return
        _timeoutsInARow++
        if (_timeoutsInARow >= MAX_TIMEOUTS) {
            // Nobody's there, so don't count it
            stop()
            return
        }
        missed(c, null)
    }

    /** Shows the right answer and plays it again, so the sound goes with the letter. */
    private fun missed(c: Char, tapped: Char?) {
        trainer.stats.recordMiss(c)
        finishCharacter()
        tapped?.let { colorKey(it, R.color.crayola) }
        colorKey(c, R.color.npc_green)
        binding.drillResult.text = "It was ${c.uppercase()}"
        _handler.postDelayed({
            val soundMs = play(c)
            _handler.postDelayed({ playNext() }, soundMs + AFTER_MISS_MS)
        }, REPLAY_DELAY_MS)
    }

    private fun finishCharacter() {
        _waitingFor = null
        _handler.removeCallbacksAndMessages(null)
        trainer.saveStats()
        updateStats()
    }

    /** Starts playing a character and returns how long it lasts. */
    private fun play(c: Char): Long {
        releaseTrack()
        val rate = Settings.supportedSampleRate
        val samples = MorseTone.renderCharacter(c, trainer.characterWpm)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
        track.write(samples, 0, samples.size)
        track.play()
        _track = track
        return samples.size * 1000L / rate
    }

    private fun releaseTrack() {
        _track?.release()
        _track = null
    }

    private fun colorKeys() = _keys.keys.forEach { colorKey(it, R.color.npc_blue) }

    private fun colorKey(c: Char, color: Int) {
        _keys[c]?.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, color))
    }

    private fun updateStats() {
        val weakest = trainer.stats.weakest(5)
        binding.drillStats.text = if (weakest.isEmpty()) {
            "Your slowest characters will show up here"
        } else {
            "Needs work: " + weakest.joinToString("   ") { (c, ms) ->
                "${c.uppercase()} ${ms?.let(::formatSecs) ?: "missed"}"
            }
        }
    }

    private fun formatSecs(ms: Long) = "%.1fs".format(ms / 1000.0)

    companion object {
        private const val NEXT_DELAY_MS = 600L
        private const val REPLAY_DELAY_MS = 500L
        private const val AFTER_MISS_MS = 1000L
        private const val TIMEOUT_MS = 5000L
        private const val MAX_TIMEOUTS = 3
    }
}
