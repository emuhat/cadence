package com.theslarty.cadence.media

import android.content.Context
import android.os.Handler
import android.util.Log
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.song.SongAndClicker
import com.theslarty.cadence.types.song.SongAndClickerSpec
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.Condition
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.thread
import kotlin.concurrent.withLock

class SessionPlayer(ctx: Context) {

    // Types
    data class SongAndCadence(val song: StretchySong, val cadence: Float?) {}

    enum class State {
        STOPPED, PAUSED, PLAYING
    }

    class Notifications {
        var onSongStarted: ((SongID) -> Unit)? = null
        var onPosChanged: ((Float) -> Unit)? = null
        var onStateChanged: ((State) -> Unit)? = null
    }

    // These are externally visible, best-effort dealies for UI consumption
    var curState: State = State.STOPPED
    var curPos = 0.0f
    var curSong: SongID? = null

    // (Should be) owned and accessed exclusively by the LOAD thread
    private var _session: Session? = null

    var session: Session? = _session
        get() = _session

    // (Should be) owned and accessed exclusively by the PLAY thread
    private var _mixer: Mixer? = null

    // Accessed exclusively by the MAIN thread.
    private var _observers = mutableListOf<Notifications>()
    private var _mainThreadHandler: Handler

    // Mutex and condition variable used when the player thread is waiting for a play signal
    private val _playLock: ReentrantLock
    private val _playCondition: Condition

    // Mutex and condition variable used when the player thread is waiting for a play signal
    private val _loadLock: ReentrantLock
    private val _loadCondition: Condition

    // Written by the LOAD thread. Cleared by the PLAY thread.
    private var _loadedNextSong = AtomicReference<SongAndCadence>(null)

    private var _shouldTransitionTo = AtomicInteger(-1)
    private var _seekToPosUpdate = AtomicReference<Float?>(null)
    private var _speedScalarUpdate = AtomicReference<Float?>(null)
    private var _cadenceUpdate = AtomicReference<Float?>(null)

    init {
        _mainThreadHandler = Handler()

        _playLock = ReentrantLock()
        _playCondition = _playLock.newCondition()

        _loadLock = ReentrantLock()
        _loadCondition = _loadLock.newCondition()

        // Play thread -- always running
        thread(start = true) {
            PT_mainLoop()
        }

        // Load thread -- always running
        thread(start = true) {
            LT_mainLoop()
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////
    // PUBLIC INTERFACE
    ////////////////////////////////////////////////////////////////////////////////////////

    fun isCurrentlyPlayingSession(): Boolean {
        return session != null && curState == State.PLAYING
    }

    fun stopPlaying() {
        if (curState != State.STOPPED) {
            _shouldTransitionTo.set(State.STOPPED.ordinal)
            curSong = null      // should we let the player stop first??
        }
    }

    fun pauseOrResume() {
        if (curState == State.PLAYING) {
            _shouldTransitionTo.set(State.PAUSED.ordinal)
        } else {
            MT_startPlaying()
        }
    }

    fun seekTo(pos: Float) {
        _seekToPosUpdate.set(pos)
    }

    fun playSession(session: Session?) {
        if (session == null) {
            _session = null
            return
        }

        Log.d("LIZARD", "PlaySession!!!")
        _session = session
        MT_startPlaying()
    }

    fun setSpeedScalar(speedScalar: Float) {
        _speedScalarUpdate.set(speedScalar)
    }

    fun addObserver(notifications: Notifications) {
        _observers.add(notifications)
    }

    fun removeObserver(notifications: Notifications) {
        _observers.remove(notifications)
    }

    fun trySetCadence(newCadence: Float) {
        if (_session == null) return
        _session!!.setCadence(newCadence)
        _cadenceUpdate.set(newCadence)
    }

    ////////////////////////////////////////////////////////////////////////////////////////
    // PRIVATE MAIN THREAD (MT) FUNCTIONS
    ////////////////////////////////////////////////////////////////////////////////////////

    private fun MT_startPlaying() {
        _playLock.withLock {
            _playCondition.signal()
        }
    }

    private fun MT_updateState(newState: State) {
        Log.d("LIZARD", "UT_updateState to $newState")
        curState = newState
        _observers.forEach {
            if (it.onStateChanged != null) {
                it.onStateChanged?.let { it(curState) }
            }
        }
    }

    private fun MT_updatePosition(newPos: Float) {
        curPos = newPos
        _observers.forEach {
            if (it.onPosChanged != null) {
                it.onPosChanged?.let { it(curPos) }
            }
        }
    }

    private fun MT_updateSong(newSong: SongID?) {
        curSong = newSong
        Log.i("LIZARD", "MT_UpdateSong!!!!")
        if (curSong != null) {
            _observers.forEach {
                if (it.onSongStarted != null) {
                    it.onSongStarted?.let { it(curSong!!) }
                }
            }
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////
    // PRIVATE PLAY THREAD (PT) FUNCTIONS
    ////////////////////////////////////////////////////////////////////////////////////////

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
            _mixer = Mixer(fun(newSong: SongID) {

                // Update anyone who cares that we have a new song
                PT_updateSong(newSong)

                // Now ask for another
                PT_requestNextSongBeLoaded()
            })
        }
    }

    private fun PT_prepareActiveSong() {

        // TODO this is not thread safe... we're accessing _session from a PT method
        var curSpec = _session!!.getFirstSpec()       // Need to handle this in the loader thread?
        if (curSpec == null) {
            return
        }

        var curSongAndClicker = Util_loadFromSpecs(curSpec)
        if (curSongAndClicker != null) {
            _mixer!!.setPrimarySongAndClicker(curSongAndClicker)
        }
    }

    private fun PT_requestNextSongBeLoaded() {
        _loadLock.withLock {
            _loadCondition.signal()
        }
    }

    private fun PT_mainLoop() {
        Log.d("LIZARD", "Session Player thread")
        while (true) {

            try {

                // We're stopped. Wait for the condition variable to trigger
                Log.d("LIZARD", "Session Player Play wait for play command")
                PT_waitForPlayCommand()
                assert(_session != null)
                Log.d("LIZARD", "Session Player Play GOT play command")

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
                    PT_prepareActiveSong()          // TODO still not thread safe
                    PT_requestNextSongBeLoaded()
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

                    PT_handlePossibleLoadedNextSong()
                    PT_handlePossibleSeek()
                    PT_handlePossibleSpeedChange()
                    PT_handlePossibleCadenceChange()

                    // write some frames
                    val (a, b) = _mixer!!.pumpIt()
                    finished = a

                    // convert frames -> seconds for display
                    val position =
                        (b.toDouble() / Settings.supportedSampleRate.toDouble()).toFloat()
                    PT_updatePosition(position)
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
                MT_updatePosition(newPos)
            }
        })
    }

    private fun PT_updateSong(newSong: SongID?) {
        _mainThreadHandler.post(object : Runnable {
            override fun run() {
                MT_updateSong(newSong)
            }
        })
    }

    private fun PT_updateState(newState: State) {
        Log.d("LIZARD", "PT_updateState to $newState")
        _mainThreadHandler.post(object : Runnable {
            override fun run() {
                MT_updateState(newState)
            }
        })
    }

    private fun PT_waitForPlayCommand() {
        Log.d("LIZARD", "Session Player waiting for play...")
        _playLock.withLock {
            _playCondition.await()
        }
    }

    private fun PT_handlePossibleLoadedNextSong() {

        // If a song has been loaded, set it as the next song
        if (_loadedNextSong.get() != null) {
            val loadedSong = _loadedNextSong.getAndSet(null)        // reset to null
            _mixer!!.setNextSong(loadedSong.song, loadedSong.cadence)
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

    private fun PT_handlePossibleCadenceChange() {
        var cadence = _cadenceUpdate.getAndSet(null)
        if (_cadenceUpdate != null && cadence != null) {
            _mixer!!.setCadence(cadence)
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////
    // PRIVATE LOAD THREAD (LT) FUNCTIONS
    ////////////////////////////////////////////////////////////////////////////////////////

    private fun LT_loadNextSong() {
        assert(_session != null)

        var nextSpec = _session!!.getNextSpec()       // Need to handle this in the loader thread?
        if (nextSpec != null) {
            var nextSongAndClicker = Util_loadFromSpecs(nextSpec)
            if (nextSongAndClicker != null && nextSongAndClicker!!.song != null) {
                _loadedNextSong.set(SongAndCadence(nextSongAndClicker!!.song!!, _session!!.cadence))
            }
        }
    }

    private fun LT_mainLoop() {
        Log.d("LIZARD", "Session Player LOAD::: thread")
        while (true) {

            try {

                // We're stopped. Wait for the condition variable to trigger
                Log.d("LIZARD", "Session Player LOAD::: wait for load command")
                LT_waitForLoadCommand()

                // Got a load command... load the song
                Log.d("LIZARD", "Session Player LOAD::: GOT load command... loading!")
                LT_loadNextSong()
                Log.d("LIZARD", "Session Player LOAD::: Done loading.")

            } catch (e: Exception) {
                Log.d("LIZARD", "Session Player Load Main Loop ... exception!!!")
            }
        }
    }

    private fun LT_waitForLoadCommand() {
        _loadLock.withLock {
            _loadCondition.await()
        }
    }

    companion object {
        fun Util_loadFromSpecs(
            spec: SongAndClickerSpec,
        ): SongAndClicker? {

            try {

                if (spec.songSpec != null) {
                    Log.d(
                        "LIZARD", "  loadSongFromPlaySpec  startfrom ${spec.songSpec!!.startOffset}"
                    )
                }

                var clicker: Clicker? = null
                if (spec.clickerSpec != null && spec.songSpec != null) {
                    spec.clickerSpec!!.prerollLength = spec.songSpec!!.prerollLength
                    clicker = Clicker(spec.clickerSpec!!)
                }

                var stretchySong: StretchySong? = null
                if (spec.songSpec != null) {
                    stretchySong = StretchySong(spec.songSpec!!)
                }

                return SongAndClicker(stretchySong, clicker)

            } catch (e: Exception) {
                // fall through
            }

            return null
        }
    }
}
