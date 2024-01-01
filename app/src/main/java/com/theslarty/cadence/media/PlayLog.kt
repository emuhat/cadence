package com.theslarty.cadence.media

import android.util.Log

class PlayLog {

    fun addPlayLogMessage(msg: String) {
//        Log.d("LIZARD", "addPlayLogMessage")
        _builder.append(":" + msg + "\n")
        if (_onPlayLogMessage != null) {
//            Log.d("LIZARD", "   addPlayLogMessage...2")
            _onPlayLogMessage?.let { it(msg) }
        }
    }

    override fun toString() : String{
        return _builder.toString()
    }

    fun setPlayLogSubscriber(func: ((String) -> Unit)) {
//        Log.d("LIZARD", "setPlayLogSubscriber")
        _onPlayLogMessage = func
    }

    private var _onPlayLogMessage: ((String) -> Unit)? = null
    private var _builder = StringBuilder()
}
