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

    fun setSpeed(speedScalar: Float)
    {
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
                        val buf: ByteBuffer = _outputBuffers.get(res)
                        val chunk = ByteArray(info.size)
                        buf[chunk]
                        buf.clear()
                        if (chunk.size > 0) {
                            audioTrack.write(chunk, 0, chunk.size)
//                            if (this.mState !== State.Playing) {
//                                mDelegateHandler.onRadioPlayerPlaybackStarted(this@MP3RadioStreamPlayer)
//                            }
//                            this.mState = State.Playing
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
                _rubber = RubberBandStretcher(sampleRate, channelCount, OptionProcessRealTime, 1.0, 1.0)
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