package com.theslarty.cadence.media.session

import android.util.Log
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.song.ClickerSpec
import com.theslarty.cadence.types.song.SongAndClickerSpec
import com.theslarty.cadence.types.song.SongSpec
import java.util.Random

class Session(private var _cadence: Float? = null) : SessionInterface {

    override val initialVolumeLevel = 100
    override val initialCadence = Settings.defaultCadence

    private var _runMode = false
    private var _numActiveSongs: Int
    private var _curSpec: SongAndClickerSpec? = null
    private var _nextSpec: SongAndClickerSpec? = null
    private var _rand = Random()

    var cadence: Float?
        get() = _cadence
        set(value) {
            if (value != null) {
                _cadence = value.coerceIn(Settings.minBPM, Settings.maxBPM)
            } else {
                _cadence = null
            }
        }

    init {
        val db = DataManager.shared.db

        _numActiveSongs = db.numActiveSongs()

        Log.i("LIZARD", "$_numActiveSongs = _numActiveSongs")
    }

    fun setActiveSpec(spec: SongAndClickerSpec) {
        _curSpec = spec
    }

    fun setNextSpec(spec: SongAndClickerSpec) {
        _nextSpec = spec
    }

    fun setCadence(newCadence: Float) {
        _cadence = newCadence
    }

    override fun getFirstSpec(): SongAndClickerSpec? {
        if (_runMode) return randomSpecWithCadence(_cadence)
        return _curSpec
    }

    override fun getNextSpec(): SongAndClickerSpec? {
        if (_runMode) return randomSpecWithCadence(_cadence)
        return _nextSpec
    }

    fun randomSpecWithCadence(cadence: Float?): SongAndClickerSpec? {
        val db = DataManager.shared.db

        val randOffset = _rand.nextInt(_numActiveSongs)

        Log.i("LIZARD", "randOffset = $randOffset (of $_numActiveSongs)")
        val songList = db.randomActiveSongList(randOffset, 1)
        if (songList.isEmpty()) {
            return null
        }

        // TODO this is where the cool PDF functions would go
        val randSong = songList[0]
        return SessionHelpers.specWithOptions(randSong, true, true, cadence, null, null, null)
    }

    companion object {

        fun runModeSession(cadence: Float): Session? {
            val session = Session(cadence)
            session._runMode = true
            return session
        }

        fun awesomeDemoSession(curSongID: SongID, nextSongID: SongID): Session? {
            val db = DataManager.shared.db

            val curSongBPM = db.getBPMForSongID(curSongID)
            if (curSongBPM.bpm == null) {
                return null
            }

            val nextSongBPM = db.getBPMForSongID(nextSongID)
            if (nextSongBPM.bpm == null) {
                return null
            }

            val cadence = Settings.defaultCadence
            val startPlaySec = db.getEndOffsetForSongID(curSongID) - 5.0123f

            val curSongSpec =
                SessionHelpers.specWithOptions(curSongID, true, true, cadence, null, null, startPlaySec)
            val nextSongSpec = SessionHelpers.specWithOptions(nextSongID, true, true, cadence, null, null, null)

            val session = Session(cadence)
            session.setActiveSpec(curSongSpec)
            session.setNextSpec(nextSongSpec)
            return session
        }

    }
}
