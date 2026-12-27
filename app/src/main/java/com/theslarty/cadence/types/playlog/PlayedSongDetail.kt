package com.theslarty.cadence.types.playlog

import com.theslarty.cadence.types.id.PlayedSongID
import com.theslarty.cadence.types.id.SongID

data class PlayedSongDetail(
    val id: PlayedSongID,
    val timestampMs: Long,
    val songID: SongID?,
    val title: String?,
    val artist: String?,
    val skipped: Boolean,
)
