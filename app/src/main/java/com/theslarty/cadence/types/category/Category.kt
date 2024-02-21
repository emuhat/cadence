package com.theslarty.cadence.types.category

import com.theslarty.cadence.types.id.CategoryID
import kotlinx.serialization.Serializable

@Serializable
data class Category(val id: CategoryID, val name: String)
