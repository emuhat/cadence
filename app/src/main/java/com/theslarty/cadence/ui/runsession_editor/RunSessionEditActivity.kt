package com.theslarty.cadence.ui.runsession_editor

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
import com.theslarty.cadence.types.category.Superlist
import com.theslarty.cadence.types.id.SuperlistID
import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.session.RunSessionData
import java.text.DecimalFormat
import kotlin.math.roundToInt


class RunSessionEditActivity : AppCompatActivity() {
    private lateinit var _bpmSlider: Slider
    private lateinit var _bpmEnableCheckbox: CheckBox
    private lateinit var _enableSysControls: CheckBox
    private lateinit var _enablePlayLogging: CheckBox
    private lateinit var _sessionName: TextView
    private lateinit var _volSlider: Slider
    private lateinit var _volumeLabel: TextView
    private lateinit var _superlistSpinner: Spinner
    private lateinit var _superlists: List<Superlist>
    private var _df = DecimalFormat("0.00")
    private var _runSessionID: RunSessionID? = null

    companion object {
        val RUN_SESSION_ID = "runSessionID"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_session_edit)
        val db = DataManager.shared.db

        // Fill the superlist spinner
        _superlistSpinner = findViewById<Spinner>(R.id.superlist_spinner)
        _superlists = db.getAllSuperlists()
        val superlistNames = mutableListOf<String>()
        for (superlistName in _superlists) {
            superlistNames.add(superlistName.name)
        }
        _superlistSpinner.adapter = ArrayAdapter<String>(
            this, R.layout.simple_list_item, R.id.textView, superlistNames.toList()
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

        var runSessionData: RunSessionData? = null
        if (intent.hasExtra(RUN_SESSION_ID)) {
            _runSessionID = RunSessionID(intent.getIntExtra(RUN_SESSION_ID, -1))
            assert(_runSessionID!!.value != -1)

            runSessionData = db.getRunSessionDataForID(_runSessionID!!)
            if (runSessionData != null) {
                _sessionName.text = runSessionData.sessionName
                _volSlider.value = runSessionData.startingVolume.coerceIn(0, 100).toFloat()
                _enablePlayLogging.isChecked = runSessionData.enablePlayLogging
                _enableSysControls.isChecked = runSessionData.enableSysControls
                _bpmEnableCheckbox.isChecked = (runSessionData.initialBPM != null)
                if (runSessionData.initialBPM != null) {
                    _bpmSlider.value =
                        runSessionData.initialBPM!!.coerceIn(Settings.minBPM, Settings.maxBPM)
                }

                val spinnerIndex = getIndexOfSuperlist(runSessionData.superlistID)
                if (spinnerIndex != null) {
                    _superlistSpinner.setSelection(spinnerIndex)
                }
            }
        }

        val saveButton = findViewById<Button>(R.id.save_button)
        saveButton.text = if (runSessionData == null) "Save" else "Update"
        saveButton.setOnClickListener({
            val updatedSessionData = getSessionDataFromUI()
            if (updatedSessionData.sessionName.isEmpty()) {
                Toast.makeText(this, "Need a session name!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Create
            if (_runSessionID == null) {
                DataManager.shared.db.makeRunSession(updatedSessionData)
                Toast.makeText(this, "Saved session.", Toast.LENGTH_SHORT).show()
            }

            // Update
            else {
                DataManager.shared.db.updateRunSession(_runSessionID!!, updatedSessionData)
                Toast.makeText(this, "Updated session.", Toast.LENGTH_SHORT).show()
            }
        })

        supportActionBar!!.title = if (_runSessionID != null) "Edit Session" else "Create Session"

        setBPMStuff()
        setVolumeStuff()
    }

    private fun getSessionDataFromUI(): RunSessionData {
        val sessionName = _sessionName.text.trim().toString()
        val superlistID = _superlists[_superlistSpinner.selectedItemPosition].id
        val startingVolume = _volSlider.value.roundToInt().coerceIn(0, 100)
        val initialBPM: Float? = if (_bpmEnableCheckbox.isChecked) _bpmSlider.value else null
        val enableSysControls = _enableSysControls.isChecked
        val enablePlayLogging = _enablePlayLogging.isChecked
        return RunSessionData(
            sessionName,
            superlistID,
            startingVolume,
            initialBPM,
            enableSysControls,
            enablePlayLogging
        )
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.play -> {
                val updatedSessionData = getSessionDataFromUI()
                if (updatedSessionData.sessionName.isEmpty()) {
                    Toast.makeText(this, "Need a session name!", Toast.LENGTH_SHORT).show()
                    return true
                }

                if (_runSessionID == null) {
                    _runSessionID = DataManager.shared.db.makeRunSession(updatedSessionData)
                } else {
                    DataManager.shared.db.updateRunSession(_runSessionID!!, updatedSessionData)
                }

                val resIntent = Intent()
                setResult(RESULT_OK, resIntent)
                if (_runSessionID != null) {
                    resIntent.putExtra(RUN_SESSION_ID, _runSessionID!!.value)
                }
                finish()
            }

            R.id.delete -> {
                if (_runSessionID != null) {
                    AlertDialog.Builder(this).setTitle("Delete").setMessage("Delete this session?")
                        .setPositiveButton("Delete", { dialog, which ->
                            DataManager.shared.db.deleteRunSessionWithID(_runSessionID!!)
                            finish()
                        }).setNegativeButton("Cancel", null).show()
                }
            }
        }
        return super.onOptionsItemSelected(item)
    }

    private fun getIndexOfSuperlist(superlistID: SuperlistID): Int? {
        for ((index, value) in _superlists.withIndex()) {
            if (value.id == superlistID) return index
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
            if (_runSessionID == null) R.menu.session_add_menu else R.menu.session_edit_menu, menu
        )
        return super.onCreateOptionsMenu(menu)
    }
}
