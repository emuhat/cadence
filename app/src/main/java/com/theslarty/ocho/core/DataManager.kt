package com.theslarty.ocho.core

import android.content.Context
import com.theslarty.ocho.media.SessionPlayer


class DataManager(context: Context) {

    val db = DBHelper(context, null, null, 1)
    val sessionPlayer = SessionPlayer(context)

    //    ...
    companion object {
        lateinit var shared: DataManager
    }
}
