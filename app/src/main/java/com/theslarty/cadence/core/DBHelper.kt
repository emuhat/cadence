package com.theslarty.cadence.core

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Environment
import android.util.Log
import android.widget.Toast
import androidx.core.database.getFloatOrNull
import androidx.core.database.getStringOrNull
import com.theslarty.cadence.types.SongImEx
import com.theslarty.cadence.types.Song
import com.theslarty.cadence.types.SongFilter
import com.theslarty.cadence.types.SongID
import com.theslarty.cadence.types.SongPlaySpec
import com.theslarty.cadence.types.Status
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import java.io.FileOutputStream
import java.io.OutputStreamWriter


class DBHelper(
    context: Context, name: String?,
    factory: SQLiteDatabase.CursorFactory?, version: Int,
) : SQLiteOpenHelper(context, DATABASE_NAME, factory, DATABASE_VERSION) {

    private var _context = context;

    companion object {
        private val DATABASE_VERSION = 1
        private val DATABASE_NAME = "cadenceDB.db"
        val TABLE_SONGS = "songs"

        val COLUMN_ID = "_id"
        val COLUMN_SONG_FILENAME = "filename"
        val COLUMN_SONG_TITLE = "title"
        val COLUMN_SONG_ARTIST = "artist"
        val COLUMN_SONG_ALBUM = "album"
        val COLUMN_SONG_DURATION = "duration"
        val COLUMN_SONG_BPM = "bpm"
        val COLUMN_SONG_STATUS = "status"
        val COLUMN_SONG_FLAGS = "flags"
        val COLUMN_SONG_OFFSET_START = "offset_start"
        val COLUMN_SONG_OFFSET_END = "offset_end"
        val COLUMN_SONG_TRACK_LOUDNESS = "track_loudness"

        val ALL_SONG_COLUMNS =
            "$COLUMN_ID, $COLUMN_SONG_FILENAME, $COLUMN_SONG_TITLE, $COLUMN_SONG_ARTIST, $COLUMN_SONG_ALBUM, $COLUMN_SONG_DURATION, $COLUMN_SONG_BPM, $COLUMN_SONG_STATUS, $COLUMN_SONG_TRACK_LOUDNESS, $COLUMN_SONG_FLAGS"

        val INDEX_SONGS_FILENAME = "idx_songs_filename"

        val BPM_LOCKED_SHIFT = 0
        val START_OFFSET_LOCKED_SHIFT = 1
        val END_OFFSET_LOCKED_SHIFT = 2
    }

    override fun onCreate(db: SQLiteDatabase) {

        Log.d("LIZARD", "DBHelper onCreate A")

        val CREATE_SONGS_TABLE =
            ("CREATE TABLE " + TABLE_SONGS + "(" + COLUMN_ID + " INTEGER PRIMARY KEY," + COLUMN_SONG_FILENAME + " TEXT, " + COLUMN_SONG_TITLE + " TEXT, " + COLUMN_SONG_ARTIST + " TEXT, " + COLUMN_SONG_ALBUM + " TEXT, " + COLUMN_SONG_DURATION + " REAL, " + COLUMN_SONG_BPM + " REAL, " + COLUMN_SONG_STATUS + " INTEGER, " + COLUMN_SONG_OFFSET_START + " REAL, " + COLUMN_SONG_OFFSET_END + " REAL, " + COLUMN_SONG_TRACK_LOUDNESS + " REAL, " + COLUMN_SONG_FLAGS + " INTEGER" + ")")
        Log.d("LIZARD", CREATE_SONGS_TABLE)
        db.execSQL(CREATE_SONGS_TABLE)


        val CREATE_SONGS_FILENAME_INDEX =
            ("CREATE UNIQUE INDEX " + INDEX_SONGS_FILENAME + " ON " + TABLE_SONGS + "(" + COLUMN_SONG_FILENAME + ")")
        Log.d("LIZARD", CREATE_SONGS_FILENAME_INDEX)
        db.execSQL(CREATE_SONGS_FILENAME_INDEX)

        Log.d("LIZARD", "DBHelper onCreate B")
    }

    override fun onUpgrade(
        db: SQLiteDatabase, oldVersion: Int,
        newVersion: Int,
    ) {

        Log.d("LIZARD", "DBHelper onUpgrade")

//        db.execSQL("DROP INDEX IF EXISTS " + INDEX_SONGS_FILENAME)
//        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SONGS)

        nuke()      // long term this is a very bad idea
    }

    fun addSong(song: Song) {

        val values = ContentValues()
        values.put(COLUMN_SONG_FILENAME, song.filename)
        if (song.title != null) {
            values.put(COLUMN_SONG_TITLE, song.title)
        }
        if (song.artist != null) {
            values.put(COLUMN_SONG_ARTIST, song.artist)
        }
        if (song.album != null) {
            values.put(COLUMN_SONG_ALBUM, song.album)
        }
        values.put(COLUMN_SONG_DURATION, song.duration)
        if (song.bpm != null) {
            values.put(COLUMN_SONG_BPM, song.bpm)
        }
        values.put(COLUMN_SONG_STATUS, song.status.value)

        val db = this.writableDatabase
        val ret = db.insertWithOnConflict(TABLE_SONGS, null, values, SQLiteDatabase.CONFLICT_IGNORE)
        db.close()

        Log.d("LIZARD", "DBHelper addSong " + song.filename + " " + song.duration)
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


    fun getSongs(songFilter: SongFilter): MutableList<Song> {
        val ret = arrayListOf<Song>()

        val query = when (songFilter) {
            SongFilter.ALL -> getBasicSongSelectQuery("order by title")
            SongFilter.MARKED -> getBasicSongSelectQuery("where title not like '%150%' order by title")
            SongFilter.NEW -> getBasicSongSelectQuery("where status = ${Status.NEW.value} order by title")
            SongFilter.ACTIVE -> getBasicSongSelectQuery("where status = ${Status.ACTIVE.value} order by title")
            SongFilter.IGNORED -> getBasicSongSelectQuery("where status = ${Status.IGNORED.value} order by title")
            SongFilter.DUPES -> getDuplicateSongsQuery(" order by title")
            SongFilter.NEW_DUPES -> getDuplicateSongsQuery("where a.status = ${Status.NEW.value} order by title")
        }

        Log.d("LIZARD", query)

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            ret.add(getSongFromCursor(cursor))
        }
        cursor.close()
        db.close()

        return ret
    }

    private fun getBasicSongSelectQuery(ending: String): String {
        return "SELECT $ALL_SONG_COLUMNS FROM $TABLE_SONGS " + ending
    }

    private fun getDuplicateSongsQuery(whereClause: String): String {
        // https://chartio.com/learn/databases/how-to-find-duplicate-values-in-a-sql-table/
        var INNER_QUERY =
            "select $ALL_SONG_COLUMNS, count(*) from songs group by title, artist having count(*) > 1"
        return "SELECT a.* FROM songs a JOIN ($INNER_QUERY) b ON a.title = b.title AND a.artist = b.artist $whereClause"
    }

    fun updateStatusForSongID(id: SongID, status: Status) {
        val values = ContentValues()
        values.put(COLUMN_SONG_STATUS, status.value)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(id.value.toString()));
        db.close()
    }

    fun updateTrackLoudnessForSong(song: Song, track_loudness: Float) {
        val values = ContentValues()
        values.put(COLUMN_SONG_TRACK_LOUDNESS, track_loudness)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(song.id.value.toString()));
        db.close()
    }

    fun getTrackLoudnessForSong(song: Song): Float? {
        val query =
            "SELECT $COLUMN_SONG_TRACK_LOUDNESS from $TABLE_SONGS WHERE $COLUMN_ID =" + song.id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getFloatOrNull(0)
        }
        return null
    }

    fun getIDForFilename(filename: String): SongID? {
        val query = "SELECT $COLUMN_ID from $TABLE_SONGS WHERE $COLUMN_SONG_FILENAME = ?"
        val db = this.readableDatabase

        db.rawQuery(query, arrayOf(filename)).use { // .use requires API 16
            if (it.moveToFirst()) {
                return SongID(it.getInt(0))
            }
        }

        return null
    }

    fun getTitleForSongID(id: SongID): String? {
        val query = "SELECT $COLUMN_SONG_TITLE from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getStringOrNull(0)
        }
        return null
    }

    fun getArtistForSong(s: Song): String? {
        return s.artist
    }

    fun getAlbumForSong(s: Song): String? {
        return s.album
    }

    fun getDurationForSong(s: Song): Float {
        return s.duration
    }

    fun getFilenameForSong(s: Song): String {
        return s.filename
    }

    fun getStatusForSong(s: Song): Status {
        return s.status
    }

    fun getStartOffsetForSong(song: Song): Float {
        val query =
            "SELECT $COLUMN_SONG_OFFSET_START from $TABLE_SONGS WHERE $COLUMN_ID =" + song.id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getFloat(0)
        }
        return 0.0f
    }

    fun updateStartOffsetForSong(song: Song, startOffset: Float) {
        val values = ContentValues()
        values.put(COLUMN_SONG_OFFSET_START, startOffset)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(song.id.value.toString()));
        db.close()
    }

    fun getEndOffsetForSong(song: Song): Float {
        val query =
            "SELECT $COLUMN_SONG_OFFSET_END from $TABLE_SONGS WHERE $COLUMN_ID =" + song.id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getFloat(0)
        }
        return 0.0f
    }

    fun playSpecForSong(song: Song): SongPlaySpec {
        return SongPlaySpec(
            song.id, getFilenameForSong(song), getStartOffsetForSong(song)
        )
    }

    fun updateEndOffsetForSong(song: Song, endOffset: Float) {
        val values = ContentValues()
        values.put(COLUMN_SONG_OFFSET_END, endOffset)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(song.id.value.toString()));
        db.close()
    }

    private fun setFlagInDB(song: Song, whichBit: Int, value: Boolean) {
        val newFlags = setBit(getFlagsForSong(song), whichBit, value)
        val values = ContentValues()
        values.put(COLUMN_SONG_FLAGS, newFlags)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(song.id.value.toString()));
        db.close()
    }

    fun setIsBPMLockedForSong(song: Song, isLocked: Boolean) {
        setFlagInDB(song, BPM_LOCKED_SHIFT, isLocked)
    }

    fun isBPMLockedForSong(song: Song): Boolean {
        return isBitSet(getFlagsForSong(song), BPM_LOCKED_SHIFT)
    }

    fun setIsStartOffsetLockedForSong(song: Song, isLocked: Boolean) {
        setFlagInDB(song, START_OFFSET_LOCKED_SHIFT, isLocked)
    }

    fun isEndOffsetLockedForSong(song: Song): Boolean {
        return isBitSet(getFlagsForSong(song), END_OFFSET_LOCKED_SHIFT)
    }

    fun setIsEndOffsetLockedForSong(song: Song, isLocked: Boolean) {
        setFlagInDB(song, END_OFFSET_LOCKED_SHIFT, isLocked)
    }

    fun isStartOffsetLockedForSong(song: Song): Boolean {
        return isBitSet(getFlagsForSong(song), START_OFFSET_LOCKED_SHIFT)
    }


    private fun isBitSet(starting: Int, whichBit: Int): Boolean {
        val shifted = 1 shl whichBit
        return (starting and shifted) > 0
    }

    private fun setBit(starting: Int, whichBit: Int, value: Boolean): Int {
        val shifted = 1 shl whichBit
        if (value) {
            return starting or shifted
        } else {
            return starting and shifted.inv()
        }
    }

    private fun getFlagsForSong(song: Song): Int {
        val query = "SELECT $COLUMN_SONG_FLAGS from $TABLE_SONGS WHERE $COLUMN_ID =" + song.id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getInt(0)
        }
        return 0
    }

    fun getBPMForSong(song: Song): Float? {
        val query = "SELECT $COLUMN_SONG_BPM from $TABLE_SONGS WHERE $COLUMN_ID =" + song.id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getFloatOrNull(0)
        }
        return null
    }

    fun updateBPMForSong(song: Song, bpm: Float) {
        val values = ContentValues()
        values.put(COLUMN_SONG_BPM, bpm)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(song.id.value.toString()));
        db.close()
    }

    fun deleteSong(song: Song) {
        val db = this.writableDatabase
        db.delete(TABLE_SONGS, "_id=?", arrayOf<String>(song.id.value.toString()))
        db.close()

        val fdelete: File = File(song.filename)
        if (fdelete.delete()) {
            val toast = Toast.makeText(_context, "DELETED.", Toast.LENGTH_SHORT)
            toast.show()
        } else {
            val toast = Toast.makeText(_context, "NOT DELETED.", Toast.LENGTH_SHORT)
            toast.show()
        }
    }

    private fun getSongFromCursor(cursor: Cursor): Song {
        val id = cursor.getInt(0)
        val filename = cursor.getString(1)
        val title = cursor.getString(2)
        val artist = cursor.getString(3)
        val album = cursor.getString(4)
        val duration = cursor.getFloat(5)
        val bpm = cursor.getFloat(6)
        val status = cursor.getInt(7)
        val track_loudness = cursor.getFloat(8)
        return Song(
            SongID(id),
            filename,
            title,
            artist,
            album,
            duration,
            bpm,
            track_loudness,
            Status.fromInt(status)
        )
    }

    fun songById(id: Int): Song? {
        val query = getBasicSongSelectQuery("where _id=" + id)

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)
        var product: Song? = null

        if (cursor.moveToNext()) {
            return getSongFromCursor(cursor)
        }

        return null
    }

    fun randomSong(): Song? {
        Log.d("LIZARD", "Random Song")
        val query = getBasicSongSelectQuery("ORDER BY RANDOM() LIMIT 1")

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)
        var product: Song? = null

        if (cursor.moveToNext()) {
            return getSongFromCursor(cursor)
        }

        return null
    }

    fun nuke() {
        Log.d("LIZARD", "DBHelper nuke start")

        val db = this.writableDatabase
        Log.d("LIZARD", "DBHelper nuke start 1")


        // Kill the filename index
        db.execSQL("DROP INDEX IF EXISTS " + INDEX_SONGS_FILENAME)

        Log.d("LIZARD", "DBHelper nuke start 2")

        // kill the songs table
        val CREATE_PRODUCTS_TABLE = ("DROP TABLE IF EXISTS " + TABLE_SONGS)
        Log.d("LIZARD", "DBHelper nuke start 3")

        db.execSQL(CREATE_PRODUCTS_TABLE)


        Log.d("LIZARD", "DBHelper nuke start 4")

        this.onCreate(db)

        Log.d("LIZARD", "DBHelper nuke done")
    }

    fun export() {

        try {
            val mutableList = mutableListOf<SongImEx>()
            val all_songs = getSongs(SongFilter.ALL)
            for (song in all_songs) {
                val imex_song = SongImEx(
                    getFilenameForSong(song),
                    getTitleForSongID(song.id),
                    getArtistForSong(song),
                    getAlbumForSong(song),
                    getDurationForSong(song),
                    getBPMForSong(song),
                    getTrackLoudnessForSong(song),
                    getStartOffsetForSong(song),
                    getEndOffsetForSong(song),
                    getStatusForSong(song).value,
                    getFlagsForSong(song)
                )
                mutableList.add(imex_song)
            }

            val serializedString = Json.encodeToString(mutableList)

            val fileName = "export.txt"
            val path: File =
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            var stream = FileOutputStream(File(path, fileName))
            var w = OutputStreamWriter(stream, "UTF-8")
            w.write(serializedString)
            w.write("\n")
            w.close()

            val text = "Exported " + mutableList.size
            val duration = Toast.LENGTH_SHORT
            val toast = Toast.makeText(_context, text, duration)
            toast.show()
        } catch (e: Exception) {
            val duration = Toast.LENGTH_SHORT
            val toast = Toast.makeText(_context, e.toString(), duration)
            toast.show()
        }

        //            val heyo = Json.decodeFromString<List<ImExSong>>(serializedString)
//            val text = "Imported " + heyo.size
//            val duration = Toast.LENGTH_SHORT
//            val toast = Toast.makeText(_context, text, duration) // in Activity
//            toast.show()
    }

    fun import() {
        try {
            val fileName = "export.txt"
            val path: File =
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)

            val importedStr = File(path, fileName).readText()
            val imported_list = Json.decodeFromString<List<SongImEx>>(importedStr)

            for (imex_song in imported_list) {
                var maybe_id = getIDForFilename(imex_song.filename)

                if (maybe_id == null) {
                    continue
                }

                val id = maybe_id!!
//                var id = SongID(-1)
//                var filename: String
//                var title: String?
//                var artist: String?
//                var album: String?
//                var duration: Float = 0.0f
//                var bpm: Float?
//                var track_loudness: Float?
//                var startFrom: Float = 0.0f
//                var endAt: Float = 0.0f
//                lateinit var status: Status
                updateStatusForSongID(id, Status.fromInt(imex_song.status))
            }

            val text = "Imported " + imported_list.size
            val duration = Toast.LENGTH_SHORT
            val toast = Toast.makeText(_context, text, duration)
            toast.show()

        } catch (e: Exception) {
            val duration = Toast.LENGTH_SHORT
            val toast = Toast.makeText(_context, e.toString(), duration)
            toast.show()
        }
    }
}
