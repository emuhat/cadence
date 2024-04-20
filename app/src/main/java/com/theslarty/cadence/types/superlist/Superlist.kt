package com.theslarty.cadence.types.category

import com.theslarty.cadence.types.id.SuperlistID
import kotlinx.serialization.Serializable

@Serializable
data class Superlist(val id: SuperlistID, val name: String)
