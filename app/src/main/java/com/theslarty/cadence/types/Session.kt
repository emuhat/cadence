package com.theslarty.cadence.types
class Session {
    var playSpec: SongPlaySpec? = null
    var bpm: Float? = null

    companion object {

        fun fromSong(playSpec: SongPlaySpec): Session {
            var res = Session()
            res.playSpec = playSpec
            return res
        }

        fun fromSongAndBPM(playSpec: SongPlaySpec, bpm: Float): Session {
            var res = Session()
            res.playSpec = playSpec
            res.bpm = bpm
            return res
        }
    }
}
