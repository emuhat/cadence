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

class StretchyMcGee(sampleRate: Int, channelCount: Int, stretch: Double)
{
    private var _rubber: RubberBandStretcher? = null

    private var _sampleRate = sampleRate
    private var _channelCount = channelCount
    private var _stretch = stretch

    private var _interFloat : Array<FloatArray>? = null
    private var _interFrames = 0

    init {
        _rubber =
            RubberBandStretcher(_sampleRate, _channelCount, OptionProcessRealTime, _stretch, 1.0)
    }

    fun addSourceSamples(byteBuffer: ByteBuffer)
    {
        // some stuff....
        var shortBuffer = byteBuffer.asShortBuffer()
        val framesRead: Int = shortBuffer.remaining() / _channelCount
        val inputBuffer = ShortArray(framesRead * _channelCount)
        _interFloat = Array<FloatArray>(_channelCount) {
            FloatArray(framesRead)
        }
        shortBuffer.get(inputBuffer)

        // Convert the shorts to floats
        for (i in 0 until framesRead) for (c in 0 until _channelCount) {
            _interFloat!![c][i] = inputBuffer[i * _channelCount + c] / 32768f
        }
        _interFrames = framesRead
    }

    fun getStretchedSamples(outputBuffer: ByteBuffer) : Int
    {
        val outputFloatBuffer = Array<FloatArray>(_channelCount) {
            FloatArray(_interFrames)
        }

        // As a test, copy the input to the output
        for (i in 0 until _interFrames) for (c in 0 until _channelCount) {
            outputFloatBuffer[c][i] = _interFloat!![c][i]
        }


//                        val framesToWrite: Int = output.remaining() / channelCount
//                        val out = Array(channelCount) {
//                            FloatArray(
//                                framesToWrite
//                            )
//                        }
//                        val retrieved: Int = retrieve(out)
//

        val framesToWrite = _interFrames
        var numBytesForOutputBuffer = framesToWrite * _channelCount * 2
        var outputBuffer = ByteBuffer.allocateDirect(numBytesForOutputBuffer)
            .order(ByteOrder.nativeOrder())


        var outputShortBuffer = outputBuffer.asShortBuffer()
        for (i in 0 until framesToWrite) for (c in 0 until _channelCount)
            outputShortBuffer.put(normToShort(outputFloatBuffer[c][i]))

        return framesToWrite
    }

    private fun normToShort(n: Float): Short {
        var n = n
        if (n < -1) n = -1f else if (n > 1) n = 1f
        return (n * 32767).toInt().toShort()
    }

}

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
    private var _stretchy: StretchyMcGee? = null

    protected var _inputBufIndex = 0
    protected var _bufIndexCheck = 0
    protected var _lastInputBufIndex = 0
    protected var _doStop = false
    var _sawInputEOS = false
    var _sawOutputEOS = false


    fun play(source: String?, barrier: CyclicBarrier) {
        _inputBufIndex = 0
        _bufIndexCheck = 0
        _lastInputBufIndex = 0
        _doStop = false
        _sawInputEOS = false
        _sawOutputEOS = false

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

    private fun decodeAndQueueSomeAudio() {

        val kTimeOutUs: Long = 10000

        var audioTrack = _audioTrack!!
//                    noOutputCounter++
        if (!_sawInputEOS) {
            _inputBufIndex = _codec!!.dequeueInputBuffer(kTimeOutUs)
            _bufIndexCheck++
            if (_inputBufIndex >= 0) {
                val dstBuf: ByteBuffer = _inputBuffers.get(_inputBufIndex)
                var sampleSize = _extractor!!.readSampleData(dstBuf, 0 /* offset */)
                var presentationTimeUs: Long = 0
                if (sampleSize < 0) {
                    _sawInputEOS = true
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
                    if (_sawInputEOS) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                )
                if (!_sawInputEOS) {
                    _extractor!!.advance()
                }
            }
        }
        val info = MediaCodec.BufferInfo()
        val res: Int = _codec!!.dequeueOutputBuffer(info, kTimeOutUs)
        if (res >= 0) {

//                        if (info.size > 0) {
//                            noOutputCounter = 0
//                        }

            // grab the decoded output buffer
            val byteBuffer: ByteBuffer = _outputBuffers.get(res)

            // some stuff....
            var channelCount = 2            // FIXME
            var shortBuffer = byteBuffer.asShortBuffer()
            val framesRead: Int = shortBuffer.remaining() / channelCount
            val inputBuffer = ShortArray(framesRead * channelCount)
            val inputFloatBuffer = Array<FloatArray>(channelCount) {
                FloatArray(framesRead)
            }
            shortBuffer.get(inputBuffer)


            // Convert the shorts to floats
            for (i in 0 until framesRead) for (c in 0 until channelCount) {
                inputFloatBuffer[c][i] = inputBuffer[i * channelCount + c] / 32768f
            }

            _stretchy!!.addSourceSamples(byteBuffer)

            byteBuffer.clear()      // release the decoded bytebuffer

            val outputFloatBuffer = Array<FloatArray>(channelCount) {
                FloatArray(framesRead)
            }

            // As a test, copy the input to the output
            for (i in 0 until framesRead) for (c in 0 until channelCount) {
                outputFloatBuffer[c][i] = inputFloatBuffer[c][i]
            }


//                        val framesToWrite: Int = output.remaining() / channelCount
//                        val out = Array(channelCount) {
//                            FloatArray(
//                                framesToWrite
//                            )
//                        }
//                        val retrieved: Int = retrieve(out)
//

            val framesToWrite = framesRead
            var numBytesForOutputBuffer = framesToWrite * channelCount * 2
            var outputBuffer = ByteBuffer.allocateDirect(numBytesForOutputBuffer)
                .order(ByteOrder.nativeOrder())
            var outputShortBuffer = outputBuffer.asShortBuffer()

            for (i in 0 until framesToWrite) for (c in 0 until channelCount)
                outputShortBuffer.put(normToShort(outputFloatBuffer[c][i]))

            if (numBytesForOutputBuffer > 0) {
                audioTrack.write(outputBuffer, numBytesForOutputBuffer, AudioTrack.WRITE_BLOCKING)
            }

            _codec!!.releaseOutputBuffer(res, false /* render */)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM !== 0) {
                Log.d("LIZARD", "saw output EOS.")
                _sawOutputEOS = true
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

    @OptIn(ExperimentalStdlibApi::class)
    private fun playback(barrier: CyclicBarrier) {
        _isDecoding = true

        _lastInputBufIndex = -1

        _thread = Thread(object : Runnable {
            var startMs: Long = 0
            override fun run() {

                _sawInputEOS = false
                _sawOutputEOS = false
//                var noOutputCounter = 0
//                val noOutputCounterLimit = 50


                var audioTrack = _audioTrack!!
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

//                    while (!sawOutputEOS && noOutputCounter < noOutputCounterLimit && !_doStop) {
                    while (!_sawOutputEOS && !_doStop) {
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
                _stretchy = StretchyMcGee(sampleRate, channelCount, 1.0)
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