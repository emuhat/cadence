package com.theslarty.ocho

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.Context
import android.content.ContentValues
import android.util.Log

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
        values.put(COLUMN_SONG_TITLE, song.title)

        val db = this.writableDatabase

        db.insert(TABLE_SONGS, null, values)
        db.close()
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

    //    ...
    companion object {
        lateinit var shared: DataManager
    }
}
