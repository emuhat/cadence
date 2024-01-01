package com.theslarty.cadence.media

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Environment
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.channels.WritableByteChannel
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.atomic.AtomicReference

// ~/Android/Sdk/platform-tools/adb pull /storage/emulated/0/Documents/derp.wav

class MixMaster {
    private var _dumpWav = false
    private lateinit var _thread: Thread
    private var _audioTrack: AudioTrack? = null
    private var _trackLizard: SongMixable? = null
    private var _metroLizard: MetronomeMixable? = null
    private var _numOutputFramesQueued = 0
    private var _source: String? = null

    private val _nFramesRequired = 2048
    private var _flatFloatArray: FloatArray? = null

    private var _speedScalarUpdate = AtomicReference<Float?>(null)
    private var _speedScalar = 1.0f

    private var _bufferSize = 0

    protected var _doStop = false

    private var _seekToPosUpdate = AtomicReference<Float?>(null)

    private var _debugWriter: FileOutputStream? = null
    private var _debugChannel: FileChannel? = null
    private var _numDebugBytes = 0


    fun play(source: String?, startFrom: Float, metronomeBPM: Float?, barrier: CyclicBarrier) {

        _trackLizard = SongMixable(source!!)

        if (metronomeBPM != null) {
            _metroLizard = MetronomeMixable(metronomeBPM)
        }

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

            if (_dumpWav) {
                openDebugWAVFile()
            }

            _source = source
            playback(barrier, startFrom)
        } catch (e: Exception) {
            Log.d("LIZARD", "whoops")
        }
    }

    fun stop() {

        closeDebugWAVFile()

        if (_audioTrack != null) {
            var audioTrack = _audioTrack!!
            if (audioTrack.playState != AudioTrack.PLAYSTATE_STOPPED) {

                _audioTrack!!.stop()
                _doStop = true
                _thread.interrupt()
            }
        }
    }

    private fun openDebugWAVFile() {
        val fileName = "derp.wav"

        val path: File =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        try {
            _debugWriter = FileOutputStream(File(path, fileName))

            // Write a junk 44 byte header (that will be overwritten later)
            val junk44 = "00000000000000000000000000000000000000000000"
            _debugWriter!!.write(junk44.toByteArray())

//            var ch = _debugWriter!!.channel
//            ch.position(44)

            _debugChannel = _debugWriter!!.channel  //Channels.newChannel(_debugWriter)
//            _debugWriter!!.write(content.toByteArray())
//            _debugWriter!!.close()
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    private fun closeDebugWAVFile() {
        if (_debugWriter == null) {
            return
        }
        try {

            // seek back to the start
            _debugChannel!!.position(0)

            // write the header
            val header = wavFileHeader(
                _numDebugBytes.toLong(),
                _numDebugBytes.toLong(),
                44100,
                2,
                176400,
                16
            )
            _debugWriter!!.write(header)
            _debugWriter!!.flush()
            _debugWriter!!.close()
            _debugWriter = null
        } catch (e: IOException) {
            e.printStackTrace()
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

    fun setMetronomeBPM(bpm: Float)
    {
        if (_metroLizard != null)
        {
            _metroLizard!!.setBPM(bpm)
        }
    }

    private fun decodeAndQueueSomeAudio(): Boolean {
        var floaties = _flatFloatArray!!
        floaties.fill(0.0f)

        val finished = _trackLizard!!.getFrames(floaties, _nFramesRequired)

        if (_metroLizard != null) {
            _metroLizard!!.getFrames(floaties, _nFramesRequired)
        }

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

            if (_debugWriter != null && _debugChannel != null) {
                _debugChannel!!.write(buffer.duplicate())
                _numDebugBytes += numBytes
            }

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
                    if (startFrom > 0.0f) {
                        _trackLizard!!.seekTo(startFrom)
                    }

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

                if (_metroLizard != null) {
                    _metroLizard!!.release()
                    _metroLizard = null
                }

                _audioTrack!!.release()
                _audioTrack = null
            }
        })

        _thread.start()
    }

    private fun wavFileHeader(
        totalAudioLen: Long,
        totalDataLen: Long,
        longSampleRate: Long,
        channels: Int,
        byteRate: Long,
        bitsPerSample: Byte,
    ): ByteArray? {
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        header[4] = (totalDataLen and 0xffL).toByte()
        header[5] = (totalDataLen shr 8 and 0xffL).toByte()
        header[6] = (totalDataLen shr 16 and 0xffL).toByte()
        header[7] = (totalDataLen shr 24 and 0xffL).toByte()
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        header[16] = 16 //  4 bytes: size of fmt chunk
        header[17] = 0
        header[18] = 0
        header[19] = 0
        header[20] = 1 // format = 1
        header[21] = 0
        header[22] = channels.toByte()
        header[23] = 0
        header[24] = (longSampleRate and 0xffL).toByte()
        header[25] = (longSampleRate shr 8 and 0xffL).toByte()
        header[26] = (longSampleRate shr 16 and 0xffL).toByte()
        header[27] = (longSampleRate shr 24 and 0xffL).toByte()
        header[28] = (byteRate and 0xffL).toByte()
        header[29] = (byteRate shr 8 and 0xffL).toByte()
        header[30] = (byteRate shr 16 and 0xffL).toByte()
        header[31] = (byteRate shr 24 and 0xffL).toByte()
        header[32] = (channels * (bitsPerSample / 8)).toByte() // block align
        header[33] = 0
        header[34] = bitsPerSample
        header[35] = 0
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        header[40] = (totalAudioLen and 0xffL).toByte()
        header[41] = (totalAudioLen shr 8 and 0xffL).toByte()
        header[42] = (totalAudioLen shr 16 and 0xffL).toByte()
        header[43] = (totalAudioLen shr 24 and 0xffL).toByte()
        return header
    }

    companion object {
        private const val DEBUG = true
        private const val TIMEOUT: Long = 10000
    }
}