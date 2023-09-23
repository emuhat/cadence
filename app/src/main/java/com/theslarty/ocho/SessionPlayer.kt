package com.theslarty.ocho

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
import java.io.File

class SessionPlayer
{
    class Notifications {
        var onPlaySong: ((Song) -> Unit)? = null
    }

    private var _customHandler: CustomHandler
    private var _handlerThread: HandlerThread
    private var _mainThreadHandler: Handler
    private var _metronome: Metronome

    // MAIN THREAD stuff
    var _context : Context
    private var _observers = mutableListOf<Notifications>()

    // SONG THREAD stuff
    private lateinit var _mediaPlayer: MediaPlayer
    private lateinit var _tickPlayer: MediaPlayer

    companion object
    {
        private const val PLAY_SONG_COMMAND = 0
        private const val START_METRONOME_COMMAND = 1
    }

    class CustomHandler(owner: SessionPlayer, looper: Looper): Handler(looper) {

        var _owner = owner

        override fun handleMessage(msg: Message) {
            super.handleMessage(msg)
//            Log.d("LIZARD", "Inside thread handle message " + msg.what)

            if (msg.what == PLAY_SONG_COMMAND)
            {
                _owner.playSongInThread(msg.obj as Song)
            }
        }
    }

    private fun initMediaStuffInThread() {
        Log.d("LIZARD", "initMediaStuff()")
        _mediaPlayer = MediaPlayer()

    }

    private fun playSongInThread(song: Song) {
        Log.d("LIZARD", " ply song in thread " + song.filename)

        val file: File = File(song.filename)
        val uri: Uri = Uri.fromFile(file)

        val playbackParams = PlaybackParams()
//        playbackParams.setSpeed(2.0f)

        try {
            _mediaPlayer.apply {

                if(isPlaying()){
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
        }
        catch(e: IllegalStateException)
        {
            Log.d("LIZARD", e.cause.toString())
        }
    }

    fun addObserver(notifications: Notifications)
    {
        _observers.add(notifications)
    }

    constructor(context: Context) {
        Log.d("LIZARD", "primary constructor")
        _context = context

        _metronome = Metronome(_context)

        _mainThreadHandler = Handler()

        var owner = this
        _handlerThread = HandlerThread("").apply {
            start()
            _customHandler = CustomHandler(owner, looper)
//            _metronomeHandler = Handler(looper)

            // Make the thread init everything that needs to be initialized there
            _customHandler.post(object : Runnable {
                override fun run () {
                    Log.d("LIZARD", "Init all the stuff in thread")

                    owner.initMediaStuffInThread()
                }
            })
        }
    }

    fun playSong(song: Song) {
        Log.d("LIZARD", "PlaySong yo!!! " + song.title)

        _customHandler.obtainMessage().also { msg ->
            msg.what = PLAY_SONG_COMMAND
            msg.obj = song
            _customHandler.sendMessage(msg)
        }

        _observers.forEach {
            if (it.onPlaySong != null)
            {
                it.onPlaySong?.let { it(song) }
            }
        }
    }

    fun startMetronome() {
        _metronome.start()
    }
}
