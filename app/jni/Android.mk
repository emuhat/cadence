LOCAL_PATH := $(call my-dir)

MINIBPM_SRC_PATH := $(LOCAL_PATH)/minibpm/src

include $(CLEAR_VARS)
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

# TARGET_ARCH_ABI	:= armeabi-v7a  # dunno if we need this?
LOCAL_ARM_MODE := arm
LOCAL_ARM_NEON := true

include $(BUILD_SHARED_LIBRARY)
