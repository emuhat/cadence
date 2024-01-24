package com.theslarty.cadence.media

import com.theslarty.cadence.core.DataManager
import com.theslarty.cadence.types.ClickerSpec
import com.theslarty.cadence.types.SongAndClickerSpec
import com.theslarty.cadence.types.SongID
import com.theslarty.cadence.types.SongPlaySpec

class Session(val spec: SongAndClickerSpec) {

    fun getNextSpec(): SongAndClickerSpec? {
        return spec
    }

    companion object {

        fun singleSongSessionWithOptions(
            id: SongID,
            applyStartTransition: Boolean = true,
            applyEndTransition: Boolean = true,
            clickerBPM: Float? = null,
            clickerPlayForSec: Float? = null,
            playStartOffset: Float? = null
        ): Session {
            val spec = specWithOptions(
                id,
                applyStartTransition,
                applyEndTransition,
                clickerBPM,
                clickerPlayForSec,
                playStartOffset
            )
            return Session(spec)
        }

        private fun specWithOptions(
            id: SongID,
            applyStartTransition: Boolean,
            applyEndTransition: Boolean,
            clickerBPM: Float?,
            clickerPlayForSec: Float?,
            playStartOffset: Float?,
        ): SongAndClickerSpec {

            var db = DataManager.shared.db
            var clickerSpec: ClickerSpec? = null

            val songSpec = SongPlaySpec(
                id,
                db.getFilenameForSongID(id),
                db.getDurationForSongID(id),
                if (applyStartTransition) db.getStartOffsetForSongID(id) else 0.0f,
                if (applyStartTransition) db.getPrerollLengthForSongID(id) else 0.0f,
                if (applyStartTransition) db.isPrerollFadeEnabledForSongID(id) else false,
                if (applyEndTransition) db.getEndOffsetForSongID(id) else db.getDurationForSongID(id),
                if (applyEndTransition) db.getPostrollLengthForSongID(id) else 0.0f,
                if (applyEndTransition) db.isPostrollFadeEnabledForSongID(id) else false,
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
