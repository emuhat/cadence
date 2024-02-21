package com.theslarty.cadence.types.category

import com.theslarty.cadence.types.id.PlaylistID
import kotlinx.serialization.Serializable

@Serializable
data class Playlist(val id: PlaylistID, val name: String)
