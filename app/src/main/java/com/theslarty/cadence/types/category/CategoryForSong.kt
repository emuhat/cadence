package com.theslarty.cadence.types.category

import com.theslarty.cadence.types.id.CategoryID

data class CategoryForSong(val id: CategoryID, val name: String, val enabled: Boolean)
