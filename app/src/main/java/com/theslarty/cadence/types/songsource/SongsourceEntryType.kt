package com.theslarty.cadence.types.songsource

enum class SongsourceEntryType(val value:Int) {
    EVERYTHING(0),
    INCLUDED_CATEGORIES(1),
    EXCLUDED_CATEGORIES(2);

    companion object {
        fun fromInt(value: Int) = SongsourceEntryType.values().first { it.value == value }
    }
}
