package com.theslarty.cadence.media

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.atomic.AtomicReference

class MixMaster {
    private lateinit var _thread: Thread
    private var _audioTrack: AudioTrack? = null
    private var _trackLizard: Mixable? = null
    private var _metroLizard: Mixable? = null
    private var _numOutputFramesQueued = 0
    private var _source: String? = null

    private val _nFramesRequired = 2048
    private var _flatFloatArray: FloatArray? = null

    private var _speedScalarUpdate = AtomicReference<Float?>(null)
    private var _speedScalar = 1.0f

    private var _bufferSize = 0

    protected var _doStop = false

    private var _seekToPosUpdate = AtomicReference<Float?>(null)


    fun play(source: String?, startFrom: Float, barrier: CyclicBarrier) {

        _trackLizard = SongMixable(source!!)
        _metroLizard = MetronomeMixable()

        _bufferSize = AudioTrack.getMinBufferSize(
            _trackLizard!!.sampleRate(),
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        _audioTrack = AudioTrack(
            AudioManager.STREAM_MUSIC,
            _trackLizard!!.sampleRate(),
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
            _bufferSize,
            AudioTrack.MODE_STREAM
        )

        val nChannels = _trackLizard!!.channelCount()
        val nRequiredFrames = 2048 //_bufferSize / nChannels / 2
        var nSamplesForOutputBuffer = nRequiredFrames * nChannels
        _flatFloatArray = FloatArray(nSamplesForOutputBuffer)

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
            playback(barrier, startFrom)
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

    private fun decodeAndQueueSomeAudio(): Boolean {
        var floaties = _flatFloatArray!!
        floaties.fill(0.0f)

        val finished = _trackLizard!!.getFrames(floaties, _nFramesRequired)
        _metroLizard!!.getFrames(floaties, _nFramesRequired)

        var numSamplesForOutputBuffer = _nFramesRequired * _trackLizard!!.channelCount()
        var numBytesForOutputBuffer = numSamplesForOutputBuffer * 2     // 2 bytes per short sample
        var outputByteBuffer =
            ByteBuffer.allocateDirect(numBytesForOutputBuffer).order(ByteOrder.nativeOrder())

        var outputShortBuffer = outputByteBuffer.asShortBuffer()

        // TODO Do overall gain control here
        for (i in 0 until numSamplesForOutputBuffer) {
            outputShortBuffer.put(normToShort(floaties[i]))
        }

        writeAudioFrames(outputByteBuffer, _nFramesRequired)

        return finished
    }

    private fun writeAudioFrames(buffer: ByteBuffer, numFrames: Int) {
        if (numFrames > 0) {
            _numOutputFramesQueued += numFrames
            val numSamples = numFrames * _trackLizard!!.channelCount()
            var numBytes = numSamples * 2     // 2 bytes per short sample
            _audioTrack!!.write(buffer, numBytes, AudioTrack.WRITE_BLOCKING)
        }
    }

    private fun normToShort(n: Float): Short {
        var n = n
        if (n < -1) n = -1f else if (n > 1) n = 1f
        var f = (n * 32767.0f).toInt()
        return f.coerceIn(-32768, 32767).toShort()
    }

    private fun handlePossibleSpeedChange() {
        var speedScalar = _speedScalarUpdate.getAndSet(null)
        if (speedScalar != null) {

            _speedScalar = speedScalar
            _trackLizard!!.handleSpeedChange(speedScalar)
        }
    }

    private fun handlePossibleSeek() {
        var seekToPos = _seekToPosUpdate.getAndSet(null)
        if (seekToPos != null) {
            _audioTrack!!.flush()
            _numOutputFramesQueued = 0      // the head position is reset by flush()

            _trackLizard!!.seekTo(seekToPos)
        }
    }

    @OptIn(ExperimentalStdlibApi::class)
    private fun playback(barrier: CyclicBarrier, startFrom: Float) {

        _thread = Thread(object : Runnable {
            var startMs: Long = 0
            override fun run() {
                _numOutputFramesQueued = 0

                var audioTrack = _audioTrack!!
                try {

                    // do some seeking as a demo
//                    if (startFrom > 0.0f) {
//                        _lizard!!.seekTo(startFrom)
//                    }

//                    queueSilentPaddingFrames(_outputIndexAnchor)

                    // Apply any speed changes that have happened before we start playing
                    handlePossibleSpeedChange()

//                    decodeAndQueueSomeAudio()
//                    decodeAndQueueSomeAudio()
//                    decodeAndQueueSomeAudio()

//                    _stretchy!!.derp()

//                    Thread.sleep(2000)

                    barrier.await()
                    audioTrack.play()

//                    while (!sawOutputEOS && noOutputCounter < noOutputCounterLimit && !_doStop) {
                    var finished = false
                    while (!_doStop) {

                        // Handle if a seek was requested
//                        handlePossibleSeek()

                        // Apply any speed changes that are happening during playback
                        handlePossibleSpeedChange()

                        finished = decodeAndQueueSomeAudio()
                        if (finished) {
                            break
                        }
                    }

                    Log.d("LIZARD", "Out of loop -- finished:$finished _doStop:$_doStop")
                } catch (e: InterruptedException) {
                    // fall through to below, which just stops

                    Log.d("LIZARD", "Exception!!!!")
                }

                audioTrack.pause()
                audioTrack.flush()

                _trackLizard!!.release()
                _trackLizard = null
                
                _metroLizard!!.release()
                _metroLizard = null

                _audioTrack!!.release()
                _audioTrack = null
            }
        })

        _thread.start()
    }

    companion object {
        private const val DEBUG = true
        private const val TIMEOUT: Long = 10000
    }
}