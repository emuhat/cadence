package com.theslarty.cadence.media.session

import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.song.SongAndClickerSpec

class CadencedTransitionTestSession(private var _curSpec: SongAndClickerSpec, private var _nextSpec: SongAndClickerSpec, private var _cadence: Float) : SessionInterface {

    override val initialVolumeLevel = 100
    override val initialCadence = _cadence

    val cadence: Float
        get() = _cadence

    override fun getFirstSpec(): SongAndClickerSpec {
        return _curSpec
    }

    override fun getNextSpec(): SongAndClickerSpec {
        return _nextSpec
    }
}
