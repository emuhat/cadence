package com.theslarty.ocho.ui.songedit

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.theslarty.ocho.DataManager
import com.theslarty.ocho.R
import com.theslarty.ocho.Song

class SongEditActivity : AppCompatActivity() {
    private var _song : Song? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_song_edit)

        _song = DataManager.shared.db.songById(intent.getIntExtra("songid", -1))
        if (_song != null)
        {
            supportActionBar!!.title = _song!!.title
        }
    }
}
