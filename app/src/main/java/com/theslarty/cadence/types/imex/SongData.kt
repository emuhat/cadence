package com.theslarty.cadence.types.imex

import kotlinx.serialization.Serializable

@Serializable
data class SongData(

    val id: Int?,   // will be null when creating a new song

    // basics
    val filename: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val duration: Float,

    // this is the stuff we expect to update
    val bpm: Float?,
    val trackLoudness: Float?,
    val startOffset: Float,
    val prerollLength: Float,
    val endOffset: Float,
    val postrollLength: Float,
    var status: Int,
    var flags: Int,
)
