package com.theslarty.cadence.media.morse

sealed class Step {
    /** A soft sound, unlike Morse, that means something new is coming. */
    object Blip : Step()
    data class Send(val text: String) : Step()
    data class Pause(val secs: Double) : Step()
    data class Speak(val text: String) : Step()
}

enum class Phase { LISTEN, GUESS, ANSWER, AGAIN }

/** One thing to copy. [shown] is the answer, which is put on screen when it's spoken. */
data class PracticeItem(val shown: String, val steps: List<Step>)

/** Says the answers. Called from the audio thread, so nothing here may block. */
interface Speaker {
    /** True from the moment [say] is called until it has finished speaking. */
    val busy: Boolean

    fun say(text: String)
    fun stop()
}
