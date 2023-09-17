package com.theslarty.ocho

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.Context
import android.content.ContentValues
import android.util.Log

class DBHelper(context: Context, name: String?,
                  factory: SQLiteDatabase.CursorFactory?, version: Int)
    : SQLiteOpenHelper(context, DATABASE_NAME, factory, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {

        Log.d("LIZARD", "DBHelper onCreate A")

        val CREATE_PRODUCTS_TABLE = ("CREATE TABLE " +
                TABLE_PRODUCTS + "("
                + COLUMN_ID + " INTEGER PRIMARY KEY,"
                + COLUMN_TITLE + " TEXT"
                + ")")
        db.execSQL(CREATE_PRODUCTS_TABLE)

        Log.d("LIZARD", "DBHelper onCreate B")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int,
                           newVersion: Int) {

        Log.d("LIZARD", "DBHelper onUpgrade")
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_PRODUCTS)
        onCreate(db)
    }

    companion object {
        private val DATABASE_VERSION = 2
        private val DATABASE_NAME = "ochoDB.db"
        val TABLE_PRODUCTS = "songs"

        val COLUMN_ID = "_id"
        val COLUMN_TITLE = "title"
    }
}
class DataManager(context: Context) {
//    ...
    companion object {
        lateinit var shared: DataManager
    }
}
