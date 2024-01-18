package com.theslarty.cadence.types

class ClickerSpec(
    var bpm: Float = Settings.defaultCadence(),
    var prerolLLength: Float = 0.0f,
    var playForSec: Float = 300.0f
) {}
