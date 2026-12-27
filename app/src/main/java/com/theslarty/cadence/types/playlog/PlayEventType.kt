package com.theslarty.cadence.types.playlog

enum class PlayEventType {
    SKIP, MARK, THUMBS_UP, THUMBS_DOWN;

    companion object {
        fun fromInt(v: Int): PlayEventType = values()[v]
    }
}
