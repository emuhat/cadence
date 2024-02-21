package com.theslarty.cadence.types.playlist

enum class PlaylistEntryType(val value:Int) {
    EVERYTHING(0),
    INCLUDED_CATEGORIES(1),
    EXCLUDED_CATEGORIES(2);

    companion object {
        fun fromInt(value: Int) = PlaylistEntryType.values().first { it.value == value }
    }
}
