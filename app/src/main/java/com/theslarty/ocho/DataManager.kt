package com.theslarty.ocho

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.Context
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.util.Log
import java.io.File
import java.util.ArrayList


class DataManager(context: Context) {

    val db = DBHelper(context, null, null, 1)
    val sessionPlayer = SessionPlayer(context)

    //    ...
    companion object {
        lateinit var shared: DataManager
    }
}
