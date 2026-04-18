package com.theslarty.cadence.types.superlist

import com.theslarty.cadence.types.id.CategoryID
import com.theslarty.cadence.types.id.PlaylistID

class SuperlistEntry(
    var type: SuperlistEntryType,
    var catList: List<CategoryID>,
    val playlistID: PlaylistID?,
    var shuffle: Boolean = false,
    var loop: Boolean = false,
) {}
