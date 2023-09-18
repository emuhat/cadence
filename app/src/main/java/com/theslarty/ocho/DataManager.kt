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


class SongPlayer(context: Context)
{
    var mediaPlayer = MediaPlayer()
    var context = context

    fun playSong(song: Song) {
        Log.d("LIZARD", "PlaySong yo!!! " + song.title)

        val file: File = File(song.filename)
        val uri: Uri = Uri.fromFile(file)

        val playbackParams = PlaybackParams()
//        playbackParams.setSpeed(2.0f)

        try {
            mediaPlayer.apply {
                reset()
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(context, uri)
                prepare()
                setPlaybackParams(playbackParams)
                start()
            }
        }
        catch(e: IllegalStateException)
        {
            Log.d("LIZARD", e.cause.toString())
        }
    }
}

class DBHelper(context: Context, name: String?,
                  factory: SQLiteDatabase.CursorFactory?, version: Int)
    : SQLiteOpenHelper(context, DATABASE_NAME, factory, DATABASE_VERSION) {

    companion object {
        private val DATABASE_VERSION = 1
        private val DATABASE_NAME = "ochoDB.db"
        val TABLE_SONGS = "songs"

        val COLUMN_ID = "_id"
        val COLUMN_SONG_TITLE = "title"
        val COLUMN_SONG_FILENAME = "filename"
        val INDEX_SONGS_FILENAME = "idx_songs_filename"
    }

    override fun onCreate(db: SQLiteDatabase) {

        Log.d("LIZARD", "DBHelper onCreate A")

        val CREATE_SONGS_TABLE = ("CREATE TABLE "
                + TABLE_SONGS + "("
                + COLUMN_ID + " INTEGER PRIMARY KEY,"
                + COLUMN_SONG_TITLE + " TEXT,"
                + COLUMN_SONG_FILENAME + " TEXT"
                + ")")
        Log.d("LIZARD", CREATE_SONGS_TABLE)
        db.execSQL(CREATE_SONGS_TABLE)


        val CREATE_SONGS_FILENAME_INDEX = ("CREATE UNIQUE INDEX "
                + INDEX_SONGS_FILENAME + " ON "
                + TABLE_SONGS + "(" + COLUMN_SONG_FILENAME + ")")
        Log.d("LIZARD", CREATE_SONGS_FILENAME_INDEX)
        db.execSQL(CREATE_SONGS_FILENAME_INDEX)

        Log.d("LIZARD", "DBHelper onCreate B")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int,
                           newVersion: Int) {

        Log.d("LIZARD", "DBHelper onUpgrade")

//        // Kill the filename index
//        db.execSQL("DROP INDEX IF EXISTS " + INDEX_SONGS_FILENAME)
//
//        //
//        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SONGS)



        nuke()      // long term this is a very bad idea
    }

    fun addSong(song: Song) {

        val values = ContentValues()
        values.put(COLUMN_SONG_FILENAME, song.filename)
        if (song.title != null)
        {
            values.put(COLUMN_SONG_TITLE, song.title)
        }

        val db = this.writableDatabase
        val ret = db.insertWithOnConflict(TABLE_SONGS, null, values, CONFLICT_IGNORE)
        db.close()

        Log.d("LIZARD", "DBHelper addSong " + song.filename + ret)
    }

    fun doesSongExistAtPath(path: String): Boolean {
        val db = this.writableDatabase
        val query =
            "SELECT EXISTS(SELECT $COLUMN_SONG_FILENAME FROM $TABLE_SONGS WHERE $COLUMN_SONG_FILENAME=?)"

        db.rawQuery(query, arrayOf(path)).use { // .use requires API 16
            if (it.moveToFirst()) {
                return if (it.getInt(0) > 0) true else false
            }
        }

        return false
    }

    fun countSongs(): MutableList<Song>
    {
        val ret = arrayListOf<Song>()

        val query =
        "SELECT $COLUMN_ID, $COLUMN_SONG_TITLE, $COLUMN_SONG_FILENAME FROM $TABLE_SONGS"

        val db = this.writableDatabase

        val cursor = db.rawQuery(query, null)

        var product: Song? = null

        Log.d("LIZARD", "Count START")
        while (cursor.moveToNext()) {
            val id = cursor.getInt(0)
            val title = cursor.getString(1)
            val filename = cursor.getString(2)
            product = Song(id, title, filename)
            Log.d("LIZARD", filename)

            ret.add(Song(id, title, filename))
        }
        cursor.close()
        Log.d("LIZARD", "Count END")

        db.close()

        return ret
    }

    fun nuke()
    {
        Log.d("LIZARD", "DBHelper nuke start")

        val db = this.writableDatabase

        // Kill the filename index
        db.execSQL("DROP INDEX IF EXISTS " + INDEX_SONGS_FILENAME)

        // kill the songs table
        val CREATE_PRODUCTS_TABLE = ("DROP TABLE " + TABLE_SONGS)
        db.execSQL(CREATE_PRODUCTS_TABLE)

        this.onCreate(db)

        Log.d("LIZARD", "DBHelper nuke done")
    }
}
class DataManager(context: Context) {

    val db = DBHelper(context, null, null, 1)
    val songPlayer = SongPlayer(context)

    //    ...
    companion object {
        lateinit var shared: DataManager
    }
}
