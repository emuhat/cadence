package com.theslarty.cadence.types

class Settings {

    companion object {
        fun getTargetLoudness(): Float {
            return -18.0f
        }

        fun supportedChannelCount(): Int {
            return 2
        }

        fun supportedSampleRate(): Int {
            return 44100
        }

        fun defaultCadence(): Float {
            return 145.0f
        }

        fun uncadencedSongGapSecs(): Float {
            return 1.0f
        }

        fun beatsBetweenSongs(): Int {
            return 4
        }
    }
}
