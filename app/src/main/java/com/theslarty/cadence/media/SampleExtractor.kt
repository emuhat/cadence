package com.theslarty.cadence.media

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import java.nio.ByteBuffer


class SampleExtractor(filename: String) {
    private var _codec: MediaCodec? = null
    private var _mediaFormat: MediaFormat? = null
    private var _extractor: MediaExtractor? = null
    private var _source: String = filename

    private lateinit var _inputBuffers: Array<ByteBuffer>
    private lateinit var _outputBuffers: Array<ByteBuffer>

    private var _inputBufIndex = 0
    private var _bufIndexCheck = 0
    private var _sawInputEOS = false
    private var _outputEOS = false

    var floatData: Array<FloatArray>? = null
    var sampleRate: Int = 0
    var channelCount: Int = 0
    var finished: Boolean = false

    class ByteBufferAndIndex(var byteBuffer: ByteBuffer, var index: Int) {}

    private var _byteBuffer: ByteBufferAndIndex? = null

    init {
        setFormat()
        initDecoder()
    }

    private fun setFormat() {

        _extractor = MediaExtractor()
        _extractor!!.setDataSource(_source)
        for (i in 0 until _extractor!!.trackCount) {
            _mediaFormat = _extractor!!.getTrackFormat(i)
            val mime = _mediaFormat!!.getString(MediaFormat.KEY_MIME)

            if (mime!!.startsWith("audio/")) {
                _extractor!!.selectTrack(i)

                sampleRate = _mediaFormat!!.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                channelCount = _mediaFormat!!.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

                Log.d("LIZARD", "unga bunga derp " + sampleRate + " " + channelCount)

                break
            }
        }
    }

    private fun initDecoder() {
        val mime = _mediaFormat!!.getString(MediaFormat.KEY_MIME)

        _codec = MediaCodec.createDecoderByType(mime!!)
        _codec!!.configure(_mediaFormat, null, null, 0)

        _codec!!.start()
        _inputBuffers = _codec!!.inputBuffers
        _outputBuffers = _codec!!.outputBuffers
    }

    fun decode(): ByteBuffer? {
        val kTimeOutUs: Long = 10000



        if (_byteBuffer != null) {
            _byteBuffer!!.byteBuffer.clear()      // release the decoded bytebuffer
            _codec!!.releaseOutputBuffer(_byteBuffer!!.index, false /* render */)
            _byteBuffer = null
        }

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
//                    var prev =  _extractor!!.sampleTime
                    _extractor!!.advance()
//                    Log.d("LIZARD", "extractor from $prev to " + _extractor!!.sampleTime)
                }
            }
        }
        val info = MediaCodec.BufferInfo()
        val res: Int = _codec!!.dequeueOutputBuffer(info, kTimeOutUs)
        if (res >= 0) {

            // grab the decoded output buffer and send it to the stretcher
            _byteBuffer = ByteBufferAndIndex(_outputBuffers.get(res), res)


            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM !== 0) {
                Log.d("LIZARD", "saw output EOS.")
                _outputEOS = true
            }

            return _byteBuffer!!.byteBuffer

        } else if (res == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED) {
            _outputBuffers = _codec!!.getOutputBuffers()
            Log.d("LIZARD", "output buffers have changed.")
        } else if (res == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            val oformat: MediaFormat = _codec!!.getOutputFormat()
            Log.d("LIZARD", "output format has changed to $oformat")
        } else {
            Log.d("LIZARD", "dequeueOutputBuffer returned $res")
            finished = true
        }

        return null
    }

    fun seekTo(seekToPos: Float) {
        Log.d("LIZARD", "SEEK TO: Req = $seekToPos,  Cur = " + sampleTime())
        _extractor!!.seekTo(
            (seekToPos.toDouble() * 1000000.0).toLong(),
            MediaExtractor.SEEK_TO_PREVIOUS_SYNC
        );
        Log.d("LIZARD", "SEEK TO: Post = " + sampleTime())
    }

    fun sampleTime(): Double {
        return _extractor!!.sampleTime.toDouble() / 1000000.0
    }

    fun release() {
    }

}

