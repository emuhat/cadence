package com.theslarty.cadence.types.song

import com.theslarty.cadence.types.Settings

data class ClickerSpec(
    val bpm: Float = Settings.defaultBPM,
    var prerollLength: Float = 0.0f,
    var playForSec: Float? = null
) {}
