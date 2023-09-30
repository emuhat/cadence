package com.theslarty.cadence.media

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
import com.theslarty.cadence.types.Song
import java.io.File
import java.util.concurrent.CyclicBarrier

class SessionPlayer {

    enum class State {
        STOPPED, PLAYING, PAUSED
    }

    class SongPackage(songArg: Song, bpmArg:Float?)
    {
        var song = songArg
        var bpm:Float? = bpmArg
    }

    class Notifications {
        var onSongStarted: ((Song) -> Unit)? = null
        var onPosChanged: ((Float) -> Unit)? = null
        var onStateChanged: ((State) -> Unit)? = null
    }

    var _metronome: Metronome
    var _decoder = Decoder()

    private var _playerThreadHandler: PlayerThreadHandler
    private var _playerThread: HandlerThread
    private var _mainThreadHandler: Handler

    // MAIN THREAD stuff
    var _context: Context
    private var _observers = mutableListOf<Notifications>()
    var _curState : State = State.STOPPED

    val currentState get() = _curState

    // SONG THREAD stuff
    private lateinit var _mediaPlayer: MediaPlayer

    companion object {
        private const val PLAY_SONG_COMMAND = 0
        private const val STOP_COMMAND = 1
        private const val SEEK_COMMAND = 2
        private const val PAUSE_OR_RESUME_COMMAND = 3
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
                _owner.playSongInThread(msg.obj as SongPackage)
            } else if (msg.what == STOP_COMMAND) {
                _owner.stopInThread()
            } else if (msg.what == SEEK_COMMAND) {
                _owner.seekToInThread(msg.arg1)
            } else if (msg.what == PAUSE_OR_RESUME_COMMAND) {
                _owner.pauseOrResumeInThread()
            }
        }
    }

    private fun pauseOrResumeInThread() {
        if (_mediaPlayer.isPlaying)
        {
            _mediaPlayer.pause()
            updateCurStateInThread(State.PAUSED)
        }
        else
        {
            _mediaPlayer.start()
            updateCurStateInThread(State.PLAYING)
        }
    }

    private fun initMediaStuffInThread() {
        _mediaPlayer = MediaPlayer()
        _mediaPlayer.setOnCompletionListener(object: MediaPlayer.OnCompletionListener {
            override fun onCompletion(p0: MediaPlayer?) {
                _mediaPlayer.reset()
                updateCurStateInThread(State.STOPPED)
            }
        })
    }

    private fun pollPlayerStatus() {
        if (_mediaPlayer == null) {
            return
        }

        try {
            if (_mediaPlayer.isPlaying()) {
                var curPos = _mediaPlayer.getCurrentPosition()

                _mainThreadHandler.post(object : Runnable {
                    override fun run() {
                        updatePosInMainThread(curPos.toFloat() / 1000.0f)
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
                updateCurStateInThread(State.STOPPED)
            }
        } catch (e: IllegalStateException) {
            Log.d("LIZARD", e.cause.toString())
        }
    }

    private fun seekToInThread(pos: Int) {
        try {
            _mediaPlayer.apply {
                seekTo(pos)
            }
        } catch (e: IllegalStateException) {
            Log.d("LIZARD", e.cause.toString())
        }
    }

    private fun playSongInThread(songPkg: SongPackage) {
        var song = songPkg.song
        val file: File = File(song.filename)
        val uri: Uri = Uri.fromFile(file)

        var barrier = CyclicBarrier(3)
        _decoder.play(song.filename, barrier)
        _metronome.play(barrier)
        barrier.await()
        return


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
                setPlaybackParams(playbackParams)
                prepare()

                if (song.startFrom > 0.0f)
                {
                    _mediaPlayer.seekTo((song.startFrom * 1000.0f).toInt())
                }

                if (songPkg.bpm != null)
                {
//                    _metronome.setBPM(songPkg.bpm!!)
//                    _metronome.play()
                }

                start()
                updateCurStateInThread(State.PLAYING)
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

        _metronome = Metronome()

        _mainThreadHandler = Handler()

        var owner = this
        _playerThread = HandlerThread("").apply {
            start()
            _playerThreadHandler = PlayerThreadHandler(owner, looper)
        }
    }

    fun playSong(song: Song, bpm:Float?) {

        if (bpm != null)
        {
            _metronome.setBPM(bpm)
        }

        Log.d("LIZARD", "PlaySong yo!!! " + song.title)

        _playerThreadHandler.obtainMessage().also { msg ->
            msg.what = PLAY_SONG_COMMAND
            msg.obj = SongPackage(song, bpm)
            _playerThreadHandler.sendMessage(msg)
        }

        // send the songstarted message (the actual state change comes from the thread)
        _observers.forEach {
            if (it.onSongStarted != null) {
                it.onSongStarted?.let { it(song) }
            }
        }
    }

    fun stopPlaying() {


        Log.d("LIZARD", "stopPlaying()")
        _decoder.reallyStop()


//        _playerThreadHandler.obtainMessage().also { msg ->
//            msg.what = STOP_COMMAND
//            _playerThreadHandler.sendMessage(msg)
//        }
    }

    fun updateCurStateInThread(state: State)
    {
        _mainThreadHandler.post(object : Runnable {
            override fun run() {
                _curState = state
                _observers.forEach {
                    if (it.onStateChanged != null) {
                        it.onStateChanged?.let { it(_curState) }
                    }
                }
            }
        })
    }

    fun seekTo(pos: Float) {
        _playerThreadHandler.obtainMessage().also { msg ->
            msg.what = SEEK_COMMAND
            msg.arg1 = (pos * 1000.0f).toInt()
            _playerThreadHandler.sendMessage(msg)
        }
    }

    fun pauseOrResume() {
        _playerThreadHandler.obtainMessage().also { msg ->
            msg.what = PAUSE_OR_RESUME_COMMAND
            _playerThreadHandler.sendMessage(msg)
        }
    }

    private fun updatePosInMainThread(pos: Float) {
        _observers.forEach {
            if (it.onPosChanged != null) {
                it.onPosChanged?.let { it(pos) }
            }
        }
    }
}
