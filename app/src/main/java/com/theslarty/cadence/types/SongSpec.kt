package com.theslarty.cadence.types

class SongSpec(
    val id: SongID,
    val source: String,
    val duration: Float,
    val startOffset: Float,
    val prerollLength: Float,
    val fadePreroll: Boolean,
    val endOffset: Float,
    val postrollLength: Float,
    val fadePostroll: Boolean,
    val playStartOffset: Float? = null,
    val speedScalar : Float = 1.0f
) {}
