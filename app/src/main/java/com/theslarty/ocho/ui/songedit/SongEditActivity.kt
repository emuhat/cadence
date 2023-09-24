package com.theslarty.ocho.ui.songedit

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.slider.Slider
import com.theslarty.ocho.core.DataManager
import com.theslarty.ocho.R
import com.theslarty.ocho.core.Song
import kotlin.math.roundToInt


class SongEditActivity : AppCompatActivity() {
    private var _song: Song? = null
    private lateinit var bpmSlider: Slider
    private lateinit var posSlider: Slider
    private lateinit var bpmText: TextView
    private lateinit var playbackPosition: TextView
    private lateinit var playbackDuration: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_song_edit)

        _song = DataManager.shared.db.songById(intent.getIntExtra("songid", -1))
        if (_song == null) {
            return
        }

        val song = _song!!
        supportActionBar!!.title = song.title

        playbackPosition = findViewById<TextView>(R.id.playback_position)
        playbackPosition.text = "0:00"

        playbackDuration = findViewById<TextView>(R.id.playback_duration)

        var minutes = (song.duration / 60.0f).toInt()
        var seconds = song.duration - (minutes * 60).toFloat()
        playbackDuration.text =
            minutes.toString() + ":" + seconds.toInt().toString().padStart(2, '0')

        val titleView = findViewById<TextView>(R.id.text_title)
        titleView.text = song.title

        val artistView = findViewById<TextView>(R.id.text_artist)
        artistView.text = song.artist

        val albumView = findViewById<TextView>(R.id.text_album)
        albumView.text = song.album

        posSlider = findViewById<Slider>(R.id.pos_slider)
        posSlider.valueFrom = 0.0f
        posSlider.valueTo = song.duration

        bpmText = findViewById<TextView>(R.id.bpm_text_id)

        val playButton = findViewById<Button>(R.id.play_button)
        playButton.setOnClickListener(View.OnClickListener {
            DataManager.shared.sessionPlayer.playSong(song)
        })

        val startButton = findViewById<Button>(R.id.start_button)
        startButton.setOnClickListener(View.OnClickListener {
            DataManager.shared.sessionPlayer.metronome.play()
        })

        val endButton = findViewById<Button>(R.id.end_button)
        endButton.setOnClickListener(View.OnClickListener {
            DataManager.shared.sessionPlayer.metronome.stop()
        })

        val tapButton = findViewById<Button>(R.id.tap_button)
        tapButton.setOnClickListener(View.OnClickListener {
            val myIntent = Intent(this, TapBPMActivity::class.java)
            startActivityForResult(myIntent, 1)
        })

        bpmSlider = findViewById<Slider>(R.id.bpm_slider)
        bpmSlider.addOnChangeListener { slider, value, fromUser ->
            DataManager.shared.sessionPlayer.metronome.setBPM(value.toInt())
            bpmText.text = "BPM " + value
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 1 && resultCode == Activity.RESULT_OK && data != null) {
            val result = data!!.getFloatExtra("bpm", 150.0f)
            bpmSlider.value = result
            DataManager.shared.sessionPlayer.metronome.setBPM(bpmSlider.value.toInt())
            bpmText.text = "BPM " + result
        }
    }

}
