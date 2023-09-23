package com.theslarty.ocho.ui.songedit

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.findNavController
import com.theslarty.ocho.DataManager
import com.theslarty.ocho.R
import com.theslarty.ocho.Song

class SongEditActivity : AppCompatActivity() {
    private var _song : Song? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_song_edit)

        _song = DataManager.shared.db.songById(intent.getIntExtra("songid", -1))
        if (_song == null)
        {
            return
        }

        val song = _song!!
        supportActionBar!!.title = song.title

        val titleView = findViewById<TextView>(R.id.text_title)
        titleView.text = song.title

        val artistView = findViewById<TextView>(R.id.text_artist)
        artistView.text = song.artist

        val albumView = findViewById<TextView>(R.id.text_album)
        albumView.text = song.album
    }
}
