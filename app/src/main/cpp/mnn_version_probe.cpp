#include <jni.h>
#include <MNN/Interpreter.hpp>

// A fixed version query only. No model path, prompt, or inference interface.
extern "C" JNIEXPORT jstring JNICALL
Java_com_geverna_presentation_ui_studio_MnnProbe_version(JNIEnv* env, jobject) {
    const char* version = MNN::getVersion();
    return version ? env->NewStringUTF(version) : nullptr;
}
