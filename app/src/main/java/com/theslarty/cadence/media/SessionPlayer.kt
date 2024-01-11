package com.theslarty.cadence.media

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Message
import android.util.Log
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Session
import com.theslarty.cadence.types.SongID
import java.util.concurrent.CyclicBarrier

class SessionPlayer {

    enum class State {
        STOPPED, PLAYING, PAUSED
    }

    class Notifications {
        var onSongStarted: ((SongID) -> Unit)? = null
        var onPosChanged: ((Float) -> Unit)? = null
        var onStateChanged: ((State) -> Unit)? = null
    }

    var _mixer = Mixer()

    private var _playerThreadHandler: PlayerThreadHandler
    private var _playerThread: HandlerThread
    private var _mainThreadHandler: Handler

    // MAIN THREAD stuff
    var _context: Context
    private var _observers = mutableListOf<Notifications>()
    var _curState: State = State.STOPPED

    // PLAYER THREAD stuff
    var _session: Session? = null

    val currentState get() = _curState

    var playLog = PlayLog()

    companion object {
        private const val PLAY_SESSION_COMMAND = 0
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

            if (msg.what == PLAY_SESSION_COMMAND) {
                _owner.playSessionInThread(msg.obj as Session)
            } else if (msg.what == STOP_COMMAND) {
                _owner.stopInThread()
            } else if (msg.what == SEEK_COMMAND) {
                _owner.seekToInThread(msg.arg1)
            } else if (msg.what == PAUSE_OR_RESUME_COMMAND) {
                _owner.pauseOrResumeInThread()
            }
        }
    }

    fun setSpeedScalar(speedScalar: Float) {
        _mixer.setSpeed(speedScalar)
    }

    private fun pauseOrResumeInThread() {
//        if (_mediaPlayer.isPlaying)
//        {
//            _mediaPlayer.pause()
//            updateCurStateInThread(State.PAUSED)
//        }
//        else
//        {
//            _mediaPlayer.start()
//            updateCurStateInThread(State.PLAYING)
//        }
    }

    private fun initMediaStuffInThread() {
//        _mediaPlayer = MediaPlayer()
//        _mediaPlayer.setOnCompletionListener(object: MediaPlayer.OnCompletionListener {
//            override fun onCompletion(p0: MediaPlayer?) {
//                _mediaPlayer.reset()
//                updateCurStateInThread(State.STOPPED)
//            }
//        })
    }

    private fun pollPlayerStatus() {
    }

    private fun stopInThread() {
        updateCurStateInThread(State.STOPPED)

        if (_session == null) {
            return
        }

        _mixer.stop()

        _session = null
    }

    private fun seekToInThread(pos: Int) {
    }

    private fun playSessionInThread(session: Session) {
        _session = session

        var playSpec = session.playSpec!!
        var barrier = CyclicBarrier(2)
        _mixer.play(playSpec, session.bpm, barrier)
        barrier.await()
        updateCurStateInThread(State.PLAYING)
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

        _mainThreadHandler = Handler()

        var owner = this
        _playerThread = HandlerThread("").apply {
            start()
            _playerThreadHandler = PlayerThreadHandler(owner, looper)
        }
    }

    fun playSession(session: Session) {
        Log.d("LIZARD", "PlaySession!!!")

        if (session.playSpec != null) {
            val title = DataManager.shared.db.getTitleForSongID(session.playSpec!!.id)
            playLog.addPlayLogMessage("*** playSession: " + title)
        } else {
            playLog.addPlayLogMessage("*** playSession (no song)")
        }

        _playerThreadHandler.obtainMessage().also { msg ->
            msg.what = PLAY_SESSION_COMMAND
            msg.obj = session
            _playerThreadHandler.sendMessage(msg)
        }
    }

    fun stopPlaying() {

        playLog.addPlayLogMessage("stopPlaying")
        _playerThreadHandler.obtainMessage().also { msg ->
            msg.what = STOP_COMMAND
            _playerThreadHandler.sendMessage(msg)
        }
    }

    fun updateCurStateInThread(state: State) {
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
        _mixer.seekTo(pos)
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
