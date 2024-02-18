package com.theslarty.cadence.core

import android.media.MediaMetadataRetriever
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.theslarty.cadence.types.imex.SongData
import com.theslarty.cadence.types.song.Status

class SongScanner {
    private lateinit var _customHandler: Handler
    private lateinit var _handlerThread: HandlerThread
    private lateinit var _mainThreadHandler: Handler

    private lateinit var _onSongFound: (Int) -> Unit
    private lateinit var _onFinished: () -> Unit

    fun stopScan() {
        _handlerThread.interrupt()
    }

    fun setOnNewSongFound(onSongFound: (Int) -> Unit) {
        _onSongFound = onSongFound
    }

    fun setOnFinished(onFinished: () -> Unit) {
        _onFinished = onFinished
    }

    private fun doActualScan() {
        var numSongsFound = 0
        var downloadFolder =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)

        if (downloadFolder != null) {
            downloadFolder.walkTopDown().forEach {
                println(it)

                if (_handlerThread.isInterrupted()) {
                    return@forEach
                }

                if (it.isDirectory()) {
                    return@forEach
                }

                var pathStr = it.toString()
//                Log.d("LIZARD", "scan " + pathStr)

                if (DataManager.shared.db.doesSongExistAtPath(pathStr)) {
//                    Log.d("LIZARD", "   already exists!!!!!")
                    return@forEach
                }

                try {
                    val runnable = object : Runnable {
                        override fun run() {
//                            Log.d("LIZARD", "Inside main thread runnable thing " + Thread.currentThread().getId())
//                            _onFinished()
                            _onSongFound(numSongsFound)
                        }
                    }

//                    mainThreadHandler.post(runnable)


                    var mmr = MediaMetadataRetriever()
                    mmr.setDataSource(it.toString())
                    var title: String? =
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    var artist: String? =
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    var album: String? =
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)

                    var duration: String? =
                        mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    if (duration == null) {
                        return@forEach
                    }

                    val fDuration = duration.toFloat() / 1000.0f
                    val sdat = SongData(
                        null,       // new song -> blank initial ID
                        pathStr,
                        title,
                        artist,
                        album,
                        fDuration,
                        null,
                        null,
                        0.0f,
                        0.0f,
                        fDuration,      // ending offset is the same as duration
                        0.0f,
                        Status.TODO.value,
                        0
                    )

                    DataManager.shared.db.addSong(sdat)

                    numSongsFound += 1
//                    _onSongFound(numSongsFound)
                    _mainThreadHandler.post(runnable)
                } catch (e: Throwable) {
//                    Log.d("LIZARD", "   whoops, caught excpetion")
                }

            }
        }

//        _onFinished()
    }

    fun startScan() {
        Log.d("LIZARD", "startScan " + Thread.currentThread().getId())

        _mainThreadHandler = Handler()

        _handlerThread = HandlerThread("").apply {
            start()
            _customHandler = Handler(looper)

            val runnable = object : Runnable {
                override fun run() {

                    try {

                        doActualScan()

                    } catch (e: InterruptedException) {
                        // We've been interrupted: no more messages.

                        Log.d("LIZARD", "interrupted")

                        return
                    }

                    val runnable = object : Runnable {
                        override fun run() {
//                            Log.d("LIZARD", "Inside main thread runnable thing " + Thread.currentThread().getId())
                            _onFinished()
                        }
                    }

                    _mainThreadHandler.post(runnable)
                }
            }

            _customHandler.post(runnable)
        }

    }

}
