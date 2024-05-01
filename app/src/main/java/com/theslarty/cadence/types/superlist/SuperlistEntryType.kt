package com.theslarty.cadence.types.superlist

enum class SuperlistEntryType(val value:Int) {
    EVERYTHING(0),
    INCLUDED_CATEGORIES(1),
    EXCLUDED_CATEGORIES(2),
    INCLUDED_PLAYLIST(3);

    companion object {
        fun fromInt(value: Int) = SuperlistEntryType.values().first { it.value == value }
    }
}
