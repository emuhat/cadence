package com.theslarty.cadence.types

class Song {
    var id = SongID(-1)
    var filename: String
    var title: String?
    var artist: String?
    var album: String?
    var duration: Float = 0.0f
    var bpm: Float?
    var track_loudness: Float?
    var startFrom: Float = 0.0f
    var endAt: Float = 0.0f
    lateinit var status: Status

    fun clone(): Song {
        return Song(id, filename, title, artist, album, duration, bpm, track_loudness, status)
    }

    constructor(
        filename: String, title: String?, artist: String?,
        album: String?, duration: Float, bpm: Float?, track_loudness: Float?, status: Status,
    ) {
        this.filename = filename
        this.title = title
        this.artist = artist
        this.album = album
        this.duration = duration
        this.bpm = bpm
        this.track_loudness = track_loudness
        this.status = status
    }

    constructor(
        id: SongID, filename: String, title: String?, artist: String?,
        album: String?, duration: Float, bpm: Float?, track_loudness: Float?, status: Status,
    ) {
        this.id = id
        this.filename = filename
        this.title = title
        this.artist = artist
        this.album = album
        this.duration = duration
        this.bpm = bpm
        this.track_loudness = track_loudness
        this.status = status
    }
}
