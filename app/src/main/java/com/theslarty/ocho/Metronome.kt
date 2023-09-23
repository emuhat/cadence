package com.theslarty.ocho

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread
import android.util.Log


class Metronome
{
    private var _metronomeThread: HandlerThread
    private var _metronomeHandler: Handler

//    private lateinit var _soundPool: SoundPool
//    private var _soundID = 0

    private lateinit var _tickPlayer: MediaPlayer

    private var _running = false
    private var _period : Long = 120

    val running get() = _running

    constructor(context: Context) {

        Log.d("LIZARD", "test 0")

        setBPM(120)

        Log.d("LIZARD", "test 1")

        _tickPlayer = MediaPlayer.create(context, R.raw.tick)

//        var audioAttributes  = AudioAttributes.Builder()
//            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
//            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
//            .build()

        Log.d("LIZARD", "test 2")

//        _soundPool = SoundPool.Builder()
//            .setMaxStreams(1)
//            .setAudioAttributes(audioAttributes).build()

        Log.d("LIZARD", "test 3")

//        _soundID = _soundPool.load(context, R.raw.tick, 1)

//        Log.d("LIZARD", "sound id is " + _soundID)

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
                    Log.d("LIZARD", "tick")
                    _tickPlayer.start()
//                    _soundPool.play(_soundID, 1.0f, 1.0f, 0, 0, 1.0f);
                    _metronomeHandler.postDelayed(this, _period)
                }
            }
        })
    }

}