package com.theslarty.cadence.types

class SongPlaySpec {
    val id: SongID
    val source: String
    val startFrom: Float

    constructor(id: SongID, source: String, startFrom: Float) {
        this.id = id
        this.source = source
        this.startFrom = startFrom
    }
}
