package com.theslarty.ocho.ui.songedit

import android.media.MediaPlayer
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.findNavController
import com.google.android.material.slider.Slider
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

        val playButton = findViewById<Button>(R.id.play_button)
        playButton.setOnClickListener(View.OnClickListener {
            DataManager.shared.sessionPlayer.playSong(song)
        })

        val startButton = findViewById<Button>(R.id.start_button)
        startButton.setOnClickListener(View.OnClickListener {
            DataManager.shared.sessionPlayer.metronome.start()
        })

        val endButton = findViewById<Button>(R.id.end_button)
        endButton.setOnClickListener(View.OnClickListener {
            DataManager.shared.sessionPlayer.metronome.stop()
        })

        val bpmSlider = findViewById<Slider>(R.id.bpm_slider)
        bpmSlider.addOnChangeListener { slider, value, fromUser ->
            DataManager.shared.sessionPlayer.metronome.setBPM(value.toInt())
        }
    }
}
