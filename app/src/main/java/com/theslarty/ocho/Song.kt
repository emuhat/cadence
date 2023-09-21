package com.theslarty.ocho

import android.util.Log

class Song {
    var id: Int = -1
    var filename: String
    var title: String?
    var artist: String?
    var album: String?

    constructor(filename: String, title: String?, artist: String?, album: String?) {
        this.filename = filename
        this.title = title
        this.artist = artist
        this.album = album

//        Log.d("LIZARD", "init construct: " + title + " " + artist + " " + album)
    }

    constructor(id: Int, filename: String, title: String?, artist: String?, album: String?) {
        this.id = id
        this.filename = filename
        this.title = title
        this.artist = artist
        this.album = album
    }
}
