package com.theslarty.cadence.types

import kotlinx.serialization.Serializable

@Serializable
data class Category(val id: CategoryID?, val name: String)
