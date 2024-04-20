package com.theslarty.cadence.types.imex

import com.theslarty.cadence.types.category.Category
import kotlinx.serialization.Serializable

@Serializable
data class ImportExport(
    val songList: List<SongData>,
    val categoryList: List<Category>,
    val songCategoryJunctionList: List<SongCategoryJunction>,
    val playlistList: List<PlaylistContent>
    )
