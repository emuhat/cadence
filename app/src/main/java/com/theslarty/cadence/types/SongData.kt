package com.theslarty.cadence.types

import kotlinx.serialization.Serializable

@Serializable
data class SongData(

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
