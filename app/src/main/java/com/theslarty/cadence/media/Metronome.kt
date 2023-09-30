package com.theslarty.cadence.media

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import java.util.concurrent.CyclicBarrier


class Metronome {
    var _sampleRate = 8000
    var _generatedTickSnd: ByteArray? = null
    var _ifreq = 800
    var _playThread: Thread? = null
    var _bStop = false
    var _audioTrack: AudioTrack? = null
    val _nTickSamples = 600
    val _nSilenceSamples = 600
    var _generatedSilenceSnd: ByteArray? = null
    var _bpm = 150.0f

    private var _playerThreadHandler: Handler
    private var _playerThread: HandlerThread

    @Synchronized
    fun stop() {
        _bStop = true

        _playerThreadHandler.post(object : Runnable {
            override fun run() {
                try {
                    _audioTrack!!.pause()
                    _audioTrack!!.flush()
//                    m_audioTrack!!.stop()
                } catch (e: Exception) {
                    Log.e("Tone", e.toString())
                } catch (e: OutOfMemoryError) {
                    Log.e("Tone", e.toString())
                }
            }
        })

//        if (m_PlayThread != null) {
//            try {
//                m_PlayThread!!.interrupt()
////                m_PlayThread!!.join()
//                m_PlayThread = null
//            } catch (e: Exception) {
//            }
//        }
//        if (m_audioTrack != null) {
//            m_audioTrack!!.stop()
//            m_audioTrack!!.release()
//            m_audioTrack = null
//        }
    }

    init {

        _playerThread = HandlerThread("").apply {
            start()
            _playerThreadHandler = Handler(looper)

            // Make the thread init everything that needs to be initialized there
            _playerThreadHandler.post(object : Runnable {
                override fun run() {

                    // Initialize the AudioTrack
                    _audioTrack = AudioTrack(
                        AudioManager.STREAM_MUSIC,
                        _sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        _sampleRate,     // need to figure this out..
                        AudioTrack.MODE_STREAM
                    )

                    // Can do this up front, because it never changes
                    genTick()

                    // generate the silence
                    genSilence()
                }
            })
        }
    }

    fun play(barrier: CyclicBarrier) {
        _bStop = false

        _playerThreadHandler.post(object : Runnable {

            fun genTickAndSilence() {
                try {
                    var iToneStep = 0
                    val samplesPerMinute = _sampleRate * 60  // samples per minute

                    // queue up the tick sound first
                    _audioTrack!!.write(_generatedTickSnd!!, 0, _generatedTickSnd!!.size)

                    // The # of silence samples for this beat
                    val samplesPerBeat = (samplesPerMinute.toFloat() / _bpm).toInt()
                    val silenceSamplesForBeat = samplesPerBeat - _nTickSamples

                    val nWholeSilenceBuffers = silenceSamplesForBeat / _nSilenceSamples
                    val nPartialSilenceSamples = silenceSamplesForBeat % _nSilenceSamples

                    for (q in 0 until nWholeSilenceBuffers) {
                        if (_bStop) {
                            break
                        }
                        _audioTrack!!.write(
                            _generatedSilenceSnd!!,
                            0,
                            _generatedSilenceSnd!!.size
                        )
                    }

                    if (nPartialSilenceSamples > 0) {
                        // This may or may not be right??
                        _audioTrack!!.write(
                            _generatedSilenceSnd!!,
                            0,
                            nPartialSilenceSamples * 2
                        )
                    }

                } catch (e: Exception) {
                    Log.e("Tone", e.toString())
                } catch (e: OutOfMemoryError) {
                    Log.e("Tone", e.toString())
                }
            }

            override fun run() {
                try {
                    genTickAndSilence()

                    barrier.await()
                    _audioTrack!!.play()

                    while (!_bStop) {
                        genTickAndSilence()

                        if (_bStop) {
                            break
                        }
                    }
                } catch (e: Exception) {
                    Log.e("Tone", e.toString())
                } catch (e: OutOfMemoryError) {
                    Log.e("Tone", e.toString())
                }
            }
        })
    }

    fun genTick() {
        val tickSample = DoubleArray(_nTickSamples)

        // gen sine wave
        for (i in 0 until _nTickSamples) {
            tickSample[i] = Math.sin(2 * Math.PI * i / (_sampleRate / _ifreq))
        }

        // convert to 16 bit pcm sound array
        // assumes the sample buffer is normalised.
        _generatedTickSnd = ByteArray(2 * _nTickSamples)
        var idx = 0
        for (dVal in tickSample) {
            // scale to maximum amplitude
            val `val` = (dVal * 32767).toInt().toShort()
            // in 16 bit wav PCM, first byte is the low order byte
            _generatedTickSnd!![idx++] = (`val`.toInt() and 0x00ff).toByte()
            _generatedTickSnd!![idx++] = (`val`.toInt() and 0xff00 ushr 8).toByte()
        }
    }

    fun genSilence() {

        // convert to 16 bit pcm sound array
        // assumes the sample buffer is normalised.
        _generatedSilenceSnd = ByteArray(2 * _nSilenceSamples)
        var idx = 0
        for (q in 0 until _nSilenceSamples) {
            _generatedSilenceSnd!![idx++] = 0        // silence is very easy to generate
            _generatedSilenceSnd!![idx++] = 0
        }
    }

    fun setBPM(bpm: Float) {
        _bpm = bpm
    }
}