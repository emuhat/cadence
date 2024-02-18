package com.theslarty.cadence.types.song

enum class Status(val value: Int) {
    TODO(0),
    ACTIVE(1),
    IGNORED(2);

    companion object {
        fun fromInt(value: Int) = Status.values().first { it.value == value }
    }
}
