package com.theslarty.cadence.types

class SongPlaySpec {
    val id: SongID
    val filename: String
    val startFrom: Float

    constructor(id: SongID, filename: String, startFrom: Float) {
        this.id = id
        this.filename = filename
        this.startFrom = startFrom
    }
}
