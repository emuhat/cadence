package com.theslarty.ocho

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.util.Log
import java.io.File

class SessionPlayer(context: Context)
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
