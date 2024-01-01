package com.theslarty.cadence.media

import android.util.Log

class PlayLog {

    fun addPlayLogMessage(msg: String) {
        _builder.append(msg + "\n")
        if (_onMessageAddedNotification != null) {
            _onMessageAddedNotification?.let { it() }
        }
    }

    override fun toString(): String {
        return _builder.toString()
    }

    fun setMessageAddedNotification(func: (() -> Unit)) {
        _onMessageAddedNotification = func
    }

    private var _onMessageAddedNotification: (() -> Unit)? = null
    private var _builder = StringBuilder()
}
