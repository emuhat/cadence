package com.theslarty.cadence.media

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Environment
import android.util.Log
import com.theslarty.cadence.types.Settings
import com.theslarty.cadence.types.SongAndClicker
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer
import java.nio.channels.FileChannel

// ~/Android/Sdk/platform-tools/adb pull /storage/emulated/0/Documents/derp.wav

class Mixer() {

    private var _dumpWav = true

    private lateinit var _thread: Thread
    private var _audioTrack: AudioTrack? = null
    private var _primarySong: StretchySong? = null
    private var _nextSong: StretchySong? = null
    private var _clicker: Clicker? = null
    private var _numOutputFramesQueued = 0

    private val _nFramesRequired = 2048
    private val _numSamplesForOutputBuffer: Int
    private var _intermediateFloatArray: FloatArray
    private var _outputByteBuffer: ByteBuffer
    private var _outputShortBuffer: ShortBuffer

    private var _speedScalar = 1.0f

    private var _bufferSize = 0

    protected var _doStop = false

    private var _debugWriter: FileOutputStream? = null
    private var _debugChannel: FileChannel? = null
    private var _numDebugBytes = 0

    private var _curDecoderPos = 0.0

    init {
        Log.d("LIZARD", "Mixer init start")

        _bufferSize = AudioTrack.getMinBufferSize(
            Settings.supportedSampleRate(),
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        _audioTrack = AudioTrack(
            AudioManager.STREAM_MUSIC,
            Settings.supportedSampleRate(),
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
            _bufferSize,
            AudioTrack.MODE_STREAM
        )

        _audioTrack!!.play()

        // Allocate the intermediate float array
        val nRequiredFrames = 2048
        var nSamplesForOutputBuffer = nRequiredFrames * Settings.supportedChannelCount()
        _intermediateFloatArray = FloatArray(nSamplesForOutputBuffer)

        // Allocate the 16-bit outbut buffer and its backing byte buffer
        _numSamplesForOutputBuffer = _nFramesRequired * Settings.supportedChannelCount()
        val numBytesForOutputBuffer = _numSamplesForOutputBuffer * 2     // 2 bytes per short sample
        _outputByteBuffer =
            ByteBuffer.allocateDirect(numBytesForOutputBuffer).order(ByteOrder.nativeOrder())
        _outputShortBuffer = _outputByteBuffer.asShortBuffer()

        Log.d("LIZARD", "Mixer init done")

        if (_dumpWav) {
            openDebugWAVFile()
        }
    }

    fun release() {
        Log.d("LIZARD", "Mixer release START")

        if (_audioTrack != null) {
            _audioTrack!!.pause()
            _audioTrack!!.flush()

            _audioTrack!!.release()
            _audioTrack = null
        }

        releaseSong()

        if (_clicker != null) {
            _clicker!!.release()
            _clicker = null
        }


        Log.d("LIZARD", "Mixer release END")
    }

    private fun releaseSong() {
        if (_primarySong != null) {
            _primarySong!!.release()
            _primarySong = null
        }
    }

    fun pumpIt(): Pair<Boolean, Double> {
        var floaties = _intermediateFloatArray!!
        floaties.fill(0.0f)

//        Log.d("LIZARD", "DECODE $_nFramesRequired")

        var overallFinished = true

        if (_primarySong != null) {
            val (songFinished, curDecoderPos) = _primarySong!!.getFrames(
                floaties,
                _nFramesRequired
            )
            _curDecoderPos = curDecoderPos

            // if we're all done, release the song
            if (songFinished) {
                releaseSong()
            }

            overallFinished = songFinished
        }

        if (_clicker != null) {
            val clickerFinished = _clicker!!.getFrames(floaties, _nFramesRequired)
            overallFinished = overallFinished && clickerFinished    // they both need to be finished
        }

        // reset the buffer so we can put more stuff in it
        _outputByteBuffer.rewind()
        _outputShortBuffer.rewind()

        // TODO Do overall gain control here
        for (i in 0 until _numSamplesForOutputBuffer) {
            _outputShortBuffer.put(normToShort(floaties[i]))
        }

        writeAudioFrames(_outputByteBuffer, _nFramesRequired)

        return Pair(overallFinished, _curDecoderPos)
    }

    fun setPrimarySongAndClicker(songAndClicker: SongAndClicker) {
        _primarySong = songAndClicker.song
        _clicker = songAndClicker.clicker
        Log.d("LIZARD", "Loaded cur song from playSpec")
    }

    fun setNextSong(songAndClicker: SongAndClicker) {
        _nextSong = songAndClicker.song
        Log.d("LIZARD", "Loaded next song from playSpec")
    }

    fun setNextSong(nextSong: StretchySong) {
        _nextSong = nextSong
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
        if (_primarySong != null) {
            _primarySong!!.seekTo(pos)
        }
    }

    fun setSpeedScalar(speedScalar: Float) {
        _speedScalar = speedScalar
        if (_primarySong != null) {
            _primarySong!!.handleSpeedChange(speedScalar)
        }
    }

    private fun writeAudioFrames(buffer: ByteBuffer, numFrames: Int) {
        if (numFrames > 0) {

            _numOutputFramesQueued += numFrames
            val numSamples = numFrames * Settings.supportedChannelCount()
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