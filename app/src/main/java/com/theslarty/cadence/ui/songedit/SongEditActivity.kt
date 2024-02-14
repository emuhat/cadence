package com.theslarty.cadence.ui.songedit

import android.app.Activity
import android.app.AlertDialog
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.button.MaterialButtonToggleGroup.OnButtonCheckedListener
import com.google.android.material.slider.Slider
import com.google.android.material.slider.Slider.OnSliderTouchListener
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.media.AudioDataExtractor
import com.theslarty.cadence.media.Session
import com.theslarty.cadence.media.SessionPlayer
import com.theslarty.cadence.types.SongID
import com.theslarty.cadence.types.Status
import com.theslarty.cadence.types.TransitionType
import java.text.DecimalFormat


class SongEditActivity : AppCompatActivity() {

    data class GroupBox(val button: Button, val layout: LinearLayout)

    class TransitionEditor(type: TransitionType, songID: SongID, durationSec: Float) {

        val offset: Float
            get() = _offset

        val rollLength: Float
            get() = _rollLength

        val stepIncrement: Float
            get() = _stepIncrement

        val type: TransitionType
            get() = _type

        fun setStepIncrement(inc: Float) {
            _stepIncrement = inc.coerceIn(MIN_STEP_INC, MAX_STEP_INC)
            _stepIncrementLabel.text = "Step Increment: " + _stepIncrement
        }

        fun setOffset(newStartOffset: Float, updateDB: Boolean = true) {
            _offset = newStartOffset.coerceIn(0.0f, _durationSec)
            clampRoll()
            if (_type == TransitionType.START) {
                if (updateDB) DataManager.shared.db.updateStartOffsetForSongID(_songID, _offset)
            }
            // End offset
            else {
                if (updateDB) DataManager.shared.db.updateEndOffsetForSongID(_songID, _offset)
            }
            updateLabel()
        }

        fun setRollLength(newRollLength: Float, updateDB: Boolean = true) {
            _rollLength = newRollLength.coerceIn(0.0f, _durationSec)
            clampRoll()
            if (updateDB) {
                if (_type == TransitionType.START) {
                    DataManager.shared.db.updatePrerollLengthForSongID(_songID, _rollLength)
                } else {
                    DataManager.shared.db.updatePostrollLengthForSongID(_songID, _rollLength)
                }
            }
            updateLabel()
        }

        fun clampRoll() {
            _rollLength = Math.min(_rollLength, _offset)
        }

        private fun updateLabel() {
            var txt: String
            if (_type == TransitionType.START) {
                txt = "Start Offset: " + _df.format(_offset)
                if (_rollLength > 0.0f) {
                    txt += ("  Preroll: " + _df.format(_rollLength))
                }
            } else {
                txt = "End Offset: " + _df.format(_offset)
                if (_rollLength > 0.0f) {
                    txt += ("  Postroll: " + _df.format(_rollLength))
                }
            }
            _offsetLabel.text = txt
        }

        fun tryPlay() {
            var player = DataManager.shared.sessionPlayer

            if (player.curState == SessionPlayer.State.PLAYING) {
                player.stopPlaying()
                return
            }

            if (_trySongID != null) {
                if (_type == TransitionType.START) {
                    player.playSession(Session.awesomeDemoSession(_trySongID!!, _songID))
                } else {
                    player.playSession(Session.awesomeDemoSession(_songID, _trySongID!!))
                }
            }
        }

        fun getNewTrySong() {
            _trySongID = DataManager.shared.db.randomActiveSong()
            _trySongLabel.text =
                if (_trySongID != null) DataManager.shared.db.getTitleForSongID(_trySongID!!) else "(null)"
        }

        private var _df = DecimalFormat("0.00")
        private var _durationSec = durationSec
        private var _songID = songID
        private var _type = type
        lateinit var _stepIncrementLabel: TextView
        lateinit var _offsetLabel: TextView
        private var _offset = 0.0f
        private var _rollLength = 0.0f
        private var _stepIncrement = 0.0f
        lateinit var _trySongLabel: TextView
        private var _trySongID: SongID? = null
    }

    companion object {
        const val MIN_BPM = 50.0f
        const val MAX_BPM = 250.0f
        const val MIN_STEP_INC = 0.015625f
        const val MAX_STEP_INC = 8.0f
    }

    private var _df = DecimalFormat("0.00")
    private lateinit var _songID: SongID
    private lateinit var _posSlider: Slider
    private lateinit var _songSpeedSlider: Slider
    private lateinit var _playbackPosition: TextView
    private lateinit var _playbackDuration: TextView
    private lateinit var _playbackBPM: TextView
    private lateinit var _playPauseButton: Button
    private lateinit var _playSpeedText: TextView
    private lateinit var _trackLoudnessText: TextView

    private lateinit var _startOffsetEditor: TransitionEditor
    private lateinit var _endOffsetEditor: TransitionEditor

    private lateinit var _statusButtonGroup: MaterialButtonToggleGroup

    private var _mediaNotifications: SessionPlayer.Notifications? = null

    private var _data_extractor: AudioDataExtractor? = null
    private lateinit var _data_extractor_spinner: ProgressBar
    private lateinit var _bpmText: TextView
    private lateinit var _bpmTimesTwo: Button
    private lateinit var _bpmDivTwo: Button
    private var _bpm: Float? = null

    private lateinit var _bpmGroup: GroupBox
    private lateinit var _startOffsetGroup: GroupBox
    private lateinit var _endOffsetGroup: GroupBox
    private lateinit var _infoGroup: GroupBox

    private var _durationSec = 0.0f
    private var _isPlayingFromHere = false

    private fun isPlayingFromHere(): Boolean {
//        var state = DataManager.shared.sessionPlayer.currentState
//        return (state != SessionPlayer.State.STOPPED && _mediaNotifications != null)
        return false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_song_edit)

        val db = DataManager.shared.db
        _songID = SongID(intent.getIntExtra("songid", -1))
        _durationSec = db.getDurationForSongID(_songID)

        _startOffsetEditor = TransitionEditor(TransitionType.START, _songID, _durationSec)
        setupTransitionEditor(
            _startOffsetEditor,
            R.id.start_offset_label,
            R.id.start_offset_step_inc_minus,
            R.id.start_offset_step_inc_plus,
            R.id.start_offset_step_inc_amount_text,
            R.id.start_offset_set,
            R.id.start_offset_play,
            R.id.start_offset_tick_play,
            R.id.start_offset_minus,
            R.id.start_offset_plus,
            R.id.start_offset_beat_minus,
            R.id.start_offset_beat_plus,
            R.id.start_preroll_minus,
            R.id.start_preroll_plus,
            R.id.start_preroll_beat_minus,
            R.id.start_preroll_beat_plus,
            R.id.start_preroll_fade_cb,
            R.id.start_offset_try_rand,
            R.id.start_offset_try,
            R.id.start_offset_try_song
        )

        _endOffsetEditor = TransitionEditor(TransitionType.END, _songID, _durationSec)
        setupTransitionEditor(
            _endOffsetEditor,
            R.id.end_offset_label,
            R.id.end_offset_step_inc_minus,
            R.id.end_offset_step_inc_plus,
            R.id.end_offset_step_inc_amount_text,
            R.id.end_offset_set,
            R.id.end_offset_play,
            R.id.end_offset_tick_play,
            R.id.end_offset_minus,
            R.id.end_offset_plus,
            R.id.end_offset_beat_minus,
            R.id.end_offset_beat_plus,
            R.id.end_postroll_minus,
            R.id.end_postroll_plus,
            R.id.end_postroll_beat_minus,
            R.id.end_postroll_beat_plus,
            R.id.end_postroll_fade_cb,
            R.id.end_offset_try_rand,
            R.id.end_offset_try,
            R.id.end_offset_try_song
        )

        val title = db.getTitleForSongID(_songID)
        supportActionBar!!.title = title

        _playbackPosition = findViewById<TextView>(R.id.playback_position)
        _playbackPosition.text = "0:00"

        _playbackDuration = findViewById<TextView>(R.id.playback_duration)
        _playbackBPM = findViewById<TextView>(R.id.playback_bpm)

        _playbackDuration.text = formatSongTime(_durationSec)

        _trackLoudnessText = findViewById<TextView>(R.id.track_loudness_text)
        _playSpeedText = findViewById<TextView>(R.id.playback_speed)
        _data_extractor_spinner = findViewById<ProgressBar>(R.id.data_extractor_spinner)

        findViewById<TextView>(R.id.track_filename).text = db.getFilenameForSongID(_songID)

        _statusButtonGroup = findViewById<MaterialButtonToggleGroup>(R.id.status_button_group)
        _statusButtonGroup.setSingleSelection(true)
        _statusButtonGroup.setSelectionRequired(true)
        _statusButtonGroup.addOnButtonCheckedListener(OnButtonCheckedListener { group, checkedId, isChecked ->
            if (isChecked) {

                when (checkedId) {
                    R.id.status_button_todo -> DataManager.shared.db.updateStatusForSongID(
                        _songID, Status.TODO
                    )

                    R.id.status_button_active -> DataManager.shared.db.updateStatusForSongID(
                        _songID, Status.ACTIVE
                    )

                    R.id.status_button_ignored -> DataManager.shared.db.updateStatusForSongID(
                        _songID, Status.IGNORED
                    )
                }
            }
        })

        val curStatus = db.getStatusForSongID(_songID)
        when (curStatus) {
            Status.TODO -> _statusButtonGroup.check(R.id.status_button_todo)
            Status.ACTIVE -> _statusButtonGroup.check(R.id.status_button_active)
            Status.IGNORED -> _statusButtonGroup.check(R.id.status_button_ignored)
        }


//        val foo = findViewById<TextView>(R.id.status_button_active)
//        foo.getBackground().setColorFilter(Color.BLUE, PorterDuff.Mode.MULTIPLY)
//        foo.setAlpha(.5f)
//        foo.setClickable(false)

        findViewById<TextView>(R.id.text_artist).text = "Artist: " + db.getArtistForSongID(_songID)
        findViewById<TextView>(R.id.text_song_id).text = "SongID: " + _songID.value.toString()

        _posSlider = findViewById<Slider>(R.id.pos_slider)
        _posSlider.valueFrom = 0.0f
        _posSlider.valueTo = _durationSec
        _posSlider.addOnSliderTouchListener(object : OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
            }

            override fun onStopTrackingTouch(slider: Slider) {
//                if (isPlayingFromHere()) {
                DataManager.shared.sessionPlayer.seekTo(slider.value)
//                }
            }
        })

        _songSpeedSlider = findViewById<Slider>(R.id.speed_slider)
        _songSpeedSlider.addOnChangeListener { slider, value, fromUser ->
            if (fromUser) {
                setSpeed(value)
            }
        }

        _playPauseButton = findViewById<Button>(R.id.play_button)
        _playPauseButton.setOnClickListener(View.OnClickListener {
            val state = DataManager.shared.sessionPlayer.curState

            if (!_isPlayingFromHere || state == SessionPlayer.State.STOPPED) {
                startPlayingFromTransition(null, false)
//                Log.i("LIZARD", "Number ONE ")
            } else {
//                Log.i("LIZARD", "Number TWO $_isPlayingFromHere $state")
                pauseOrResume()
            }
        })

        val bpmTapButton = findViewById<Button>(R.id.bpm_tap_button)
        bpmTapButton.setOnClickListener(View.OnClickListener {
            val myIntent = Intent(this, TapBPMActivity::class.java)
            startActivityForResult(myIntent, 1)
        })

        val bpmRescanButton = findViewById<Button>(R.id.bpm_rescan_button)
        bpmRescanButton.setOnClickListener(View.OnClickListener {
//            setBPM(null)
//            startDataExtraction()
        })

        findViewById<Button>(R.id.bpm_minus_button).setOnClickListener(View.OnClickListener {
            if (_bpm != null) {
                setBPM(_bpm!! - 0.5f)
            }
        })

        findViewById<Button>(R.id.bpm_plus_button).setOnClickListener(View.OnClickListener {
            if (_bpm != null) {
                setBPM(_bpm!! + 0.5f)
            }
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

        setSpeed(1.0f)

        _bpmText = findViewById<TextView>(R.id.found_songs_text)
        _bpmTimesTwo = findViewById<Button>(R.id.bpm_times_two)
        _bpmTimesTwo.setOnClickListener(View.OnClickListener {
            if (_bpm != null) {
                setBPM(_bpm!! * 2)
            }
        })
        _bpmDivTwo = findViewById<Button>(R.id.bpm_div_two)
        _bpmDivTwo.setOnClickListener(View.OnClickListener {
            if (_bpm != null) {
                setBPM(_bpm!! / 2)
            }
        })

        val songBPM = db.getBPMForSongID(_songID)
        val track_loudness = db.getTrackLoudnessForSongID(_songID)

        _bpmGroup = setupGroupBox(R.id.bpm_lock_button,
            R.id.bpm_hidden_panel,
            !(db.isBPMLockedForSongID(_songID) && songBPM.bpm != null),
            { curVis: Boolean ->
                DataManager.shared.db.setIsBPMLockedForSongID(_songID, curVis)
            })

        _startOffsetGroup = setupGroupBox(R.id.start_offset_lock_button,
            R.id.start_offset_hidden_panel,
            !db.isStartOffsetLockedForSongID(_songID),
            { curVis: Boolean ->
                DataManager.shared.db.setIsStartOffsetLockedForSongID(_songID, curVis)
            })

        _endOffsetGroup = setupGroupBox(R.id.end_offset_lock_button,
            R.id.end_offset_hidden_panel,
            !db.isEndOffsetLockedForSongID(_songID),
            { curVis: Boolean ->
                DataManager.shared.db.setIsEndOffsetLockedForSongID(_songID, curVis)
            })

        _infoGroup = setupGroupBox(R.id.info_lock_button,
            R.id.info_hidden_panel,
            false,  // never initially visible
            {})

        val needBPM = (songBPM.bpm == null)
        val needTrackGain = (track_loudness == null)

        setBPM(songBPM.bpm, false)
        setTrackLoudness(track_loudness, false)

        Log.d("LIZARD", ">>>>>>>>>> BPM $songBPM  track loudness = $track_loudness")

        _mediaNotifications = makeNotifications()
        DataManager.shared.sessionPlayer.addObserver(_mediaNotifications!!)

        // Maybe launch the BPM estimator
        startDataExtraction(needBPM, needTrackGain)
    }

    private fun setupTransitionEditor(
        editor: TransitionEditor,
        mainLabelID: Int,
        incMinusID: Int, incPlusID: Int, incLabelID: Int,
        offsetSetID: Int, offsetPlayID: Int, tickPlayID: Int,
        stepMinusID: Int, stepPlusID: Int,
        beatMinusID: Int, beatPlusID: Int,
        rollStepMinusID: Int, rollStepPlusID: Int,
        rollBeatMinusID: Int, rollBeatPlusID: Int,
        fadeRollCheckboxID: Int,
        tryButtonID: Int, tryRandButtonID: Int, tryLabelID: Int,
    ) {
        val db = DataManager.shared.db
        val player = DataManager.shared.sessionPlayer

        editor._offsetLabel = findViewById<TextView>(mainLabelID)
        editor._stepIncrementLabel = findViewById<TextView>(incLabelID)
        editor._trySongLabel = findViewById<TextView>(tryLabelID)

        findViewById<Button>(incMinusID).setOnClickListener(View.OnClickListener {
            editor.setStepIncrement(editor.stepIncrement * 0.5f)
        })

        findViewById<Button>(incPlusID).setOnClickListener(View.OnClickListener {
            editor.setStepIncrement(editor.stepIncrement * 2.0f)
        })

        var fadeRollCheckbox = findViewById<CheckBox>(fadeRollCheckboxID)
        fadeRollCheckbox.setOnCheckedChangeListener { buttonView, isChecked ->
            if (editor.type == TransitionType.START) {
                db.setIsPrerollFadeEnabledForSongID(_songID, isChecked)
            } else {
                db.setIsPostrollFadeEnabledForSongID(_songID, isChecked)
            }
        }
        fadeRollCheckbox.isChecked = if (editor.type == TransitionType.START) {
            db.isPrerollFadeEnabledForSongID(_songID)
        } else {
            db.isPostrollFadeEnabledForSongID(_songID)
        }

        findViewById<Button>(offsetSetID).setOnClickListener(View.OnClickListener {
            editor.setOffset(player.curPos)
        })

        findViewById<Button>(offsetPlayID).setOnClickListener(View.OnClickListener {
            stopPlaying()

            val db = DataManager.shared.db
            Log.i("LIZARD", "StartOffset " + db.getStartOffsetForSongID(_songID))
            Log.i("LIZARD", "Preroll " + db.getPrerollLengthForSongID(_songID))
            Log.i("LIZARD", "Duration " + db.getDurationForSongID(_songID))
            Log.i("LIZARD", "EndOffset " + db.getEndOffsetForSongID(_songID))
            Log.i("LIZARD", "Postroll " + db.getPostrollLengthForSongID(_songID))

            startPlayingFromTransition(editor.type, false)
        })

        findViewById<Button>(tickPlayID).setOnClickListener(View.OnClickListener {
            stopPlaying()
            if (_bpm != null) {
                startPlayingFromTransition(editor.type, true)
            }
        })

        findViewById<Button>(stepMinusID).setOnClickListener(View.OnClickListener {
            editor.setOffset(editor.offset - editor.stepIncrement)
        })

        findViewById<Button>(stepPlusID).setOnClickListener(View.OnClickListener {
            editor.setOffset(editor.offset + editor.stepIncrement)
        })

        findViewById<Button>(beatMinusID).setOnClickListener(View.OnClickListener {
            if (_bpm != null) editor.setOffset(editor.offset - (60.0f / _bpm!!))
        })

        findViewById<Button>(beatPlusID).setOnClickListener(View.OnClickListener {
            if (_bpm != null) editor.setOffset(editor.offset + (60.0f / _bpm!!))
        })

        findViewById<Button>(rollStepMinusID).setOnClickListener(View.OnClickListener {
            editor.setRollLength(editor.rollLength - editor.stepIncrement)
        })

        findViewById<Button>(rollStepPlusID).setOnClickListener(View.OnClickListener {
            editor.setRollLength(editor.rollLength + editor.stepIncrement)
        })

        findViewById<Button>(rollBeatMinusID).setOnClickListener(View.OnClickListener {
            if (_bpm != null) editor.setRollLength(editor.rollLength - (60.0f / _bpm!!))
        })

        findViewById<Button>(rollBeatPlusID).setOnClickListener(View.OnClickListener {
            if (_bpm != null) editor.setRollLength(editor.rollLength + (60.0f / _bpm!!))
        })

        editor.setStepIncrement(0.25f)
        if (editor.type == TransitionType.START) {
            editor.setOffset(db.getStartOffsetForSongID(_songID), false)
            editor.setRollLength(db.getPrerollLengthForSongID(_songID), false)
        } else {
            editor.setOffset(db.getEndOffsetForSongID(_songID), false)
            editor.setRollLength(db.getPostrollLengthForSongID(_songID), false)
        }

        findViewById<Button>(tryRandButtonID).setOnClickListener(View.OnClickListener {
            editor.tryPlay()
        })

        findViewById<Button>(tryButtonID).setOnClickListener(View.OnClickListener {
            editor.getNewTrySong()
        })

        editor.getNewTrySong()
    }

    private fun setupGroupBox(
        buttonID: Int,
        layoutID: Int,
        initialState: Boolean,
        onVisibilityChange: (currentVisibility: Boolean) -> Unit,
    ): GroupBox {
        val button = findViewById<Button>(buttonID)
        val layout = findViewById<LinearLayout>(layoutID)

        layout.visibility = if (initialState) android.view.View.VISIBLE else android.view.View.GONE

        button.text = if (initialState) getString(R.string.faicon_lock) else getString(R.string.faicon_unlock)
        button.setOnClickListener(View.OnClickListener {
            var currentVisibility = (layout.visibility == android.view.View.VISIBLE)
            onVisibilityChange(currentVisibility)
            layout.visibility =
                if (currentVisibility) android.view.View.GONE else android.view.View.VISIBLE
            button.text = if (currentVisibility) getString(R.string.faicon_unlock) else getString(R.string.faicon_lock)
        })
        return GroupBox(button, layout)
    }

    private fun startDataExtraction(needBPM: Boolean, needTrackGain: Boolean) {
        if ((!needBPM && !needTrackGain) || _data_extractor != null) {
            return
        }

        val filename = DataManager.shared.db.getFilenameForSongID(_songID)
        _data_extractor_spinner.visibility = android.view.View.VISIBLE
        _data_extractor = AudioDataExtractor(filename, needBPM, needTrackGain)

        _data_extractor!!.setOnGotBPM({
            setBPM(it)
        })

        _data_extractor!!.setOnBPMError({
            setBPM(null)
            val toast = Toast.makeText(this, "No BPM!", Toast.LENGTH_SHORT) // in Activity
            toast.show()
        })

        _data_extractor!!.setOnGotTrackLoudness({
            setTrackLoudness(it)
        })

        _data_extractor!!.setOnTrackLoudnessError({
            val toast = Toast.makeText(this, "No TrackLoudness!", Toast.LENGTH_SHORT) // in Activity
            toast.show()
        })

        _data_extractor!!.setOnAllDone({
            _data_extractor_spinner.visibility = android.view.View.GONE
        })
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        super.onCreateOptionsMenu(menu)
        menuInflater.inflate(R.menu.songedit_option_menu, menu)
        return true
    }

    private fun startPlayingFromTransition(transitionType: TransitionType?, withClicker: Boolean) {
        val db = DataManager.shared.db
        var playStartOffset: Float? = null
        val pre_transition_leadin_sec = 3.0f

        // Ending transition
        if (transitionType != null && transitionType == TransitionType.END) {
            playStartOffset = db.getEndOffsetForSongID(_songID) - pre_transition_leadin_sec
        }

        var clickerPlayForSec: Float? = null
        if (withClicker && _bpm != null) {

            // For ending transitions, only play through until the end offset (not through the postroll)
            if (transitionType != null && transitionType == TransitionType.END) {
                clickerPlayForSec = pre_transition_leadin_sec
            }
        }

        val applyStartTransition = transitionType != null && transitionType == TransitionType.START
        val applyEndTransition = transitionType != null && transitionType == TransitionType.END
        val session = Session.singleSongSessionWithOptions(
            _songID,
            applyStartTransition,
            applyEndTransition,
            if (withClicker && _bpm != null) _bpm!! else null,
            clickerPlayForSec,
            playStartOffset,
        )

        Log.d("LIZARD", "starting the song... " + isPlayingFromHere())

        DataManager.shared.sessionPlayer.apply {
            playSession(session)
        }

        _isPlayingFromHere = true
    }

    private fun makeNotifications(): SessionPlayer.Notifications {
        var notifications = SessionPlayer.Notifications()

//        notifications.onSongStarted = { song: Song ->
////            Log.d("LIZARD", "SONG STARTED PLAYING FROM FRAGMENT " + song.filename)
//            textView.text = song.title + " " + song.artist + " " + song.album
//        }
//
        notifications.onPosChanged = { pos: Float ->
            setPosInUI(pos)
        }

        notifications.onStateChanged = { state: SessionPlayer.State ->
            if (state == SessionPlayer.State.PLAYING) {
                _playPauseButton.text = "Pause"
            } else {
                _playPauseButton.text = "Play"
                if (state == SessionPlayer.State.STOPPED) {
                    setPosInUI(0.0f)
                }
            }
        }

        return notifications
    }

    private fun setPosInUI(pos: Float) {
        // TODO here we need to check to see if we're playing the *right* song, before updating the position
        _posSlider.value = pos.coerceIn(0.0f, _durationSec)
        _playbackPosition.text = formatSongTime(pos)
    }

    private fun seekBy(amt: Float) {
        Log.d("LIZARD", "seek by " + amt)
//        if (isPlayingFromHere()) {
        DataManager.shared.sessionPlayer.seekTo(_posSlider.value + amt)
//        }
    }

    private fun formatSongTime(value: Float): String {
        var minutes = (value * (1.0 / 60.0f)).toInt()
        var seconds = value - (minutes * 60).toFloat()
        return minutes.toString() + ":" + seconds.toInt().toString().padStart(2, '0')
    }

    override fun onDestroy() {

        DataManager.shared.sessionPlayer.removeObserver(_mediaNotifications!!)
        _mediaNotifications = null

        stopPlaying()
        super.onDestroy()
    }

    fun stopPlaying() {
//        if (isPlayingFromHere())
//        {
        DataManager.shared.sessionPlayer.apply {
            stopPlaying()
        }
//        }
    }

    fun pauseOrResume() {
//        if (isPlayingFromHere()) {
        DataManager.shared.sessionPlayer.pauseOrResume()
//        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 1 && resultCode == Activity.RESULT_OK && data != null) {
            val result = data!!.getFloatExtra("bpm", 150.0f)
            setBPM(result)
        }
    }

    fun setBPM(bpm: Float?, updateDB: Boolean = true) {

        if (bpm == null) {
            _bpm = null
            _bpmText.text = "BPM: ???"
        } else {
            var fixedBPM = bpm.coerceIn(MIN_BPM, MAX_BPM)
            _bpm = fixedBPM
            _bpmText.text = "BPM: " + _df.format(fixedBPM)

            if (updateDB) {
                DataManager.shared.db.updateBPMForSongID(_songID, bpm)
            }
        }

        updatePlaybackBPM()
    }

    fun setTrackLoudness(track_loudness: Float?, updateDB: Boolean = true) {
        if (track_loudness == null) {
            _bpm = null
            _trackLoudnessText.text = "Track Loudness: ???"
        } else {
            _trackLoudnessText.text = "Track Loudness: " + _df.format(track_loudness)

            if (updateDB) {
                DataManager.shared.db.updateTrackLoudnessForSongID(_songID, track_loudness)
            }
        }
    }

    fun setSpeed(speedScalar: Float) {
        DataManager.shared.sessionPlayer.setSpeedScalar(speedScalar)

        _playSpeedText.text = _df.format(speedScalar)

        updatePlaybackBPM()
    }

    fun updatePlaybackBPM() {
        if (_bpm != null) {
            _playbackBPM.text = _df.format(_bpm!! * _songSpeedSlider.value)
        } else {
            _playbackBPM.text = "--"
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {

            R.id.forget_song -> {
                AlertDialog.Builder(this).setTitle("Forget Song")
                    .setMessage("Are you sure you want to forget this song?")
                    .setPositiveButton("Forget", DialogInterface.OnClickListener { dialog, which ->
                        val wasForgotten = DataManager.shared.db.forgetSong(_songID)

                        val toast = Toast.makeText(
                            this, "Successfully forgot song.", Toast.LENGTH_SHORT
                        )
                        toast.show()
                        finish()

                    }).setNegativeButton("Cancel", null).show()

                return true;
            }

            R.id.delete_song -> {
                AlertDialog.Builder(this).setTitle("Delete Song")
                    .setMessage("Are you sure you want to delete this song?")
                    .setPositiveButton("Delete", DialogInterface.OnClickListener { dialog, which ->
                        val wasDeleted = DataManager.shared.db.deleteSong(_songID)

                        if (wasDeleted) {
                            val toast = Toast.makeText(
                                this, "Successfully deleted song.", Toast.LENGTH_SHORT
                            )
                            toast.show()
                            finish()
                        } else {
                            val toast =
                                Toast.makeText(this, "Could not delete song!", Toast.LENGTH_SHORT)
                            toast.show()
                        }

                    }).setNegativeButton("Cancel", null).show()

                return true;
            }

            else -> super.onOptionsItemSelected(item)
        }
    }
}
