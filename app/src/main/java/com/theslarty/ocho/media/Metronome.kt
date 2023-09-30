package com.theslarty.ocho.media

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import java.util.concurrent.CyclicBarrier


class Metronome {
    var sampleRate = 8000
    var generatedTickSnd: ByteArray? = null
    var m_ifreq = 800
    var m_PlayThread: Thread? = null
    var m_bStop = false
    var m_audioTrack: AudioTrack? = null
    val tickSamples = 600
    val silenceSamples = 600
    var generatedSilenceSnd: ByteArray? = null
    var _bpm = 150.0f

    private var _playerThreadHandler: Handler
    private var _playerThread: HandlerThread

    @Synchronized
    fun stop() {
        m_bStop = true

        _playerThreadHandler.post(object : Runnable {
            override fun run() {
                try {
                    m_audioTrack!!.pause()
                    m_audioTrack!!.flush()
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
                    m_audioTrack = AudioTrack(
                        AudioManager.STREAM_MUSIC,
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        sampleRate,     // need to figure this out..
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
        m_bStop = false

        _playerThreadHandler.post(object : Runnable {

            fun genTickAndSilence() {
                try {
                    var iToneStep = 0
                    val samplesPerMinute = sampleRate * 60  // samples per minute

                    // queue up the tick sound first
                    m_audioTrack!!.write(generatedTickSnd!!, 0, generatedTickSnd!!.size)

                    // The # of silence samples for this beat
                    val samplesPerBeat = (samplesPerMinute.toFloat() / _bpm).toInt()
                    val silenceSamplesForBeat = samplesPerBeat - tickSamples

                    val nWholeSilenceBuffers = silenceSamplesForBeat / silenceSamples
                    val nPartialSilenceSamples = silenceSamplesForBeat % silenceSamples

                    for (q in 0 until nWholeSilenceBuffers) {
                        if (m_bStop) {
                            break
                        }
                        m_audioTrack!!.write(
                            generatedSilenceSnd!!,
                            0,
                            generatedSilenceSnd!!.size
                        )
                    }

                    if (nPartialSilenceSamples > 0) {
                        // This may or may not be right??
                        m_audioTrack!!.write(
                            generatedSilenceSnd!!,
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
                    m_audioTrack!!.play()

                    while (!m_bStop) {
                        genTickAndSilence()

                        if (m_bStop) {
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
        val tickSample = DoubleArray(tickSamples)

        // gen sine wave
        for (i in 0 until tickSamples) {
            tickSample[i] = Math.sin(2 * Math.PI * i / (sampleRate / m_ifreq))
        }

        // convert to 16 bit pcm sound array
        // assumes the sample buffer is normalised.
        generatedTickSnd = ByteArray(2 * tickSamples)
        var idx = 0
        for (dVal in tickSample) {
            // scale to maximum amplitude
            val `val` = (dVal * 32767).toInt().toShort()
            // in 16 bit wav PCM, first byte is the low order byte
            generatedTickSnd!![idx++] = (`val`.toInt() and 0x00ff).toByte()
            generatedTickSnd!![idx++] = (`val`.toInt() and 0xff00 ushr 8).toByte()
        }
    }

    fun genSilence() {

        // convert to 16 bit pcm sound array
        // assumes the sample buffer is normalised.
        generatedSilenceSnd = ByteArray(2 * silenceSamples)
        var idx = 0
        for (q in 0 until silenceSamples) {
            generatedSilenceSnd!![idx++] = 0        // silence is very easy to generate
            generatedSilenceSnd!![idx++] = 0
        }
    }

    fun setBPM(bpm: Float) {
        _bpm = bpm
    }
}