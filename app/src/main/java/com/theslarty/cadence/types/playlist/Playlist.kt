package com.theslarty.cadence.types.playlist

import com.theslarty.cadence.types.id.PlaylistID

class Playlist(val name: String) {
    val entries = listOf<PlaylistID>()
}
