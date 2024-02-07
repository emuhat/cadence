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

    private val _nFramesToWrite = 2048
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

    private var _transitionPtFrames: Long? = null
//    private var _nFramesUntilTransition: Long? = null


    private var _activeSong: LizardSong? = null

    private var _nextSong: LizardSong? = null

    private var _outgoingSong: LizardSong? = null

    private var _masterFramePos = 0L
    private var _nGapFramesLeft = 0L

    init {
        Log.d("LIZARD", "Mixer init start")

        _bufferSize = AudioTrack.getMinBufferSize(
            Settings.supportedSampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        _audioTrack = AudioTrack(
            AudioManager.STREAM_MUSIC,
            Settings.supportedSampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
            _bufferSize,
            AudioTrack.MODE_STREAM
        )

        _audioTrack!!.play()

        // Allocate the intermediate float array
        val nRequiredFrames = 2048
        var nSamplesForOutputBuffer = nRequiredFrames * Settings.supportedChannelCount
        _intermediateFloatArray = FloatArray(nSamplesForOutputBuffer)

        // Allocate the 16-bit outbut buffer and its backing byte buffer
        _numSamplesForOutputBuffer = _nFramesToWrite * Settings.supportedChannelCount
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

        releaseActiveSong()

        if (_clicker != null) {
            _clicker!!.release()
            _clicker = null
        }
    }

    private fun releaseActiveSong() {
        if (_activeSong != null) {
            _activeSong!!.song.release()
            _activeSong = null
        }
    }

    private fun releaseOutgoingSong() {
        if (_outgoingSong != null) {
            _outgoingSong!!.song.release()
            _outgoingSong = null
        }
    }

    private fun writeOutgoingFrames(floaties: FloatArray): Boolean {
        var nFramesWrittenSoFar = 0

        // No active song means we're finished
        if (_outgoingSong == null) {
            return true
        }

        // While we don't have nFetchFrames yet...
        while (_outgoingSong != null && nFramesWrittenSoFar < _nFramesToWrite) {

            // If the song is NOT finished (there are samples left)...
            if (!_outgoingSong!!.song.finished) {

                // Get frames for the song
                assert(nFramesWrittenSoFar < _nFramesToWrite)
                val nFramesLeftToWrite = _nFramesToWrite - nFramesWrittenSoFar
                assert(nFramesLeftToWrite > 0)
                val stretchedInfo = _outgoingSong!!.song.getFrames(
                    floaties, nFramesWrittenSoFar, nFramesLeftToWrite
                )

//                Log.i(
//                    "LIZARD",
//                    "[${stretchedInfo.curDecoderFrame}] Processed OUTGOING ${stretchedInfo.nFramesWritten} of $_nFramesToWrite, finished ${stretchedInfo.songFinished}"
//                )

                _outgoingSong!!.decoderFrame = stretchedInfo.curDecoderFrame
                nFramesWrittenSoFar += stretchedInfo.nFramesWritten

                if (stretchedInfo.songFinished) {
                    Log.i("LIZARD", "OUTGOING stretchedInfo.songFinished!!!! ")
                }

                // If that's the end of the outgoing frames, we're all done
                if (stretchedInfo.songFinished) {
                    releaseOutgoingSong()   // can release this now
                    return true
                }
            }
        }

        return false    // if we got here, there are still more frames
    }

    private fun writeActiveFrames(floaties: FloatArray): Boolean {
        var nFramesWrittenSoFar = 0
        var songFinished = false

        // No active song means we're finished
        if (_activeSong == null) {
            return true
        }

        // While we don't have nFetchFrames yet...
        while (_activeSong != null && nFramesWrittenSoFar < _nFramesToWrite) {


            // If there's an OUTGOING song, dump up to nFetchFrames into the sample buffer.
            // This will happen concurrently with any other frames that get dumped here.
            // If that finished off the outgoing song, then release it, but continue... we're not done yet


            // If the ACTIVE song is NOT finished (there are samples left)...
            if (!_activeSong!!.song.finished) {

                // Get frames for the song
                assert(nFramesWrittenSoFar < _nFramesToWrite)
                val nFramesLeftToWrite = _nFramesToWrite - nFramesWrittenSoFar
                assert(nFramesLeftToWrite > 0)
                val stretchedInfo = _activeSong!!.song.getFrames(
                    floaties, nFramesWrittenSoFar, nFramesLeftToWrite
                )

//                Log.i(
//                    "LIZARD",
//                    "[${stretchedInfo.curDecoderFrame}] Processed ACTIVE ${stretchedInfo.nFramesWritten} of $_nFramesToWrite, finished ${stretchedInfo.songFinished}"
//                )

                _activeSong!!.decoderFrame = stretchedInfo.curDecoderFrame
                _masterFramePos = stretchedInfo.curDecoderFrame
                nFramesWrittenSoFar += stretchedInfo.nFramesWritten

//                if (_transitionPtFrames != null) {
//                    Log.d("LIZARD", "Trans frame ${_transitionPtFrames} decoder frame $_masterFramePos")
//                }

                if (stretchedInfo.songFinished) {
                    Log.i("LIZARD", "ACTIVE stretchedInfo.songFinished!!!! ")
                }

                // If that didn't finish it off (there are still samples left), we're done --
                // break out of the loop so we can write the frames to the audio track
                if (!stretchedInfo.songFinished) {
                    break
                }
            }

            // Check if the ACTIVE song IS finished and there are still frames left to write...
            // (note that this not an else statement; it could have become true at this point)
            if (_activeSong!!.song.finished && nFramesWrittenSoFar < _nFramesToWrite) {

                val nFramesLeftToWrite = _nFramesToWrite - nFramesWrittenSoFar
                val nGapFramesToWrite =
                    Math.min(_nGapFramesLeft, nFramesLeftToWrite.toLong()).toInt()

                // Writing gap frames is just a no-op, since the buffer is pre-inited to 0.0 anyway
                if (nGapFramesToWrite > 0) {
                    _nGapFramesLeft -= nGapFramesToWrite
                    nFramesWrittenSoFar += nGapFramesToWrite
//                    Log.i("LIZARD", "Writing $nGapFramesToWrite gap frames ($_nGapFramesLeft left)")
                }

                // ... OK, so there's no gap frames left, AND the active song is finished. That means
                // we're finally done with the active song, for realsies.
                if (_nGapFramesLeft == 0L) {

                    // Release the ACTIVE song.
                    releaseActiveSong()
                    Log.i("LIZARD", "RELEASE current song " + System.currentTimeMillis())


                    // There IS a next song
                    if (switchToNextSong()) {
                        continue    // Jump back to the top of the loop, in case more samples are needed
                    }

                    // Failed to switch to next song (probably isn't one)
                    else {
                        songFinished = true     // Then the whole shebang is done.
                        break
                    }


                }


            }


        }

        return songFinished
    }

    private fun switchToNextSong(): Boolean {

        if (_nextSong == null) {
            return false
        }

        Log.i("LIZARD", "Next song YES")

        // Do the transition
        _activeSong = _nextSong
        // TODO NotifyNewActiveSong()

        return true
    }

    private fun checkForSongTransition() {

        if (_transitionPtFrames == null) return

//        val a = _activeSong != null
//        val b = !_activeSong!!.song.finished
//        val c = _transitionPtFrames != null
//        val d = _transitionPtFrames!! >= _masterFramePos
//        val e = _transitionPtFrames!! < (_masterFramePos + _nFramesToWrite)
//
//        Log.i("LIZARD", "Transition check $a $b $c $d $e")

        if (_activeSong != null && !_activeSong!!.song.finished && _transitionPtFrames != null) {
//            if (_transitionPtFrames!! >= _masterFramePos && _transitionPtFrames!! < (_masterFramePos + _nFramesToWrite)) {
            if (_masterFramePos > _transitionPtFrames!!) {
                Log.d("LIZARD", "Mixer Transition!!!!")

                _transitionPtFrames = null      // TODO doesn't belong here
                _outgoingSong = _activeSong // This is bad

                switchToNextSong()
            }
        }
    }

    fun pumpIt(): Pair<Boolean, Long> {
        var floaties = _intermediateFloatArray!!
        floaties.fill(0.0f)

        // First, deal with the clicker.
        var clickerFinished = true  // default this to true in case there isn't one
        if (_clicker != null) {
            clickerFinished = _clicker!!.getFrames(floaties, _nFramesToWrite)
        }

        // Check to see if we'll be crossing the transition frame
        checkForSongTransition()

        // Play any frames from the outgoing song (if present)
        val outgoingFinished = writeOutgoingFrames(floaties)

        // Play the frames from the active and (possibly) next songs
        val primaryFinished = writeActiveFrames(floaties)

        // Write the frames to the AudioTrack
        writeAudioFrames(floaties, _nFramesToWrite)

        // these all need to be finished for us to be done
        val overallFinished = primaryFinished && outgoingFinished && clickerFinished
        return Pair(overallFinished, _masterFramePos)
    }

    fun setPrimarySongAndClicker(songAndClicker: SongAndClicker) {
        if (songAndClicker.song != null) {
            _activeSong = LizardSong(songAndClicker.song!!)
        }
        _clicker = songAndClicker.clicker
        Log.d("LIZARD", "Loaded cur song from playSpec")
    }

    private fun determineTransition(targetBPM: Float) {
        val activePlaySpec = _activeSong!!.song.playSpec
        val nextPlaySpec = _nextSong!!.song.playSpec

        val wallToActiveScalar = targetBPM / activePlaySpec.songBPM.bpm!!
        val activeToWallScalar = activePlaySpec.songBPM.bpm!! / targetBPM

        val wallToNextScalar = targetBPM / nextPlaySpec.songBPM.bpm!!      // scalar = 2.0
        val nextToWallScalar = nextPlaySpec.songBPM.bpm!! / targetBPM     // scalar = 0.5

        val activePostrollSecs_Wall = activePlaySpec.postrollLength * activeToWallScalar
        val nextPrerollSecs_Wall = nextPlaySpec.prerollLength * nextToWallScalar

        val minTransitionSecs_Wall = Math.min(activePostrollSecs_Wall, nextPrerollSecs_Wall)
        val estBeats = Settings.secsToBeatsScalar * minTransitionSecs_Wall

        val beatsBetweenSongs = Math.min(
            Settings.maxBeatsBetweenSongs,
            Math.max(Settings.minBeatsBetweenSongs, estBeats.toInt())
        )

        Log.i("LIZARD", "wall BPM ${targetBPM}")
        val singleBeatTimeSec_Wall = (60.0f / targetBPM)
        val breakSecs_Wall = singleBeatTimeSec_Wall * beatsBetweenSongs.toFloat()
        Log.i("LIZARD", "breakSecs_Wall (${beatsBetweenSongs} beats) $breakSecs_Wall")

        Log.i("LIZARD", "-------------------------------------------")

        Log.i("LIZARD", "active BPM ${activePlaySpec.songBPM.bpm!!}")
        Log.i("LIZARD", "wallToActiveScalar $wallToActiveScalar")
        Log.i("LIZARD", "activeToWallScalar $activeToWallScalar")

        Log.i("LIZARD", "-------------------------------------------")

        Log.i("LIZARD", "next BPM ${nextPlaySpec.songBPM.bpm!!}")
        Log.i("LIZARD", "wallToNextScalar $wallToNextScalar")
        Log.i("LIZARD", "nextToWallScalar $nextToWallScalar")

        Log.i("LIZARD", "-------------------------------------------")

        Log.i("LIZARD", "Active Postroll Secs ${activePlaySpec.postrollLength}")
        Log.i("LIZARD", "activePostrollSecs_Wall $activePostrollSecs_Wall")

        Log.i("LIZARD", "-------------------------------------------")


        Log.i("LIZARD", "Next Preroll Secs ${nextPlaySpec.prerollLength}")
        Log.i("LIZARD", "nextPrerollSecs_Wall $nextPrerollSecs_Wall")
        val nextPrerollSecs_Active = nextPrerollSecs_Wall * wallToActiveScalar
        Log.i("LIZARD", "nextPrerollSecs_Active $nextPrerollSecs_Active")

        Log.i("LIZARD", "-------------------------------------------")

        var gapLenSecs_Wall = breakSecs_Wall - activePostrollSecs_Wall - nextPrerollSecs_Wall
        Log.i("LIZARD", "gapLenSecs_Wall $gapLenSecs_Wall")

        Log.i("LIZARD", "-------------------------------------------")

        Log.i("LIZARD", "endOffset_Active ${activePlaySpec.endOffset}")
        val breakSecs_Active = breakSecs_Wall * wallToActiveScalar

        Log.i("LIZARD", "breakSecs_Active $breakSecs_Active")


//        Log.i("LIZARD", "transPoint_Active $transPoint_Active")

        Log.i("LIZARD", "-------------------------------------------")


        Log.i("LIZARD", "_transitionPtFrames $_transitionPtFrames")


        Log.i("LIZARD", "-------------------------------------------")

        Log.i("LIZARD", "activePostrollSecs_Wall $activePostrollSecs_Wall")
        Log.i("LIZARD", "nextPrerollSecs_Wall $nextPrerollSecs_Wall")

        Log.i("LIZARD", "minTransitionSecs_Wall $minTransitionSecs_Wall")
        Log.i("LIZARD", "estBeats $estBeats")
        Log.i("LIZARD", "beatsBetweenSongs $beatsBetweenSongs")

        // Shorter -- less beats
        // Longer -- more beats (max of 8?)


        Log.i("LIZARD", "-------------------------------------------")


        // There's a gap -- compute the number of gap frames
        if (gapLenSecs_Wall > 0.0) {


//            val breakSecs4_Wall = singleBeatTimeSec_Wall * 4.0f     // TODO HACK HACK
//
//            if (gapLenSecs_Wall > breakSecs4_Wall) {
//                gapLenSecs_Wall -= breakSecs4_Wall
//            }

            _nGapFramesLeft =
                (Settings.supportedSampleRate.toDouble() * gapLenSecs_Wall.toDouble()).toLong()
        }

        // No gap -- compute a transition point
        else {
            val transPoint_Active =
                activePlaySpec.endOffset + breakSecs_Active - nextPrerollSecs_Active
            Log.i("LIZARD", "transPoint_Active $transPoint_Active")

            _transitionPtFrames =
                (Settings.supportedSampleRate.toDouble() * transPoint_Active.toDouble()).toLong()
        }

        //        val activeCadencedSongGapSecs = cadencedSongGapSecs / activeDurationScalar


//        Log.i("LIZARD", "Postroll: ${activePlaySpec.postrollLength} -> $activePostrollScaledSecs")
//        Log.i("LIZARD", "Preroll: ${nextPlaySpec.prerollLength} -> $nextPrerollScaledSecs")
//        Log.i("LIZARD", "nextPrerollScaledInActiveTimeSecs: $nextPrerollScaledInActiveTimeSecs")
//        Log.i("LIZARD", "cadencedSongGapSecs $cadencedSongGapSecs")
//        Log.i("LIZARD", "activeCadencedSongGapSecs $activeCadencedSongGapSecs")
//
//        val leftoverGapSecs =
//            cadencedSongGapSecs - nextPrerollScaledSecs - activePostrollSecs_Target
//
//        Log.i("LIZARD", "leftoverGapSecs $leftoverGapSecs")
//
//        // There's gonna be a gap
//        if (leftoverGapSecs > 0) {
//            _nGapFramesLeft =
//                (Settings.supportedSampleRate().toDouble() * leftoverGapSecs.toDouble()).toLong()
//            Log.i("LIZARD", "Setting _nGapFramesLeft = $_nGapFramesLeft")
//        }
//
//        // No gap -- need to compute the transition point
//        else {
////            val transitionPtSec = _activeSong!!.song.playSpec.endOffset
//            // We transition to the new song as soon as soon as we start playing it
//            // Computing FRAMES here so we use UNSCALED times
//            val transitionPtSec =
//                activePlaySpec.endOffset + activeCadencedSongGapSecs - nextPrerollSecs_Target// + cadencedSongGapSecs// - activePlaySpec.postrollLength// + cadencedSongGapSecs - nextPlaySpec.prerollLength
//            _transitionPtFrames =
//                (Settings.supportedSampleRate().toDouble() * transitionPtSec.toDouble()).toLong()
//            //TODO there's still a leftover frame fudge factor here to consider!!!
//        }

    }


    fun setNextSong(songAndClicker: SongAndClicker, targetBPM: Float?) {

        if (_nextSong == null) {
            Log.d("LIZARD", "No next song. Weird.")
        }

        _nextSong = LizardSong(songAndClicker.song!!)



        if (_activeSong == null) {
            Log.d("LIZARD", "No primary song. Weird.")
            return
        }

        // Need a cadence, and both active/next song BPMs. Without that, we can't compute what we need
        // so in that case use the uncadenced gap from the settings and call it good
        if (targetBPM == null || _activeSong!!.song.playSpec.songBPM.bpm == null || _nextSong!!.song.playSpec.songBPM.bpm == null) {
            _nGapFramesLeft =
                (Settings.supportedSampleRate.toDouble() * Settings.uncadencedSongGapSecs
                    .toDouble()).toLong()
            return
        }

        determineTransition(targetBPM)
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
        if (_activeSong != null) {
            _activeSong!!.song.seekTo(pos)
        }
    }

    fun setSpeedScalar(speedScalar: Float) {
        _speedScalar = speedScalar
        if (_activeSong != null) {
            _activeSong!!.song.handleSpeedChange(speedScalar)
        }
    }

    private fun writeAudioFrames(floaties: FloatArray, numFrames: Int) {
        if (numFrames > 0) {

            // reset the buffer so we can put more stuff in it
            _outputByteBuffer.rewind()
            _outputShortBuffer.rewind()

            // TODO Do overall gain control here
            for (i in 0 until _numSamplesForOutputBuffer) {
                _outputShortBuffer.put(normToShort(floaties[i]))
            }

            _numOutputFramesQueued += numFrames
            val numSamples = numFrames * Settings.supportedChannelCount
            var numBytes = numSamples * 2     // 2 bytes per short sample

            // DEBUG
            if (_debugWriter != null && _debugChannel != null) {
                _debugChannel!!.write(_outputByteBuffer.duplicate())
                _numDebugBytes += numBytes
            }

            _audioTrack!!.write(_outputByteBuffer, numBytes, AudioTrack.WRITE_BLOCKING)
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