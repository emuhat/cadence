package com.theslarty.cadence.media.morse

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

/** Speaks through the phone's text-to-speech engine. Stays silent if there isn't one. */
class SpokenAnswers(context: Context) : Speaker {

    @Volatile
    var volume = 1.0f

    @Volatile
    private var _ready = false

    // The utterance being spoken, so that a late callback for an old one is ignored
    @Volatile
    private var _current: String? = null
    private var _count = 0

    private val _tts: TextToSpeech

    override val busy
        get() = _current != null

    init {
        _tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configure()
            } else {
                Log.w("LIZARD", "No text-to-speech engine: $status")
            }
        }
    }

    private fun configure() {
        _tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        _tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) {}
            override fun onDone(id: String) = finished(id)
            override fun onStop(id: String, interrupted: Boolean) = finished(id)

            @Deprecated("Deprecated in Java")
            override fun onError(id: String) = finished(id)
            override fun onError(id: String, errorCode: Int) = finished(id)
        })
        _tts.setSpeechRate(SPEECH_RATE)
        val result = _tts.setLanguage(Locale.US)
        _ready = result >= TextToSpeech.LANG_AVAILABLE
        Log.i("LIZARD", "Text-to-speech ready: $_ready")
    }

    @Synchronized
    private fun finished(id: String) {
        if (id == _current) {
            _current = null
        }
    }

    @Synchronized
    override fun say(text: String) {
        if (!_ready) {
            return
        }
        val id = "answer${_count++}"
        _current = id
        val params = Bundle()
        params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
        Log.d("LIZARD", "Speaking: $text")
        if (_tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, id) != TextToSpeech.SUCCESS) {
            _current = null
        }
    }

    @Synchronized
    override fun stop() {
        if (_current != null) {
            _current = null
            _tts.stop()
        }
    }

    companion object {
        // A little slower than normal, to be clear outdoors
        private const val SPEECH_RATE = 0.85f
    }
}
