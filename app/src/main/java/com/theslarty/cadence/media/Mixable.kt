package com.theslarty.cadence.media

import com.theslarty.cadence.types.Settings

interface Mixable {

    fun getFrames(flatFloatBuffer: FloatArray, nRequiredFrames: Int) : Boolean

    fun channelCount(): Int

    fun sampleRate(): Int

    fun release()

    fun handleSpeedChange(speedScalar: Float)

    fun seekTo(pos: Float)
}