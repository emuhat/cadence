package com.theslarty.cadence.media.session

import android.util.Log
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.id.CategoryID
import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.id.SongIDAndDuration
import com.theslarty.cadence.types.song.SongAndClickerSpec
import com.theslarty.cadence.types.superlist.SuperlistEntryType
import java.util.Random

class CadencedRunSession(runSessionID: RunSessionID) : SessionInterface {

    override val initialVolumeLevel: Int
    override val initialCadence: Float?
    override val runSessionID = RunSessionID(42)
    override val enablePlayLogging: Boolean

    private var _numActiveSongs: Int
    private var _rand = Random()
    private var _runSessionID = runSessionID
    private var _catList: List<CategoryID>? = null
    private var _superlistEntryType = SuperlistEntryType.EVERYTHING

    private var _playlistEntries: MutableList<SongIDAndDuration> = mutableListOf()
    private var _playlistPos = 0
    private var _shuffle = false
    private var _loop = false

    init {
        val db = DataManager.shared.db

        // Grab the session data
        val sessionData = db.getRunSessionDataForID(_runSessionID)
        assert(sessionData != null)

        initialCadence = sessionData!!.initialBPM
        initialVolumeLevel = sessionData.startingVolume
        enablePlayLogging = sessionData.enablePlayLogging

        // Grab the superlist
        val superlist = db.getSuperlistByID(sessionData.superlistID)
        assert(superlist != null)

        // Grab all the entries
        val superlistEntries = db.getEntriesForSuperlist(superlist!!.id)
        if (!superlistEntries.isEmpty()) {

            // Grab the first entry (for now)
            val firstEntry = superlistEntries[0]
            _superlistEntryType = firstEntry.type
            if (_superlistEntryType == SuperlistEntryType.INCLUDED_CATEGORIES || _superlistEntryType == SuperlistEntryType.EXCLUDED_CATEGORIES) {
                _catList = firstEntry.catList
            } else if (_superlistEntryType == SuperlistEntryType.INCLUDED_PLAYLIST && firstEntry.playlistID != null) {
                _shuffle = firstEntry.shuffle
                _loop = firstEntry.loop
                val loaded = db.getSongsForPlaylist(firstEntry.playlistID!!).toMutableList()
                if (_shuffle) loaded.shuffle()
                _playlistEntries = loaded
            }
        }

        _numActiveSongs = db.numActiveSongs(_superlistEntryType, _catList)
        Log.d("LIZARD", "_numActiveSongs = $_numActiveSongs")
    }

    override fun getFirstSpec(): SongAndClickerSpec? {
        if (_superlistEntryType == SuperlistEntryType.INCLUDED_PLAYLIST) {
            return if (_playlistEntries.isEmpty()) null else songSpecWithSongID(_playlistEntries[0].songID)
        }

        // for all cases other than the playlist
        return randomSongSpec()
    }

    override fun getNextSpec(): SongAndClickerSpec? {

        if (_superlistEntryType == SuperlistEntryType.INCLUDED_PLAYLIST) {
            _playlistPos += 1
            if (_playlistPos >= _playlistEntries.size) {
                if (!_loop || _playlistEntries.isEmpty()) return null
                _playlistPos = 0
                if (_shuffle) _playlistEntries.shuffle()
            }
            return songSpecWithSongID(_playlistEntries[_playlistPos].songID)
        }

        // for all cases other than the playlist
        return randomSongSpec()
    }

    private fun randomSongSpec(): SongAndClickerSpec? {
        val db = DataManager.shared.db

        val randOffset = _rand.nextInt(_numActiveSongs)

        Log.i("LIZARD", "randOffset = $randOffset (of $_numActiveSongs)")
        val songList = db.randomActiveSongList(_superlistEntryType, _catList, randOffset, 1)
        if (songList.isEmpty()) {
            return null
        }

        // TODO this is where the cool PDF functions would go
        val randSong = songList[0]
        return songSpecWithSongID(randSong)
    }

    private fun songSpecWithSongID(songID: SongID): SongAndClickerSpec? {
        return SessionHelpers.specWithOptions(songID, true, true, null, null, null)
    }
}
