package com.theslarty.cadence.media

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.core.VolumeUtils
import com.theslarty.cadence.media.morse.MorseTrainer
import com.theslarty.cadence.media.session.SessionInterface
import com.theslarty.cadence.session.LizardForegroundService
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.id.PlayedSessionID
import com.theslarty.cadence.types.id.PlayedSongID
import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.playlog.PlayEventType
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
    private var _curState: State = State.STOPPED
    private var _curPos = 0.0f
    private var _curSong: SongID? = null
    private var _curVolume = 100
    private var _curCadence: Float? = null
    private var _curPlayedSessionID: PlayedSessionID? = null
    private var _curPlayedSongID: PlayedSongID? = null
    private val _context = ctx

    val morse = MorseTrainer(ctx)

    val curState
        get() = _curState

    val curPos
        get() = _curPos

    val curSong
        get() = _curSong

    val curVolume
        get() = _curVolume

    val curCadence
        get() = _curCadence

    // (Should be) owned and accessed exclusively by the LOAD thread
    private var _session: SessionInterface? = null

    val session: SessionInterface?
        get() = _session

    val runSessionID: RunSessionID
        get() = _session!!.runSessionID!!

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

    // TODO May want include state here too
    class ParamUpdateRequest {
        var newPos: Float? = null
        var newSpeed: Float? = null
        var newCadence: Float? = null
        var newVolume: Int? = null
    }

    // Atomic ref used to convey update requests to the player thread
    private var _playParamsUpdate = AtomicReference<ParamUpdateRequest?>(null)

    // Atomic ref used to convey state change requests to the player thread. Might want to move this
    // into the ParamUpdateRequest at some point, but at the moment it's a bit snowflakey
    private var _shouldTransitionStateTo = AtomicInteger(-1)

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

    fun hasSession(): Boolean {
        return _session != null
    }

    fun setVolumeLevel(value: Int) {
        _curVolume = value.coerceIn(0, 100)  // best effort
        updateMorseVolume()
        MT_requestParamUpdate({ x: ParamUpdateRequest -> x.newVolume = value })
    }

    // The mixer looks after the Morse itself, but the spoken answers don't go through it
    private fun updateMorseVolume() {
        morse.setSessionVolume(VolumeUtils.toLogarithmicScale(_curVolume.toFloat() * 0.01f))
    }

    fun isCurrentlyPlayingSession(): Boolean {
        return hasSession() && _curState == State.PLAYING
    }

    fun isCurrentlyPlayingRunSession(): Boolean {
        return hasSession() && _curState == State.PLAYING && _session!!.runSessionID != null
    }

    fun stopPlaying() {
        if (_curState == State.STOPPED) {
            return
        }

        morse.sessionStopped()
        stopService()   // might not be running, but just in case
        requestTransitionTo(State.STOPPED)
        _curSong = null      // should we let the player stop first??
        _session = null
        _curPlayedSessionID = null
        _curPlayedSongID = null
    }

    fun pauseOrResume() {
        if (_curState == State.PLAYING) {
            requestTransitionTo(State.PAUSED)
        } else {
            MT_startPlaying()
        }
    }

    fun seekTo(pos: Float) {
        MT_requestParamUpdate({ x: ParamUpdateRequest -> x.newPos = pos })
    }

    fun playSession(session: SessionInterface?) {
        if (session == null) {
            _session = null
            return
        }

        Log.d("LIZARD", "PlaySession!!!")
        _session = session
        // Every session starts with just the music
        morse.stop(keepService = _session!!.runSessionID != null)
        _curVolume = _session!!.initialVolumeLevel
        updateMorseVolume()
        _curCadence = _session!!.initialCadence
        _curPlayedSessionID = if (_session!!.enablePlayLogging) {
            DataManager.shared.db.logPlayedSession(_session!!.runSessionID)
        } else {
            null
        }

        if (_session!!.runSessionID != null) {
            startService()
        }

        MT_startPlaying()
    }

    fun setSpeedScalar(speedScalar: Float) {
        MT_requestParamUpdate({ x: ParamUpdateRequest -> x.newSpeed = speedScalar })
    }

    fun addObserver(notifications: Notifications) {
        _observers.add(notifications)
    }

    fun removeObserver(notifications: Notifications) {
        _observers.remove(notifications)
    }

    fun trySetCadence(newCadence: Float) {
        _curCadence = newCadence
        MT_requestParamUpdate({ x: ParamUpdateRequest -> x.newCadence = newCadence })
    }

    ////////////////////////////////////////////////////////////////////////////////////////
    // PRIVATE MAIN THREAD (MT) FUNCTIONS
    ////////////////////////////////////////////////////////////////////////////////////////

    private fun requestTransitionTo(newState: State) {
        _shouldTransitionStateTo.set(newState.ordinal)
    }

    private fun MT_requestParamUpdate(updateFunc: (ParamUpdateRequest) -> Unit) {
        do {
            // Get whatever is in the atomic ref currently
            var curParams = _playParamsUpdate.get()

            // If it was empty, make a new one
            if (curParams == null) {
                curParams = ParamUpdateRequest()
            }

            // Call the supplied lambda to do whatever update the caller wants, on top of whatever else may be there already
            updateFunc(curParams)

            // Now push it back into the atomic ref
            val oldVal = _playParamsUpdate.getAndSet(curParams)
        } while (oldVal == null)    // If we get back a null value, the play thread consumed it and we need to repeat
    }

    private fun MT_startPlaying() {
        _playLock.withLock {
            _playCondition.signal()
        }
    }

    private fun MT_updateState(newState: State) {
        Log.d("LIZARD", "UT_updateState to $newState")
        _curState = newState
        if (newState == State.STOPPED) {
            morse.sessionStopped()
        }
        _observers.forEach {
            if (it.onStateChanged != null) {
                it.onStateChanged?.let { it(_curState) }
            }
        }
    }

    private fun MT_updatePosition(newPos: Float) {
        _curPos = newPos
        _observers.forEach {
            if (it.onPosChanged != null) {
                it.onPosChanged?.let { it(_curPos) }
            }
        }
    }

    private fun MT_updateSong(newSong: SongID?) {
        _curSong = newSong
        Log.i("LIZARD", "MT_UpdateSong!!!!")
        if (_curSong != null) {
            _curPlayedSongID = _curPlayedSessionID?.let {
                DataManager.shared.db.logPlayedSong(it, _curSong!!)
            }
            _observers.forEach {
                if (it.onSongStarted != null) {
                    it.onSongStarted?.let { it(_curSong!!) }
                }
            }
        } else {
            _curPlayedSongID = null
        }
    }

    fun logEventOnCurrentSong(type: PlayEventType) {
        _curPlayedSongID?.let {
            DataManager.shared.db.logPlayEvent(it, type)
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

        assert(_session != null)
        if (_mixer == null) {
            _curVolume = _session!!.initialVolumeLevel
            morse.sender.reset()
            _mixer = Mixer(_curVolume, _curCadence, morse.sender, fun(newSong: SongID) {

                // Update anyone who cares that we have a new song
                PT_updateSong(newSong)

                // Now ask for another
                PT_requestNextSongBeLoaded()
            })
        }
    }

    private fun PT_prepareActiveSong() {

        // TODO this is not thread safe... we're accessing _session from a PT method
        val curSpec = _session!!.getFirstSpec()       // Need to handle this in the loader thread?
        if (curSpec == null) {
            return
        }

        var curSongAndClicker = Util_loadFromSpecs(curSpec, _mixer!!.targetCadence)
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
                _shouldTransitionStateTo.set(-1)

                // This is the main play loop... play until we either get a transition request, or we run out of data
                var shouldPause = false
                Log.d("LIZARD", "Session Player main play loop")
                var finished = false
                while (!finished) {

                    val shouldTransitionTo = _shouldTransitionStateTo.get()
                    if (shouldTransitionTo != State.PLAYING.ordinal && shouldTransitionTo != -1) {
                        Log.d("LIZARD", " interrupted!!!!!!!")
                        shouldPause = (shouldTransitionTo == State.PAUSED.ordinal)
                        break   // kick out of the loop
                    }

                    val shouldKeepPlaying = PT_handlePossiblePlayParamsChange()
                    if (!shouldKeepPlaying) {
                        break   // kick out of the loop if a state transition asks us to
                    }

                    PT_handlePossibleLoadedNextSong()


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
                _shouldTransitionStateTo.set(-1)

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
                Log.d("LIZARD", "Session Player Main Loop ... exception!!! " + e.toString())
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
            _mixer!!.setNextSong(loadedSong.song)
        }
    }

    private fun PT_handlePossiblePlayParamsChange(): Boolean {

        var shouldKeepPlaying = true
        var oldVal = _playParamsUpdate.getAndSet(null)
        while (oldVal != null) {

            // Apply updates!!
            if (oldVal.newCadence != null) {
                _mixer!!.setCadence(oldVal.newCadence!!)
            }

            if (oldVal.newSpeed != null) {
                _mixer!!.setSpeedScalar(oldVal.newSpeed!!)
            }

            if (oldVal.newPos != null) {
                _mixer!!.seekTo(oldVal.newPos!!)
            }

            if (oldVal.newVolume != null) {
                _mixer!!.volumeLevel = oldVal.newVolume!!
            }

            // See if there's more
            oldVal = _playParamsUpdate.getAndSet(null)
        }

        return shouldKeepPlaying
    }

    ////////////////////////////////////////////////////////////////////////////////////////
    // PRIVATE LOAD THREAD (LT) FUNCTIONS
    ////////////////////////////////////////////////////////////////////////////////////////

    private fun LT_loadNextSong() {
        assert(_session != null)

        var nextSpec = _session!!.getNextSpec()
        if (nextSpec != null) {
            var nextSongAndClicker = Util_loadFromSpecs(nextSpec, _curCadence)
            if (nextSongAndClicker != null && nextSongAndClicker!!.song != null) {
                _loadedNextSong.set(SongAndCadence(nextSongAndClicker!!.song!!, _curCadence))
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
            targetBPM: Float?,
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
                    stretchySong = StretchySong(spec.songSpec!!, targetBPM)
                }

                return SongAndClicker(stretchySong, clicker)

            } catch (e: Exception) {
                // fall through
            }

            return null
        }
    }

    ////////////////////////////////////////////////////////////////////////////////////////
    // SERVICE CONTROL FUNCTIONS
    ////////////////////////////////////////////////////////////////////////////////////////

    private fun isServiceRunning(): Boolean {
        val manager = _context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        for (service in manager.getRunningServices(Int.MAX_VALUE)) {
            if (LizardForegroundService::class.java.name == service.service.className) {
                return true
            }
        }
        return false
    }

    private fun startService() {
        if (isServiceRunning()) {
            return
        }

        val serviceIntent = Intent(_context, LizardForegroundService::class.java)
        ContextCompat.startForegroundService(_context, serviceIntent)
        val toast = Toast.makeText(_context, "STARTING", Toast.LENGTH_SHORT) // in Activity
        toast.show()
    }

    private fun stopService() {
        if (!isServiceRunning()) {
            return
        }

        val serviceIntent = Intent(_context, LizardForegroundService::class.java)
        _context.stopService(serviceIntent)
        val toast = Toast.makeText(_context, "STOPPING", Toast.LENGTH_SHORT) // in Activity
        toast.show()
    }
}
