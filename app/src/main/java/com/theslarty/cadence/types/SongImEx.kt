package com.theslarty.cadence.types

import kotlinx.serialization.Serializable

@Serializable
data class SongImEx(
    val filename: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val duration: Float,
    val bpm: Float?,
    val track_loudness: Float?,
    val start_offset: Float,
    val end_offset: Float,
    var status: Int,
    var flags: Int,
)
