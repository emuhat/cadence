package com.theslarty.cadence.media.session

import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.song.ClickerSpec
import com.theslarty.cadence.types.song.SongAndClickerSpec
import com.theslarty.cadence.types.song.SongSpec

class SessionHelpers {

    companion object
    {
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
            session.setActiveSpec(spec)
            return session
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

    }
}