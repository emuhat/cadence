package com.theslarty.cadence.types
class Session {
    var song: SongPlaySpec? = null
    var bpm: Float? = null

    companion object {

        fun fromSong(song: SongPlaySpec): Session {
            var res = Session()
            res.song = song
            return res
        }

        fun fromSongAndBPM(song: SongPlaySpec, bpm: Float): Session {
            var res = Session()
            res.song = song
            res.bpm = bpm
            return res
        }
    }
}
