LOCAL_PATH := $(call my-dir)

##################################################################
###### libebur128
##################################################################
include $(CLEAR_VARS)

LOCAL_MODULE    := mp3decoder-jni
LOCAL_SRC_FILES := $(LOCAL_PATH)/MP3Decoder.cpp

LOCAL_CFLAGS_DEBUG := \
	-g \
	-mfloat-abi=softfp

LOCAL_CFLAGS_RELEASE := \
	-O3 \
	-mfpu=neon \
	-mfloat-abi=softfp \
	-ffast-math \
	-ftree-vectorize \
	-freciprocal-math \
	-fsingle-precision-constant \
	-D__ARM_ARCH_8__

LOCAL_CFLAGS := \
	-Wall \
	-I$(LOCAL_PATH)/minimp3 \
	-DNO_EXCEPTIONS \
	$(LOCAL_CFLAGS_RELEASE)

LOCAL_LDLIBS := -llog

TARGET_ARCH_ABI	:= arm64-v8a
LOCAL_ARM_MODE := arm
LOCAL_ARM_NEON := true

include $(BUILD_SHARED_LIBRARY)


##################################################################
###### libebur128
##################################################################
include $(CLEAR_VARS)

LIBEBUR128_SRC_PATH := $(LOCAL_PATH)/libebur128/ebur128

LOCAL_MODULE    := ebur128-jni
LOCAL_SRC_FILES := $(LIBEBUR128_SRC_PATH)/ebur128.c \
                   $(LIBEBUR128_SRC_PATH)/ebur128_jni.cpp

LOCAL_CFLAGS_DEBUG := \
	-g \
	-mfloat-abi=softfp

LOCAL_CFLAGS_RELEASE := \
	-O3 \
	-mfpu=neon \
	-mfloat-abi=softfp \
	-ffast-math \
	-ftree-vectorize \
	-freciprocal-math \
	-fsingle-precision-constant \
	-D__ARM_ARCH_8__

LOCAL_CFLAGS := \
	-Wall \
	-I$(MINIBPM_SRC_PATH) \
	-DNO_EXCEPTIONS \
	$(LOCAL_CFLAGS_RELEASE)

TARGET_ARCH_ABI	:= arm64-v8a
LOCAL_ARM_MODE := arm
LOCAL_ARM_NEON := true

include $(BUILD_SHARED_LIBRARY)


##################################################################
###### MiniBPM
##################################################################
include $(CLEAR_VARS)

MINIBPM_SRC_PATH := $(LOCAL_PATH)/minibpm/src

LOCAL_MODULE    := minibpm-jni
LOCAL_SRC_FILES := $(MINIBPM_SRC_PATH)/MiniBpm.cpp \
                   $(MINIBPM_SRC_PATH)/jni/MiniBpmJNI.cpp

LOCAL_CFLAGS_DEBUG := \
	-g \
	-mfloat-abi=softfp

LOCAL_CFLAGS_RELEASE := \
	-O3 \
	-mfpu=neon \
	-mfloat-abi=softfp \
	-ffast-math \
	-ftree-vectorize \
	-freciprocal-math \
	-fsingle-precision-constant \
	-D__ARM_ARCH_8__

LOCAL_CFLAGS := \
	-Wall \
	-I$(MINIBPM_SRC_PATH) \
	-DNO_EXCEPTIONS \
	$(LOCAL_CFLAGS_RELEASE)

TARGET_ARCH_ABI	:= arm64-v8a
LOCAL_ARM_MODE := arm
LOCAL_ARM_NEON := true

include $(BUILD_SHARED_LIBRARY)


##################################################################
###### RubberBand
##################################################################
include $(CLEAR_VARS)

RUBBERBAND_SRC_PATH := $(LOCAL_PATH)/rubberband/src

LOCAL_MODULE    := rubberband-jni
LOCAL_SRC_FILES := \
    $(RUBBERBAND_SRC_PATH)/jni/RubberBandStretcherJNI.cpp \
    $(RUBBERBAND_SRC_PATH)/RubberBandStretcher.cpp \
    $(RUBBERBAND_SRC_PATH)/RubberBandLiveShifter.cpp \
    $(RUBBERBAND_SRC_PATH)/finer/R3LiveShifter.cpp \
    $(RUBBERBAND_SRC_PATH)/common/Allocators.cpp \
    $(RUBBERBAND_SRC_PATH)/common/BQResampler.cpp \
    $(RUBBERBAND_SRC_PATH)/common/FFT.cpp \
    $(RUBBERBAND_SRC_PATH)/common/Log.cpp \
    $(RUBBERBAND_SRC_PATH)/common/mathmisc.cpp \
    $(RUBBERBAND_SRC_PATH)/common/Profiler.cpp \
    $(RUBBERBAND_SRC_PATH)/common/Resampler.cpp \
    $(RUBBERBAND_SRC_PATH)/common/StretchCalculator.cpp \
    $(RUBBERBAND_SRC_PATH)/common/sysutils.cpp \
    $(RUBBERBAND_SRC_PATH)/common/Thread.cpp \
	$(RUBBERBAND_SRC_PATH)/faster/AudioCurveCalculator.cpp \
	$(RUBBERBAND_SRC_PATH)/faster/CompoundAudioCurve.cpp \
	$(RUBBERBAND_SRC_PATH)/faster/HighFrequencyAudioCurve.cpp \
	$(RUBBERBAND_SRC_PATH)/faster/PercussiveAudioCurve.cpp \
	$(RUBBERBAND_SRC_PATH)/faster/R2Stretcher.cpp \
	$(RUBBERBAND_SRC_PATH)/faster/SilentAudioCurve.cpp \
	$(RUBBERBAND_SRC_PATH)/faster/StretcherChannelData.cpp \
	$(RUBBERBAND_SRC_PATH)/faster/StretcherProcess.cpp \
	$(RUBBERBAND_SRC_PATH)/finer/R3Stretcher.cpp \
	$(RUBBERBAND_SRC_PATH)/ext/kissfft/kiss_fft.c \
	$(RUBBERBAND_SRC_PATH)/ext/kissfft/kiss_fftr.c \
	$(RUBBERBAND_SRC_PATH)/ext/speex/resample.c

LOCAL_CFLAGS_DEBUG := \
	-g \
	-mfloat-abi=softfp \
	-DWANT_TIMING \
	-DFFT_MEASUREMENT

LOCAL_CFLAGS_RELEASE := \
	-O3 \
	-mfloat-abi=softfp \
	-mfpu=neon \
	-DNO_TIMING \
	-DNO_TIMING_COMPLETE_NOOP \
	-ffast-math \
	-ftree-vectorize \
	-freciprocal-math \
	-fsingle-precision-constant

LOCAL_CFLAGS := \
	-Wall \
	-I$(RUBBERBAND_SRC_PATH) \
	-I$(RUBBERBAND_SRC_PATH)/../ \
	-I$(RUBBERBAND_SRC_PATH)/ext \
	-I$(RUBBERBAND_SRC_PATH)/ext/kissfft \
	-I$(RUBBERBAND_SRC_PATH)/common \
	-DUSE_SPEEX \
	-DHAVE_KISSFFT \
	-DPROCESS_SAMPLE_TYPE=float \
	-DHAVE_POSIX_MEMALIGN \
	-DLACK_SINCOS \
	-DNO_EXCEPTIONS \
	-DNO_THREADING \
	-DNO_THREAD_CHECKS \
	$(LOCAL_CFLAGS_RELEASE)

TARGET_ARCH_ABI	:= arm64-v8a
LOCAL_ARM_MODE := arm
LOCAL_ARM_NEON := true

include $(BUILD_SHARED_LIBRARY)
