package com.theslarty.cadence.types

data class ClickerSpec(
    val bpm: Float = Settings.defaultCadence(),
    var prerollLength: Float = 0.0f,
    var playForSec: Float? = null
) {}
