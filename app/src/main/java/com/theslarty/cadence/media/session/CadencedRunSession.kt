package com.theslarty.cadence.media.session

import android.util.Log
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.song.SongAndClickerSpec
import java.util.Random

class CadencedRunSession : SessionInterface {

    override val initialVolumeLevel = 100
    override val initialCadence = Settings.defaultBPM
    override val runSessionID = RunSessionID(42)

    private var _numActiveSongs: Int
    private var _rand = Random()

    init {
        val db = DataManager.shared.db

        _numActiveSongs = db.numActiveSongs()
    }

    override fun getFirstSpec(): SongAndClickerSpec? {
        return randomSongSpec()
    }

    override fun getNextSpec(): SongAndClickerSpec? {
        return randomSongSpec()
    }

    fun randomSongSpec(): SongAndClickerSpec? {
        val db = DataManager.shared.db

        val randOffset = _rand.nextInt(_numActiveSongs)

        Log.i("LIZARD", "randOffset = $randOffset (of $_numActiveSongs)")
        val songList = db.randomActiveSongList(randOffset, 1)
        if (songList.isEmpty()) {
            return null
        }

        // TODO this is where the cool PDF functions would go
        val randSong = songList[0]
        return SessionHelpers.specWithOptions(randSong, true, true, null, null, null)
    }
}
