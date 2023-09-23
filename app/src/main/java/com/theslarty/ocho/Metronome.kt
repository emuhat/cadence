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
    private var _running = false
    private var _period : Long = 120

    val running get() = _running

    constructor(context: Context) {

        setBPM(120)

        _tickPlayer = MediaPlayer.create(context, R.raw.tick)

        _metronomeThread = HandlerThread("").apply {
            start()
            _metronomeHandler = Handler(looper)
        }
    }

    fun setBPM(bpm: Int)
    {
        _period = (60000.0f / bpm.toFloat()).toLong()
    }

    fun stop()
    {
        _running = false
    }

    fun start() {
        _running = true

        _metronomeHandler.post(object : Runnable {
            override fun run () {
                if (_running)
                {
                    _tickPlayer.start()
                    _metronomeHandler.postDelayed(this, _period)
                }
            }
        })
    }

}