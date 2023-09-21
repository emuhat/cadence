package com.theslarty.ocho

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log

class DBHelper(context: Context, name: String?,
               factory: SQLiteDatabase.CursorFactory?, version: Int)
    : SQLiteOpenHelper(context, DATABASE_NAME, factory, DATABASE_VERSION) {

    companion object {
        private val DATABASE_VERSION = 1
        private val DATABASE_NAME = "ochoDB.db"
        val TABLE_SONGS = "songs"

        val COLUMN_ID = "_id"
        val COLUMN_SONG_FILENAME = "filename"
        val COLUMN_SONG_TITLE = "title"
        val COLUMN_SONG_ARTIST = "artist"
        val COLUMN_SONG_ALBUM = "album"

        val INDEX_SONGS_FILENAME = "idx_songs_filename"
    }

    override fun onCreate(db: SQLiteDatabase) {

        Log.d("LIZARD", "DBHelper onCreate A")

        val CREATE_SONGS_TABLE = ("CREATE TABLE "
                + TABLE_SONGS + "("
                + COLUMN_ID + " INTEGER PRIMARY KEY,"
                + COLUMN_SONG_FILENAME + " TEXT, "
                + COLUMN_SONG_TITLE + " TEXT, "
                + COLUMN_SONG_ARTIST + " TEXT, "
                + COLUMN_SONG_ALBUM + " TEXT "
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

//        db.execSQL("DROP INDEX IF EXISTS " + INDEX_SONGS_FILENAME)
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
        if (song.artist != null)
        {
            values.put(COLUMN_SONG_ARTIST, song.artist)
        }
        if (song.album != null)
        {
            values.put(COLUMN_SONG_ALBUM, song.album)
        }

        val db = this.writableDatabase
        val ret = db.insertWithOnConflict(TABLE_SONGS, null, values, SQLiteDatabase.CONFLICT_IGNORE)
        db.close()

        Log.d("LIZARD", "DBHelper addSong " + song.filename + ret)
    }

    fun doesSongExistAtPath(path: String): Boolean {
        val db = this.readableDatabase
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
            "SELECT $COLUMN_ID, $COLUMN_SONG_FILENAME, $COLUMN_SONG_TITLE, $COLUMN_SONG_ARTIST, $COLUMN_SONG_ALBUM FROM $TABLE_SONGS"

        Log.d("LIZARD", query)

        val db = this.readableDatabase

        val cursor = db.rawQuery(query, null)

        Log.d("LIZARD", "Count START")
        while (cursor.moveToNext()) {
            val id = cursor.getInt(0)
            val filename = cursor.getString(1)
            val title = cursor.getString(2)
            val artist = cursor.getString(3)
            val album = cursor.getString(4)
            Log.d("LIZARD", filename + " " + title + " " + artist + " " + album)

            ret.add(Song(id, filename, title, artist, album))
        }
        cursor.close()
        Log.d("LIZARD", "Count END")

        db.close()

        return ret
    }

    fun randomSong() : Song?
    {
        Log.d("LIZARD", "Random Song")
        val query =
            "SELECT $COLUMN_ID, $COLUMN_SONG_FILENAME, $COLUMN_SONG_TITLE, $COLUMN_SONG_ARTIST, $COLUMN_SONG_ALBUM FROM $TABLE_SONGS ORDER BY RANDOM() LIMIT 1"

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)
        var product: Song? = null

        if (cursor.moveToNext()) {
            val id = cursor.getInt(0)
            val filename = cursor.getString(1)
            val title = cursor.getString(2)
            val artist = cursor.getString(3)
            val album = cursor.getString(4)
            Log.d("LIZARD", "Random Song filename " + filename)
            var product = Song(id, filename, title, artist, album)
            Log.d("LIZARD", "Random Song product.filename " + product.filename)
            return product
        }

        return null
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
