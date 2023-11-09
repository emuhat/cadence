package com.theslarty.cadence.media

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.atomic.AtomicReference

// https://www.silisoftware.com/tools/db.php
//function Amplitude2dB(amplitude) {
//    return 20 * Math.log(amplitude) / Math.LN10;
//}
//function dB2Amplitude(db) {
//    return Math.pow(10, db / 20);
//}

class SongPlayer {
    private lateinit var _thread: Thread
    private var _audioTrack: AudioTrack? = null
    private var _source: String? = null
    private var _speedScalar = 1.0f
    private var _seekToPos = AtomicReference<Float?>(null)

    private var _stretchy: AudioStretcher? = null

    protected var _doStop = false
    var _sawInputEOS = false
    var _sawOutputEOS = false

    private var _sampleExtractor: SampleExtractor? = null

    fun play(source: String?, barrier: CyclicBarrier) {

        _sampleExtractor = SampleExtractor(source!!)
        _stretchy = AudioStretcher(
            _sampleExtractor!!.sampleRate,
            _sampleExtractor!!.channelCount,
            1.0 / _speedScalar.toDouble()
        )

        _audioTrack = AudioTrack(
            AudioManager.STREAM_MUSIC,
            _sampleExtractor!!.sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
            AudioTrack.getMinBufferSize(
                _sampleExtractor!!.sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ) * 2,  // this needs to be big enough to allow speeding up
            AudioTrack.MODE_STREAM
        )

        _doStop = false

        try {
            // First try to stop
            stop()

            _source = source
            playback(barrier)
        } catch (e: Exception) {
            Log.d("LIZARD", "whoops")
        }
    }

    fun setSpeed(speedScalar: Float) {
        if (_stretchy != null) {
            _stretchy!!.setSpeed(speedScalar)
        }
        _speedScalar = speedScalar
    }

    fun stop() {
        if (_audioTrack != null) {
            var audioTrack = _audioTrack!!
            if (audioTrack.playState != AudioTrack.PLAYSTATE_STOPPED) {

                _doStop = true
                _thread.interrupt()
            }
        }
    }

    fun seekTo(pos: Float) {
        _seekToPos.set(pos)
    }

    private fun decodeAndQueueSomeAudio() {

        var needMoreSamples = true
        while (needMoreSamples && !_sampleExtractor!!.finished) {
            var byteBuffer = _sampleExtractor!!.decode()
            if (byteBuffer == null) {
                break
            }

            needMoreSamples = _stretchy!!.addSourceSamples(byteBuffer)
        }

        // Grab the stretched output and write it to the audiotrack
        var audioTrack = _audioTrack!!
        val (numOutputBytes, outputBuffer) = _stretchy!!.getStretchedSamples()
        if (numOutputBytes > 0) {
            audioTrack.write(outputBuffer, numOutputBytes, AudioTrack.WRITE_BLOCKING)
        }
    }

    @OptIn(ExperimentalStdlibApi::class)
    private fun playback(barrier: CyclicBarrier) {

        _thread = Thread(object : Runnable {
            var startMs: Long = 0
            override fun run() {
                _sawInputEOS = false
                _sawOutputEOS = false

                var audioTrack = _audioTrack!!
                try {

                    // do some seeking as a demo
//                    _extractor!!.seekTo(5000000, SEEK_TO_PREVIOUS_SYNC);

                    // Get the first chunks of audio ready
                    decodeAndQueueSomeAudio()

                    _stretchy!!.derp()

                    barrier.await()
                    audioTrack.play()

//                    while (!sawOutputEOS && noOutputCounter < noOutputCounterLimit && !_doStop) {
                    while (!_sawOutputEOS && !_doStop) {

                        var seekToPos = _seekToPos.getAndSet(null)
                        if (seekToPos != null) {
//                            _extractor!!.seekTo((seekToPos.toDouble() * 1000000.0).toLong(), SEEK_TO_PREVIOUS_SYNC);
                            _sampleExtractor!!.seekTo(seekToPos)
                        }

                        decodeAndQueueSomeAudio()
                    }
                } catch (e: InterruptedException) {
                    // fall through to below, which just stops
                }

                audioTrack.pause()
                audioTrack.flush()

                _stretchy!!.release()
                _stretchy = null

                _audioTrack!!.release()
                _audioTrack = null

                _sampleExtractor!!.release()
                _sampleExtractor = null
            }
        })

        _thread.start()
    }

    companion object {
        private const val DEBUG = true
        private const val TIMEOUT: Long = 10000
    }
}