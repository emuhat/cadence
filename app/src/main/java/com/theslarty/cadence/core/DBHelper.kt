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
import com.theslarty.cadence.types.SongBPM
import com.theslarty.cadence.types.SongData
import com.theslarty.cadence.types.SongDisplayInfo
import com.theslarty.cadence.types.SongFilter
import com.theslarty.cadence.types.SongID
import com.theslarty.cadence.types.Status
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import kotlin.system.measureTimeMillis


class DBHelper(
    context: Context, name: String?,
    factory: SQLiteDatabase.CursorFactory?, version: Int,
) : SQLiteOpenHelper(context, DATABASE_NAME, factory, DATABASE_VERSION) {

    private var _context = context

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
        val COLUMN_SONG_PREROLL_LENGTH = "preroll_length"
        val COLUMN_SONG_OFFSET_END = "offset_end"
        val COLUMN_SONG_POSTROLL_LENGTH = "postroll_length"
        val COLUMN_SONG_TRACK_LOUDNESS = "track_loudness"

        val ALL_SONG_COLUMNS =
            "$COLUMN_ID, $COLUMN_SONG_FILENAME, $COLUMN_SONG_TITLE, $COLUMN_SONG_ARTIST, $COLUMN_SONG_ALBUM, $COLUMN_SONG_DURATION, $COLUMN_SONG_BPM, $COLUMN_SONG_STATUS, $COLUMN_SONG_TRACK_LOUDNESS, $COLUMN_SONG_FLAGS"

        val INDEX_SONGS_FILENAME = "idx_songs_filename"

        val BPM_LOCKED_SHIFT = 0
        val START_OFFSET_LOCKED_SHIFT = 1
        val END_OFFSET_LOCKED_SHIFT = 2
        val PREROLL_FADE_ENABLED_SHIFT = 3
        val POSTROLL_FADE_ENABLED_SHIFT = 4
    }

    override fun onCreate(db: SQLiteDatabase) {

//        Log.d("LIZARD", "DBHelper onCreate A")

        val CREATE_SONGS_TABLE =
            ("CREATE TABLE $TABLE_SONGS ($COLUMN_ID INTEGER PRIMARY KEY, $COLUMN_SONG_FILENAME TEXT, $COLUMN_SONG_TITLE TEXT, $COLUMN_SONG_ARTIST TEXT, $COLUMN_SONG_ALBUM TEXT, $COLUMN_SONG_DURATION REAL, $COLUMN_SONG_BPM REAL, $COLUMN_SONG_STATUS INTEGER, $COLUMN_SONG_OFFSET_START REAL, $COLUMN_SONG_PREROLL_LENGTH REAL, $COLUMN_SONG_OFFSET_END REAL, $COLUMN_SONG_POSTROLL_LENGTH REAL, $COLUMN_SONG_TRACK_LOUDNESS REAL, $COLUMN_SONG_FLAGS INTEGER)")
//        Log.d("LIZARD", CREATE_SONGS_TABLE)
        db.execSQL(CREATE_SONGS_TABLE)


        val CREATE_SONGS_FILENAME_INDEX =
            ("CREATE UNIQUE INDEX $INDEX_SONGS_FILENAME ON $TABLE_SONGS ($COLUMN_SONG_FILENAME)")
//        Log.d("LIZARD", CREATE_SONGS_FILENAME_INDEX)
        db.execSQL(CREATE_SONGS_FILENAME_INDEX)

//        Log.d("LIZARD", "DBHelper onCreate B")
    }

    override fun onUpgrade(
        db: SQLiteDatabase, oldVersion: Int,
        newVersion: Int,
    ) {

//        Log.d("LIZARD", "DBHelper onUpgrade")

//        db.execSQL("DROP INDEX IF EXISTS " + INDEX_SONGS_FILENAME)
//        db.execSQL("DROP TABLE IF EXISTS " + TABLE_SONGS)

        nuke()      // long term this is a very bad idea
    }

    private fun insertBlankSong(): SongID {
        val values = ContentValues()
        values.putNull(COLUMN_SONG_FILENAME)
        val db = this.writableDatabase
        val newlyInsertedRow =
            db.insertWithOnConflict(TABLE_SONGS, null, values, SQLiteDatabase.CONFLICT_IGNORE)
        db.close()

        return SongID(newlyInsertedRow.toInt())
    }

    fun addSong(sdat: SongData) {
        val newlyInsertedSongID = insertBlankSong()
        updateDataForSongID(newlyInsertedSongID, sdat)

//        Log.d(
//            "LIZARD",
//            "DBHelper addSong " + sdat.filename + " " + sdat.duration + " " + newlyInsertedSongID.value
//        )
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


    fun getSongs(songFilter: SongFilter): MutableList<SongID> {
        val ret = arrayListOf<SongID>()

        val query = when (songFilter) {
            SongFilter.ALL -> getBasicSongSelectQuery("order by title COLLATE NOCASE asc")
            SongFilter.MARKED -> getBasicSongSelectQuery("where title not like '%150%' order by title COLLATE NOCASE asc")
            SongFilter.TODO -> getBasicSongSelectQuery("where status = ${Status.TODO.value} order by title COLLATE NOCASE asc")
            SongFilter.ACTIVE -> getBasicSongSelectQuery("where status = ${Status.ACTIVE.value} order by title COLLATE NOCASE asc")
            SongFilter.IGNORED -> getBasicSongSelectQuery("where status = ${Status.IGNORED.value} order by title COLLATE NOCASE asc")
            SongFilter.DUPES -> getDuplicateSongsQuery(" order by title COLLATE NOCASE asc, status desc")
            SongFilter.NEW_DUPES -> getDuplicateSongsQuery("where a.status = ${Status.TODO.value} order by title COLLATE NOCASE asc, status desc")
        }

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            ret.add(getSongIDFromCursor(cursor))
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

    fun updateTrackLoudnessForSongID(id: SongID, track_loudness: Float?) {
        val values = ContentValues()

        if (track_loudness != null) {
            values.put(COLUMN_SONG_TRACK_LOUDNESS, track_loudness)
        } else {
            values.putNull(COLUMN_SONG_TRACK_LOUDNESS)
        }

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(id.value.toString()));
        db.close()
    }

    fun updateBasicsForSongID(
        id: SongID,
        filename: String,
        title: String?,
        artist: String?,
        album: String?,
        duration: Float,
    ) {
        val values = ContentValues()

        // filename
        values.put(COLUMN_SONG_FILENAME, filename)

        // title
        if (title != null) {
            values.put(COLUMN_SONG_TITLE, title)
        } else {
            values.putNull(COLUMN_SONG_TITLE)
        }

        // artist
        if (artist != null) {
            values.put(COLUMN_SONG_ARTIST, artist)
        } else {
            values.putNull(COLUMN_SONG_ARTIST)
        }

        // album
        if (album != null) {
            values.put(COLUMN_SONG_ALBUM, album)
        } else {
            values.putNull(COLUMN_SONG_ALBUM)
        }

        // duration
        values.put(COLUMN_SONG_DURATION, duration)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(id.value.toString()));
        db.close()
    }

    fun getTrackLoudnessForSongID(id: SongID): Float? {
        val query =
            "SELECT $COLUMN_SONG_TRACK_LOUDNESS from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            val res = cursor.getFloatOrNull(0)
            if (res != null && res.isFinite()) {
                return res
            }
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

    fun getArtistForSongID(id: SongID): String? {
        val query = "SELECT $COLUMN_SONG_ARTIST from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getStringOrNull(0)
        }
        return null
    }

    fun getAlbumForSongID(id: SongID): String? {
        val query = "SELECT $COLUMN_SONG_ALBUM from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getStringOrNull(0)
        }
        return null
    }

    fun getDurationForSongID(id: SongID): Float {
        val query = "SELECT $COLUMN_SONG_DURATION from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getFloat(0)
        }
        return 0.0f
    }

    fun getFilenameForSongID(id: SongID): String {
        val query = "SELECT $COLUMN_SONG_FILENAME from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getString(0)
        }
        return ""
    }

    fun getStatusForSongID(id: SongID): Status {
        val query = "SELECT $COLUMN_SONG_STATUS from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return Status.fromInt(cursor.getInt(0))
        }
        return Status.TODO
    }

    fun getStartOffsetForSongID(id: SongID): Float {
        val query =
            "SELECT $COLUMN_SONG_OFFSET_START from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getFloat(0)
        }
        return 0.0f
    }

    fun getPrerollLengthForSongID(id: SongID): Float {
        val query =
            "SELECT $COLUMN_SONG_PREROLL_LENGTH from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getFloat(0)
        }
        return 0.0f
    }

    fun getPostrollLengthForSongID(id: SongID): Float {
        val query =
            "SELECT $COLUMN_SONG_POSTROLL_LENGTH from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getFloat(0)
        }
        return 0.0f
    }

    fun getSongDisplayInfoForSongID(songID: SongID): SongDisplayInfo {

        val query =
            "SELECT $COLUMN_SONG_STATUS, $COLUMN_SONG_TITLE, $COLUMN_SONG_ARTIST from $TABLE_SONGS WHERE $COLUMN_ID =" + songID.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            val status = Status.fromInt(cursor.getInt(0))
            val title = cursor.getStringOrNull(1)
            val artist = cursor.getStringOrNull(2)
            return SongDisplayInfo(
                songID, status,
                if (title != null) title else "",
                if (artist != null) artist else ""
            )
        }
        return SongDisplayInfo(songID)
    }

    fun updateStartOffsetForSongID(id: SongID, startOffset: Float) {
        val values = ContentValues()
        values.put(COLUMN_SONG_OFFSET_START, startOffset)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(id.value.toString()));
        db.close()
    }

    fun updatePrerollLengthForSongID(id: SongID, startOffset: Float) {
        val values = ContentValues()
        values.put(COLUMN_SONG_PREROLL_LENGTH, startOffset)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(id.value.toString()));
        db.close()
    }

    fun updatePostrollLengthForSongID(id: SongID, endOffset: Float) {
        val values = ContentValues()
        values.put(COLUMN_SONG_POSTROLL_LENGTH, endOffset)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(id.value.toString()));
        db.close()
    }

    fun getEndOffsetForSongID(id: SongID): Float {
        val query = "SELECT $COLUMN_SONG_OFFSET_END from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getFloat(0)
        }
        return 0.0f
    }

    fun updateEndOffsetForSongID(id: SongID, endOffset: Float) {
        val values = ContentValues()
        values.put(COLUMN_SONG_OFFSET_END, endOffset)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(id.value.toString()));
        db.close()
    }

    private fun setFlagInDB(id: SongID, whichBit: Int, value: Boolean) {
        val newFlags = setBit(getFlagsForSongID(id), whichBit, value)
        updateFlagsForSongID(id, newFlags)
    }

    private fun updateFlagsForSongID(id: SongID, flags: Int) {
        val values = ContentValues()
        values.put(COLUMN_SONG_FLAGS, flags)

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(id.value.toString()));
        db.close()
    }

    fun setIsBPMLockedForSongID(id: SongID, isLocked: Boolean) {
        setFlagInDB(id, BPM_LOCKED_SHIFT, isLocked)
    }

    fun isBPMLockedForSongID(id: SongID): Boolean {
        return isBitSet(getFlagsForSongID(id), BPM_LOCKED_SHIFT)
    }

    fun setIsStartOffsetLockedForSongID(id: SongID, isLocked: Boolean) {
        setFlagInDB(id, START_OFFSET_LOCKED_SHIFT, isLocked)
    }

    fun isStartOffsetLockedForSongID(id: SongID): Boolean {
        return isBitSet(getFlagsForSongID(id), START_OFFSET_LOCKED_SHIFT)
    }

    fun isEndOffsetLockedForSongID(id: SongID): Boolean {
        return isBitSet(getFlagsForSongID(id), END_OFFSET_LOCKED_SHIFT)
    }

    fun setIsEndOffsetLockedForSongID(id: SongID, isLocked: Boolean) {
        setFlagInDB(id, END_OFFSET_LOCKED_SHIFT, isLocked)
    }

    fun setIsPrerollFadeEnabledForSongID(id: SongID, isEnabled: Boolean) {
        setFlagInDB(id, PREROLL_FADE_ENABLED_SHIFT, isEnabled)
    }

    fun isPrerollFadeEnabledForSongID(id: SongID): Boolean {
        return isBitSet(getFlagsForSongID(id), PREROLL_FADE_ENABLED_SHIFT)
    }

    fun setIsPostrollFadeEnabledForSongID(id: SongID, isLocked: Boolean) {
        setFlagInDB(id, POSTROLL_FADE_ENABLED_SHIFT, isLocked)
    }

    fun isPostrollFadeEnabledForSongID(id: SongID): Boolean {
        return isBitSet(getFlagsForSongID(id), POSTROLL_FADE_ENABLED_SHIFT)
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

    private fun getFlagsForSongID(id: SongID): Int {
        val query = "SELECT $COLUMN_SONG_FLAGS from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getInt(0)
        }
        return 0
    }

    fun getBPMForSongID(id: SongID): SongBPM {
        val query = "SELECT $COLUMN_SONG_BPM from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return SongBPM(cursor.getFloatOrNull(0))
        }
        return SongBPM(null)
    }

    fun updateBPMForSongID(id: SongID, bpm: Float?) {
        val values = ContentValues()

        if (bpm != null) {
            values.put(COLUMN_SONG_BPM, bpm)
        } else {
            values.putNull(COLUMN_SONG_BPM)
        }

        val db = this.writableDatabase
        db.update(TABLE_SONGS, values, "_id = ?", arrayOf(id.value.toString()));
        db.close()
    }

    fun deleteSong(id: SongID): Boolean {
        val filename = getFilenameForSongID(id)

        val fdelete: File = File(filename)
        if (!fdelete.delete()) {
            return false
        }

        val db = this.writableDatabase
        db.delete(TABLE_SONGS, "_id=?", arrayOf<String>(id.value.toString()))
        db.close()

        return true
    }

    fun forgetSong(id: SongID) {
        val db = this.writableDatabase
        db.delete(TABLE_SONGS, "_id=?", arrayOf<String>(id.value.toString()))
        db.close()
    }

    private fun getSongIDFromCursor(cursor: Cursor): SongID {
        return SongID(cursor.getInt(0))
    }

    fun songById(id: Int): SongID? {
        val query = getBasicSongSelectQuery("where _id=" + id)

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return getSongIDFromCursor(cursor)
        }

        return null
    }

    fun numActiveSongs(): Int {
        val query =
            "select count(*) from $TABLE_SONGS where $COLUMN_SONG_STATUS = ${Status.ACTIVE.value}"

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getInt(0)
        }

        return 0
    }

    fun randomActiveSongList(startOffset: Int, numSongs: Int): Array<SongID> {
        var mutList = mutableListOf<SongID>()

        val query =
            getBasicSongSelectQuery("where status = ${Status.ACTIVE.value} ORDER BY $COLUMN_ID LIMIT $numSongs OFFSET $startOffset")

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            mutList.add(getSongIDFromCursor(cursor))
        }

        return mutList.toTypedArray()
    }

    fun randomActiveSong(): SongID? {
        val query =
            getBasicSongSelectQuery("where status = ${Status.ACTIVE.value} ORDER BY RANDOM() LIMIT 1")

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return getSongIDFromCursor(cursor)
        }

        return null
    }

    fun nuke() {
//        Log.d("LIZARD", "DBHelper nuke start")

        val db = this.writableDatabase
//        Log.d("LIZARD", "DBHelper nuke start 1")


        // Kill the filename index
        db.execSQL("DROP INDEX IF EXISTS " + INDEX_SONGS_FILENAME)

//        Log.d("LIZARD", "DBHelper nuke start 2")

        // kill the songs table
        val CREATE_PRODUCTS_TABLE = ("DROP TABLE IF EXISTS " + TABLE_SONGS)
//        Log.d("LIZARD", "DBHelper nuke start 3")

        db.execSQL(CREATE_PRODUCTS_TABLE)


//        Log.d("LIZARD", "DBHelper nuke start 4")

        this.onCreate(db)

//        Log.d("LIZARD", "DBHelper nuke done")
    }

    fun export() {
        try {
            val mutableList = mutableListOf<SongData>()

            val timeInMills = measureTimeMillis {




//                return "SELECT $ALL_SONG_COLUMNS FROM $TABLE_SONGS " + ending

//                val db = this.readableDatabase
//                val query = "SELECT $ALL_SONG_COLUMNS FROM $TABLE_SONGS"
//                val cursor = db.rawQuery(query, null)
//
//                while (cursor.moveToNext()) {
////                    ret.add(getSongIDFromCursor(cursor))
//
////                    "$COLUMN_ID, $COLUMN_SONG_FILENAME, $COLUMN_SONG_TITLE, $COLUMN_SONG_ARTIST, $COLUMN_SONG_ALBUM, $COLUMN_SONG_DURATION, $COLUMN_SONG_BPM, $COLUMN_SONG_STATUS, $COLUMN_SONG_TRACK_LOUDNESS, $COLUMN_SONG_FLAGS"
//
//                }
//                cursor.close()
//                db.close()



                val all_songs = getSongs(SongFilter.ALL)
                for (songID in all_songs) {
                    val sdat_song = SongData(
                        getFilenameForSongID(songID),
                        getTitleForSongID(songID),
                        getArtistForSongID(songID),
                        getAlbumForSongID(songID),
                        getDurationForSongID(songID),
                        getBPMForSongID(songID).bpm,
                        getTrackLoudnessForSongID(songID),
                        getStartOffsetForSongID(songID),
                        getPrerollLengthForSongID(songID),
                        getEndOffsetForSongID(songID),
                        getPostrollLengthForSongID(songID),
                        getStatusForSongID(songID).value,
                        getFlagsForSongID(songID)
                    )
                    mutableList.add(sdat_song)
                }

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

            val text = "Exported " + mutableList.size + " -- $timeInMills ms"
            val duration = Toast.LENGTH_SHORT
            val toast = Toast.makeText(_context, text, duration)
            toast.show()
        } catch (e: Exception) {
            val duration = Toast.LENGTH_SHORT
            val toast = Toast.makeText(_context, e.toString(), duration)
            toast.show()

            Log.d("LIZARD", e.toString())
        }
    }


    private fun updateDataForSongID(id: SongID, sdat: SongData) {
        updateBasicsForSongID(
            id, sdat.filename, sdat.title, sdat.artist, sdat.album, sdat.duration
        )
        updateTrackLoudnessForSongID(id, sdat.trackLoudness)
        updateBPMForSongID(id, sdat.bpm)
        updateStartOffsetForSongID(id, sdat.startOffset)
        updatePrerollLengthForSongID(id, sdat.prerollLength)
        updateEndOffsetForSongID(id, sdat.endOffset)
        updatePostrollLengthForSongID(id, sdat.postrollLength)
        updateStatusForSongID(id, Status.fromInt(sdat.status))
        updateFlagsForSongID(id, sdat.flags)
    }

    fun import() {
        try {
            val fileName = "export.txt"
            val path: File =
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)

            val importedStr = File(path, fileName).readText()
            val imported_list = Json.decodeFromString<List<SongData>>(importedStr)

            val timeInMills = measureTimeMillis {
                for (sdat in imported_list) {
                    var maybe_id = getIDForFilename(sdat.filename)
                    if (maybe_id == null) {
                        maybe_id = insertBlankSong()
                    }

                    updateDataForSongID(maybe_id, sdat)
                }
            }

            val text = "Imported " + imported_list.size + " -- $timeInMills ms"
            val duration = Toast.LENGTH_SHORT
            val toast = Toast.makeText(_context, text, duration)
            toast.show()

        } catch (e: Exception) {
            val duration = Toast.LENGTH_SHORT
            val toast = Toast.makeText(_context, e.toString(), duration)
            toast.show()
        }
    }

    fun getSmartDeleteList(): MutableList<SongID> {
        var dupesList = getSongs(SongFilter.DUPES)
        var deleteList = arrayListOf<SongID>()

        fun isDupe(i: Int, j: Int): Boolean {
            var iTitle = getTitleForSongID(dupesList[i])
            var jTitle = getTitleForSongID(dupesList[j])
            if (iTitle != jTitle) return false
            var iArtist = getArtistForSongID(dupesList[i])
            var jArtist = getArtistForSongID(dupesList[j])
            if (iArtist != jArtist) return false
            return true
        }

        fun figureOut(i: Int, count: Int) {
            Log.d("LIZARD", "i $i  count $count")

            // See if any of these are active
            var activeIndex: Int? = null
            for (c in 0 until count) {
                var status = getStatusForSongID(dupesList[i + c])

                if (status == Status.ACTIVE) {
                    activeIndex = c
                    break
                }
            }

            if (activeIndex == null) activeIndex = 0

            Log.d("LIZARD", "      keep $activeIndex")
            for (c in 0 until count) {
                if (c == activeIndex) continue;
                var deleteSongID = dupesList[i + c]
                var deleteSongTitle = getTitleForSongID(deleteSongID)
                var deleteSongStatus = getStatusForSongID(deleteSongID)
                Log.d("LIZARD", "   delete! $deleteSongID $deleteSongStatus $deleteSongTitle")
                deleteList.add(deleteSongID)
            }
        }

        var i = 0
        Log.d("LIZARD", "SmartDupe StART")
        while (i < dupesList.size) {

            var j = i + 1
            while (j < dupesList.size && isDupe(i, j)) {
                j++
            }

            figureOut(i, j - i)
            i = j
        }
        Log.d("LIZARD", "SmartDupe END")

        return deleteList
    }

    fun deleteSongsFromList(deleteList: MutableList<SongID>): Int {
        var nFailed = 0
        for (c in deleteList) {
            if (!deleteSong(c)) {
                nFailed++
            }
        }
        return nFailed
    }

//    fun awesome() {
//        val values = ContentValues()
//        values.put(COLUMN_SONG_STATUS, Status.TODO.value)
//
//        val db = this.writableDatabase
//        db.update(TABLE_SONGS, values, "$COLUMN_SONG_STATUS = ?", arrayOf(Status.ACTIVE.value.toString()));
//        db.close()
//    }
}
