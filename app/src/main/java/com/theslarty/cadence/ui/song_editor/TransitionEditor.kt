package com.theslarty.cadence.ui.song_editor

import android.widget.TextView
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.media.SessionPlayer
import com.theslarty.cadence.media.session.SessionHelpers
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.song.TransitionType
import java.text.DecimalFormat

class TransitionEditor(type: TransitionType, songID: SongID, durationSec: Float) {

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
        clampAndUpdateRoll(updateDB)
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
        clampAndUpdateRoll(updateDB)
        updateLabel()
    }

    fun clampAndUpdateRoll(updateDB: Boolean) {

        val curVal = _rollLength
        if (_type == TransitionType.START) {
            _rollLength = Math.min(_rollLength, _offset)
        } else {
            _rollLength = Math.min(_rollLength, _durationSec - _offset)
        }

        if (!updateDB && curVal == _rollLength) return

        if (_type == TransitionType.START) {
            _rollLength = Math.min(_rollLength, _offset)
            DataManager.shared.db.updatePrerollLengthForSongID(_songID, _rollLength)
        } else {
            _rollLength = Math.min(_rollLength, _durationSec - _offset)
            DataManager.shared.db.updatePostrollLengthForSongID(_songID, _rollLength)
        }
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
                player.playSession(SessionHelpers.awesomeDemoSession(_trySongID!!, _songID))
            } else {
                player.playSession(SessionHelpers.awesomeDemoSession(_songID, _trySongID!!))
            }
        }
    }

    fun getNewTrySong() {
        _trySongID = DataManager.shared.db.randomActiveSong()
        _trySongLabel.text =
            if (_trySongID != null) DataManager.shared.db.getTitleForSongID(_trySongID!!) else "(null)"
    }


    companion object {
        const val MIN_STEP_INC = 0.015625f
        const val MAX_STEP_INC = 8.0f
    }
}
