package com.theslarty.cadence.media.session

import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.song.SongAndClickerSpec

class CadencedTransitionTestSession(
    private var _curSpec: SongAndClickerSpec,
    private var _nextSpec: SongAndClickerSpec,
    _cadence: Float,
) : SessionInterface {

    override val initialVolumeLevel = 100
    override val initialCadence = _cadence
    override val runSessionID = null
    override val enablePlayLogging = false

    override fun getFirstSpec(): SongAndClickerSpec {
        return _curSpec
    }

    override fun getNextSpec(): SongAndClickerSpec {
        return _nextSpec
    }
}
