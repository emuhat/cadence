package com.theslarty.ocho.ui.songedit

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.slider.Slider
import com.google.android.material.slider.Slider.OnSliderTouchListener
import com.theslarty.ocho.R
import com.theslarty.ocho.core.DataManager
import com.theslarty.ocho.core.Song
import com.theslarty.ocho.media.SessionPlayer


class SongEditActivity : AppCompatActivity() {

    companion object {
        const val MIN_BPM = 50.0f
        const val MAX_BPM = 250.0f
    }

    private var _song: Song? = null
    private lateinit var _bpmSlider: Slider
    private lateinit var _posSlider: Slider
    private lateinit var _startFromSlider: Slider
    private lateinit var _endAtSlider: Slider
    private lateinit var _bpmText: TextView
    private lateinit var _playbackPosition: TextView
    private lateinit var _playbackDuration: TextView
    private lateinit var _playPauseButton: Button
    private var _mediaNotifications: SessionPlayer.Notifications? = null

    private fun isPlayingFromHere(): Boolean {
        var state = DataManager.shared.sessionPlayer.currentState
        return (state != SessionPlayer.State.STOPPED && _mediaNotifications != null)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_song_edit)

        _song = DataManager.shared.db.songById(intent.getIntExtra("songid", -1))
        if (_song == null) {
            return
        }

        val song = _song!!
        supportActionBar!!.title = song.title

        _playbackPosition = findViewById<TextView>(R.id.playback_position)
        _playbackPosition.text = "0:00"

        _playbackDuration = findViewById<TextView>(R.id.playback_duration)
        _playbackDuration.text = formatSongTime(song.duration)

        val titleView = findViewById<TextView>(R.id.text_title)
        titleView.text = song.title

        val artistView = findViewById<TextView>(R.id.text_artist)
        artistView.text = song.artist

        val albumView = findViewById<TextView>(R.id.text_album)
        albumView.text = song.album

        _posSlider = findViewById<Slider>(R.id.pos_slider)
        _posSlider.valueFrom = 0.0f
        _posSlider.valueTo = song.duration

        _startFromSlider = findViewById<Slider>(R.id.pos_start_from_slider)

        _posSlider.addOnSliderTouchListener(object : OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
            }

            override fun onStopTrackingTouch(slider: Slider) {
                if (isPlayingFromHere()) {
                    DataManager.shared.sessionPlayer.seekTo(slider.value)
                }
            }
        })

        _bpmText = findViewById<TextView>(R.id.bpm_text_id)
        _bpmSlider = findViewById<Slider>(R.id.bpm_slider)
        _bpmSlider.valueFrom = MIN_BPM
        _bpmSlider.valueTo = MAX_BPM
        _bpmSlider.addOnChangeListener { slider, value, fromUser ->
            if (fromUser) {
                setBPM(value)
            }
        }

        _playPauseButton = findViewById<Button>(R.id.play_button)
        _playPauseButton.setOnClickListener(View.OnClickListener {
            var state = DataManager.shared.sessionPlayer.currentState

            if (state == SessionPlayer.State.STOPPED) {
                startPlaying(0.0f)
            } else {
                pauseOrResume()
            }
        })

        val startButton = findViewById<Button>(R.id.start_button)
        startButton.setOnClickListener(View.OnClickListener {
//            stopPlaying()
//            startPlaying(_startFromSlider.value)
            DataManager.shared.sessionPlayer.metronome.play()
        })

        val endButton = findViewById<Button>(R.id.end_button)
        endButton.setOnClickListener(View.OnClickListener {
            DataManager.shared.sessionPlayer.metronome.stop()
//            stopPlaying()
        })

        val tapButton = findViewById<Button>(R.id.tap_button)
        tapButton.setOnClickListener(View.OnClickListener {
            val myIntent = Intent(this, TapBPMActivity::class.java)
            startActivityForResult(myIntent, 1)
        })

        findViewById<Button>(R.id.bpm_minus_button).setOnClickListener(View.OnClickListener {
            setBPM(_bpmSlider.value - 0.5f)
        })

        findViewById<Button>(R.id.bpm_plus_button).setOnClickListener(View.OnClickListener {
            setBPM(_bpmSlider.value + 0.5f)
        })

        findViewById<Button>(R.id.minus_5s_button).setOnClickListener(View.OnClickListener {
            seekBy(-5.0f)
        })

        findViewById<Button>(R.id.minus_1s_button).setOnClickListener(View.OnClickListener {
            seekBy(-1.0f)
        })

        findViewById<Button>(R.id.plus_1s_button).setOnClickListener(View.OnClickListener {
            seekBy(1.0f)
        })

        findViewById<Button>(R.id.plus_5s_button).setOnClickListener(View.OnClickListener {
            seekBy(5.0f)
        })
    }

    private fun startPlaying(startOffset: Float) {
        if (_song == null) {
            return
        }

        var songCopy = _song!!.clone()
        songCopy.startFrom = startOffset

        _mediaNotifications = SessionPlayer.Notifications()
//        notifications.onSongStarted = { song: Song ->
////            Log.d("LIZARD", "SONG STARTED PLAYING FROM FRAGMENT " + song.filename)
//            textView.text = song.title + " " + song.artist + " " + song.album
//        }

        Log.d("LIZARD", "starting the song... " + isPlayingFromHere())
//
        _mediaNotifications!!.onPosChanged = { pos: Float ->
            setPosInUI(pos)
        }

        _mediaNotifications!!.onStateChanged = { state: SessionPlayer.State ->
            if (state == SessionPlayer.State.PLAYING) {
                _playPauseButton.text = "Pause"
            } else {
                _playPauseButton.text = "Play"
                if (state == SessionPlayer.State.STOPPED) {
                    setPosInUI(0.0f)
                }
            }
        }

        DataManager.shared.sessionPlayer.apply {
            addObserver(_mediaNotifications!!)
            playSong(songCopy)
        }
    }

    private fun setPosInUI(pos: Float) {
        _posSlider.value = pos
        _playbackPosition.text = formatSongTime(pos)
    }

    private fun seekBy(amt: Float) {
        Log.d("LIZARD", "seek by " + amt)
        if (isPlayingFromHere()) {
            DataManager.shared.sessionPlayer.seekTo(_posSlider.value + amt)
        }
    }

    private fun formatSongTime(value: Float): String {
        var minutes = (value * (1.0 / 60.0f)).toInt()
        var seconds = value - (minutes * 60).toFloat()
        return minutes.toString() + ":" + seconds.toInt().toString().padStart(2, '0')
    }

    override fun onDestroy() {
        super.onDestroy()
        stopPlaying()
        DataManager.shared.sessionPlayer.metronome.stop()
    }

    fun stopPlaying() {
        if (isPlayingFromHere()) {
            DataManager.shared.sessionPlayer.apply {
                removeObserver(_mediaNotifications!!)
                _mediaNotifications = null
                stopPlaying()
            }
        }
    }

    fun pauseOrResume() {
        if (isPlayingFromHere()) {
            DataManager.shared.sessionPlayer.pauseOrResume()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 1 && resultCode == Activity.RESULT_OK && data != null) {
            val result = data!!.getFloatExtra("bpm", 150.0f)
            _bpmSlider.value = result
            DataManager.shared.sessionPlayer.metronome.setBPM(_bpmSlider.value)
            _bpmText.text = "BPM " + result
        }
    }

    fun setBPM(bpm: Float) {
        var fixedBPM = bpm.coerceIn(MIN_BPM, MAX_BPM)
        _bpmSlider.value = fixedBPM
        DataManager.shared.sessionPlayer.metronome.setBPM(fixedBPM)
        _bpmText.text = "BPM " + fixedBPM
    }

}
