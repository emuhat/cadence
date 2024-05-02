package com.theslarty.cadence.types.id

import kotlinx.serialization.Serializable

@Serializable
data class SongIDAndDuration(val songID: SongID, val scaledDuration:Float)
