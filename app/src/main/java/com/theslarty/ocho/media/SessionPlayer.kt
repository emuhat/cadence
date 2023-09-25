package com.theslarty.ocho.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Message
import android.util.Log
import com.theslarty.ocho.core.Song
import java.io.File

class SessionPlayer {
    class Notifications {
        var onSongStarted: ((Song) -> Unit)? = null
        var onPosChanged: ((Float) -> Unit)? = null
    }

    var metronome: Metronome

    private var _playerThreadHandler: PlayerThreadHandler
    private var _playerThread: HandlerThread
    private var _mainThreadHandler: Handler

    // MAIN THREAD stuff
    var _context: Context
    private var _observers = mutableListOf<Notifications>()

    // SONG THREAD stuff
    private lateinit var _mediaPlayer: MediaPlayer

    companion object {
        private const val PLAY_SONG_COMMAND = 0
        private const val STOP_COMMAND = 1
    }

    class PlayerThreadHandler(owner: SessionPlayer, looper: Looper) : Handler(looper) {

        var _owner = owner

        var _pollFreq_ms: Long = 250

        init {
            // Make the thread init everything that needs to be initialized there
            post(object : Runnable {
                override fun run() {
                    _owner.initMediaStuffInThread()
                }
            })

            post(object : Runnable {
                override fun run() {
                    postDelayed(this, _pollFreq_ms);
                    _owner.pollPlayerStatus()
                }
            })
        }

        override fun handleMessage(msg: Message) {
            super.handleMessage(msg)

            if (msg.what == PLAY_SONG_COMMAND) {
                _owner.playSongInThread(msg.obj as Song)
            } else if (msg.what == STOP_COMMAND) {
                _owner.stopInThread()
            }
        }
    }

    private fun initMediaStuffInThread() {
        _mediaPlayer = MediaPlayer()
    }

    private fun pollPlayerStatus() {
        if (_mediaPlayer == null) {
            return
        }

        try {
            if (_mediaPlayer.isPlaying()) {
                var bob = _mediaPlayer.getCurrentPosition()

                _mainThreadHandler.post(object : Runnable {
                    override fun run() {
                        updatePosInMainThread(bob.toFloat() / 1000.0f)
                    }
                })
            }
        } catch (e: Exception) {
//            Log.d("LIZARD", "exception getting current state")
        }
    }

    private fun stopInThread() {
        try {
            _mediaPlayer.apply {
                if (isPlaying()) {
                    stop()
                }
            }
        } catch (e: IllegalStateException) {
            Log.d("LIZARD", e.cause.toString())
        }
    }

    private fun playSongInThread(song: Song) {
        val file: File = File(song.filename)
        val uri: Uri = Uri.fromFile(file)

        val playbackParams = PlaybackParams()
//        playbackParams.setSpeed(2.0f)

        try {
            _mediaPlayer.apply {

                if (isPlaying()) {
                    stop()
                }

                reset()
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(_context, uri)
                prepare()
                setPlaybackParams(playbackParams)
                start()
            }
        } catch (e: IllegalStateException) {
            Log.d("LIZARD", e.cause.toString())
        }
    }

    fun addObserver(notifications: Notifications) {
        _observers.add(notifications)
    }

    fun removeObserver(notifications: Notifications) {
        _observers.remove(notifications)
    }

    constructor(context: Context) {
        Log.d("LIZARD", "primary constructor")
        _context = context

        metronome = Metronome()

        _mainThreadHandler = Handler()

        var owner = this
        _playerThread = HandlerThread("").apply {
            start()
            _playerThreadHandler = PlayerThreadHandler(owner, looper)
        }
    }

    fun playSong(song: Song) {
        Log.d("LIZARD", "PlaySong yo!!! " + song.title)

        _playerThreadHandler.obtainMessage().also { msg ->
            msg.what = PLAY_SONG_COMMAND
            msg.obj = song
            _playerThreadHandler.sendMessage(msg)
        }

        _observers.forEach {
            if (it.onSongStarted != null) {
                it.onSongStarted?.let { it(song) }
            }
        }
    }

    fun stopPlaying() {
        _playerThreadHandler.obtainMessage().also { msg ->
            msg.what = STOP_COMMAND
            _playerThreadHandler.sendMessage(msg)
        }

//        _observers.forEach {
//            if (it.onSongStarted != null) {
//                it.onSongStarted?.let { it(song) }
//            }
//        }
    }

    private fun updatePosInMainThread(pos: Float) {
        _observers.forEach {
            if (it.onPosChanged != null) {
                it.onPosChanged?.let { it(pos) }
            }
        }
    }
}
