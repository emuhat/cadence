package com.theslarty.cadence.types

class SongPlaySpec(
    val id: SongID,
    val source: String,
    val startFrom: Float,
    val prerollLength: Float,
    val fadePreroll: Boolean,
) {}
