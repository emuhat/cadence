package com.theslarty.cadence.media

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaExtractor.SEEK_TO_PREVIOUS_SYNC
import android.media.MediaFormat
import android.media.PlaybackParams
import android.util.Log
import com.breakfastquay.rubberband.RubberBandStretcher
import com.breakfastquay.rubberband.RubberBandStretcher.OptionProcessRealTime
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CyclicBarrier

class Decoder {
    private var _codec: MediaCodec? = null
    private var _mediaFormat: MediaFormat? = null
    private lateinit var _inputBuffers: Array<ByteBuffer>
    private lateinit var _outputBuffers: Array<ByteBuffer>
    private lateinit var _thread: Thread
    private var _extractor: MediaExtractor? = null
    private var _audioTrack: AudioTrack? = null
    private var _source: String? = null
    private var _isDecoding = false
    private var _speedScalar = 1.0f

    private var _rubber: RubberBandStretcher? = null

    protected var _inputBufIndex = 0
    protected var _bufIndexCheck = 0
    protected var _lastInputBufIndex = 0
    protected var _doStop = false


    fun play(source: String?, barrier: CyclicBarrier) {
        _inputBufIndex = 0
        _bufIndexCheck = 0
        _lastInputBufIndex = 0
        _doStop = false

        try {
            // First try to stop
            stop()

            _source = source
            setFormat()
            initDecoder()
            playback(barrier)
        } catch (e: Exception) {
            Log.d("LIZARD", "whoops")
        }
    }

    fun setSpeed(speedScalar: Float) {
//        _decoder.setSpeed(speedScalar)
//        _thread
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

    fun bytesToFloats(byteArray: ByteArray): FloatArray {
        val shortArray = ShortArray(byteArray.size / 2)

        // Convert the ByteArray to a ShortArray
        for (i in 0 until shortArray.size) {
            val byte1 = byteArray[i * 2]
            val byte2 = byteArray[i * 2 + 1]
            val combined = byte1.toInt() or (byte2.toInt() shl 8)
            shortArray[i] = combined.toShort()
        }

        val floatArray = FloatArray(shortArray.size)
        val scalingFactor = 1.0f / Short.MAX_VALUE

        // Convert the ShortArray to a FloatArray
        for (i in shortArray.indices) {
            floatArray[i] = shortArray[i] * scalingFactor
        }

        return floatArray
    }

    fun floatsToShorts(floatData: FloatArray): ShortArray {
        val shortData = ShortArray(floatData.size)

        for (i in floatData.indices) {
            val clampedValue = when {
                floatData[i] > 1.0f -> 1.0f
                floatData[i] < -1.0f -> -1.0f
                else -> floatData[i]
            }

            shortData[i] = (clampedValue * Short.MAX_VALUE).toInt().toShort()
        }

        return shortData
    }

    private fun normToShort(n: Float): Short {
        var n = n
        if (n < -1) n = -1f else if (n > 1) n = 1f
        return (n * 32767).toInt().toShort()
    }

    @OptIn(ExperimentalStdlibApi::class)
    private fun playback(barrier: CyclicBarrier) {
        _isDecoding = true

        val kTimeOutUs: Long = 10000;
        _lastInputBufIndex = -1

        _thread = Thread(object : Runnable {
            var startMs: Long = 0
            override fun run() {

                var sawInputEOS = false
                var sawOutputEOS = false
                var noOutputCounter = 0
                val noOutputCounterLimit = 50
                val info = MediaCodec.BufferInfo()
                var audioTrack = _audioTrack!!

                fun decodeAndQueueSomeAudio() {
                    noOutputCounter++
                    if (!sawInputEOS) {
                        _inputBufIndex = _codec!!.dequeueInputBuffer(kTimeOutUs)
                        _bufIndexCheck++
                        if (_inputBufIndex >= 0) {
                            val dstBuf: ByteBuffer = _inputBuffers.get(_inputBufIndex)
                            var sampleSize = _extractor!!.readSampleData(dstBuf, 0 /* offset */)
                            var presentationTimeUs: Long = 0
                            if (sampleSize < 0) {
                                sawInputEOS = true
                                sampleSize = 0
                            } else {
                                presentationTimeUs = _extractor!!.sampleTime
                            }

                            // can throw illegal state exception (???)
                            _codec!!.queueInputBuffer(
                                _inputBufIndex,
                                0 /* offset */,
                                sampleSize,
                                presentationTimeUs,
                                if (sawInputEOS) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                            )
                            if (!sawInputEOS) {
                                _extractor!!.advance()
                            }
                        }
                    }
                    val res: Int = _codec!!.dequeueOutputBuffer(info, kTimeOutUs)
                    if (res >= 0) {
                        //Log.d(LOG_TAG, "got frame, size " + info.size + "/" + info.presentationTimeUs);
                        if (info.size > 0) {
                            noOutputCounter = 0
                        }

                        // grab the decoded output buffer
                        val byteBuffer: ByteBuffer = _outputBuffers.get(res)


                        // some stuff....
                        var channelCount = 2
                        var shortBuffer = byteBuffer.asShortBuffer()
                        val framesToWrite: Int = shortBuffer.remaining() / channelCount
                        val inputBuffer = ShortArray(framesToWrite * channelCount)
                        val inputFloatBuffer = Array<FloatArray>(channelCount) {
                            FloatArray(
                                framesToWrite
                            )
                        }
                        shortBuffer.get(inputBuffer)



                        Log.d("LIZARD", "FOOOO!")
                        Log.d("LIZARD", "   framesToWrite " + framesToWrite)

                        // Convert the shorts to floats
                        var blam = 0.0f
                        for (i in 0 until framesToWrite) for (c in 0 until channelCount) {
                            inputFloatBuffer[c][i] = inputBuffer[i * channelCount + c] / 32768f
                            blam += inputFloatBuffer[c][i]
                        }
                        Log.d("LIZARD", "   blam " + blam)


//                        val framesToWrite: Int = output.remaining() / channelCount
//                        val out = Array(channelCount) {
//                            FloatArray(
//                                framesToWrite
//                            )
//                        }
//                        val retrieved: Int = retrieve(out)
//
                        var numBytesForAwesomeBuffer = framesToWrite * channelCount * 2
                        var awesomeBuffer = ByteBuffer.allocateDirect(numBytesForAwesomeBuffer)
                            .order(ByteOrder.nativeOrder())
                        var awesomeShortBuffer = awesomeBuffer.asShortBuffer()

                        for (i in 0 until framesToWrite) for (c in 0 until channelCount)
                            awesomeShortBuffer.put(normToShort(inputFloatBuffer[c][i]))




                        Log.d("LIZARD", "   numBytesForAwesomeBuffer " + numBytesForAwesomeBuffer)

//                        val shorts = floatsToShorts(floats)

                        if (numBytesForAwesomeBuffer > 0) {
                            audioTrack.write(awesomeBuffer, numBytesForAwesomeBuffer, AudioTrack.WRITE_BLOCKING)
                        }


                        // this one works
                        // This is the stuff that actually works (currently)
                        if (false)
                        {
                            val chunkByteArray = ByteArray(info.size)
                            byteBuffer.get(chunkByteArray)
                            byteBuffer.clear()
                            if (chunkByteArray.size > 0) {
                                audioTrack.write(chunkByteArray, 0, chunkByteArray.size)
                            }
                        }



                        _codec!!.releaseOutputBuffer(res, false /* render */)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM !== 0) {
                            Log.d("LIZARD", "saw output EOS.")
                            sawOutputEOS = true
                        }
                    } else if (res == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
                        _outputBuffers = _codec!!.getOutputBuffers()
                        Log.d("LIZARD", "output buffers have changed.")
                    } else if (res == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val oformat: MediaFormat = _codec!!.getOutputFormat()
                        Log.d("LIZARD", "output format has changed to $oformat")
                    } else {
                        Log.d("LIZARD", "dequeueOutputBuffer returned $res")
                    }
                }

                try {
                    var params = PlaybackParams()
                    params.setSpeed(_speedScalar)
                    audioTrack.setPlaybackParams(params)

                    // do some seeking as a demo
                    _extractor!!.seekTo(5000000, SEEK_TO_PREVIOUS_SYNC);

                    // Get the first chunks of audio ready
                    decodeAndQueueSomeAudio()

                    barrier.await()
                    audioTrack.play()

                    while (!sawOutputEOS && noOutputCounter < noOutputCounterLimit && !_doStop) {
                        decodeAndQueueSomeAudio()
                    }
                } catch (e: InterruptedException) {
                    // fall through to below, which just stops
                }

                audioTrack.pause()
                audioTrack.flush()

                _codec!!.stop()
                _codec!!.release()
                _extractor!!.release()
                _audioTrack!!.release()
                _audioTrack = null
            }
        })

        _thread.start()
    }

    private fun initDecoder() {
        val mime = _mediaFormat!!.getString(MediaFormat.KEY_MIME)

        Log.d("LIZARD", "mime " + mime)
        _codec = MediaCodec.createDecoderByType(mime!!)
        _codec!!.configure(_mediaFormat, null, null, 0)

        _codec!!.start()
        _inputBuffers = _codec!!.inputBuffers
        _outputBuffers = _codec!!.outputBuffers
    }

    private fun setFormat() {

        _extractor = MediaExtractor()
        _extractor!!.setDataSource(_source!!)
        for (i in 0 until _extractor!!.trackCount) {
            _mediaFormat = _extractor!!.getTrackFormat(i)
            val mime = _mediaFormat!!.getString(MediaFormat.KEY_MIME)

            if (mime!!.startsWith("audio/")) {
                _extractor!!.selectTrack(i)

                var sampleRate = _mediaFormat!!.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var channelCount = _mediaFormat!!.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

                Log.d("LIZARD", "pre-outer-init")
                _rubber =
                    RubberBandStretcher(sampleRate, channelCount, OptionProcessRealTime, 1.0, 1.0)
                Log.d("LIZARD", "post-outer-init")

                // I guess check that it's only stereo, and ignore everything else??

                Log.d("LIZARD", "samplerate " + sampleRate)
                Log.d("LIZARD", "channelCount " + channelCount)

                _audioTrack = AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    AudioTrack.getMinBufferSize(
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_STEREO,
                        AudioFormat.ENCODING_PCM_16BIT
                    ) * 2,  // this needs to be big enough to allow speeding up
                    AudioTrack.MODE_STREAM
                )

                break
            }
        }
    }

    companion object {
        private const val DEBUG = true
        private const val TIMEOUT: Long = 10000
    }
}