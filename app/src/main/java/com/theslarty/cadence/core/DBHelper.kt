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
import androidx.core.database.getIntOrNull
import androidx.core.database.getStringOrNull
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.category.Category
import com.theslarty.cadence.types.category.CategoryForSong
import com.theslarty.cadence.types.category.Superlist
import com.theslarty.cadence.types.id.CategoryID
import com.theslarty.cadence.types.id.PlayedSessionID
import com.theslarty.cadence.types.id.PlayedSongID
import com.theslarty.cadence.types.id.PlaylistID
import com.theslarty.cadence.types.id.RunSessionID
import com.theslarty.cadence.types.id.SongID
import com.theslarty.cadence.types.id.SongIDAndDuration
import com.theslarty.cadence.types.id.SuperlistEntryID
import com.theslarty.cadence.types.id.SuperlistID
import com.theslarty.cadence.types.imex.ImportExport
import com.theslarty.cadence.types.imex.PlaylistContent
import com.theslarty.cadence.types.imex.PlaylistEntry
import com.theslarty.cadence.types.imex.SongCategoryJunction
import com.theslarty.cadence.types.imex.SongData
import com.theslarty.cadence.types.playlist.PlaylistNameAndID
import com.theslarty.cadence.types.playlog.PlayEventType
import com.theslarty.cadence.types.playlog.PlayedSessionSummary
import com.theslarty.cadence.types.playlog.PlayedSongDetail
import com.theslarty.cadence.types.session.RunSessionData
import com.theslarty.cadence.types.session.RunSessionNameAndID
import com.theslarty.cadence.types.song.SongBPM
import com.theslarty.cadence.types.song.SongDisplayInfo
import com.theslarty.cadence.types.song.SongFilter
import com.theslarty.cadence.types.song.Status
import com.theslarty.cadence.types.superlist.SuperlistEntry
import com.theslarty.cadence.types.superlist.SuperlistEntryType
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
        private val DATABASE_VERSION = 3
        private val DATABASE_NAME = "cadenceDB.db"

        val COLUMN_ID = "_id"

        // Songs table
        val TABLE_SONGS = "songs"
        val COLUMN_SONG_FILENAME = "filename"
        val COLUMN_SONG_TITLE = "title"
        val COLUMN_SONG_ARTIST = "artist"
        val COLUMN_SONG_ALBUM = "album"
        val COLUMN_SONG_DURATION = "duration"
        val COLUMN_SONG_BPM = "bpm"
        val COLUMN_SONG_STATUS = "status"
        val COLUMN_SONG_FLAGS = "flags"
        val COLUMN_SONG_START_OFFSET = "offset_start"
        val COLUMN_SONG_PREROLL_LENGTH = "preroll_length"
        val COLUMN_SONG_END_OFFSET = "offset_end"
        val COLUMN_SONG_POSTROLL_LENGTH = "postroll_length"
        val COLUMN_SONG_TRACK_LOUDNESS = "track_loudness"

        // we INCLUDE the preroll but EXCLUDE the postroll
        val DURATION_SUBEXPR =
            "CASE WHEN $COLUMN_SONG_BPM IS NULL THEN $COLUMN_SONG_DURATION ELSE ($COLUMN_SONG_PREROLL_LENGTH + $COLUMN_SONG_END_OFFSET - $COLUMN_SONG_START_OFFSET) * ($COLUMN_SONG_BPM / ${Settings.defaultBPM}) END"

        val ALL_SONG_COLUMNS =
            "$COLUMN_ID, $COLUMN_SONG_FILENAME, $COLUMN_SONG_TITLE, $COLUMN_SONG_ARTIST, $COLUMN_SONG_ALBUM, $COLUMN_SONG_DURATION, $COLUMN_SONG_BPM, $COLUMN_SONG_STATUS, $COLUMN_SONG_TRACK_LOUDNESS, $COLUMN_SONG_FLAGS, $COLUMN_SONG_START_OFFSET, $COLUMN_SONG_END_OFFSET, $COLUMN_SONG_PREROLL_LENGTH, $COLUMN_SONG_POSTROLL_LENGTH, $DURATION_SUBEXPR"

        // Song filename index
        val INDEX_SONGS_FILENAME = "idx_songs_filename"

        // Categories table
        val TABLE_CATEGORIES = "categories"
        val COLUMN_CATEGORY_NAME = "name"
        val TABLE_SONG_CATEGORIES = "song_categories"

        // ID columns
        val COLUMN_SONG_ID = "song_id"
        val COLUMN_CATEGORY_ID = "category_id"
        val COLUMN_SUPERLIST_ENTRY_ID = "superlist_entry_id"
        val COLUMN_SUPERLIST_ID = "superlist_id"

        // Superlists
        val TABLE_SUPERLISTS = "superlists"
        val COLUMN_SUPERLIST_NAME = "name"

        // Superlist entry
        val TABLE_SUPERLIST_ENTRIES = "superlist_entries"
        val COLUMN_SUPERLIST_ENTRIES_TYPE = "type"
        val COLUMN_SUPERLIST_ENTRY_SHUFFLE = "shuffle"
        val COLUMN_SUPERLIST_ENTRY_LOOP = "loop"

        // Superlist ID groups
        val TABLE_SUPERLIST_ENTRY_CATEGORIES = "superlist_entry_categories"

        // Playlists
        val TABLE_PLAYLISTS = "playlists"
        val COLUMN_PLAYLIST_NAME = "name"

        // Playlist entries
        val TABLE_PLAYLIST_ENTRIES = "playlist_entries"
        val COLUMN_PLAYLIST_ID = "playlist_id"
        val COLUMN_PLAYLIST_ORDER = "playlist_order"

        // Sessions
        val TABLE_SESSIONS = "sessions"
        val COLUMN_SESSION_NAME = "name"
        val COLUMN_VOLUME = "volume"
        val COLUMN_ENABLE_MEDIA_CONTROLS = "enable_media_controls"
        val COLUMN_PLAY_LOGGING = "enable_play_logging"
        val COLUMN_SESSION_BPM = "bpm"

        // Play logging
        val TABLE_PLAYED_SESSIONS = "played_sessions"
        val TABLE_PLAYED_SONGS = "played_songs"
        val TABLE_PLAY_EVENTS = "play_events"
        val COLUMN_PLAYED_TIMESTAMP = "timestamp_ms"
        val COLUMN_RUN_SESSION_ID = "run_session_id"
        val COLUMN_PLAYED_SESSION_ID = "played_session_id"
        val COLUMN_PLAYED_SONG_ID = "played_song_id"
        val COLUMN_PLAY_EVENT_TYPE = "event_type"

        val BPM_LOCKED_SHIFT = 0
        val START_OFFSET_LOCKED_SHIFT = 1
        val END_OFFSET_LOCKED_SHIFT = 2
        val PREROLL_FADE_ENABLED_SHIFT = 3
        val POSTROLL_FADE_ENABLED_SHIFT = 4
    }

    override fun onCreate(db: SQLiteDatabase) {

        val createSongTable =
            ("CREATE TABLE $TABLE_SONGS ($COLUMN_ID INTEGER PRIMARY KEY, $COLUMN_SONG_FILENAME TEXT, $COLUMN_SONG_TITLE TEXT, $COLUMN_SONG_ARTIST TEXT, $COLUMN_SONG_ALBUM TEXT, $COLUMN_SONG_DURATION REAL, $COLUMN_SONG_BPM REAL, $COLUMN_SONG_STATUS INTEGER, $COLUMN_SONG_START_OFFSET REAL, $COLUMN_SONG_PREROLL_LENGTH REAL, $COLUMN_SONG_END_OFFSET REAL, $COLUMN_SONG_POSTROLL_LENGTH REAL, $COLUMN_SONG_TRACK_LOUDNESS REAL, $COLUMN_SONG_FLAGS INTEGER)")
        db.execSQL(createSongTable)

        val CREATE_SONGS_FILENAME_INDEX =
            ("CREATE UNIQUE INDEX $INDEX_SONGS_FILENAME ON $TABLE_SONGS ($COLUMN_SONG_FILENAME)")
        db.execSQL(CREATE_SONGS_FILENAME_INDEX)

        val createCategoryTable =
            ("CREATE TABLE $TABLE_CATEGORIES ($COLUMN_ID INTEGER PRIMARY KEY, $COLUMN_CATEGORY_NAME NAME)")
        db.execSQL(createCategoryTable)

        val createSongCategoryJunctionTable = """
            CREATE TABLE $TABLE_SONG_CATEGORIES (
                $COLUMN_SONG_ID INTEGER,
                $COLUMN_CATEGORY_ID INTEGER,
                FOREIGN KEY ($COLUMN_SONG_ID) REFERENCES $TABLE_SONGS($COLUMN_ID),
                FOREIGN KEY ($COLUMN_CATEGORY_ID) REFERENCES $TABLE_CATEGORIES($COLUMN_ID),
                PRIMARY KEY ($COLUMN_SONG_ID, $COLUMN_CATEGORY_ID)
            )
            """.trimIndent()
        db.execSQL(createSongCategoryJunctionTable)

        val createSuperlistsTable = """
            CREATE TABLE $TABLE_SUPERLISTS (
                $COLUMN_ID INTEGER PRIMARY KEY,
                $COLUMN_SUPERLIST_NAME TEXT
            )
            """.trimIndent()
        db.execSQL(createSuperlistsTable)

        val createSuperlistEntriesTable = """
            CREATE TABLE $TABLE_SUPERLIST_ENTRIES (
                $COLUMN_ID INTEGER PRIMARY KEY,
                $COLUMN_SUPERLIST_ENTRIES_TYPE INTEGER,
                $COLUMN_PLAYLIST_ID INTEGER,
                $COLUMN_SUPERLIST_ID INTEGER,
                $COLUMN_SUPERLIST_ENTRY_SHUFFLE INTEGER NOT NULL DEFAULT 0,
                $COLUMN_SUPERLIST_ENTRY_LOOP INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY ($COLUMN_SUPERLIST_ID) REFERENCES $TABLE_SUPERLISTS($COLUMN_ID)
            )
            """.trimIndent()
        db.execSQL(createSuperlistEntriesTable)

        val createSuperlistEntryCategoryJunctionTable = """
            CREATE TABLE $TABLE_SUPERLIST_ENTRY_CATEGORIES (
                $COLUMN_SUPERLIST_ENTRY_ID INTEGER,
                $COLUMN_CATEGORY_ID INTEGER,
                FOREIGN KEY ($COLUMN_SUPERLIST_ENTRY_ID) REFERENCES $TABLE_SUPERLIST_ENTRIES($COLUMN_ID),
                FOREIGN KEY ($COLUMN_CATEGORY_ID) REFERENCES $TABLE_CATEGORIES($COLUMN_ID),
                PRIMARY KEY ($COLUMN_SUPERLIST_ENTRY_ID, $COLUMN_CATEGORY_ID)
            )
            """.trimIndent()
        db.execSQL(createSuperlistEntryCategoryJunctionTable)

        val createSessionsTable = """
            CREATE TABLE $TABLE_SESSIONS (
                $COLUMN_ID INTEGER PRIMARY KEY,
                $COLUMN_SESSION_NAME TEXT,
                $COLUMN_SUPERLIST_ID INTEGER,
                $COLUMN_VOLUME INTEGER,
                $COLUMN_ENABLE_MEDIA_CONTROLS INTEGER,
                $COLUMN_PLAY_LOGGING INTEGER,
                $COLUMN_SESSION_BPM REAL,
                FOREIGN KEY ($COLUMN_SUPERLIST_ID) REFERENCES $TABLE_SUPERLISTS($COLUMN_ID)                
            )
            """.trimIndent()
        db.execSQL(createSessionsTable)

        val createPlaylistsTable = """
            CREATE TABLE $TABLE_PLAYLISTS (
                $COLUMN_ID INTEGER PRIMARY KEY,
                $COLUMN_PLAYLIST_NAME TEXT
            )
            """.trimIndent()
        db.execSQL(createPlaylistsTable)

        val createPlaylistEntriesTable = """
            CREATE TABLE $TABLE_PLAYLIST_ENTRIES (
                $COLUMN_ID INTEGER PRIMARY KEY,
                $COLUMN_PLAYLIST_ID INTEGER,
                $COLUMN_PLAYLIST_ORDER INTEGER,
                $COLUMN_SONG_ID INTEGER,
                FOREIGN KEY ($COLUMN_SONG_ID) REFERENCES $TABLE_SONGS($COLUMN_ID),
                FOREIGN KEY ($COLUMN_PLAYLIST_ID) REFERENCES $TABLE_PLAYLISTS($COLUMN_ID)
            )
            """.trimIndent()

        Log.d("LIZARD", createPlaylistEntriesTable)

        db.execSQL(createPlaylistEntriesTable)

        createPlayLogTables(db)

//        playlists:
        //  999  "test playlist"

        // entries:
        // 999 1 SongID(5)
        // 999 2 SongID(10)
    }


    override fun onUpgrade(
        db: SQLiteDatabase, oldVersion: Int,
        newVersion: Int,
    ) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE $TABLE_SUPERLIST_ENTRIES ADD COLUMN $COLUMN_SUPERLIST_ENTRY_SHUFFLE INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE $TABLE_SUPERLIST_ENTRIES ADD COLUMN $COLUMN_SUPERLIST_ENTRY_LOOP INTEGER NOT NULL DEFAULT 0")
        }
        if (oldVersion < 3) {
            createPlayLogTables(db)
        }
    }

    private fun createPlayLogTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_PLAYED_SESSIONS (
                $COLUMN_ID INTEGER PRIMARY KEY,
                $COLUMN_PLAYED_TIMESTAMP INTEGER NOT NULL,
                $COLUMN_RUN_SESSION_ID INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_PLAYED_SONGS (
                $COLUMN_ID INTEGER PRIMARY KEY,
                $COLUMN_PLAYED_TIMESTAMP INTEGER NOT NULL,
                $COLUMN_PLAYED_SESSION_ID INTEGER NOT NULL,
                $COLUMN_SONG_ID INTEGER,
                FOREIGN KEY ($COLUMN_PLAYED_SESSION_ID) REFERENCES $TABLE_PLAYED_SESSIONS($COLUMN_ID)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE $TABLE_PLAY_EVENTS (
                $COLUMN_ID INTEGER PRIMARY KEY,
                $COLUMN_PLAYED_TIMESTAMP INTEGER NOT NULL,
                $COLUMN_PLAYED_SONG_ID INTEGER NOT NULL,
                $COLUMN_PLAY_EVENT_TYPE INTEGER NOT NULL,
                FOREIGN KEY ($COLUMN_PLAYED_SONG_ID) REFERENCES $TABLE_PLAYED_SONGS($COLUMN_ID)
            )
            """.trimIndent()
        )
    }

    fun addSong(sdat: SongData) {
        val db = this.writableDatabase
        insertFromSongData(db, sdat)
        db.close()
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

    fun getAllCategories(): List<Category> {
        val ret = arrayListOf<Category>()

        val query = """
            SELECT 
                $COLUMN_ID,
                $COLUMN_CATEGORY_NAME
            FROM 
                $TABLE_CATEGORIES
            ORDER BY 
                $COLUMN_CATEGORY_NAME ASC
        """.trimIndent()

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            ret.add(Category(CategoryID(cursor.getInt(0)), cursor.getString(1)))
        }
        cursor.close()
        db.close()

        return ret.toList()
    }

    fun getCategoriesForSong(songID: SongID): List<CategoryForSong> {
        val ret = arrayListOf<CategoryForSong>()

        val query = """
            SELECT 
                $TABLE_CATEGORIES.$COLUMN_ID,
                $TABLE_CATEGORIES.$COLUMN_CATEGORY_NAME,
                $TABLE_SONG_CATEGORIES.$COLUMN_SONG_ID
            FROM 
                $TABLE_CATEGORIES
            LEFT JOIN 
                $TABLE_SONG_CATEGORIES ON $TABLE_CATEGORIES.$COLUMN_ID = $TABLE_SONG_CATEGORIES.$COLUMN_CATEGORY_ID AND $TABLE_SONG_CATEGORIES.$COLUMN_SONG_ID = ${songID.value}
            ORDER BY 
                $TABLE_CATEGORIES.$COLUMN_CATEGORY_NAME ASC
        """.trimIndent()

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            val maybeCat = cursor.getIntOrNull(2)
            val catEnabled = maybeCat != null
            ret.add(CategoryForSong(CategoryID(cursor.getInt(0)), cursor.getString(1), catEnabled))
        }
        cursor.close()
        db.close()

        return ret.toList()
    }

    private fun enableCategoryForSong(
        db: SQLiteDatabase,
        songID: SongID,
        categoryID: CategoryID,
        enable: Boolean,
    ) {
        if (enable) {
            val values = ContentValues()
            values.put(COLUMN_SONG_ID, songID.value)
            values.put(COLUMN_CATEGORY_ID, categoryID.value)
            db.insertWithOnConflict(
                TABLE_SONG_CATEGORIES, null, values, SQLiteDatabase.CONFLICT_IGNORE
            )
        } else {
            db.delete(
                TABLE_SONG_CATEGORIES,
                "$COLUMN_SONG_ID=? and $COLUMN_CATEGORY_ID=?",
                arrayOf<String>(songID.value.toString(), categoryID.value.toString())
            )
        }
    }

    fun enableCategoryForSong(songID: SongID, categoryID: CategoryID, enable: Boolean) {
        val db = this.writableDatabase
        enableCategoryForSong(db, songID, categoryID, enable)
        db.close()
    }

    private fun addCategory(db: SQLiteDatabase, id: CategoryID?, catName: String) {
        val values = ContentValues()

        // If there's an ID given, then use it
        if (id != null) {
            values.put(COLUMN_ID, id.value)
        }

        // cat name
        values.put(COLUMN_CATEGORY_NAME, catName)
        db.insertWithOnConflict(TABLE_CATEGORIES, null, values, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun addCategory(id: CategoryID?, catName: String) {
        val db = this.writableDatabase
        addCategory(db, id, catName)
        db.close()
    }

    fun removeCategoryWithID(categoryID: CategoryID) {
        val db = this.writableDatabase
        db.delete(TABLE_CATEGORIES, "$COLUMN_ID=?", arrayOf<String>(categoryID.value.toString()))
        db.delete(
            TABLE_SONG_CATEGORIES,
            "$COLUMN_CATEGORY_ID=?",
            arrayOf<String>(categoryID.value.toString())
        )
        db.close()
    }

    fun getSongs(songFilter: SongFilter): MutableList<SongIDAndDuration> {
        val ret = arrayListOf<SongIDAndDuration>()

        val query = when (songFilter) {
            SongFilter.ALL -> getBasicSongSelectQuery("order by title COLLATE NOCASE asc")
            SongFilter.TODO -> getBasicSongSelectQuery("where status = ${Status.TODO.value} order by title COLLATE NOCASE asc")
            SongFilter.ACTIVE -> getBasicSongSelectQuery("where status = ${Status.ACTIVE.value} order by title COLLATE NOCASE asc")
            SongFilter.IGNORED -> getBasicSongSelectQuery("where status = ${Status.IGNORED.value} order by title COLLATE NOCASE asc")
            SongFilter.DUPES -> getDuplicateSongsQuery(" order by title COLLATE NOCASE asc, status desc")
        }

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            ret.add(getSongIDAndDurationFromCursor(cursor))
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

    private fun fixupTrackLoudness(loudness: Float?): Float? {
        if (loudness != null && loudness.isFinite()) {
            return loudness
        }
        return null
    }

    fun getTrackLoudnessForSongID(id: SongID): Float? {
        val query =
            "SELECT $COLUMN_SONG_TRACK_LOUDNESS from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return fixupTrackLoudness(cursor.getFloatOrNull(0))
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
            "SELECT $COLUMN_SONG_START_OFFSET from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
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

    fun getSongDisplayInfoForSongID(songID: SongID, playlistID: PlaylistID?): SongDisplayInfo {
        val query =
            "SELECT $COLUMN_SONG_STATUS, $COLUMN_SONG_TITLE, $COLUMN_SONG_ARTIST from $TABLE_SONGS WHERE $COLUMN_ID =" + songID.value

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            val status = Status.fromInt(cursor.getInt(0))
            val title = cursor.getStringOrNull(1)
            val artist = cursor.getStringOrNull(2)
            val songInPlaylist =
                if (playlistID != null) isSongInPlaylist(db, songID, playlistID) else false
            return SongDisplayInfo(
                songID,
                status,
                if (title != null) title else "",
                if (artist != null) artist else "",
                songInPlaylist
            )
        }
        return SongDisplayInfo(songID)
    }

    fun updateStartOffsetForSongID(id: SongID, startOffset: Float) {
        val values = ContentValues()
        values.put(COLUMN_SONG_START_OFFSET, startOffset)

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
        val query = "SELECT $COLUMN_SONG_END_OFFSET from $TABLE_SONGS WHERE $COLUMN_ID =" + id.value
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        if (cursor.moveToNext()) {
            return cursor.getFloat(0)
        }
        return 0.0f
    }

    fun updateEndOffsetForSongID(id: SongID, endOffset: Float) {
        val values = ContentValues()
        values.put(COLUMN_SONG_END_OFFSET, endOffset)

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

    private fun getSongIDAndDurationFromCursor(cursor: Cursor): SongIDAndDuration {
        return SongIDAndDuration(SongID(cursor.getInt(0)), 42.1234f)
    }

    private fun catListString(list: List<CategoryID>): String {
        val catListStr = list.map { it.value }.joinToString(",")
        return "($catListStr)"
    }

    fun numActiveSongs(
        superlistEntryType: SuperlistEntryType,
        catList: List<CategoryID>?,
    ): Int {
        val query =
            if (superlistEntryType == SuperlistEntryType.EXCLUDED_CATEGORIES && catList != null) {
                val catty = catListString(catList)
                """
                select count(*) from $TABLE_SONGS s
                LEFT JOIN $TABLE_SONG_CATEGORIES sc ON s._id = sc.song_id
                WHERE (sc.category_id IS NULL OR sc.category_id NOT IN $catty) AND s.$COLUMN_SONG_STATUS = ${Status.ACTIVE.value}      
            """.trimIndent()
            } else if (superlistEntryType == SuperlistEntryType.INCLUDED_CATEGORIES && catList != null) {
                val catty = catListString(catList)
                """
                select count(*) from $TABLE_SONGS s
                JOIN $TABLE_SONG_CATEGORIES sc ON s.$COLUMN_ID = sc.$COLUMN_SONG_ID
                WHERE sc.category_id IN $catty AND s.$COLUMN_SONG_STATUS = ${Status.ACTIVE.value}                
            """.trimIndent()
            } else {
                """
                select count(*) from $TABLE_SONGS
                where $COLUMN_SONG_STATUS = ${Status.ACTIVE.value}                
            """.trimIndent()
            }

        Log.i("LIZARD", "$query")

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        Log.i("LIZARD", "yeaaaaaaaaaaaaaaaaaaaaaaaaaaahhhhh")

        if (cursor.moveToNext()) {
            return cursor.getInt(0)
        }

        return 0
    }

    fun randomActiveSongList(
        superlistEntryType: SuperlistEntryType,
        catList: List<CategoryID>?,
        startOffset: Int,
        numSongs: Int,
    ): Array<SongID> {
        val mutList = mutableListOf<SongID>()

        val query =
            if (superlistEntryType == SuperlistEntryType.EXCLUDED_CATEGORIES && catList != null) {
                Log.d("LIZARD", "YEAAAAAAAAHHHHHH!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!")
                val catty = catListString(catList)
                val ending = """ s 
                LEFT JOIN $TABLE_SONG_CATEGORIES sc ON s._id = sc.song_id
                WHERE (sc.category_id IS NULL OR sc.category_id NOT IN $catty) AND s.$COLUMN_SONG_STATUS = ${Status.ACTIVE.value}
                ORDER BY $COLUMN_ID
                LIMIT $numSongs OFFSET $startOffset
            """.trimIndent()
                getBasicSongSelectQuery(ending)
            } else if (superlistEntryType == SuperlistEntryType.INCLUDED_CATEGORIES && catList != null) {
                val catty = catListString(catList)
                val ending = """ s 
                JOIN $TABLE_SONG_CATEGORIES sc ON s.$COLUMN_ID = sc.$COLUMN_SONG_ID
                WHERE sc.category_id IN $catty AND $COLUMN_SONG_STATUS = ${Status.ACTIVE.value}
                ORDER BY $COLUMN_ID
                LIMIT $numSongs OFFSET $startOffset
            """.trimIndent()
                getBasicSongSelectQuery(ending)
            } else {
                val ending = """ s 
                WHERE $COLUMN_SONG_STATUS = ${Status.ACTIVE.value}
                ORDER BY $COLUMN_ID
                LIMIT $numSongs OFFSET $startOffset
            """.trimIndent()
                getBasicSongSelectQuery(ending)
            }

        Log.i("LIZARD", "$query")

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
        val db = this.writableDatabase

        // Kill the filename index
        db.execSQL("DROP INDEX IF EXISTS $INDEX_SONGS_FILENAME")

        // kill the songs table
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SONGS")

        // kill the categories
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CATEGORIES")

        // Kill the song/category junction table
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SONG_CATEGORIES")

        // Kill the superlists table
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SUPERLISTS")

        // Kill the superlist entries table
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SUPERLIST_ENTRIES")

        // Kill the superlist entry/category junction table
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SUPERLIST_ENTRY_CATEGORIES")

        // Kill the sessions table
        db.execSQL("DROP TABLE IF EXISTS $TABLE_SESSIONS")

        // Kill the playlists tables
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PLAYLISTS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PLAYLIST_ENTRIES")

        this.onCreate(db)
    }

    private fun getCategoryListForExport(db: SQLiteDatabase): List<Category> {
        val mutableList = mutableListOf<Category>()

        val query = "SELECT $COLUMN_ID, $COLUMN_CATEGORY_NAME FROM $TABLE_CATEGORIES"
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            val cat = Category(CategoryID(cursor.getInt(0)), cursor.getString(1))
            mutableList.add(cat)
        }
        cursor.close()
        return mutableList.toList()
    }

    private fun getSongCategoryJunctionListForExport(db: SQLiteDatabase): List<SongCategoryJunction> {
        val mutableList = mutableListOf<SongCategoryJunction>()

        val query = "SELECT $COLUMN_SONG_ID, $COLUMN_CATEGORY_ID FROM $TABLE_SONG_CATEGORIES"
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            val junction =
                SongCategoryJunction(SongID(cursor.getInt(0)), CategoryID(cursor.getInt(1)))
            mutableList.add(junction)
        }
        cursor.close()
        return mutableList.toList()
    }

    private fun getPlaylistListForExport(db: SQLiteDatabase): List<PlaylistContent> {
        val query = "SELECT $COLUMN_ID, $COLUMN_PLAYLIST_NAME FROM $TABLE_PLAYLISTS"
        val cursor = db.rawQuery(query, null)

        val totesList = mutableListOf<PlaylistContent>()
        while (cursor.moveToNext()) {
            val playlistID = PlaylistID(cursor.getInt(0))
            val playlistName = cursor.getString(1)
            val mutList = getPlaylistEntriesForExport(db, playlistID)
            totesList.add(PlaylistContent(playlistID, playlistName, mutList.toList()))
        }
        cursor.close()
        return totesList.toList()
    }

    private fun getPlaylistEntriesForExport(
        db: SQLiteDatabase,
        playlistID: PlaylistID,
    ): List<PlaylistEntry> {
        val query =
            "SELECT $COLUMN_SONG_ID, $COLUMN_PLAYLIST_ORDER FROM $TABLE_PLAYLIST_ENTRIES WHERE $COLUMN_PLAYLIST_ID == ${playlistID.value}"
        val cursor = db.rawQuery(query, null)

        val totesList = mutableListOf<PlaylistEntry>()
        while (cursor.moveToNext()) {
            val songID = SongID(cursor.getInt(0))
            val songOrder = cursor.getInt(1)
            totesList.add(PlaylistEntry(songID, songOrder))
        }
        cursor.close()
        return totesList.toList()
    }

    private fun getSongListForExport(db: SQLiteDatabase): List<SongData> {
        val mutableList = mutableListOf<SongData>()

        val query = "SELECT $ALL_SONG_COLUMNS FROM $TABLE_SONGS"
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            // 0                   "$COLUMN_ID,
            // 1                  $COLUMN_SONG_FILENAME,
            // 2                  $COLUMN_SONG_TITLE,
            // 3                  $COLUMN_SONG_ARTIST,
            // 4                  $COLUMN_SONG_ALBUM,
            // 5                  $COLUMN_SONG_DURATION,
            // 6                  $COLUMN_SONG_BPM,
            // 7                  $COLUMN_SONG_STATUS,
            // 8                  $COLUMN_SONG_TRACK_LOUDNESS,
            // 9                  $COLUMN_SONG_FLAGS"
            // 10                 COLUMN_SONG_START_OFFSET
            // 11                 COLUMN_SONG_END_OFFSET
            // 12                 COLUMN_SONG_PREROLL_LENGTH
            // 13                 COLUMN_SONG_POSTROLL_LENGTH

//                    COLUMN_SONG_START_OFFSET
            val songID = SongID(cursor.getInt(0))
            val sdat_song = SongData(
                songID.value,
                cursor.getString(1),
                cursor.getStringOrNull(2),
                cursor.getStringOrNull(3),
                cursor.getStringOrNull(4),
                cursor.getFloat(5),
                cursor.getFloatOrNull(6),
                fixupTrackLoudness(cursor.getFloatOrNull(8)),
                cursor.getFloat(10),
                cursor.getFloat(12),
                cursor.getFloat(11),
                cursor.getFloat(13),
                cursor.getInt(7),
                cursor.getInt(9)
            )

            mutableList.add(sdat_song)
        }
        cursor.close()

        return mutableList.toList()
    }

    fun export() {
        try {

            val db = this.readableDatabase
            var songList: List<SongData>
            var catList: List<Category>
            var songCatList: List<SongCategoryJunction>
            val playlistList: List<PlaylistContent>

            val timeInMills = measureTimeMillis {
                songList = getSongListForExport(db)
                catList = getCategoryListForExport(db)
                songCatList = getSongCategoryJunctionListForExport(db)
                playlistList = getPlaylistListForExport(db)

                val imex = ImportExport(songList, catList, songCatList, playlistList)
                val serializedString = Json.encodeToString(imex)

                val fileName = "export.txt"
                val path: File =
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                val stream = FileOutputStream(File(path, fileName))
                val w = OutputStreamWriter(stream, "UTF-8")
                w.write(serializedString)
                w.write("\n")
                w.close()
            }

            val text = "Exported " + songList.size + " -- $timeInMills ms"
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

    private fun insertFromSongData(db: SQLiteDatabase, sdat: SongData) {
        val values = ContentValues()

        // If there's an ID given, then use it
        if (sdat.id != null) {
            values.put(COLUMN_ID, sdat.id!!)
        }

        // filename
        values.put(COLUMN_SONG_FILENAME, sdat.filename)

        // title
        if (sdat.title != null) {
            values.put(COLUMN_SONG_TITLE, sdat.title)
        } else {
            values.putNull(COLUMN_SONG_TITLE)
        }

        // artist
        if (sdat.artist != null) {
            values.put(COLUMN_SONG_ARTIST, sdat.artist)
        } else {
            values.putNull(COLUMN_SONG_ARTIST)
        }

        // album
        if (sdat.album != null) {
            values.put(COLUMN_SONG_ALBUM, sdat.album)
        } else {
            values.putNull(COLUMN_SONG_ALBUM)
        }

        // track loudness
        if (sdat.trackLoudness != null) {
            values.put(COLUMN_SONG_TRACK_LOUDNESS, sdat.trackLoudness)
        } else {
            values.putNull(COLUMN_SONG_TRACK_LOUDNESS)
        }

        // BPM
        if (sdat.bpm != null) {
            values.put(COLUMN_SONG_BPM, sdat.bpm)
        } else {
            values.putNull(COLUMN_SONG_BPM)
        }

        // durations
        values.put(COLUMN_SONG_DURATION, sdat.duration)
        values.put(COLUMN_SONG_START_OFFSET, sdat.startOffset)
        values.put(COLUMN_SONG_END_OFFSET, sdat.endOffset)
        values.put(COLUMN_SONG_PREROLL_LENGTH, sdat.prerollLength)
        values.put(COLUMN_SONG_POSTROLL_LENGTH, sdat.postrollLength)

        // status
        values.put(COLUMN_SONG_STATUS, sdat.status)

        // flags
        values.put(COLUMN_SONG_FLAGS, sdat.flags)

//        db.insert(TABLE_SONGS, values, "_id = ?", arrayOf(id.value.toString()));
        db.insertWithOnConflict(TABLE_SONGS, null, values, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun import() {
        try {

            val fileName = "export.txt"
            val path: File =
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)

            val db = this.writableDatabase
            try {
                var numSongs = 0
                val timeInMillis = measureTimeMillis {

                    val importedStr = File(path, fileName).readText()
                    val imex = Json.decodeFromString<ImportExport>(importedStr)

                    Log.d("LIZARD", "IMPORT YEAH!!!!!!")

                    Log.d("LIZARD", "num playlists ${imex.playlistList.size}")
                    Log.d("LIZARD", "num playlist entries ${imex.playlistList[0].entries.size}")

                    nuke()      // gulp

                    numSongs = imex.songList.size
                    for (sdat in imex.songList) {
                        insertFromSongData(db, sdat)
                    }

                    for (cat in imex.categoryList) {
                        addCategory(db, cat.id, cat.name)
                    }

                    for (junction in imex.songCategoryJunctionList) {
                        enableCategoryForSong(db, junction.songID, junction.categoryID, true)
                    }

                    for (pl in imex.playlistList) {
                        insertPlaylistContent(pl)
                    }
                }

                val text = "Imported " + numSongs + " -- $timeInMillis ms"
                val duration = Toast.LENGTH_SHORT
                val toast = Toast.makeText(_context, text, duration)
                toast.show()

            } catch (e: Exception) {

                val text = "Exception on import :("
                Log.d("LIZARD", e.toString())
                val duration = Toast.LENGTH_SHORT
                val toast = Toast.makeText(_context, text, duration)
                toast.show()
            }
            db.close()
        } catch (e: Exception) {
            val duration = Toast.LENGTH_SHORT
            val toast = Toast.makeText(_context, e.toString(), duration)
            toast.show()
        }
    }

    fun getSmartDeleteList(): MutableList<SongID> {
        val dupesList = getSongs(SongFilter.DUPES)
        val deleteList = arrayListOf<SongID>()

        fun isDupe(i: Int, j: Int): Boolean {
            val iTitle = getTitleForSongID(dupesList[i].songID)
            val jTitle = getTitleForSongID(dupesList[j].songID)
            if (iTitle != jTitle) return false
            val iArtist = getArtistForSongID(dupesList[i].songID)
            val jArtist = getArtistForSongID(dupesList[j].songID)
            if (iArtist != jArtist) return false
            return true
        }

        fun figureOut(i: Int, count: Int) {
            Log.d("LIZARD", "i $i  count $count")

            // See if any of these are active
            var activeIndex: Int? = null
            for (c in 0 until count) {
                val status = getStatusForSongID(dupesList[i + c].songID)

                if (status == Status.ACTIVE) {
                    activeIndex = c
                    break
                }
            }

            if (activeIndex == null) activeIndex = 0

            Log.d("LIZARD", "      keep $activeIndex")
            for (c in 0 until count) {
                if (c == activeIndex) continue;
                val deleteSongID = dupesList[i + c].songID
                val deleteSongTitle = getTitleForSongID(deleteSongID)
                val deleteSongStatus = getStatusForSongID(deleteSongID)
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

    fun getAllSuperlists(): List<Superlist> {
        val list = mutableListOf<Superlist>()

        val query =
            "SELECT $COLUMN_ID, $COLUMN_SUPERLIST_NAME from $TABLE_SUPERLISTS ORDER BY $COLUMN_SUPERLIST_NAME ASC"
        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            list.add(Superlist(SuperlistID(cursor.getInt(0)), cursor.getString(1)))
        }

        cursor.close()
        return list.toList()
    }

    fun getSuperlistByID(id: SuperlistID): Superlist? {
        val db = this.readableDatabase
        val query =
            "SELECT $COLUMN_ID, $COLUMN_SUPERLIST_NAME from $TABLE_SUPERLISTS WHERE $COLUMN_ID=?"

        db.rawQuery(query, arrayOf(id.value.toString())).use { // .use requires API 16
            if (it.moveToFirst()) {
                return Superlist(SuperlistID(it.getInt(0)), it.getString(1))
            }
        }

        return null
    }

    private fun getCategoriesForEntry(
        db: SQLiteDatabase,
        entryID: SuperlistEntryID,
    ): List<CategoryID> {
        val query =
            "SELECT $COLUMN_SUPERLIST_ENTRY_ID, $COLUMN_CATEGORY_ID from $TABLE_SUPERLIST_ENTRY_CATEGORIES WHERE $COLUMN_SUPERLIST_ENTRY_ID=?"

        Log.d("LIZARD", "^^^^^^^^^^^^^^^^^^^^ Getting cats for entry $entryID")

        val mutList = mutableListOf<CategoryID>()
        val cursor = db.rawQuery(query, arrayOf(entryID.value.toString()))
        while (cursor.moveToNext()) {
            mutList.add(CategoryID(cursor.getInt(1)))
        }

        return mutList.toList()
    }

    fun getEntriesForSuperlist(superlistID: SuperlistID): MutableList<SuperlistEntry> {
        val db = this.readableDatabase
        val query =
            "SELECT $COLUMN_ID, $COLUMN_SUPERLIST_ENTRIES_TYPE, $COLUMN_PLAYLIST_ID, $COLUMN_SUPERLIST_ENTRY_SHUFFLE, $COLUMN_SUPERLIST_ENTRY_LOOP from $TABLE_SUPERLIST_ENTRIES WHERE $COLUMN_SUPERLIST_ID=?"

        val mutableList = mutableListOf<SuperlistEntry>()
        val cursor = db.rawQuery(query, arrayOf(superlistID.value.toString()))
        while (cursor.moveToNext()) {
            val entryID = SuperlistEntryID(cursor.getInt(0))
            val entryType = SuperlistEntryType.fromInt(cursor.getInt(1))

            var playlistID: PlaylistID? = null
            if (!cursor.isNull(2)) {
                playlistID = PlaylistID(cursor.getInt(2))
            }

            mutableList.add(
                SuperlistEntry(
                    entryType,
                    getCategoriesForEntry(db, entryID),
                    playlistID,
                    shuffle = cursor.getInt(3) != 0,
                    loop = cursor.getInt(4) != 0,
                )
            )
        }

        return mutableList
    }

//    fun awesome() {
//        val values = ContentValues()
//        values.put(COLUMN_SONG_STATUS, Status.TODO.value)
//
//        val db = this.writableDatabase
//        db.update(TABLE_SONGS, values, "$COLUMN_SONG_STATUS = ?", arrayOf(Status.ACTIVE.value.toString()));
//        db.close()
//    }

    fun deleteSuperlist(superlistID: SuperlistID) {
        val db = this.writableDatabase

        // Nuke everything in the superlist
        deleteSuperlistContentsButNotSuperlist(db, superlistID)

        // Now delete the superlist itself
        db.delete(
            TABLE_SUPERLISTS, "$COLUMN_ID=?", arrayOf<String>(superlistID.value.toString())
        )
    }

    private fun deleteSuperlistCategoryEntries(db: SQLiteDatabase, entryID: SuperlistEntryID) {
        // Delete all the categories for this superlist
        db.delete(
            TABLE_SUPERLIST_ENTRY_CATEGORIES,
            "$COLUMN_SUPERLIST_ENTRY_ID=?",
            arrayOf<String>(entryID.value.toString())
        )
    }

    fun nukeAllSuperlists() {
        val db = this.writableDatabase

        // Kill the superlists table
        db.execSQL("DELETE FROM $TABLE_SUPERLISTS")

        // Kill the superlist entries table
        db.execSQL("DELETE FROM $TABLE_SUPERLIST_ENTRIES")

        // Kill the superlist entry/category junction table
        db.execSQL("DELETE FROM $TABLE_SUPERLIST_ENTRY_CATEGORIES")

        db.execSQL("DELETE FROM $TABLE_SESSIONS")
    }

    private fun deleteSuperlistContentsButNotSuperlist(
        db: SQLiteDatabase,
        superlistID: SuperlistID,
    ) {
        Log.d("LIZARD", "deleteSuperlistContentsButNotSuperlist!!!")

        // Find all the entries for this superlist
        val query =
            "SELECT $COLUMN_ID, $COLUMN_SUPERLIST_ENTRIES_TYPE from $TABLE_SUPERLIST_ENTRIES WHERE $COLUMN_ID = ${superlistID.value}"
        val cursor = db.rawQuery(query, null)
        while (cursor.moveToNext()) {

            val entryID = cursor.getInt(0)
            val type = SuperlistEntryType.fromInt(cursor.getInt(1))
            Log.d("LIZARD", "  entry $entryID")

            when (type) {

                SuperlistEntryType.INCLUDED_CATEGORIES -> deleteSuperlistCategoryEntries(
                    db, SuperlistEntryID(entryID)
                )

                SuperlistEntryType.EXCLUDED_CATEGORIES -> deleteSuperlistCategoryEntries(
                    db, SuperlistEntryID(entryID)
                )

                else -> {}
            }
        }
        cursor.close()

        // Then delete the entries for the superlist
        db.delete(
            TABLE_SUPERLIST_ENTRIES,
            "$COLUMN_SUPERLIST_ID=?",
            arrayOf<String>(superlistID.value.toString())
        )
    }

    private fun updateSuperlistWithEntries(
        db: SQLiteDatabase,
        superlistID: SuperlistID,
        entries: List<SuperlistEntry>,
    ) {

        // First nuke everything in the superlist (but not the superlist itself)
        deleteSuperlistContentsButNotSuperlist(db, superlistID)

        // Loop through and insert the entries
        for (entry in entries) {

            // add an entry, link it with the superlist
            var values = ContentValues()
            values.put(COLUMN_SUPERLIST_ENTRIES_TYPE, entry.type.ordinal)
            values.put(COLUMN_SUPERLIST_ID, superlistID.value)
            values.put(COLUMN_SUPERLIST_ENTRY_SHUFFLE, if (entry.shuffle) 1 else 0)
            values.put(COLUMN_SUPERLIST_ENTRY_LOOP, if (entry.loop) 1 else 0)
            if (entry.playlistID != null) {
                values.put(COLUMN_PLAYLIST_ID, entry.playlistID.value)
            }
            val entryID = db.insertWithOnConflict(
                TABLE_SUPERLIST_ENTRIES, null, values, SQLiteDatabase.CONFLICT_IGNORE
            )

            // For categories, insert all of those
            if (entry.type == SuperlistEntryType.INCLUDED_CATEGORIES || entry.type == SuperlistEntryType.EXCLUDED_CATEGORIES) {

                Log.d("LIZARD", "   entry type ${entry.type} with ${entry.catList.size} cats")

                for (cat in entry.catList) {
                    values = ContentValues()

                    Log.d("LIZARD", "      adding cat $entryID ${cat.value}")

                    values.put(COLUMN_SUPERLIST_ENTRY_ID, entryID)
                    values.put(COLUMN_CATEGORY_ID, cat.value)
                    db.insertWithOnConflict(
                        TABLE_SUPERLIST_ENTRY_CATEGORIES,
                        null,
                        values,
                        SQLiteDatabase.CONFLICT_IGNORE
                    )
                }
            }
        }
    }

    fun updateSuperlistWithEntries(
        superlistID: SuperlistID,
        name: String,
        entries: List<SuperlistEntry>,
    ) {
        val db = writableDatabase

        // Update the superlist name
        val values = ContentValues()
        values.put(COLUMN_SUPERLIST_NAME, name)
        db.update(
            TABLE_SUPERLISTS, values, "$COLUMN_ID = ?", arrayOf(superlistID.value.toString())
        );

        // Call the other function to do the rest of the work
        updateSuperlistWithEntries(db, superlistID, entries)

        db.close()
    }

    fun makeSuperlistWithEntries(superlistName: String, entries: List<SuperlistEntry>) {
        val db = writableDatabase

        Log.d("LIZARD", "make superlist with name $superlistName and ${entries.size} entries")

        // make a superlist, get the ID
        val values = ContentValues()
        values.put(COLUMN_SUPERLIST_NAME, superlistName)
        val superlistID = db.insertWithOnConflict(
            TABLE_SUPERLISTS, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )

        Log.d("LIZARD", "Made superlist!! new ID = $superlistID")

        // Call the other function to do the rest of the work
        updateSuperlistWithEntries(db, SuperlistID(superlistID.toInt()), entries)
    }

    private fun makeContentValuesForRunSessionData(runSessionData: RunSessionData): ContentValues {
        val values = ContentValues()
        values.put(COLUMN_SUPERLIST_ID, runSessionData.superlistID.value)
        values.put(COLUMN_SESSION_NAME, runSessionData.sessionName)
        values.put(COLUMN_VOLUME, runSessionData.startingVolume)
        values.put(COLUMN_ENABLE_MEDIA_CONTROLS, runSessionData.enableSysControls)
        values.put(COLUMN_PLAY_LOGGING, runSessionData.enablePlayLogging)

        if (runSessionData.initialBPM != null) {
            values.put(COLUMN_SESSION_BPM, runSessionData.initialBPM)
        } else {
            values.putNull(COLUMN_SESSION_BPM)
        }
        return values
    }

    fun makeRunSession(runSessionData: RunSessionData): RunSessionID {
        val db = writableDatabase
        val values = makeContentValuesForRunSessionData(runSessionData)

        val newID = db.insertWithOnConflict(
            TABLE_SESSIONS, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        return RunSessionID(newID.toInt())
    }

    fun updateRunSession(runSessionID: RunSessionID, runSessionData: RunSessionData) {
        val values = makeContentValuesForRunSessionData(runSessionData)
        val db = this.writableDatabase
        db.update(TABLE_SESSIONS, values, "_id = ?", arrayOf(runSessionID.value.toString()));
        db.close()
    }

    fun deleteRunSessionWithID(runSessionID: RunSessionID) {
        val db = this.writableDatabase
        db.delete(
            TABLE_SESSIONS, "$COLUMN_ID=?", arrayOf<String>(runSessionID.value.toString())
        )
    }

    fun getRunSessionList(): MutableList<RunSessionNameAndID> {
        val query = """
            SELECT 
                $COLUMN_ID,
                $COLUMN_SESSION_NAME
            FROM 
                $TABLE_SESSIONS
            ORDER BY 
                $COLUMN_SESSION_NAME ASC
        """.trimIndent()

        val db = this.readableDatabase
        val mutList = mutableListOf<RunSessionNameAndID>()
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            mutList.add(RunSessionNameAndID(RunSessionID(cursor.getInt(0)), cursor.getString(1)))
        }
        cursor.close()
        db.close()
        return mutList
    }

    fun getRunSessionDataForID(runSessionID: RunSessionID): RunSessionData? {
        val query = """
            SELECT 
                $COLUMN_SESSION_NAME,
                $COLUMN_SUPERLIST_ID,
                $COLUMN_VOLUME,
                $COLUMN_SESSION_BPM,
                $COLUMN_ENABLE_MEDIA_CONTROLS,
                $COLUMN_PLAY_LOGGING
            FROM 
                $TABLE_SESSIONS
            WHERE
                $COLUMN_ID = ? 
            ORDER BY 
                $COLUMN_SESSION_NAME ASC
        """.trimIndent()

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, arrayOf(runSessionID.value.toString()))

        if (!cursor.moveToNext()) {
            cursor.close()
            db.close()
            return null
        }

        val runSessionData = RunSessionData(
            cursor.getString(0),
            SuperlistID(cursor.getInt(1)),
            cursor.getInt(2),
            cursor.getFloatOrNull(3),
            if (cursor.getInt(4) == 0) false else true,
            if (cursor.getInt(5) == 0) false else true
        )

        cursor.close()
        db.close()
        return runSessionData
    }

    private fun insertPlaylistContent(playlistContent: PlaylistContent) {
        createPlaylist(playlistContent.name, playlistContent.id)

        val db = writableDatabase
        for (entry in playlistContent.entries) {
            addSongToPlaylistAtIndex(db, entry.id, playlistContent.id, entry.orderIndex)
        }
    }

    fun updatePlaylistName(playlistName: String, playlistID: PlaylistID) {
        val values = ContentValues()
        values.put(COLUMN_PLAYLIST_NAME, playlistName)

        val db = this.writableDatabase
        db.update(TABLE_PLAYLISTS, values, "_id = ?", arrayOf(playlistID.value.toString()));
        db.close()
    }

    fun createPlaylist(playlistName: String, playlistID: PlaylistID? = null) {
        val db = writableDatabase

        val values = ContentValues()
        values.put(COLUMN_SUPERLIST_NAME, playlistName)

        // If an ID was specified, then use that
        if (playlistID != null) {
            values.put(COLUMN_ID, playlistID!!.value)
        }

        db.insertWithOnConflict(
            TABLE_PLAYLISTS, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
    }

    fun getPlaylistNameByID(id: PlaylistID): String? {
        val db = this.readableDatabase
        val query = "SELECT $COLUMN_PLAYLIST_NAME from $TABLE_PLAYLISTS WHERE $COLUMN_ID=?"
//
        var name = ""
        db.rawQuery(query, arrayOf(id.value.toString())).use { // .use requires API 16
            if (!it.moveToFirst()) {
                return null
            }
            name = it.getString(0)
        }

        return name
    }

    fun getAllPlaylists(): MutableList<PlaylistNameAndID> {
        val query = """
            SELECT 
                $COLUMN_ID,
                $COLUMN_PLAYLIST_NAME
            FROM 
                $TABLE_PLAYLISTS
            ORDER BY 
                $COLUMN_PLAYLIST_NAME ASC
        """.trimIndent()

        val db = this.readableDatabase
        val mutList = mutableListOf<PlaylistNameAndID>()
        val cursor = db.rawQuery(query, null)

        while (cursor.moveToNext()) {
            mutList.add(PlaylistNameAndID(PlaylistID(cursor.getInt(0)), cursor.getString(1)))
        }
        cursor.close()
        db.close()
        return mutList
    }

    private fun getNumEntriesInPlaylist(db: SQLiteDatabase, playlistID: PlaylistID): Int {
        val query =
            "select count($COLUMN_PLAYLIST_ORDER) from $TABLE_PLAYLIST_ENTRIES where $COLUMN_PLAYLIST_ID = ${playlistID.value}"
        val cursor = db.rawQuery(query, null)
        if (cursor.moveToNext()) {
            val id = cursor.getInt(0)
            cursor.close()
            return id
        }
        cursor.close()
        return 0
    }

    private fun getOrderNumForPlaylistInsertion(db: SQLiteDatabase, playlistID: PlaylistID): Int {

        // no entries -- just return 0
        if (getNumEntriesInPlaylist(db, playlistID) == 0) {
            return 0
        }

        val query =
            "select max($COLUMN_PLAYLIST_ORDER) from $TABLE_PLAYLIST_ENTRIES where $COLUMN_PLAYLIST_ID = ${playlistID.value}"
        val cursor = db.rawQuery(query, null)
        if (cursor.moveToNext()) {
            val id = cursor.getInt(0) + 1
            cursor.close()
            return id
        }
        cursor.close()
        return 0
    }

    fun addSongToEndOfPlaylist(songID: SongID, playlistID: PlaylistID) {
        val db = this.writableDatabase
        val orderNum = getOrderNumForPlaylistInsertion(db, playlistID)
        addSongToPlaylistAtIndex(db, songID, playlistID, orderNum)
    }

    private fun addSongToPlaylistAtIndex(
        db: SQLiteDatabase,
        songID: SongID,
        playlistID: PlaylistID,
        orderIndex: Int,
    ) {
        Log.d(
            "LIZARD",
            "addSongToPlaylist!!!! playlist ${playlistID.value}  songid ${songID.value}, maxOrderValue $orderIndex"
        )

        val values = ContentValues()
        values.put(COLUMN_PLAYLIST_ID, playlistID.value)
        values.put(COLUMN_PLAYLIST_ORDER, orderIndex)
        values.put(COLUMN_SONG_ID, songID.value)
        db.insertWithOnConflict(
            TABLE_PLAYLIST_ENTRIES, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
    }


    fun isSongInPlaylist(db: SQLiteDatabase, songID: SongID, inPlaylist: PlaylistID): Boolean {
        val query =
            "select $COLUMN_PLAYLIST_ORDER from $TABLE_PLAYLIST_ENTRIES where $COLUMN_PLAYLIST_ID = ${inPlaylist.value} and $COLUMN_SONG_ID = ${songID.value}"

        val cursor = db.rawQuery(query, null)
        val res = if (cursor.moveToNext()) true else false
        cursor.close()
        return res
    }

    fun getSongsForPlaylist(playlistID: PlaylistID): MutableList<SongIDAndDuration> {
        Log.d("LIZARD", "getSongsForPlaylist!!!! playlist ${playlistID.value}")

        val list = mutableListOf<SongIDAndDuration>()      // SongID(5), SongID(13)
        val query =
//            "select $COLUMN_SONG_ID, $COLUMN_PLAYLIST_ORDER from $TABLE_PLAYLIST_ENTRIES where $COLUMN_PLAYLIST_ID = ${playlistID.value} ORDER by $COLUMN_PLAYLIST_ORDER"
            "select $COLUMN_SONG_ID, $COLUMN_PLAYLIST_ORDER, $DURATION_SUBEXPR from $TABLE_PLAYLIST_ENTRIES, $TABLE_SONGS where $COLUMN_PLAYLIST_ID = ${playlistID.value} and $TABLE_SONGS.$COLUMN_ID = $COLUMN_SONG_ID ORDER by $COLUMN_PLAYLIST_ORDER"

        val db = this.readableDatabase
        val cursor = db.rawQuery(query, null)

//        Log.d("LIZARD", "START")
        while (cursor.moveToNext()) {
//            Log.d("LIZARD", "  >>> [${cursor.getInt(1)}] -- ${cursor.getInt(0)}")
            list.add(SongIDAndDuration(SongID(cursor.getInt(0)), cursor.getFloat(2)))
        }
//        Log.d("LIZARD", "   total ${list.size}")

        cursor.close()
        db.close()

        return list
    }

    fun removeItemFromPlaylistAtIndex(playlistID: PlaylistID, orderIndex: Int) {
        val db = writableDatabase
        Log.d("LIZARD", "**** remove $playlistID $orderIndex")

        val query0 =
            "delete from $TABLE_PLAYLIST_ENTRIES where $COLUMN_PLAYLIST_ID = ${playlistID.value} and $COLUMN_PLAYLIST_ORDER = $orderIndex"
        Log.d("LIZARD", query0)
        db.execSQL(query0)

        val query1 =
            "update $TABLE_PLAYLIST_ENTRIES set $COLUMN_PLAYLIST_ORDER = $COLUMN_PLAYLIST_ORDER - 1 where $COLUMN_PLAYLIST_ID = ${playlistID.value} and $COLUMN_PLAYLIST_ORDER > $orderIndex"
        Log.d("LIZARD", query1)
        db.execSQL(query1)
    }

    fun insertItemIntoPlaylistAtIndex(playlistID: PlaylistID, songID: SongID, orderIndex: Int) {
        val db = writableDatabase
        Log.d("LIZARD", "**** insert ${songID.value}  into $playlistID  at $orderIndex")

        // First shift everything down to make room
        val query0 =
            "update $TABLE_PLAYLIST_ENTRIES set $COLUMN_PLAYLIST_ORDER = $COLUMN_PLAYLIST_ORDER + 1 where $COLUMN_PLAYLIST_ID = ${playlistID.value} and $COLUMN_PLAYLIST_ORDER >= $orderIndex"
        Log.d("LIZARD", query0)
        db.execSQL(query0)

        // Then insert the song ID in its correct spot
        Log.d("LIZARD", "GONNA DO INSERT NOW THING")
        val values = ContentValues()
        values.put(COLUMN_PLAYLIST_ID, playlistID.value)
        values.put(COLUMN_SONG_ID, songID.value)
        values.put(COLUMN_PLAYLIST_ORDER, orderIndex)
        db.insertWithOnConflict(
            TABLE_PLAYLIST_ENTRIES, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
    }

    fun moveSongInPlaylist(playlistID: PlaylistID, songID: SongID, fromPos: Int, toPos: Int) {
        removeItemFromPlaylistAtIndex(playlistID, fromPos)
        insertItemIntoPlaylistAtIndex(playlistID, songID, toPos)
    }

    fun deletePlaylist(playlistID: PlaylistID) {
        val db = writableDatabase
        val idArg = arrayOf(playlistID.value.toString())

        db.delete(
            TABLE_PLAYLIST_ENTRIES, "$COLUMN_PLAYLIST_ID=?", idArg
        )
        db.delete(
            TABLE_SUPERLIST_ENTRIES, "$COLUMN_PLAYLIST_ID=?", idArg
        )
        db.delete(
            TABLE_PLAYLISTS, "$COLUMN_ID=?", idArg
        )
    }

    fun logPlayedSession(runSessionID: RunSessionID?): PlayedSessionID {
        val db = writableDatabase
        val values = ContentValues()
        values.put(COLUMN_PLAYED_TIMESTAMP, System.currentTimeMillis())
        if (runSessionID != null) {
            values.put(COLUMN_RUN_SESSION_ID, runSessionID.value)
        }
        val rowID = db.insertWithOnConflict(
            TABLE_PLAYED_SESSIONS, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        return PlayedSessionID(rowID.toInt())
    }

    fun logPlayedSong(playedSessionID: PlayedSessionID, songID: SongID): PlayedSongID {
        val db = writableDatabase
        val values = ContentValues()
        values.put(COLUMN_PLAYED_TIMESTAMP, System.currentTimeMillis())
        values.put(COLUMN_PLAYED_SESSION_ID, playedSessionID.value)
        values.put(COLUMN_SONG_ID, songID.value)
        val rowID = db.insertWithOnConflict(
            TABLE_PLAYED_SONGS, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        return PlayedSongID(rowID.toInt())
    }

    fun logPlayEvent(playedSongID: PlayedSongID, type: PlayEventType) {
        val db = writableDatabase
        val values = ContentValues()
        values.put(COLUMN_PLAYED_TIMESTAMP, System.currentTimeMillis())
        values.put(COLUMN_PLAYED_SONG_ID, playedSongID.value)
        values.put(COLUMN_PLAY_EVENT_TYPE, type.ordinal)
        db.insertWithOnConflict(
            TABLE_PLAY_EVENTS, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
    }

    fun getRecentPlayedSessionSummaries(limit: Int = 100): List<PlayedSessionSummary> {
        val query = """
            SELECT
                ps.$COLUMN_ID,
                ps.$COLUMN_PLAYED_TIMESTAMP,
                s.$COLUMN_SESSION_NAME,
                (SELECT COUNT(*) FROM $TABLE_PLAYED_SONGS sg WHERE sg.$COLUMN_PLAYED_SESSION_ID = ps.$COLUMN_ID),
                COALESCE(
                    (SELECT MAX(sg.$COLUMN_PLAYED_TIMESTAMP) FROM $TABLE_PLAYED_SONGS sg WHERE sg.$COLUMN_PLAYED_SESSION_ID = ps.$COLUMN_ID) - ps.$COLUMN_PLAYED_TIMESTAMP,
                    0
                )
            FROM $TABLE_PLAYED_SESSIONS ps
            LEFT JOIN $TABLE_SESSIONS s ON s.$COLUMN_ID = ps.$COLUMN_RUN_SESSION_ID
            ORDER BY ps.$COLUMN_PLAYED_TIMESTAMP DESC
            LIMIT $limit
        """.trimIndent()

        val db = this.readableDatabase
        val result = mutableListOf<PlayedSessionSummary>()
        val cursor = db.rawQuery(query, null)
        while (cursor.moveToNext()) {
            result.add(
                PlayedSessionSummary(
                    id = PlayedSessionID(cursor.getInt(0)),
                    timestampMs = cursor.getLong(1),
                    sessionName = if (cursor.isNull(2)) null else cursor.getString(2),
                    songCount = cursor.getInt(3),
                    durationMs = cursor.getLong(4),
                )
            )
        }
        cursor.close()
        return result
    }

    fun deletePlayedSession(playedSessionID: PlayedSessionID) {
        val db = writableDatabase
        val idStr = playedSessionID.value.toString()
        db.execSQL(
            """
            DELETE FROM $TABLE_PLAY_EVENTS
            WHERE $COLUMN_PLAYED_SONG_ID IN (
                SELECT $COLUMN_ID FROM $TABLE_PLAYED_SONGS WHERE $COLUMN_PLAYED_SESSION_ID = ?
            )
            """.trimIndent(),
            arrayOf(idStr),
        )
        db.delete(
            TABLE_PLAYED_SONGS, "$COLUMN_PLAYED_SESSION_ID=?", arrayOf(idStr)
        )
        db.delete(
            TABLE_PLAYED_SESSIONS, "$COLUMN_ID=?", arrayOf(idStr)
        )
    }

    fun getSongsForPlayedSession(playedSessionID: PlayedSessionID): List<PlayedSongDetail> {
        val query = """
            SELECT
                sg.$COLUMN_ID,
                sg.$COLUMN_PLAYED_TIMESTAMP,
                sg.$COLUMN_SONG_ID,
                s.$COLUMN_SONG_TITLE,
                s.$COLUMN_SONG_ARTIST,
                EXISTS (
                    SELECT 1 FROM $TABLE_PLAY_EVENTS ev
                    WHERE ev.$COLUMN_PLAYED_SONG_ID = sg.$COLUMN_ID
                      AND ev.$COLUMN_PLAY_EVENT_TYPE = ${PlayEventType.SKIP.ordinal}
                )
            FROM $TABLE_PLAYED_SONGS sg
            LEFT JOIN $TABLE_SONGS s ON s.$COLUMN_ID = sg.$COLUMN_SONG_ID
            WHERE sg.$COLUMN_PLAYED_SESSION_ID = ?
            ORDER BY sg.$COLUMN_PLAYED_TIMESTAMP ASC
        """.trimIndent()

        val db = this.readableDatabase
        val result = mutableListOf<PlayedSongDetail>()
        val cursor = db.rawQuery(query, arrayOf(playedSessionID.value.toString()))
        while (cursor.moveToNext()) {
            result.add(
                PlayedSongDetail(
                    id = PlayedSongID(cursor.getInt(0)),
                    timestampMs = cursor.getLong(1),
                    songID = if (cursor.isNull(2)) null else SongID(cursor.getInt(2)),
                    title = if (cursor.isNull(3)) null else cursor.getString(3),
                    artist = if (cursor.isNull(4)) null else cursor.getString(4),
                    skipped = cursor.getInt(5) != 0,
                )
            )
        }
        cursor.close()
        return result
    }

    fun duplicatePlaylist(sourceID: PlaylistID, newName: String): PlaylistID {
        // Read source entries first — getSongsForPlaylist closes the db handle when done.
        val sourceEntries = getSongsForPlaylist(sourceID)

        val db = writableDatabase

        val values = ContentValues()
        values.put(COLUMN_PLAYLIST_NAME, newName)
        val newRowID = db.insertWithOnConflict(
            TABLE_PLAYLISTS, null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        val newPlaylistID = PlaylistID(newRowID.toInt())

        for ((index, entry) in sourceEntries.withIndex()) {
            addSongToPlaylistAtIndex(db, entry.songID, newPlaylistID, index)
        }

        return newPlaylistID
    }
}
