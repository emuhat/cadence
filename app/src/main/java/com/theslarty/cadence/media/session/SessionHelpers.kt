package com.theslarty.cadence.media.session

import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.song.ClickerSpec
import com.theslarty.cadence.types.song.SongAndClickerSpec
import com.theslarty.cadence.types.song.SongSpec

class SessionHelpers {

    companion object {
        fun singleSongSessionWithOptions(
            id: SongID,
            applyStartTransition: Boolean = true,
            applyEndTransition: Boolean = true,
            clickerBPM: Float? = null,
            clickerPlayForSec: Float? = null,
            playStartOffset: Float? = null,
        ): SessionInterface {
            val spec = specWithOptions(
                id,
                applyStartTransition,
                applyEndTransition,
                null,
                clickerBPM,
                clickerPlayForSec,
                playStartOffset
            )
            return NonCadencedSingleSongSession(spec)
        }

        fun specWithOptions(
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
                db.getTrackLoudnessForSongID(id),
                db.getBPMForSongID(id),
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

        fun runModeSession(cadence: Float): SessionInterface? {
            return CadencedMultiSongSession(cadence)
        }

        fun awesomeDemoSession(curSongID: SongID, nextSongID: SongID): SessionInterface? {
            val db = DataManager.shared.db

            val curSongBPM = db.getBPMForSongID(curSongID)
            if (curSongBPM.bpm == null) {
                return null
            }

            val nextSongBPM = db.getBPMForSongID(nextSongID)
            if (nextSongBPM.bpm == null) {
                return null
            }

            val cadence = Settings.defaultCadence
            val startPlaySec = db.getEndOffsetForSongID(curSongID) - 5.0123f

            val curSongSpec =
                specWithOptions(curSongID, true, true, cadence, null, null, startPlaySec)
            val nextSongSpec = specWithOptions(nextSongID, true, true, cadence, null, null, null)

            return CadencedTransitionTestSession(curSongSpec, nextSongSpec, cadence)
        }
    }
}