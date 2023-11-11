package com.theslarty.cadence.media

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
    private var _numOutputFramesQueued = 0
    private var _source: String? = null

    private var _speedScalarUpdate = AtomicReference<Float?>(null)
    private var _speedScalar = 1.0f

    private var _seekToPosUpdate = AtomicReference<Float?>(null)

    private var _stretchy: AudioStretcher? = null

    private var _outputIndexAnchor = 0
    private var _inputSecondsAnchor = 0.0

    protected var _doStop = false
    var _sawInputEOS = false
    var _sawOutputEOS = false

    private var _sampleExtractor: SampleExtractor? = null

    // mapping FROM position in the original, unstretched source... TO a sample index in the AudioTrack
    // we want to map between:
    //   the position in the INPUT where the time-changed data started, and (seconds, float value)
    //   the position in the OUTPUT where the time-changed data started playing  (a sample-index integer)

    private fun sourceTimestampToAudioTrackPosition(timestamp: Double): Int {
        val markerPoint =
            (timestamp - _inputSecondsAnchor) * _sampleExtractor!!.sampleRate.toDouble() / _speedScalar.toDouble()
        val ret = _outputIndexAnchor + markerPoint.toInt()
        Log.d(
            "LIZARD",
            "SOURCE!! ts {$timestamp} speed ${_speedScalar.toDouble()} isa ${_inputSecondsAnchor}, oia ${_outputIndexAnchor} -> ${ret}"
        )
        return ret
    }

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
            ),
            AudioTrack.MODE_STREAM
        )

        Log.d("LIZARD", "Calling setPlaybackPositionUpdateListener")

//        _audioTrack!!.setNotificationMarkerPosition(sourceTimestampToAudioTrackPosition(11.555))

        // notify every half second
//        _audioTrack!!.setPositionNotificationPeriod(_sampleExtractor!!.sampleRate / 2)
        _audioTrack!!.setPlaybackPositionUpdateListener(
            object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(track: AudioTrack) {
                    // do your work here....
                    Log.d("LIZARD", "onMarkerReached")
                    stop()
                }

                override fun onPeriodicNotification(p0: AudioTrack?) {
                    // stuff
//                    Log.d("LIZARD", "onPeriodicNotification " + p0!!.getPlaybackHeadPosition())
                }
            })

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

    fun stop() {
        if (_audioTrack != null) {
            var audioTrack = _audioTrack!!
            if (audioTrack.playState != AudioTrack.PLAYSTATE_STOPPED) {

                _audioTrack!!.stop()
                _doStop = true
                _thread.interrupt()
            }
        }
    }

    fun seekTo(pos: Float) {
        // The actual change is picked up in the thread
        _seekToPosUpdate.set(pos)
    }

    fun setSpeed(speedScalar: Float) {
        Log.d("LIZARD", "set Speed " + speedScalar)
        // The actual change is picked up in the thread
        _speedScalarUpdate.set(speedScalar)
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
        val (numOutputFrames, outputBuffer) = _stretchy!!.getStretchedFrames()
        writeAudioFrames(outputBuffer, numOutputFrames)
    }

    private fun queueSilentPaddingFrames(numSilenceFrames: Int) {
        var numSilenceSamples = numSilenceFrames * _sampleExtractor!!.channelCount
        var numBytes = numSilenceSamples * 2  // 2 bytes per short sample

        val byteBuffer = ByteBuffer.allocate(numBytes)
        byteBuffer.order(ByteOrder.nativeOrder())
        repeat(numSilenceSamples) {
            byteBuffer.putShort(0)
        }

        byteBuffer.flip() // Prepare the buffer for reading
        writeAudioFrames(byteBuffer, numSilenceFrames)
    }

    private fun writeAudioFrames(buffer: ByteBuffer, numFrames: Int) {
        if (numFrames > 0) {
            _numOutputFramesQueued += numFrames
            var numBytes =
                numFrames * _sampleExtractor!!.channelCount * 2     // 2 bytes per short sample
            _audioTrack!!.write(buffer, numBytes, AudioTrack.WRITE_BLOCKING)
        }
    }

    private fun handlePossibleSpeedChange() {
        var speedScalar = _speedScalarUpdate.getAndSet(null)
        if (speedScalar != null) {
            _stretchy!!.setSpeed(speedScalar)
            _speedScalar = speedScalar

            //                            var framesQueuedButNotPresented =
//                                _numOutputFramesQueued - _audioTrack!!.playbackHeadPosition
//                            framesQueuedButNotPresented.toDouble() / _sampleExtractor!!.sampleRate.toDouble()
//                            private var _outputIndexAnchor = 0
//                            private var _inputSecondsAnchor = 0.0

            // the position in the OUTPUT where the time-changed data started playing  (a sample-index integer)
            // so we want the total number of samples we've already queued, plus the latency
            _outputIndexAnchor = _numOutputFramesQueued// + _stretchy!!.startDelay()


            //   the position in the INPUT where the time-changed data started, and (seconds, float value)
            _inputSecondsAnchor = _sampleExtractor!!.sampleTime()


            Log.d("LIZARD", "SETTING isa ${_inputSecondsAnchor} oia ${_outputIndexAnchor}")


            _audioTrack!!.setNotificationMarkerPosition(
                sourceTimestampToAudioTrackPosition(11.555)
            )

//            Log.d(
//                "LIZARD",
//                "Setting speed to " + speedScalar + ", latency=" + _stretchy!!.derp()
//            )


        }
    }

    private fun handlePossibleSeek() {
        var seekToPos = _seekToPosUpdate.getAndSet(null)
        if (seekToPos != null) {
            _audioTrack!!.flush()
            _numOutputFramesQueued = 0      // the head position is reset by flush()

            _stretchy!!.reset()
            _sampleExtractor!!.seekTo(seekToPos)
        }
    }

    @OptIn(ExperimentalStdlibApi::class)
    private fun playback(barrier: CyclicBarrier) {

        _thread = Thread(object : Runnable {
            var startMs: Long = 0
            override fun run() {
                _sawInputEOS = false
                _sawOutputEOS = false
                _numOutputFramesQueued = 0

                var audioTrack = _audioTrack!!
                try {

                    // do some seeking as a demo
//                    _extractor!!.seekTo(5000000, SEEK_TO_PREVIOUS_SYNC);

                    // Get the first chunks of audio ready
                    _outputIndexAnchor =
                        _stretchy!!.preferredStartPad() * _sampleExtractor!!.channelCount
                    queueSilentPaddingFrames(_outputIndexAnchor)

                    // Apply any speed changes that have happened before we start playing
                    handlePossibleSpeedChange()

                    decodeAndQueueSomeAudio()

                    _stretchy!!.derp()

                    barrier.await()
                    audioTrack.play()

//                    while (!sawOutputEOS && noOutputCounter < noOutputCounterLimit && !_doStop) {
                    while (!_sawOutputEOS && !_doStop) {

                        // Handle if a seek was requested
                        handlePossibleSeek()

                        // Apply any speed changes that are happening during playback
                        handlePossibleSpeedChange()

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