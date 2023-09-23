package com.theslarty.ocho

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.HandlerThread
import android.util.Log

class Metronome
{
    private var _metronomeThread: HandlerThread
    private var _metronomeHandler: Handler

    private lateinit var _tickPlayer: MediaPlayer

    constructor(context: Context) {

        _tickPlayer = MediaPlayer.create(context, R.raw.tick)

        _metronomeThread = HandlerThread("").apply {
            start()
            _metronomeHandler = Handler(looper)
        }
    }

    fun start() {
        val fBPM = Integer(120).toFloat()
        val period = (60000.0f / fBPM).toLong()
        _metronomeHandler.post(object : Runnable {
            override fun run () {
                _tickPlayer.start()
                _metronomeHandler.postDelayed(this, period)
            }
        })
    }

}