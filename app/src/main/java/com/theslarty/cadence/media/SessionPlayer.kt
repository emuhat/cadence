package com.theslarty.cadence.media

import android.content.Context
import android.os.Handler
import android.util.Log
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Session
import com.theslarty.cadence.types.SongID
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.Condition
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.thread
import kotlin.concurrent.withLock

class SessionPlayer(ctx: Context) {

    // These are externally visible, best-effort dealies for UI consumption
    var curState: State = State.STOPPED
    var curPos = 0.0f

    var playLog = PlayLog()

    private var _session: Session? = null

    private var _observers = mutableListOf<Notifications>()
    private var _mainThreadHandler: Handler

    // Mutex and condition variable used when the player thread is waiting for a play signal
    private val _playLock: ReentrantLock
    private val _playCondition: Condition

    private var _shouldTransitionTo = AtomicInteger(-1)

    private var _seekToPosUpdate = AtomicReference<Float?>(null)
    private var _speedScalarUpdate = AtomicReference<Float?>(null)

    private var _mixer: Mixer? = null

    enum class State {
        STOPPED, PAUSED, PLAYING
    }

    class Notifications {
        var onSongStarted: ((SongID) -> Unit)? = null
        var onPosChanged: ((Float) -> Unit)? = null
        var onStateChanged: ((State) -> Unit)? = null
    }

    init {
        _mainThreadHandler = Handler()

        _playLock = ReentrantLock()
        _playCondition = _playLock.newCondition()

        // This thread is always running
        thread(start = true) {
            PT_mainLoop()
        }
    }

    private fun UT_startPlaying() {
        _playLock.withLock {
            _playCondition.signal()
        }
    }

    private fun UT_updateState(newState: State) {
        Log.d("LIZARD", "UT_updateState to $newState")
        curState = newState
        _observers.forEach {
            if (it.onStateChanged != null) {
                it.onStateChanged?.let { it(curState) }
            }
        }
        Log.d("LIZARD", "UT_updateState END")
    }

    private fun UT_updatePosition(newPos: Float) {
        curPos = newPos
        _observers.forEach {
            if (it.onPosChanged != null) {
                it.onPosChanged?.let { it(curPos) }
            }
        }
    }

    private fun PT_shutdownMixerIfExists() {
        Log.d("LIZARD", "Session Player PT_shutdownMixerIfExists")

        if (_mixer != null) {
            _mixer!!.release()
            _mixer = null
        }
    }

    private fun PT_createMixer() {
        Log.d("LIZARD", "Session Player PT_createMixer")

        if (_mixer == null) {
            _mixer = Mixer()
        }
    }

    private fun PT_prepareSongForNextPlay() {

        if (_session == null) {
            return
        }

        // TODO this is not thread safe... we're accessing _session from a PT method
        // Need to handle this in the loader thread?
        var playSpec = _session!!.playSpec

        if (playSpec == null) {
            return
        }

        Log.d(
            "LIZARD",
            "Session Player PT_prepareSongForNextPlay " + DataManager.shared.db.getTitleForSongID(
                playSpec.id
            )
        )

        _mixer!!.loadSongFromPlaySpec(playSpec, _session!!.bpm)
    }

    private fun PT_startPlayingNextSong() {
        Log.d("LIZARD", "Session Player PT_startPlayingNextSong")
    }

    private fun PT_mainLoop() {
        Log.d("LIZARD", "Session Player thread")
        while (true) {

            try {

                // We're stopped. Wait for the condition variable to trigger
                Log.d("LIZARD", "Session Player wait for play command")
                PT_waitForPlayCommand()
                Log.d("LIZARD", "Session Player GOT play command")

                // At this point... either we need to unpause, or re-init and start something
                var isPaused = false  // ... if the mixer exists and is currently paused
                // isPaused = mixer && mixer->isPaused()
                if (isPaused) {
                    // do stuff to unpause it
                } else {
                    // at this point, either:
                    // 1. The mixer doesn't exist
                    // 2. It does exist, but is NOT paused. (Either playing or stopped or something)
                    // Eventually we can check if the mixer exists and we just need to restart it
                    // but right now, we can just recreate it from scratch and then start playing.
                    PT_shutdownMixerIfExists()
                    PT_createMixer()
                    PT_prepareSongForNextPlay()
                    PT_startPlayingNextSong()
                }

                // We're playing now (we hope), so update the external state
                Log.d("LIZARD", "Session Player update play state to PLAYING")
                PT_updateState(State.PLAYING)

                // reset the state transition request
                _shouldTransitionTo.set(-1)

                // This is the main play loop... play until we either get a transition request, or we run out of data
                var shouldPause = false
                Log.d("LIZARD", "Session Player main play loop")
                var finished = false
                while (!finished) {

                    val shouldTransitionTo = _shouldTransitionTo.get()
                    if (shouldTransitionTo != State.PLAYING.ordinal && shouldTransitionTo != -1) {
                        Log.d("LIZARD", " interrupted!!!!!!!")
                        shouldPause = (shouldTransitionTo == State.PAUSED.ordinal)
                        break   // kick out of the loop
                    }

                    PT_handlePossibleSeek()
                    PT_handlePossibleSpeedChange()

                    // this is all fake right now...
                    finished = _mixer!!.pumpIt()
//                    PT_updatePosition(i.toFloat() * 0.1f)
                }

                Log.d("LIZARD", "Session Player out of loop")

                // Out of the loop now. Reset the transition thinger.
                _shouldTransitionTo.set(-1)

                // OK, so we got kicked out by a request to pause
                if (shouldPause) {
                    // ... do the pause thing. Mixer better exist at this point.
                    // mixer->pause()
                    PT_updateState(State.PAUSED)
                    continue
                }

                // Either we ran out of data, or we got asked to stop.
                // We're done playing, so transition back into STOPPED
                // mixer->reset()
                // mixer = null
                Log.d("LIZARD", "Session Player update state to STOPPED")
                _session = null
                PT_shutdownMixerIfExists()
                PT_updateState(State.STOPPED)
                Log.d("LIZARD", "Session Player update state to STOPPED END")

            } catch (e: Exception) {
                Log.d("LIZARD", "Session Player Main Loop ... exception!!!")
            } finally {
                Log.d("LIZARD", "Session Player Main Loop ... finally!!!")
            }
        }
    }

    private fun PT_updatePosition(newPos: Float) {
        _mainThreadHandler.post(object : Runnable {
            override fun run() {
                UT_updatePosition(newPos)
            }
        })
    }

    private fun PT_updateState(newState: State) {
        Log.d("LIZARD", "PT_updateState to $newState")
        _mainThreadHandler.post(object : Runnable {
            override fun run() {
                UT_updateState(newState)
            }
        })
    }

    private fun PT_waitForPlayCommand() {
        Log.d("LIZARD", "Session Player waiting for play...")
        _playLock.withLock {
            _playCondition.await()
        }
    }

    private fun PT_handlePossibleSeek() {
        var seekToPos = _seekToPosUpdate.getAndSet(null)
        if (seekToPos != null) {
            _mixer!!.seekTo(seekToPos)
        }
    }

    private fun PT_handlePossibleSpeedChange() {
        var speedScalar = _speedScalarUpdate.getAndSet(null)
        if (speedScalar != null) {
            _mixer!!.setSpeedScalar(speedScalar)
        }
    }


//    class SessionPlayerThreadGuts(looper: Looper) : Handler(looper) {
//        private val _playLock: ReentrantLock
//        private val _playCondition: Condition
//        private var _mixer: Mixer? = null
//        @Volatile private var _shouldStop = false
//
//        init {
//            _playLock = ReentrantLock()
//            _playCondition = _playLock.newCondition()
//
//            // Make the thread init everything that needs to be initialized there
//            post(object : Runnable {
//                override fun run() {
//                    PT_mainLoop()
//                }
//            })
//        }
//
//        fun UT_setSpeedScalar(speedScalar: Float) {
//            // no-op for now
//        }
//
//        fun UT_startPlaying() {
//            _playLock.withLock {
//                _playCondition.signal()
//            }
//        }
//
//        fun PT_mainLoop() {
//            Log.d("LIZARD", "Session Player thread")
//            while (true) {
//                Log.d("LIZARD", "Session Player waiting for state change...")
//                PT_waitForPlay()
//                Log.d("LIZARD", "Session Player state changed!!!")
//
//                _mixer = Mixer()
//
//                val isPlaying = true
//                if (isPlaying) {
//                    PT_playAudio()
//                }
//            }
//        }
//
//        fun PT_playAudio() {
//            Log.d("LIZARD", "Session Player playing audio!!!!")
//
//            for (i in 0 until 5) {
//                Thread.sleep(1_000)
//                Log.d("LIZARD", " ... play")
//            }
//        }
//
//        fun PT_waitForPlay() {
//            _playLock.withLock {
//                _playCondition.await()
//            }
//        }
//    }

    fun stopPlaying() {
        if (curState != State.STOPPED) {
            _shouldTransitionTo.set(State.STOPPED.ordinal)
        }
    }

    fun pauseOrResume() {
        if (curState == State.PLAYING) {
            _shouldTransitionTo.set(State.PAUSED.ordinal)
        } else {
            UT_startPlaying()
        }
    }

    fun seekTo(pos: Float)
    {
        _seekToPosUpdate.set(pos)
    }

    fun playSession(session: Session) {
        Log.d("LIZARD", "PlaySession!!!")
        if (session.playSpec != null) {
            Log.d("LIZARD", "  startfrom ${session.playSpec!!.startFrom}")

        }
        if (session.bpm != null) {
            Log.d("LIZARD", "  bpm ${session.bpm}")
        }
        _session = session
        UT_startPlaying()
    }

    fun setSpeedScalar(speedScalar: Float) {
//        _guts.UT_setSpeedScalar(speedScalar)
        _speedScalarUpdate.set(speedScalar)
    }

    fun addObserver(notifications: Notifications) {
        _observers.add(notifications)
    }

    fun removeObserver(notifications: Notifications) {
        _observers.remove(notifications)
    }

    //
//    var _mixer = Mixer()
//
//    private var _playerThreadHandler: PlayerThreadHandler
//    private var _playerThread: HandlerThread
//    private var _mainThreadHandler: Handler
//
//    // MAIN THREAD stuff
//    var _context: Context

    //
//    // PLAYER THREAD stuff
//    var _session: Session? = null
//
//    val currentState get() = _curState
//
//    var playLog = PlayLog()
//
//    companion object {
//        private const val PLAY_SESSION_COMMAND = 0
//        private const val STOP_COMMAND = 1
//        private const val SEEK_COMMAND = 2
//        private const val PAUSE_OR_RESUME_COMMAND = 3
//    }
//
//    class PlayerThreadHandler(owner: SessionPlayer, looper: Looper) : Handler(looper) {
//        var _owner = owner
//        var _pollFreq_ms: Long = 250
//
//        init {
//            // Make the thread init everything that needs to be initialized there
//            post(object : Runnable {
//                override fun run() {
//                    _owner.initMediaStuffInThread()
//                }
//            })
//
//            post(object : Runnable {
//                override fun run() {
//                    postDelayed(this, _pollFreq_ms);
//                    _owner.pollPlayerStatus()
//                }
//            })
//        }
//
//        override fun handleMessage(msg: Message) {
//            super.handleMessage(msg)
//
//            if (msg.what == PLAY_SESSION_COMMAND) {
//                _owner.playSessionInThread(msg.obj as Session)
//            } else if (msg.what == STOP_COMMAND) {
//                _owner.stopInThread()
//            } else if (msg.what == SEEK_COMMAND) {
//                _owner.seekToInThread(msg.arg1)
//            } else if (msg.what == PAUSE_OR_RESUME_COMMAND) {
//                _owner.pauseOrResumeInThread()
//            }
//        }
//    }
//
//    fun setSpeedScalar(speedScalar: Float) {
//        _mixer.setSpeed(speedScalar)
//    }
//
//    private fun pauseOrResumeInThread() {
////        if (_mediaPlayer.isPlaying)
////        {
////            _mediaPlayer.pause()
////            updateCurStateInThread(State.PAUSED)
////        }
////        else
////        {
////            _mediaPlayer.start()
////            updateCurStateInThread(State.PLAYING)
////        }
//    }
//
//    private fun initMediaStuffInThread() {
////        _mediaPlayer = MediaPlayer()
////        _mediaPlayer.setOnCompletionListener(object: MediaPlayer.OnCompletionListener {
////            override fun onCompletion(p0: MediaPlayer?) {
////                _mediaPlayer.reset()
////                updateCurStateInThread(State.STOPPED)
////            }
////        })
//    }
//
//    private fun pollPlayerStatus() {
//    }
//
//    private fun stopInThread() {
//        updateCurStateInThread(State.STOPPED)
//
//        if (_session == null) {
//            return
//        }
//
//        _mixer.stop()
//
//        _session = null
//    }
//
//    private fun seekToInThread(pos: Int) {
//    }
//
    private fun playSessionInThread(session: Session) {
//        _session = session
//
//        var playSpec = session.playSpec!!
//        _mixer.play(playSpec, session.bpm)
//        updateCurStateInThread(State.PLAYING)
    }

    //

//
//    constructor(context: Context) {
//        Log.d("LIZARD", "primary constructor")
//        _context = context
//
//        _mainThreadHandler = Handler()
//
//        var owner = this
//        _playerThread = HandlerThread("").apply {
//            start()
//            _playerThreadHandler = PlayerThreadHandler(owner, looper)
//        }
//    }
//
//    fun playSession(session: Session) {
//        Log.d("LIZARD", "PlaySession!!!")
//
//        if (session.playSpec != null) {
//            val title = DataManager.shared.db.getTitleForSongID(session.playSpec!!.id)
//            playLog.addPlayLogMessage("*** playSession: " + title)
//        } else {
//            playLog.addPlayLogMessage("*** playSession (no song)")
//        }
//
//        _playerThreadHandler.obtainMessage().also { msg ->
//            msg.what = PLAY_SESSION_COMMAND
//            msg.obj = session
//            _playerThreadHandler.sendMessage(msg)
//        }
//    }
//
//    fun stopPlaying() {
//
//        playLog.addPlayLogMessage("stopPlaying")
//        _playerThreadHandler.obtainMessage().also { msg ->
//            msg.what = STOP_COMMAND
//            _playerThreadHandler.sendMessage(msg)
//        }
//    }
//
//    fun updateCurStateInThread(state: State) {
//        _mainThreadHandler.post(object : Runnable {
//            override fun run() {
//                _curState = state
//                _observers.forEach {
//                    if (it.onStateChanged != null) {
//                        it.onStateChanged?.let { it(_curState) }
//                    }
//                }
//            }
//        })
//    }
//
//    fun seekTo(pos: Float) {
//        _mixer.seekTo(pos)
//    }
//
//    fun pauseOrResume() {
//        _playerThreadHandler.obtainMessage().also { msg ->
//            msg.what = PAUSE_OR_RESUME_COMMAND
//            _playerThreadHandler.sendMessage(msg)
//        }
//    }
//
//    private fun updatePosInMainThread(pos: Float) {
//        _observers.forEach {
//            if (it.onPosChanged != null) {
//                it.onPosChanged?.let { it(pos) }
//            }
//        }
//    }
}
