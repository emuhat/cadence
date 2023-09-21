package com.theslarty.ocho

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.util.Log
import java.io.File
import kotlin.properties.Delegates

class SessionPlayer(context: Context)
{
    class Notifications {
        var onPlaySong: ((Song) -> Unit)? = null
    }

    private var _observers = mutableListOf<Notifications>()

    var mediaPlayer = MediaPlayer()
    var context = context

    fun addObserver(notifications: Notifications)
    {
        _observers.add(notifications)
    }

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


                _observers.forEach {
                    if (it.onPlaySong != null)
                    {
                        it.onPlaySong?.let { it(song) }
                    }
                }
            }
        }
        catch(e: IllegalStateException)
        {
            Log.d("LIZARD", e.cause.toString())
        }
    }
}
