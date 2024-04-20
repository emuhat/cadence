package com.theslarty.cadence.types.session

import com.theslarty.cadence.types.id.SongsourceID

class RunSessionData(
    val sessionName: String,
    val songsourceID: SongsourceID,
    val startingVolume: Int,
    val initialBPM: Float?,
    val enableSysControls: Boolean,
    val enablePlayLogging: Boolean,
) {}
