package com.theslarty.cadence.types

class Song {
    var id: Int = -1
    var filename: String
    var title: String?
    var artist: String?
    var album: String?
    var duration: Float = 0.0f
    var bpm: Float?
    var startFrom: Float = 0.0f
    var endAt: Float = 0.0f
    lateinit var status: Status

    fun clone() : Song {
        return Song(id, filename, title, artist, album, duration, bpm, status)
    }

    constructor(
        filename: String, title: String?, artist: String?,
        album: String?, duration: Float, bpm: Float?, status: Status
    ) {
        this.filename = filename
        this.title = title
        this.artist = artist
        this.album = album
        this.duration = duration
        this.bpm = bpm
        this.status = status
    }

    constructor(
        id: Int, filename: String, title: String?, artist: String?,
        album: String?, duration: Float, bpm: Float?, status: Status
    ) {
        this.id = id
        this.filename = filename
        this.title = title
        this.artist = artist
        this.album = album
        this.duration = duration
        this.bpm = bpm
        this.status = status
    }
}
