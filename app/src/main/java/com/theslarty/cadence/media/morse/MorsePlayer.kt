package com.theslarty.cadence.media.morse

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.core.content.ContextCompat
import com.theslarty.cadence.session.LizardForegroundService
import com.theslarty.cadence.types.Settings
import kotlin.concurrent.thread

/**
 * Plays Morse practice on its own, when there's no run session to mix it into. Use from the main
 * thread only.
 *
 * [onInterrupted] is called when something else means it should stop, such as a phone call or the
 * headphones being disconnected.
 */
class MorsePlayer(
    private val context: Context,
    private val sender: MorseSender,
    private val onInterrupted: () -> Unit,
) {
    private class Playback {
        @Volatile
        var running = true
    }

    private val _audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    // "May duck" means music from another app keeps playing quietly underneath
    private val _focusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(_attributes)
            .setOnAudioFocusChangeListener { change ->
                val lost = change == AudioManager.AUDIOFOCUS_LOSS ||
                        change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                if (lost && playing) onInterrupted()
            }
            .build()

    private val _unpluggedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (playing) onInterrupted()
        }
    }

    private var _playback: Playback? = null

    val playing
        get() = _playback != null

    /** Returns false if the phone won't allow it, for example during a call. */
    fun start(): Boolean {
        if (playing) return true
        val granted = _audioManager.requestAudioFocus(_focusRequest)
        if (granted != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false

        val playback = Playback()
        _playback = playback
        context.registerReceiver(
            _unpluggedReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        )
        ContextCompat.startForegroundService(context, serviceIntent())
        sender.reset()
        thread(start = true, name = "MorsePlayer") { play(playback) }
        return true
    }

    fun stop(keepService: Boolean) {
        val playback = _playback ?: return
        playback.running = false
        _playback = null
        context.unregisterReceiver(_unpluggedReceiver)
        _audioManager.abandonAudioFocusRequest(_focusRequest)
        if (!keepService) {
            context.stopService(serviceIntent())
        }
    }

    private fun serviceIntent() = Intent(context, LizardForegroundService::class.java)

    private fun play(playback: Playback) {
        val rate = Settings.supportedSampleRate
        val minBytes = AudioTrack.getMinBufferSize(
            rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(_attributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBytes, FRAMES * 4))
            .build()

        val mix = FloatArray(FRAMES * Settings.supportedChannelCount)
        val out = ShortArray(mix.size)
        track.play()
        while (playback.running) {
            mix.fill(0.0f)
            sender.mixInto(mix, FRAMES)
            for (i in mix.indices) {
                out[i] = (mix[i].coerceIn(-1.0f, 1.0f) * 32767.0f).toInt().toShort()
            }
            if (track.write(out, 0, out.size) < 0) break
        }
        track.pause()
        track.flush()
        track.release()
    }

    companion object {
        private const val FRAMES = 1024
    }
}
