package com.theslarty.cadence.core

import android.content.Context
import com.theslarty.cadence.media.SessionPlayer

class DataManager(context: Context) {
    val db = DBHelper(context, null, null, 1)
    val sessionPlayer = SessionPlayer(context)

    companion object {
        lateinit var shared: DataManager

        fun initIfNeeded(context: Context) {
            if (!::shared.isInitialized) {
                shared = DataManager(context)
            }
        }
    }
}
