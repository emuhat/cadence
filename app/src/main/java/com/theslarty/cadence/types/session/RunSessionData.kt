package com.theslarty.cadence.types.session

import com.theslarty.cadence.types.id.PlaylistID

class RunSessionData(
    val sessionName: String,
    val playlistID: PlaylistID,
    val startingVolume: Int,
    val initialBPM: Float?,
    val enableSysControls: Boolean,
    val enablePlayLogging: Boolean,
) {}
