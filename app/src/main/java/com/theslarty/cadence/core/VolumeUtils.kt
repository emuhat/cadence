package com.theslarty.cadence.core

import kotlin.math.pow

class VolumeUtils {
    companion object {

        private val FADE_POW_EXPONENT = 2.0f

        fun toLogarithmicScale(x: Float): Float {
            // Fine for now, but might want to do something nicer
            // https://www.dr-lex.be/info-stuff/volumecontrols.html#summary
            return x.pow(FADE_POW_EXPONENT)
        }
    }
}