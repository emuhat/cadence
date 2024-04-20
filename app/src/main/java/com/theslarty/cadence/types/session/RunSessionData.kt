package com.theslarty.cadence.types.session

import com.theslarty.cadence.types.id.SuperlistID

class RunSessionData(
    val sessionName: String,
    val superlistID: SuperlistID,
    val startingVolume: Int,
    val initialBPM: Float?,
    val enableSysControls: Boolean,
    val enablePlayLogging: Boolean,
) {}
