package com.theslarty.cadence.media.session

import android.util.Log
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.song.SongAndClickerSpec
import java.util.Random

class CadencedMultiSongSession(private var _cadence: Float) : SessionInterface {

    override val initialVolumeLevel = 100
    override val initialCadence = Settings.defaultCadence

    private var _numActiveSongs: Int
    private var _curSpec: SongAndClickerSpec? = null
    private var _nextSpec: SongAndClickerSpec? = null
    private var _rand = Random()

    var cadence: Float
        get() = _cadence
        set(value) {
            _cadence = value.coerceIn(Settings.minBPM, Settings.maxBPM)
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

    override fun getFirstSpec(): SongAndClickerSpec? {
        return randomSpecWithCadence(_cadence)
    }

    override fun getNextSpec(): SongAndClickerSpec? {
        return randomSpecWithCadence(_cadence)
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
}
