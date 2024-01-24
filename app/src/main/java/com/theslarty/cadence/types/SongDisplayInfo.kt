package com.theslarty.cadence.types

class SongDisplayInfo(
    val id: SongID,
    val status: Status = Status.IGNORED,
    val title: String = "",
    val artist: String = "",
) {
}
