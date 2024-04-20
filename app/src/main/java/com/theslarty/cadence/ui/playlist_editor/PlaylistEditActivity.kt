package com.theslarty.cadence.ui.playlist_editor

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.id.PlaylistID
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.ui.songlist.SongListFragment
import com.theslarty.cadence.ui.songs.SongsFragment


class PlaylistEditActivity : AppCompatActivity() {

    companion object {
        var PLAYLIST_ID = "playlistID"
    }

    private lateinit var _songsFragment: SongListFragment
    private lateinit var _playlistNameEdit: TextView
    private var _playlistID: PlaylistID? = null
    private var _playlistName: String? = null
//    private lateinit var _displayEntries: MutableList<DisplayedEntry>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_playlist_edit)

        if (intent.hasExtra(PLAYLIST_ID)) {
            _playlistID = PlaylistID(intent.getIntExtra(PLAYLIST_ID, -1))
            _playlistName = DataManager.shared.db.getPlaylistNameByID(_playlistID!!)
        }

        supportActionBar!!.title = if (_playlistID == null) "Create Playlist" else "Edit Playlist"

        _playlistNameEdit = findViewById(R.id.playlist_name)

        if (_playlistName != null) {
            _playlistNameEdit.text = _playlistName
        }

        _songsFragment = SongListFragment()
        val bundle = Bundle()
        if (_playlistID != null) {
            bundle.putSerializable(SongListFragment.PLAYLIST_ID, _playlistID!!.value)
            bundle.putSerializable(SongListFragment.EDIT_PLAYLIST_MODE, true)
        }
        _songsFragment.setArguments(bundle)

        val fragmentManager = supportFragmentManager
        val transaction = fragmentManager.beginTransaction()
        transaction.add(R.id.fragment_container, _songsFragment)
        transaction.commit()

        val fab = findViewById<FloatingActionButton>(R.id.add_fab)

        // For now only put the FAB on there if we have a playlist
        if (_playlistID == null) {
            fab.visibility = android.view.View.GONE
        }

        fab.setOnClickListener(View.OnClickListener {
            val myIntent = Intent(this, PlaylistAddSongsActivity::class.java)
            myIntent.putExtra(PlaylistAddSongsActivity.PLAYLIST_ID, _playlistID!!.value)
            startActivityForResult(myIntent, 0)
        })
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(
            if (_playlistID == null) R.menu.playlist_add_menu else R.menu.playlist_edit_menu, menu
        )
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.save -> savePlaylist()
//            R.id.delete -> maybeDeletePlaylist()
        }
        return super.onOptionsItemSelected(item)
    }

    private fun savePlaylist() {

        // First make sure we have a name
        val name = _playlistNameEdit.text.trim()
        if (name.isEmpty()) {
            Toast.makeText(this, "Need a name!!", Toast.LENGTH_LONG).show()
            return
        }

        // Then make sure we have some entries
//        if (_displayEntries.isEmpty()) {
//            Toast.makeText(this, "Need some entries!!", Toast.LENGTH_LONG).show()
//            return
//        }

        val db = DataManager.shared.db
        // we're editing, so we already have a playlist
        if (_playlistID != null) {
//            db.updatePlaylistWithEntries(
//                _playlistID!!, _playlistNameEdit.text.trim().toString(), mutableEntryList.toList()
//            )
        } else {
            Log.d("LIZARD", "Making new playlist!!!")
            db.createPlaylist(
                _playlistNameEdit.text.trim().toString()
            )
        }

        finish()
    }

}
