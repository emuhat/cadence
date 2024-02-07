package com.theslarty.cadence.types

class Settings {

    companion object {
        val targetLoudness = -18.0f
        val supportedSampleRate = 44100
        val supportedChannelCount = 2
        val defaultCadence = 165.0f
        val uncadencedSongGapSecs = 1.0f
        val secsToBeatsScalar = 6.0f
        val minBeatsBetweenSongs = 1
        val maxBeatsBetweenSongs = 8
    }
}
