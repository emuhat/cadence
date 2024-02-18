package com.theslarty.cadence.types.imex

import com.theslarty.cadence.types.id.CategoryID
import com.theslarty.cadence.types.id.SongID
import kotlinx.serialization.Serializable

@Serializable
data class SongCategoryJunction(
    val songID: SongID,
    val categoryID: CategoryID
)
