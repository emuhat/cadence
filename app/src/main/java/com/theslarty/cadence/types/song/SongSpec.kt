package com.theslarty.cadence.types.song

import com.theslarty.cadence.types.id.SongID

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
    val trackLoudness: Float?,
    val songBPM: SongBPM,
    val targetBPM: Float? = null,
    val playStartOffset: Float? = null
) {}
