package com.theslarty.cadence.media.session

import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.song.SongAndClickerSpec

interface SessionInterface {
    val initialVolumeLevel: Int
    val initialCadence: Float?
    val runSessionID: RunSessionID?
    val enablePlayLogging: Boolean

    fun getFirstSpec(): SongAndClickerSpec?

    fun getNextSpec(): SongAndClickerSpec?
}
