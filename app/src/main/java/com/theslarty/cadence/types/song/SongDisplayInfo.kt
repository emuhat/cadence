package com.theslarty.cadence.types.song

import com.theslarty.cadence.types.id.SongID

class SongDisplayInfo(
    val id: SongID,
    val status: Status = Status.IGNORED,
    val title: String = "",
    val artist: String = "",
    val songInPlaylist: Boolean = false
) {
}
