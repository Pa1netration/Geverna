#include <jni.h>
#include <stdint.h>

// Fixed bounded arithmetic test; no model, allocation or user input.
JNIEXPORT jlong JNICALL Java_com_geverna_presentation_ui_studio_NativeProbe_checksum(JNIEnv *env, jobject self) {
    (void)env;
    (void)self;
    uint64_t sum = 0;
    for (uint64_t i = 1; i <= 4096; ++i) sum += i * i;
    return (jlong)sum;
}
JNIEXPORT jstring JNICALL Java_com_geverna_presentation_ui_studio_NativeProbe_abi(JNIEnv *env, jobject self) {
    (void)self;
#if defined(__aarch64__)
    const char *abi = "arm64-v8a";
#elif defined(__arm__)
    const char *abi = "armeabi-v7a";
#elif defined(__x86_64__)
    const char *abi = "x86_64";
#elif defined(__i386__)
    const char *abi = "x86";
#else
    const char *abi = "unknown";
#endif
    return (*env)->NewStringUTF(env, abi);
}
