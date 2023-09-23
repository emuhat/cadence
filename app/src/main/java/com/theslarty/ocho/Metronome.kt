package com.theslarty.ocho

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.HandlerThread
import android.util.Log


class ToneGenerator {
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
                        AudioFormat.ENCODING_PCM_16BIT, 2 * sampleRate,
                        AudioTrack.MODE_STREAM
                    )
                    while (!m_bStop && m_play_length-- > 0) {
                        genTone(iToneStep++)
                        m_audioTrack!!.write(generatedSnd!!, 0, generatedSnd!!.size)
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

    //Generate tone data for 1 seconds
    @Synchronized
    fun genTone(iStep: Int) {
        sample = DoubleArray(sampleRate)
        for (i in 0 until sampleRate) {
            sample!![i] = Math.sin(2 * Math.PI * (i + iStep * sampleRate) / (sampleRate / m_ifreq))
        }

        // convert to 16 bit pcm sound array
        // assumes the sample buffer is normalised.
        generatedSnd = ByteArray(2 * sampleRate)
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
            val player = ToneGenerator()
            player.m_ifreq = freq
            player.m_play_length = play_length
            player.play()
        }
    }
}





class AudioGenerator(private val sampleRate: Int) {
    private var audioTrack: AudioTrack? = null
    fun getSineWave(samples: Int, sampleRate: Int, frequencyOfTone: Double): DoubleArray {
        val sample = DoubleArray(samples)
        for (i in 0 until samples) {
            sample[i] = Math.sin(2 * Math.PI * i / (sampleRate / frequencyOfTone))
        }
        return sample
    }

    fun get16BitPcm(samples: DoubleArray): ByteArray {
        val generatedSound = ByteArray(2 * samples.size)
        var index = 0
        for (sample in samples) {
            // scale to maximum amplitude
            val maxSample = (sample * Short.MAX_VALUE).toInt().toShort()
            // in 16 bit wav PCM, first byte is the low order byte
            generatedSound[index++] = (maxSample.toInt() and 0x00ff).toByte()
            generatedSound[index++] = (maxSample.toInt() and 0xff00 ushr 8).toByte()
        }
        return generatedSound
    }

    fun createPlayer() {
        audioTrack = AudioTrack(
            AudioManager.STREAM_MUSIC,
            sampleRate, AudioFormat.CHANNEL_CONFIGURATION_MONO,
            AudioFormat.ENCODING_PCM_16BIT, sampleRate,
            AudioTrack.MODE_STREAM
        )

    }

    fun startAudioTrack()
    {
        audioTrack!!.play()
    }

    fun writeSound(samples: DoubleArray) {
        val generatedSnd = get16BitPcm(samples)
        audioTrack!!.write(generatedSnd, 0, generatedSnd.size)
    }

    fun destroyAudioTrack() {
        audioTrack!!.stop()
        audioTrack!!.release()
    }
}


class Metronome
{

    private var tone = ToneGenerator()

//    private val bpm = 0.0
//    private val beat = 0
//    private val noteValue = 0
//    private var silence = 0
//
//    private val beatSound = 0.0
//    private val sound = 0.0
//    private val tick = 1000 // samples of tick
//
//
//    private var play = true
//
//    private val audioGenerator = AudioGenerator(8000)
//
//    lateinit var _handlerThread : HandlerThread
//    lateinit var _handler : Handler

    init {

    }

    init {

//        _handlerThread = HandlerThread("").apply {
//            start()
//            _handler = Handler(looper)
//            // Make the thread init everything that needs to be initialized there
//            _handler.post(object : Runnable {
//                override fun run () {
//                    Log.d("LIZARD", "Init all the stuff in metro thread")
//                    audioGenerator.createPlayer()
//                }
//            })
//        }
    }
//
//    fun calcSilence() {
//        silence = (60 / bpm * 8000 - tick).toInt()
//    }
//
    fun setBPM(bpm: Int)
    {
    }
//
    fun superPlay()
    {
        tone.play()
    }
//
//    fun play() {
//        Log.d("LIZARD", "zero")
//        audioGenerator.startAudioTrack()
//        Log.d("LIZARD", "a")
//        calcSilence()
//        Log.d("LIZARD", "b")
//        val tick = audioGenerator.getSineWave(tick, 8000, beatSound)
//        Log.d("LIZARD", "c")
//        val tock = audioGenerator.getSineWave(this.tick, 8000, sound)
//        Log.d("LIZARD", "d")
//        val silence = 0.0
//        val sound = DoubleArray(8000)
//        Log.d("LIZARD", "e")
//        var t = 0
//        var s = 0
//        var b = 0
//        Log.d("LIZARD", "f")
//        do {
//            var i = 0
//            while (i < sound.size && play) {
//                if (t < this.tick) {
//                    if (b == 0) sound[i] = tock[t] else sound[i] = tick[t]
//                    t++
//                } else {
//                    sound[i] = silence
//                    s++
//                    if (s >= this.silence) {
//                        t = 0
//                        s = 0
//                        b++
//                        if (b > beat - 1) b = 0
//                    }
//                }
//                i++
//            }
//            audioGenerator.writeSound(sound)
//        } while (play)
//    }
//
    fun stop() {
        tone.stop()
    }

}