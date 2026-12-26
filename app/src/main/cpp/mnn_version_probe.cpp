#include <jni.h>
#include <MNN/Interpreter.hpp>

// Fixed diagnostics only. No model path or prompt interface.
extern "C" JNIEXPORT jstring JNICALL
Java_com_geverna_presentation_ui_studio_MnnProbe_version(JNIEnv* env, jobject) {
    const char* version = MNN::getVersion();
    return version ? env->NewStringUTF(version) : nullptr;
}

#include <MNN/expr/ExprCreator.hpp>
#include <MNN/expr/Executor.hpp>
#include <MNN/expr/ExecutorScope.hpp>
#include <cmath>

// Fixed-size inputs, dedicated CPU executor, no external model or user data.
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_geverna_presentation_ui_studio_MnnProbe_tensor(JNIEnv* env, jobject) {
    using namespace MNN::Express;
    try {
        MNN::BackendConfig config;
        auto executor = Executor::newExecutor(MNN_FORWARD_CPU, config, 1);
        if (!executor) return nullptr;
        ExecutorScope scope(executor);
        auto a = _Input({4}, NCHW);
        auto b = _Input({4}, NCHW);
        const float av[] = {1, 2, 3, 4};
        const float bv[] = {5, 6, 7, 8};
        auto ap = a->writeMap<float>();
        auto bp = b->writeMap<float>();
        if (!ap || !bp) return nullptr;
        for (int i = 0; i < 4; ++i) { ap[i] = av[i]; bp[i] = bv[i]; }
        a->unMap(); b->unMap();
        auto result = _Add(a, b);
        auto values = result->readMap<float>();
        if (!values) return nullptr;
        jfloat output[4];
        for (int i = 0; i < 4; ++i) {
            output[i] = values[i];
            if (!std::isfinite(output[i])) return nullptr;
        }
        auto array = env->NewFloatArray(4);
        if (array) env->SetFloatArrayRegion(array, 0, 4, output);
        return array;
    } catch (...) { return nullptr; }
}

#include <diffusion/diffusion.hpp>

// Link against the actual upstream factory, but never invoke it.
// Volatile storage prevents the compiler from optimizing away the relocation.
extern "C" JNIEXPORT jboolean JNICALL
Java_com_geverna_presentation_ui_studio_MnnProbe_diffusionLinked(JNIEnv*, jobject) {
    using Factory = decltype(&MNN::DIFFUSION::Diffusion::createDiffusion);
    Factory volatile factory = &MNN::DIFFUSION::Diffusion::createDiffusion;
    return factory != nullptr ? JNI_TRUE : JNI_FALSE;
}

// Constructor/destructor smoke test only. No load(), run(), external paths or prompts.
#include <memory>
extern "C" JNIEXPORT jboolean JNICALL
Java_com_geverna_presentation_ui_studio_MnnProbe_diffusionLifecycle(JNIEnv*, jobject) {
    using namespace MNN::DIFFUSION;
    try {
        std::unique_ptr<Diffusion> instance(Diffusion::createDiffusion(
            std::string{}, STABLE_DIFFUSION_1_5, MNN_FORWARD_CPU, 0));
        if (!instance) return JNI_FALSE;
        instance.reset();
        return JNI_TRUE;
    } catch (...) { return JNI_FALSE; }
}
