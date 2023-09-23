package com.theslarty.ocho

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.HandlerThread
import android.util.Log


class Metronome {
    var sampleRate = 8000
    var sample: DoubleArray? = null
    var generatedSnd: ByteArray? = null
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
                        sampleRate, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        4 * sampleRate,     // need to figure this out..
                        AudioTrack.MODE_STREAM
                    )
                    while (!m_bStop && m_play_length-- > 0) {
                        genTone()
                        m_audioTrack!!.write(generatedSnd!!, 0, generatedSnd!!.size)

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
    fun genTone() {

        val toneSamples = 1000
        val silenceSamples = 7000
        val nSamples = toneSamples + silenceSamples

        sample = DoubleArray(nSamples)

        // gen sine wave
        for (i in 0 until toneSamples) {
            sample!![i] = Math.sin(2 * Math.PI * i / (sampleRate / m_ifreq))
        }

        // gen silence
        for (i in toneSamples until toneSamples + silenceSamples) {
            sample!![i] = 0.0
        }

        // convert to 16 bit pcm sound array
        // assumes the sample buffer is normalised.
        generatedSnd = ByteArray(2 * nSamples)
        var idx = 0
        for (dVal in sample!!) {
            // scale to maximum amplitude
            val `val` = (dVal * 32767).toInt().toShort()
            // in 16 bit wav PCM, first byte is the low order byte
            generatedSnd!![idx++] = (`val`.toInt() and 0x00ff).toByte()
            generatedSnd!![idx++] = (`val`.toInt() and 0xff00 ushr 8).toByte()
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

    fun setBPM(bpm: Int)
    {
    }
}