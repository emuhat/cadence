package com.theslarty.cadence.media.session

import com.theslarty.cadence.types.song.SongAndClickerSpec

class NonCadencedSingleSongSession(private val _curSpec: SongAndClickerSpec) : SessionInterface {
    override val initialVolumeLevel = 100
    override val initialCadence = null
    override val runSessionID = null
    override val enablePlayLogging = false

    override fun getFirstSpec(): SongAndClickerSpec {
        return _curSpec
    }

    override fun getNextSpec(): SongAndClickerSpec? {
        return null     // No next song for this kind of session
    }
}
