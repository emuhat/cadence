package com.theslarty.cadence.media.session

import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.song.SongAndClickerSpec

interface SessionInterface {
    val initialVolumeLevel: Int
    val initialCadence: Float?

    fun getFirstSpec(): SongAndClickerSpec?
    fun getNextSpec(): SongAndClickerSpec?
}
