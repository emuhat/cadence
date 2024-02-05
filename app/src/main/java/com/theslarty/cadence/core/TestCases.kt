package com.theslarty.cadence.core

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.theslarty.cadence.media.Session
import com.theslarty.cadence.media.SessionPlayer
import com.theslarty.cadence.types.SongID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.FileInputStream
import java.io.InputStreamReader
import java.io.PrintWriter
import java.nio.charset.StandardCharsets


@Serializable
data class SongIDPair(val from: SongID, val to: SongID) {}

@Serializable
data class TestCaseData(
    val from: SongID?,
    val to: SongID?,
    val testCases: Array<SongIDPair>,
)

class TestCases(val _context: Context) {

    private var _testCaseStringArray: MutableList<String> = mutableListOf()
    private var _testCasePairs: MutableList<SongIDPair> = mutableListOf()
    private var _fromID: SongID? = null
    private var _toID: SongID? = null

    val from: SongID?
        get() = _fromID

    val to: SongID?
        get() = _toID

    init {
        load()
    }

    fun test() {
        save()
    }

    fun loadRandom() {
        loadRandomFrom()
        loadRandomTo()
    }

    fun loadRandomFrom() {
        _fromID = DataManager.shared.db.randomActiveSong()
    }

    fun loadRandomTo() {
        _toID = DataManager.shared.db.randomActiveSong()
    }

    fun playTestCase() {
        var player = DataManager.shared.sessionPlayer

        if (player.curState == SessionPlayer.State.PLAYING) {
            player.stopPlaying()
            return
        }

        if (_fromID != null && _toID != null) {
            player.playSession(Session.awesomeDemoSession(_fromID!!, _toID!!))
        }
    }

    fun fromSongString(): String {
        return songIDToString(_fromID)
    }


    fun toSongString(): String {
        return songIDToString(_toID)
    }

    private fun songIDToString(id: SongID?): String {
        if (id == null) return "(null)"
        val title = DataManager.shared.db.getTitleForSongID(id)
        if (title == null) return "(null)"
        return title!!
    }

    fun add() {
        if (_fromID == null || _toID == null) {
            return
        }

        addImpl(_fromID!!, _toID!!, true)
    }

    fun remove() {
        if (_fromID == null || _toID == null) {
            return
        }

        // make sure it's actually in there
        val pair = SongIDPair(_fromID!!, _toID!!)
        val index = _testCasePairs.indexOfFirst { it == pair }
        if (index == -1) {
            return
        }

        _testCaseStringArray.removeAt(index)
        _testCasePairs.removeAt(index)
        assert(_testCasePairs.size == _testCaseStringArray.size)

        _fromID = null
        _toID = null

        save()
    }

    private fun addImpl(from: SongID, to: SongID, shouldSave: Boolean) {

        // make sure it's not already in the list
        val pair = SongIDPair(from, to)
        val maybePair: SongIDPair? = _testCasePairs.firstOrNull { it == pair }
        if (maybePair != null) return

        _testCaseStringArray.add(songIDToString(from) + " / " + songIDToString(to))
        _testCasePairs.add(pair)
        assert(_testCasePairs.size == _testCaseStringArray.size)

        if (shouldSave) {
            save()
        }
    }

    fun getArray(): Array<String> {
        return _testCaseStringArray.toTypedArray()
    }

    private fun save() {
        var text = ""
        try {
            val serializedString =
                Json.encodeToString(TestCaseData(_fromID, _toID, _testCasePairs.toTypedArray()))
            text = serializedString

            PrintWriter(
                _context.openFileOutput(
                    "testCases.json", 0
                )
            ).use { p -> p.println(text) }
        } catch (e: Exception) {
            text = "Exception: " + e.toString()
            Log.d("LIZARD", text)

            Toast.makeText(_context, text, Toast.LENGTH_SHORT).show()
        }
    }

    fun loadAt(index: Int) {
        _fromID = _testCasePairs[index].from
        _toID = _testCasePairs[index].to
    }

    private fun readIntoString(inputStream: FileInputStream): String {
        val textBuilder = StringBuilder()
        BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8)).use { reader ->
            var c = 0
            while (reader.read().also { c = it } != -1) {
                textBuilder.append(c.toChar())
            }
        }
        return textBuilder.toString()
    }

    private fun load() {
        try {
            val str = readIntoString(_context.openFileInput("testCases.json"))
            val loadedData = Json.decodeFromString<TestCaseData>(str)
            for (x in loadedData.testCases) {
                addImpl(x.from, x.to, false)
            }

            _fromID = loadedData.from
            _toID = loadedData.to

        } catch (e: Exception) {
            val text = "Exception: " + e.toString()
            Log.d("LIZARD", text)
            Toast.makeText(_context, text, Toast.LENGTH_SHORT).show()
        }
    }
}

