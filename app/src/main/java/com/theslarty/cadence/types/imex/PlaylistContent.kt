package com.theslarty.cadence.types.imex

import com.theslarty.cadence.types.id.CategoryID
import com.theslarty.cadence.types.id.PlaylistID
import com.theslarty.cadence.types.id.SongID
import kotlinx.serialization.Serializable

@Serializable
data class PlaylistContent(
    val id: PlaylistID, val name: String, val entries: List<PlaylistEntry>
)
