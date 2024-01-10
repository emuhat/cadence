#define MINIMP3_IMPLEMENTATION
#include "minimp3_ex.h"

#include <jni.h>
#include <android/log.h>

#define TAG "LIZARD"

#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR,    TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN,     TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,     TAG, __VA_ARGS__)
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG,    TAG, __VA_ARGS__)

namespace
{
    struct DecoderState
    {
        mp3dec_ex_t decoder;
        bool valid = false;
    };

    DecoderState *
    getDecoderState(JNIEnv *env, jobject obj)
    {
        jclass c = env->GetObjectClass(obj);
        jfieldID fid = env->GetFieldID(c, "handle", "J");
        jlong handle = env->GetLongField(obj, fid);
        return (DecoderState *)handle;
    }

    void
    setDecoderState(JNIEnv *env, jobject obj, DecoderState *stretcher)
    {
        jclass c = env->GetObjectClass(obj);
        jfieldID fid = env->GetFieldID(c, "handle", "J");
        jlong handle = (jlong)stretcher;
        env->SetLongField(obj, fid, handle);
    }
}

extern "C" {

/*
* Class:     com_theslarty_cadence_mp3_MP3Decoder
* Method:    init
* Signature: (Ljava/lang/String;)Z
*/
JNIEXPORT bool JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_init
(JNIEnv*, jobject, jstring filename);

/*
 * Class:     com_theslarty_cadence_mp3_MP3Decoder
 * Method:    disposeInternal
 * Signature: ()V
 */
JNIEXPORT void JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_disposeInternal
(JNIEnv *, jobject);

/*
 * Class:     com_theslarty_cadence_mp3_MP3Decoder
 * Method:    readInternal
 * Signature: ([S)I
 */
JNIEXPORT int JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_readInternal
(JNIEnv *, jobject, jshortArray output);

/*
 * Class:     com_theslarty_cadence_mp3_getSampleRateInternal
 * Method:    getSampleRateInternal
 * Signature: ()I
 */
JNIEXPORT int JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_getSampleRateInternal
(JNIEnv *, jobject);

/*
 * Class:     com_theslarty_cadence_mp3_getNumChannelsInternal
 * Method:    getSampleRateInternal
 * Signature: ()I
 */
JNIEXPORT int JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_getNumChannelsInternal
(JNIEnv *, jobject);

/*
 * Class:     com_theslarty_cadence_mp3_getNumChannelsInternal
 * Method:    getCurSamplePosition
 * Signature: ()J
 */
JNIEXPORT long JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_getCurSamplePosition
(JNIEnv *, jobject);

/*
 * Class:     com_theslarty_cadence_mp3_seekToInternal
 * Method:    seekToInternal
 * Signature: (J)V
 */
JNIEXPORT void JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_seekToInternal
(JNIEnv *, jobject, jlong);

}

JNIEXPORT bool JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_init(JNIEnv *env, jobject obj, jstring filename)
{
    DecoderState* state = new DecoderState();
    auto& dec = state->decoder;
    setDecoderState(env, obj, state);

    const char *nativeFilename = env->GetStringUTFChars(filename, 0);

    // Try to open the thing
    if (mp3dec_ex_open(&dec, nativeFilename, MP3D_SEEK_TO_SAMPLE))
    {
        env->ReleaseStringUTFChars(filename, nativeFilename);
        return false;
    }

    // Don't need the string anymore, so release it
    env->ReleaseStringUTFChars(filename, nativeFilename);
    state->valid = true;
    return true;
}

JNIEXPORT void JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_disposeInternal(JNIEnv *env, jobject obj)
{
    DecoderState* state = getDecoderState(env, obj);

    // Close the decoder if it's open
    if (state->valid) {
        auto& dec = state->decoder;
        mp3dec_ex_close(&dec);
    }

    state->valid = false;
}

JNIEXPORT int JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_readInternal(JNIEnv* env, jobject obj, jshortArray output)
{
    jsize len = env->GetArrayLength(output);
    jshort *body = env->GetShortArrayElements(output, 0);

    DecoderState* state = getDecoderState(env, obj);
    auto& dec = state->decoder;

    return mp3dec_ex_read(&dec, body, len);
}

JNIEXPORT int JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_getSampleRateInternal
(JNIEnv * env, jobject obj)
{
    DecoderState* state = getDecoderState(env, obj);
    return state->valid ? state->decoder .info.hz : 0;
}

JNIEXPORT int JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_getNumChannelsInternal
(JNIEnv * env, jobject obj)
{
    DecoderState* state = getDecoderState(env, obj);
    return state->valid ? state->decoder.info.channels : 0;
}

JNIEXPORT long JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_getCurSamplePosition
(JNIEnv * env, jobject obj)
{
    DecoderState* state = getDecoderState(env, obj);
    auto& dec = state->decoder;
    return state->valid ? dec.cur_sample : 0;
}

JNIEXPORT void JNICALL
Java_com_theslarty_cadence_mp3_MP3Decoder_seekToInternal
(JNIEnv * env, jobject obj, jlong sampleOffset)
{
    DecoderState* state = getDecoderState(env, obj);
    if (state->valid)
    {
        auto& dec = state->decoder;
        if (sampleOffset > 0 && sampleOffset % dec.info.channels != 0)
        {
            --sampleOffset;
        }

        mp3dec_ex_seek(&dec, sampleOffset);
    }
}
