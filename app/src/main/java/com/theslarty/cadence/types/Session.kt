package com.theslarty.cadence.types
class Session {
    var playSpec: SongPlaySpec? = null
    var clickerSpec: ClickerSpec? = null

    companion object {

        fun fromPlaySpec(playSpec: SongPlaySpec): Session {
            var res = Session()
            res.playSpec = playSpec
            return res
        }

        fun fromPlaySpecAndClickerSpec(playSpec: SongPlaySpec, clickerSpec: ClickerSpec): Session {
            var res = Session()
            res.playSpec = playSpec
            res.clickerSpec = clickerSpec
            return res
        }
    }
}
