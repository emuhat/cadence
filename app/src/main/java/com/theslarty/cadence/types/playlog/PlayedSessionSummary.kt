package com.theslarty.cadence.types.playlog

import com.theslarty.cadence.types.id.PlayedSessionID

data class PlayedSessionSummary(
    val id: PlayedSessionID,
    val timestampMs: Long,
    val sessionName: String?,
    val songCount: Int,
    val durationMs: Long,
)
