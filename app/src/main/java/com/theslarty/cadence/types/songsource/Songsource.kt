package com.theslarty.cadence.types.category

import com.theslarty.cadence.types.id.SongsourceID
import kotlinx.serialization.Serializable

@Serializable
data class Songsource(val id: SongsourceID, val name: String)
