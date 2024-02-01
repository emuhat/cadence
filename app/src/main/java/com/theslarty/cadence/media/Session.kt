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
            var db = DataManager.shared.db

            var curSongID = SongID(54) //db.randomSong()
            var curSongBPM = db.getBPMForSongID(curSongID)
            if (curSongBPM == null) {
                return null
            }

            var nextSongID = SongID(5) //db.randomSong()
            var nextSongBPM = db.getBPMForSongID(nextSongID)
            if (nextSongBPM == null) {
                return null
            }

            val cadence = Settings.defaultCadence()

            var curSongSpeedScalar = cadence / curSongBPM
            Log.i("LIZARD", "CUR $curSongBPM => songSpeedScalar $curSongSpeedScalar")

            var nextSongSpeedScalar = cadence / nextSongBPM
            Log.i("LIZARD", "NXT $nextSongBPM => songSpeedScalar $nextSongSpeedScalar")


            val startPlaySec = db.getEndOffsetForSongID(curSongID) - 5.0123f

            val curSongSpec =
                specWithOptions(curSongID, true, true, curSongSpeedScalar, null, null, startPlaySec)
            val nextSongSpec =
                specWithOptions(nextSongID, true, true, nextSongSpeedScalar, null, null, null)

            var session = Session(cadence)
            session.setSingleSpec(curSongSpec)
            session.setNextSpec(nextSongSpec)
            return session
        }

        fun singleSongSessionWithOptions(
            id: SongID,
            applyStartTransition: Boolean = true,
            applyEndTransition: Boolean = true,
            speedScalar: Float = 1.0f,
            clickerBPM: Float? = null,
            clickerPlayForSec: Float? = null,
            playStartOffset: Float? = null,
        ): Session {
            val spec = specWithOptions(
                id,
                applyStartTransition,
                applyEndTransition,
                speedScalar,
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
            speedScalar: Float,
            clickerBPM: Float?,
            clickerPlayForSec: Float?,
            playStartOffset: Float?,
        ): SongAndClickerSpec {

            var db = DataManager.shared.db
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
                playStartOffset,
                speedScalar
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
