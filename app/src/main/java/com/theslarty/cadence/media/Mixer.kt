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

    /*
    The RETIRED song runs until it's done.
    The ACTIVE song runs until's done, BUT we monitor for the scheduled transition point
    (which could be AFTER the active song ends if they don't overlap)
    The NEXT song isn't running at all, but it's ready to.

    Loading the active song doesn't really change anything.
    Loading the NEXT song determines:
    1. A transition point (relative to the active song) at which we start playing the NEXT song
    2. The number of padding frames we need to dump on in case there's no overlap

    At the transition point:
    1. We make the ACTIVE song be the RETIRED song (assuming it's still playing -- it might not be)
    2. We make the NEXT song be the ACTIVE song (which will eventually trigger notifications)

    How we know whether the next song is currently playing? If the cur decoder pos is >= the transition
    point, it should be playing. Easy peasy.

    How do we know the retired song is playing? Because it exists. Once it's done, it should go away.
    */

    class LizardSong(var song: StretchySong) {
        var decoderFrame = 0L
    }

    private var _dumpWav = true

    private lateinit var _thread: Thread
    private var _audioTrack: AudioTrack? = null


    private var _clicker: Clicker? = null
    private var _numOutputFramesQueued = 0

    private val _nFetchFrames = 2048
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

    private var _transitionPtFrames: Long = 0
//    private var _nFramesUntilTransition: Long? = null

    private var _primarySong: LizardSong? = null

    private var _nextSong: LizardSong? = null

    private var _masterFramePos = 0L
    private var _nGapFramesLeft = 0L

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
        _numSamplesForOutputBuffer = _nFetchFrames * Settings.supportedChannelCount()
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
        Log.d("LIZARD", "Mixer release")

        if (_audioTrack != null) {
            _audioTrack!!.pause()
            _audioTrack!!.flush()

            _audioTrack!!.release()
            _audioTrack = null
        }

        releaseCurrentSong()

        if (_clicker != null) {
            _clicker!!.release()
            _clicker = null
        }
    }

    private fun releaseCurrentSong() {
        if (_primarySong != null) {
            _primarySong!!.song.release()
            _primarySong = null
        }
    }

    private fun writeGapFrames()
    {
        val nGapFramesToWrite = Math.min(_nGapFramesLeft, _nFetchFrames.toLong())
        val nGapSamplesToWrite = nGapFramesToWrite * Settings.supportedChannelCount()
        _nGapFramesLeft -= nGapFramesToWrite

        Log.d("LIZARD", "Writing $nGapFramesToWrite gap frames")

        // reset the buffer so we can put more stuff in it
        _outputByteBuffer.rewind()
        _outputShortBuffer.rewind()

        // Write a bunch of zeros
        for (i in 0 until nGapSamplesToWrite) {
            _outputShortBuffer.put(0)
        }

        writeAudioFrames(_outputByteBuffer, nGapFramesToWrite.toInt())
    }

    fun pumpIt(): Pair<Boolean, Long> {
        var floaties = _intermediateFloatArray!!
        floaties.fill(0.0f)


        if (_nGapFramesLeft > 0) {
            writeGapFrames()
            return Pair(false, _masterFramePos)
        }

        var overallFinished = true

        // The PRIMARY song
        if (_primarySong != null) {
            val stretchedInfo = _primarySong!!.song.getFrames(
                floaties, _nFetchFrames
            )
            _primarySong!!.decoderFrame = stretchedInfo.curDecoderFrame
            _masterFramePos = stretchedInfo.curDecoderFrame

            overallFinished = stretchedInfo.songFinished

//            if (_nextSong != null && stretchedInfo.nFramesUntilTransition != null) {
//                _nFramesUntilTransition = stretchedInfo.nFramesUntilTransition!!
//                Log.i("LIZARD", "HEEEEEYY TRANSITION!!!! {$_nFramesUntilTransition}")
//            }

            // if we're all done, release the song
            if (stretchedInfo.songFinished) {
                releaseCurrentSong()
                Log.i("LIZARD", "RELEASE current song")
            }
        }

        // _nFramesUntilTransition could be bigger than the number of _nFetchFrames, because the rubber
        // band transition's delay is tacked on there too.
//        if (_nFramesUntilTransition != null) {
//            _nFramesUntilTransition = _nFramesUntilTransition!! - Math.min(
//                _nFramesUntilTransition!!,
//                _nFetchFrames.toLong()
//            )
//            val sadf = _nFramesUntilTransition!!
//        }

//        // The NEXT song
//        if (_nFramesUntilTransition != null && _nFramesUntilTransition == 0L && _nextSong != null) {
//            val stretchedInfo = _nextSong!!.getFrames(
//                floaties,
//                _nFetchFrames
//            )
////            _curDecoderPos = curDecoderPos
//
//            // if we're all done, release the song
////            if (songFinished) {
////                releaseSong()
////            }
//
////            overallFinished = songFinished
//        }

        // The CLICKER
        if (_clicker != null) {
            val clickerFinished = _clicker!!.getFrames(floaties, _nFetchFrames)
            overallFinished = overallFinished && clickerFinished    // they both need to be finished
        }

        // reset the buffer so we can put more stuff in it
        _outputByteBuffer.rewind()
        _outputShortBuffer.rewind()

        // TODO Do overall gain control here
        for (i in 0 until _numSamplesForOutputBuffer) {
            _outputShortBuffer.put(normToShort(floaties[i]))
        }

        writeAudioFrames(_outputByteBuffer, _nFetchFrames)

        return Pair(overallFinished, _masterFramePos)
    }

    fun setPrimarySongAndClicker(songAndClicker: SongAndClicker) {
        if (songAndClicker.song != null) {
            _primarySong = LizardSong(songAndClicker.song!!)
        }
        _clicker = songAndClicker.clicker
        Log.d("LIZARD", "Loaded cur song from playSpec")
        
//        _nGapFramesLeft = 44100 * 2
    }

    fun setNextSong(songAndClicker: SongAndClicker, cadenceBPM: Float?) {

        if (_nextSong == null) {
            Log.d("LIZARD", "No next song. Weird.")
        }

        _nextSong = LizardSong(songAndClicker.song!!)

        if (_primarySong == null) {
            Log.d("LIZARD", "No primary song. Weird.")
            return
        }

        if (cadenceBPM != null) {
            val singleBeatTimeSec = (60.0f / cadenceBPM)
            val gapBetweenSongsSec = singleBeatTimeSec * 2.0f   // TODO

            val transitionPtSec =
                _primarySong!!.song.playSpec.endOffset + gapBetweenSongsSec - _nextSong!!.song.playSpec.prerollLength
            _transitionPtFrames = (Settings.supportedSampleRate().toDouble() * transitionPtSec.toDouble()).toLong()

            Log.i("LIZARD", "TransitionPoint: $transitionPtSec")
            Log.i("LIZARD", "TransitionPointFrames: $_transitionPtFrames")
        }

        // If the cadence is null... we do stuff
        else {
            assert(false)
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
                _numDebugBytes.toLong(), _numDebugBytes.toLong(), 44100, 2, 176400, 16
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
            _primarySong!!.song.seekTo(pos)
        }
    }

    fun setSpeedScalar(speedScalar: Float) {
        _speedScalar = speedScalar
        if (_primarySong != null) {
            _primarySong!!.song.handleSpeedChange(speedScalar)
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