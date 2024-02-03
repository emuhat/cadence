package com.theslarty.cadence.media

import android.util.Log
import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.ClickerSpec
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.SongAndClickerSpec
import com.theslarty.cadence.types.SongID
import com.theslarty.cadence.types.SongSpec

class Session(val cadence: Float? = null) {
    var _curSpec: SongAndClickerSpec? = null
    var _nextSpec: SongAndClickerSpec? = null

    fun setSingleSpec(spec: SongAndClickerSpec) {
        _curSpec = spec
    }

    fun setNextSpec(spec: SongAndClickerSpec) {
        _nextSpec = spec
    }

    fun getCurSpec(): SongAndClickerSpec? {
        return _curSpec
    }

    fun getNextSpec(): SongAndClickerSpec? {
        return _nextSpec
    }

    companion object {

        fun awesomeDemoSession(): Session? {
            val db = DataManager.shared.db

            val curSongID = SongID(72) //db.randomSong()
            val curSongBPM = db.getBPMForSongID(curSongID)
            if (curSongBPM.bpm == null) {
                return null
            }

            val nextSongID = SongID(358) //db.randomSong()
            val nextSongBPM = db.getBPMForSongID(nextSongID)
            if (nextSongBPM.bpm == null) {
                return null
            }

            val cadence = Settings.defaultCadence()
            val startPlaySec = db.getEndOffsetForSongID(curSongID) - 5.0123f

            val curSongSpec =
                specWithOptions(curSongID, true, true, cadence, null, null, startPlaySec)
            val nextSongSpec =
                specWithOptions(nextSongID, true, true, cadence, null, null, null)

            val session = Session(cadence)
            session.setSingleSpec(curSongSpec)
            session.setNextSpec(nextSongSpec)
            return session
        }

        fun singleSongSessionWithOptions(
            id: SongID,
            applyStartTransition: Boolean = true,
            applyEndTransition: Boolean = true,
            clickerBPM: Float? = null,
            clickerPlayForSec: Float? = null,
            playStartOffset: Float? = null,
        ): Session {
            val spec = specWithOptions(
                id,
                applyStartTransition,
                applyEndTransition,
                null,
                clickerBPM,
                clickerPlayForSec,
                playStartOffset
            )
            var session = Session()
            session.setSingleSpec(spec)
            return session
        }

        private fun specWithOptions(
            id: SongID,
            applyStartTransition: Boolean,
            applyEndTransition: Boolean,
            targetBPM: Float?,
            clickerBPM: Float?,
            clickerPlayForSec: Float?,
            playStartOffset: Float?,
        ): SongAndClickerSpec {

            val db = DataManager.shared.db
            var clickerSpec: ClickerSpec? = null

            val songSpec = SongSpec(
                id,
                db.getFilenameForSongID(id),
                db.getDurationForSongID(id),
                if (applyStartTransition) db.getStartOffsetForSongID(id) else 0.0f,
                if (applyStartTransition) db.getPrerollLengthForSongID(id) else 0.0f,
                if (applyStartTransition) db.isPrerollFadeEnabledForSongID(id) else false,
                if (applyEndTransition) db.getEndOffsetForSongID(id) else db.getDurationForSongID(id),
                if (applyEndTransition) db.getPostrollLengthForSongID(id) else 0.0f,
                if (applyEndTransition) db.isPostrollFadeEnabledForSongID(id) else false,
                db.getBPMForSongID(id),
                targetBPM,
                playStartOffset
            )

            if (clickerBPM != null) {
                clickerSpec = ClickerSpec(clickerBPM)
                if (clickerPlayForSec != null) {
                    clickerSpec.playForSec = clickerPlayForSec
                }
            }

            return SongAndClickerSpec(songSpec, clickerSpec)
        }

    }
}
