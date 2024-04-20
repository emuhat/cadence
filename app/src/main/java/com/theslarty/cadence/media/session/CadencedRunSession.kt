package com.theslarty.cadence.media.session

import android.util.Log
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.id.CategoryID
import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.songsource.SongsourceEntryType
import com.theslarty.cadence.types.song.SongAndClickerSpec
import java.util.Random

class CadencedRunSession(runSessionID: RunSessionID) : SessionInterface {

    override val initialVolumeLevel = 100
    override val initialCadence = Settings.defaultBPM
    override val runSessionID = RunSessionID(42)

    private var _numActiveSongs: Int
    private var _rand = Random()
    private var _runSessionID = runSessionID
    private var _catList: List<CategoryID>? = null
    private var _songsourceEntryType = SongsourceEntryType.EVERYTHING

    init {
        val db = DataManager.shared.db

        // Grab the session data
        val sessionData = db.getRunSessionDataForID(_runSessionID)
        assert(sessionData != null)

        // Grab the songsource
        val songsource = db.getSongsourceByID(sessionData!!.songsourceID)
        assert(songsource != null)

        // Grab all the entries
        val songsourceEntries = db.getEntriesForSongsource(songsource!!.id)
        if (!songsourceEntries.isEmpty()) {

            // Grab the first entry (for now)
            val firstEntry = songsourceEntries[0]
            _songsourceEntryType = firstEntry.type
            if (firstEntry.type == SongsourceEntryType.INCLUDED_CATEGORIES) {
                _catList = firstEntry.catList
            }
            if (firstEntry.type == SongsourceEntryType.EXCLUDED_CATEGORIES) {
                _catList = firstEntry.catList
            }
        }

        _numActiveSongs = db.numActiveSongs(_songsourceEntryType, _catList)
        Log.d("LIZARD", "_numActiveSongs = $_numActiveSongs")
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
        val songList = db.randomActiveSongList(_songsourceEntryType, _catList, randOffset, 1)
        if (songList.isEmpty()) {
            return null
        }

        // TODO this is where the cool PDF functions would go
        val randSong = songList[0]
        return SessionHelpers.specWithOptions(randSong, true, true, null, null, null)
    }
}
