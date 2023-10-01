package com.theslarty.cadence.types

class Session {
    var song: Song? = null
    var bpm: Float? = null

    companion object {

        fun fromSong(song: Song) : Session
        {
            var res = Session()
            res.song = song
            return res
        }

        fun fromSongAndBPM(song: Song, bpm: Float) : Session
        {
            var res = Session()
            res.song = song
            res.bpm = bpm
            return res
        }
    }
}
