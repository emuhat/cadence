package com.theslarty.cadence.ui.playlist_editor

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.id.PlaylistID
import com.theslarty.cadence.types.song.SongFilter
import com.theslarty.cadence.ui.songlist.SongListFragment
import com.theslarty.cadence.ui.songs.SongsFragment


class PlaylistAddSongsActivity : AppCompatActivity() {
    companion object {
        var PLAYLIST_ID = "playlistID"
    }

    private lateinit var _songsFragment: SongsFragment
    private var _playlistID: PlaylistID? = null
    private var _playlistName: String? = null
//    private lateinit var _displayEntries: MutableList<DisplayedEntry>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_playlist_add_songs)

        if (intent.hasExtra(PLAYLIST_ID)) {
            _playlistID = PlaylistID(intent.getIntExtra(PLAYLIST_ID, -1))
            _playlistName = DataManager.shared.db.getPlaylistNameByID(_playlistID!!)
        }

        supportActionBar!!.title = "Add Songs"

        val _songsFragment = SongListFragment()
        val bundle = Bundle()
        bundle.putSerializable(SongListFragment.SONG_FILTER, SongFilter.ACTIVE)
        bundle.putSerializable(SongListFragment.ADD_MORE_SONGS_MODE, true)
        bundle.putSerializable(
            SongListFragment.PLAYLIST_ID,
            _playlistID!!.value
        )   // hopefully doesn't crash
        _songsFragment.setArguments(bundle)

        val fragmentManager = supportFragmentManager
        val transaction = fragmentManager.beginTransaction()
        transaction.add(R.id.fragment_container, _songsFragment)
        transaction.commit()
    }
}
