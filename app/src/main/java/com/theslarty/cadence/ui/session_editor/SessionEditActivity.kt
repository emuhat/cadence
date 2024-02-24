package com.theslarty.cadence.ui.session_editor

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.slider.Slider
import com.theslarty.cadence.R
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.category.Playlist
import com.theslarty.cadence.types.id.PlaylistID
import com.theslarty.cadence.types.id.SessionID
import com.theslarty.cadence.types.session.SessionData
import java.text.DecimalFormat
import kotlin.math.roundToInt


class SessionEditActivity : AppCompatActivity() {
    private lateinit var _bpmSlider: Slider
    private lateinit var _bpmEnableCheckbox: CheckBox
    private lateinit var _enableSysControls: CheckBox
    private lateinit var _enablePlayLogging: CheckBox
    private lateinit var _sessionName: TextView
    private lateinit var _volSlider: Slider
    private lateinit var _volumeLabel: TextView
    private lateinit var _playlistSpinner: Spinner
    private lateinit var _playlists: List<Playlist>
    private var _df = DecimalFormat("0.00")
    private var _sessionID: SessionID? = null

    companion object {
        val SESSION_ID = "sessionID"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_session_edit)
        val db = DataManager.shared.db

        // Fill the playlist spinner
        _playlistSpinner = findViewById<Spinner>(R.id.playlist_spinner)
        _playlists = db.getAllPlaylists()
        val playlistNames = mutableListOf<String>()
        for (playlist in _playlists) {
            playlistNames.add(playlist.name)
        }
        _playlistSpinner.adapter = ArrayAdapter<String>(
            this, R.layout.simple_list_item, R.id.textView, playlistNames.toList()
        )

        // Handle the cadencing stuff
        _bpmSlider = findViewById(R.id.bpm_slider)
        _bpmSlider.valueFrom = Settings.minBPM
        _bpmSlider.valueTo = Settings.maxBPM
        _bpmSlider.value = Settings.defaultBPM
        _bpmEnableCheckbox = findViewById<CheckBox>(R.id.enable_bpm_cb)
        _bpmEnableCheckbox.isChecked = true
        _bpmEnableCheckbox.setOnCheckedChangeListener { compoundButton, checked ->
            run {
                _bpmSlider.visibility =
                    if (checked) android.view.View.VISIBLE else android.view.View.GONE
                setBPMStuff()
            }
        }
        _bpmSlider.addOnChangeListener { slider, value, fromUser ->
            setBPMStuff()
        }

        // Volume stuff
        _volSlider = findViewById(R.id.vol_slider)
        _volumeLabel = findViewById(R.id.vol_label)
        _volSlider.addOnChangeListener { slider, value, fromUser ->
            setVolumeStuff()
        }

        _enableSysControls = findViewById(R.id.enable_system_media_controls)
        _enablePlayLogging = findViewById(R.id.enable_play_logging)
        _sessionName = findViewById(R.id.session_name)

        var sessionData: SessionData? = null
        if (intent.hasExtra(SESSION_ID)) {
            _sessionID = SessionID(intent.getIntExtra(SESSION_ID, -1))
            assert(_sessionID!!.value != -1)

            sessionData = db.getSessionDataForSessionID(_sessionID!!)
            if (sessionData != null) {
                _sessionName.text = sessionData.sessionName
                _volSlider.value = sessionData.startingVolume.coerceIn(0, 100).toFloat()
                _enablePlayLogging.isChecked = sessionData.enablePlayLogging
                _enableSysControls.isChecked = sessionData.enableSysControls
                _bpmEnableCheckbox.isChecked = (sessionData.initialBPM != null)
                if (sessionData.initialBPM != null) {
                    _bpmSlider.value =
                        sessionData.initialBPM!!.coerceIn(Settings.minBPM, Settings.maxBPM)
                }

                val spinnerIndex = getIndexOfPlaylist(sessionData.playlistID)
                if (spinnerIndex != null) {
                    _playlistSpinner.setSelection(spinnerIndex)
                }
            }
        }

        val saveButton = findViewById<Button>(R.id.save_button)
        saveButton.text = if (sessionData == null) "Save" else "Update"
        saveButton.setOnClickListener({
            val updatedSessionData = getSessionDataFromUI()
            if (updatedSessionData.sessionName.isEmpty()) {
                Toast.makeText(this, "Need a session name!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Create
            if (_sessionID == null) {
                DataManager.shared.db.makeSession(updatedSessionData)
                Toast.makeText(this, "Saved session.", Toast.LENGTH_SHORT).show()
            }

            // Update
            else {
                DataManager.shared.db.updateSession(_sessionID!!, updatedSessionData)
                Toast.makeText(this, "Updated session.", Toast.LENGTH_SHORT).show()
            }
        })

        supportActionBar!!.title = if (_sessionID != null) "Edit Session" else "Create Session"

        setBPMStuff()
        setVolumeStuff()
    }

    private fun getSessionDataFromUI(): SessionData {
        val sessionName = _sessionName.text.trim().toString()
        val playlistID = _playlists[_playlistSpinner.selectedItemPosition].id
        val startingVolume = _volSlider.value.roundToInt().coerceIn(0, 100)
        val initialBPM: Float? = if (_bpmEnableCheckbox.isChecked) _bpmSlider.value else null
        val enableSysControls = _enableSysControls.isChecked
        val enablePlayLogging = _enablePlayLogging.isChecked
        return SessionData(
            sessionName,
            playlistID,
            startingVolume,
            initialBPM,
            enableSysControls,
            enablePlayLogging
        )
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.play -> {
                val resIntent = Intent()
                setResult(RESULT_OK, resIntent)
                finish()
            }

            R.id.delete -> {
                if (_sessionID != null) {
                    AlertDialog.Builder(this).setTitle("Delete").setMessage("Delete this session?")
                        .setPositiveButton("Delete", { dialog, which ->
                            DataManager.shared.db.deleteSessionWithID(_sessionID!!)
                            finish()
                        }).setNegativeButton("Cancel", null).show()
                }
            }
        }
        return super.onOptionsItemSelected(item)
    }

    private fun getIndexOfPlaylist(playlistID: PlaylistID): Int? {
        for ((index, value) in _playlists.withIndex()) {
            if (value.id == playlistID) return index
        }
        return null
    }

    private fun setBPMStuff() {
        if (_bpmEnableCheckbox.isChecked) {
            val bpm = _df.format(_bpmSlider.value)
            _bpmEnableCheckbox.text = "Apply Cadence, Starting with $bpm BPM"
        } else {
            _bpmEnableCheckbox.text = "Apply Cadence"
        }
    }

    private fun setVolumeStuff() {
        val curVolume = _volSlider.value.roundToInt()
        _volumeLabel.text = "Starting Volume $curVolume"
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(
            if (_sessionID == null) R.menu.session_add_menu else R.menu.session_edit_menu, menu
        )
        return super.onCreateOptionsMenu(menu)
    }
}
