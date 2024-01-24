package com.theslarty.cadence.media

import com.theslarty.cadence.types.SongAndClickerSpec
import com.theslarty.cadence.types.SongPlaySpec

class Session {
    var _spec = SongAndClickerSpec()

    fun getNextSpec(): SongAndClickerSpec? {
        return _spec
    }

    companion object {

        fun fromPlaySpec(playSpec: SongPlaySpec): Session {
            var res = Session()
            res._spec.songSpec = playSpec
            return res
        }

        fun fromPlaySpecAndClickerSpec(spec: SongAndClickerSpec): Session {
            var res = Session()
            res._spec.songSpec = spec.songSpec
            res._spec.clickerSpec = spec.clickerSpec
            return res
        }
    }
}
