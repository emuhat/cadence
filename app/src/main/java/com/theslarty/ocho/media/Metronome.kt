package com.theslarty.ocho.media

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log


class Metronome {
    var sampleRate = 8000
    var tickSample: DoubleArray? = null
    var silenceSample: DoubleArray? = null
    var generatedTickSnd: ByteArray? = null
    var generatedSilenceSnd: ByteArray? = null
    var m_ifreq = 800
    var m_PlayThread: Thread? = null
    var m_bStop = false
    var m_audioTrack: AudioTrack? = null
    var m_play_length = 1000 //in seconds

    @Synchronized
    fun stop() {
        m_bStop = true
        if (m_PlayThread != null) {
            try {
                m_PlayThread!!.interrupt()
                m_PlayThread!!.join()
                m_PlayThread = null
            } catch (e: Exception) {
            }
        }
        if (m_audioTrack != null) {
            m_audioTrack!!.stop()
            m_audioTrack!!.release()
            m_audioTrack = null
        }
    }

    @Synchronized
    fun play() {
        m_bStop = false
        m_PlayThread = object : Thread() {
            override fun run() {
                try {
                    var iToneStep = 0
                    m_audioTrack = AudioTrack(
                        AudioManager.STREAM_MUSIC,
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        4 * sampleRate,     // need to figure this out..
                        AudioTrack.MODE_STREAM
                    )

                    // Can do this up front, because it never changes
                    genTick()

                    while (!m_bStop && m_play_length-- > 0) {
                        m_audioTrack!!.write(generatedTickSnd!!, 0, generatedTickSnd!!.size)

                        // Whenever BPM changes, either regen silence, or just pregen the max and write a longer/shorter number of bytes here
                        genSilence()
                        m_audioTrack!!.write(generatedSilenceSnd!!, 0, generatedSilenceSnd!!.size)

                        iToneStep++
                        if (iToneStep == 1) {
                            m_audioTrack!!.play()
                        }
                    }
                } catch (e: Exception) {
                    Log.e("Tone", e.toString())
                } catch (e: OutOfMemoryError) {
                    Log.e("Tone", e.toString())
                }
            }
        }
        m_PlayThread!!.start()
    }

    @Synchronized
    fun genTick() {
        val tickSamples = 750

        tickSample = DoubleArray(tickSamples)

        // gen sine wave
        for (i in 0 until tickSamples) {
            tickSample!![i] = Math.sin(2 * Math.PI * i / (sampleRate / m_ifreq))
        }

        // convert to 16 bit pcm sound array
        // assumes the sample buffer is normalised.
        generatedTickSnd = ByteArray(2 * tickSamples)
        var idx = 0
        for (dVal in tickSample!!) {
            // scale to maximum amplitude
            val `val` = (dVal * 32767).toInt().toShort()
            // in 16 bit wav PCM, first byte is the low order byte
            generatedTickSnd!![idx++] = (`val`.toInt() and 0x00ff).toByte()
            generatedTickSnd!![idx++] = (`val`.toInt() and 0xff00 ushr 8).toByte()
        }
    }

    @Synchronized
    fun genSilence() {
        val silenceSamples = 5000

        silenceSample = DoubleArray(silenceSamples)

        // gen silence
        for (i in 0 until silenceSamples) {
            silenceSample!![i] = 0.0
        }

        // convert to 16 bit pcm sound array
        // assumes the sample buffer is normalised.
        generatedSilenceSnd = ByteArray(2 * silenceSamples)
        var idx = 0
        for (dVal in silenceSample!!) {
            // scale to maximum amplitude
            val `val` = (dVal * 32767).toInt().toShort()
            // in 16 bit wav PCM, first byte is the low order byte
            generatedSilenceSnd!![idx++] = (`val`.toInt() and 0x00ff).toByte()
            generatedSilenceSnd!![idx++] = (`val`.toInt() and 0xff00 ushr 8).toByte()
        }
    }

    companion object {
        fun PlayTone(freq: Int, play_length: Int) {
            val player = Metronome()
            player.m_ifreq = freq
            player.m_play_length = play_length
            player.play()
        }
    }

    fun setBPM(bpm: Int) {
    }
}