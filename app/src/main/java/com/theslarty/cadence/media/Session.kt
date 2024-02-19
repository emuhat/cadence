package com.theslarty.cadence.media

import android.util.Log
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.song.ClickerSpec
import com.theslarty.cadence.types.song.SongAndClickerSpec
import com.theslarty.cadence.types.song.SongSpec
import java.util.Random

class Session(private var _cadence: Float? = null) {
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

    val initialVolumeLevel = 100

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

    fun getFirstSpec(): SongAndClickerSpec? {
        if (_runMode) return randomSpecWithCadence(_cadence)
        return _curSpec
    }

    fun getNextSpec(): SongAndClickerSpec? {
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
        return specWithOptions(randSong, true, true, cadence, null, null, null)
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
                specWithOptions(curSongID, true, true, cadence, null, null, startPlaySec)
            val nextSongSpec = specWithOptions(nextSongID, true, true, cadence, null, null, null)

            val session = Session(cadence)
            session.setActiveSpec(curSongSpec)
            session.setNextSpec(nextSongSpec)
            return session
        }

        fun singleSongSessionWithOptions(
            id: SongID,
            applyStartTransition: Boolean = true,
            applyEndTransition: Boolean = true,
            clickerBPM: Float? = null,
            clickerPlayForSec: Float? = null,
            playStartOffset: Float? = null,
        ): Session {
            val spec = specWithOptions(
                id,
                applyStartTransition,
                applyEndTransition,
                null,
                clickerBPM,
                clickerPlayForSec,
                playStartOffset
            )
            var session = Session()
            session.setActiveSpec(spec)
            return session
        }

        private fun specWithOptions(
            id: SongID,
            applyStartTransition: Boolean,
            applyEndTransition: Boolean,
            targetBPM: Float?,
            clickerBPM: Float?,
            clickerPlayForSec: Float?,
            playStartOffset: Float?,
        ): SongAndClickerSpec {

            val db = DataManager.shared.db
            var clickerSpec: ClickerSpec? = null

            val songSpec = SongSpec(
                id,
                db.getFilenameForSongID(id),
                db.getDurationForSongID(id),
                if (applyStartTransition) db.getStartOffsetForSongID(id) else 0.0f,
                if (applyStartTransition) db.getPrerollLengthForSongID(id) else 0.0f,
                if (applyStartTransition) db.isPrerollFadeEnabledForSongID(id) else false,
                if (applyEndTransition) db.getEndOffsetForSongID(id) else db.getDurationForSongID(id),
                if (applyEndTransition) db.getPostrollLengthForSongID(id) else 0.0f,
                if (applyEndTransition) db.isPostrollFadeEnabledForSongID(id) else false,
                db.getTrackLoudnessForSongID(id),
                db.getBPMForSongID(id),
                targetBPM,
                playStartOffset
            )

            if (clickerBPM != null) {
                clickerSpec = ClickerSpec(clickerBPM)
                if (clickerPlayForSec != null) {
                    clickerSpec.playForSec = clickerPlayForSec
                }
            }

            return SongAndClickerSpec(songSpec, clickerSpec)
        }

    }
}
