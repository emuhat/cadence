package com.theslarty.cadence.media.session

import android.util.Log
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.id.CategoryID
import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.playlist.PlaylistEntryType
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
    private var _playlistEntryType = PlaylistEntryType.EVERYTHING

    init {
        val db = DataManager.shared.db

        // Grab the session data
        val sessionData = db.getRunSessionDataForID(_runSessionID)
        assert(sessionData != null)

        // Grab the playlist
        val playlist = db.getPlaylistByID(sessionData!!.playlistID)
        assert(playlist != null)

        // Grab all the entries
        val playlistEntries = db.getEntriesForPlaylist(playlist!!.id)
        if (!playlistEntries.isEmpty()) {

            // Grab the first entry (for now)
            val firstEntry = playlistEntries[0]
            _playlistEntryType = firstEntry.type
            if (firstEntry.type == PlaylistEntryType.INCLUDED_CATEGORIES) {
                _catList = firstEntry.catList
            }
            if (firstEntry.type == PlaylistEntryType.EXCLUDED_CATEGORIES) {
                _catList = firstEntry.catList
            }
        }

        _numActiveSongs = db.numActiveSongs(_playlistEntryType, _catList)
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
        val songList = db.randomActiveSongList(_playlistEntryType, _catList, randOffset, 1)
        if (songList.isEmpty()) {
            return null
        }

        // TODO this is where the cool PDF functions would go
        val randSong = songList[0]
        return SessionHelpers.specWithOptions(randSong, true, true, null, null, null)
    }
}
