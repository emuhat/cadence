package com.theslarty.cadence.types.imex

import com.theslarty.cadence.types.id.PlaylistID
import com.theslarty.cadence.types.id.SongID
import kotlinx.serialization.Serializable

@Serializable
data class PlaylistEntry(
    val id: SongID,
    val orderIndex: Int
)
