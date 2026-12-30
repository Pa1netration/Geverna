#include <jni.h>
#include <MNN/Interpreter.hpp>

// Diagnostics plus reviewed-model initialization only. No prompt or generation interface.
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

// Called only after the Kotlin store validates a compiled-in reviewed fingerprint,
// resource budget, and the staged files. No run() or output path is exposed.
extern "C" JNIEXPORT jboolean JNICALL
Java_com_geverna_presentation_ui_studio_MnnProbe_reviewedDiffusionInit(JNIEnv* env, jobject, jstring directory) {
    if (!directory) return JNI_FALSE;
    const char* raw = env->GetStringUTFChars(directory, nullptr);
    if (!raw) return JNI_FALSE;
    std::string path(raw);
    env->ReleaseStringUTFChars(directory, raw);
    if (path.empty()) return JNI_FALSE;
    try {
        using namespace MNN::DIFFUSION;
        std::unique_ptr<Diffusion> instance(Diffusion::createDiffusion(path, STABLE_DIFFUSION_1_5, MNN_FORWARD_CPU, 0));
        if (!instance || !instance->load()) return JNI_FALSE;
        instance.reset();
        return JNI_TRUE;
    } catch (...) { return JNI_FALSE; }
}

// Only a fixed, app-private synthetic vocabulary is accepted. No model or prompt interface.
#include <tokenizer.hpp>
#include <fstream>
#include <cstring>
#include <vector>
extern "C" JNIEXPORT jstring JNICALL
Java_com_geverna_presentation_ui_studio_MnnProbe_tokenizer(JNIEnv* env, jobject, jstring file) {
    if (!file) return nullptr;
    const char* raw = env->GetStringUTFChars(file, nullptr);
    if (!raw) return nullptr;
    std::string path(raw);
    env->ReleaseStringUTFChars(file, raw);
    try {
        const std::string fixture = "430 2\n0 0 0\n\n3\nW1VOS10=\naGVsbG8=\nd29ybGQ=\n";
        std::ifstream input(path, std::ios::binary);
        std::string bytes(fixture.size(), '\0');
        if (!input.read(&bytes[0], bytes.size()) || bytes != fixture || input.peek() != EOF) return nullptr;
        input.close();
        using MNN::Transformer::Tokenizer;
        std::unique_ptr<Tokenizer> tok(Tokenizer::createTokenizer(path));
        if (!tok) return nullptr;
        auto a = tok->encode("hello");
        auto b = tok->encode("world");
        if (a != std::vector<int>{1} || b != std::vector<int>{2}) return nullptr;
        auto da = tok->decode(a);
        auto db = tok->decode(b);
        if (da != "hello" || db != "world") return nullptr;
        std::string result = "Encoded: " + std::to_string(a[0]) + ", " + std::to_string(b[0]) + "\nDecoded: " + da + ", " + db;
        return env->NewStringUTF(result.c_str());
    } catch (...) { return nullptr; }
}

// Serialize a fixed arithmetic graph, then parse it via the actual MNN Interpreter.
// No external model data, prompt, image, or runSession call is accepted.
static jint initializeFixedGraph(const std::string* stagePath) {
    using namespace MNN::Express;
    try {
        MNN::BackendConfig config;
        auto executor = Executor::newExecutor(MNN_FORWARD_CPU, config, 1);
        if (!executor) return 0;
        ExecutorScope scope(executor);
        auto a = _Input({4}, NCHW);
        auto b = _Input({4}, NCHW);
        a->setName("probe_a");
        b->setName("probe_b");
        auto result = _Add(a, b);
        result->setName("probe_sum");
        const auto bytes = Variable::save({result});
        if (bytes.empty() || bytes.size() > 65536) return 0;
        // Only write the graph generated above; never parse arbitrary external bytes.
        std::vector<char> staged;
        const void* modelBytes = bytes.data();
        if (stagePath) {
            std::ofstream output(*stagePath, std::ios::binary | std::ios::trunc);
            if (!output.write(reinterpret_cast<const char*>(bytes.data()), bytes.size())) return 0;
            output.close();
            if (!output) return 0;
            std::ifstream input(*stagePath, std::ios::binary);
            staged.resize(bytes.size());
            if (!input.read(staged.data(), staged.size()) || input.peek() != EOF ||
                std::memcmp(staged.data(), bytes.data(), bytes.size()) != 0) return 0;
            modelBytes = staged.data();
        }
        std::unique_ptr<MNN::Interpreter, decltype(&MNN::Interpreter::destroy)> model(
            MNN::Interpreter::createFromBuffer(modelBytes, bytes.size()),
            &MNN::Interpreter::destroy);
        if (!model) return 0;
        MNN::ScheduleConfig schedule;
        schedule.type = MNN_FORWARD_CPU;
        schedule.backupType = MNN_FORWARD_CPU;
        schedule.numThread = 1;
        auto session = model->createSession(schedule);
        if (!session) return 0;
        const bool valid = model->getSessionInput(session, "probe_a") != nullptr &&
            model->getSessionInput(session, "probe_b") != nullptr &&
            model->getSessionOutput(session, "probe_sum") != nullptr;
        const bool released = model->releaseSession(session);
        model.reset();
        return valid && released ? static_cast<jint>(bytes.size()) : 0;
    } catch (...) { return 0; }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_geverna_presentation_ui_studio_MnnProbe_serializedModelInit(JNIEnv*, jobject) {
    return initializeFixedGraph(nullptr);
}

// The Kotlin caller supplies a freshly created app-private temporary file.
// The native routine overwrites it with its own fixed graph before reading it.
extern "C" JNIEXPORT jint JNICALL
Java_com_geverna_presentation_ui_studio_MnnProbe_stagedModelInit(JNIEnv* env, jobject, jstring file) {
    if (!file) return 0;
    const char* raw = env->GetStringUTFChars(file, nullptr);
    if (!raw) return 0;
    try {
        std::string path(raw);
        env->ReleaseStringUTFChars(file, raw);
        raw = nullptr;
        return initializeFixedGraph(&path);
    } catch (...) {
        if (raw) env->ReleaseStringUTFChars(file, raw);
        return 0;
    }
}

// Two fixed arithmetic cases only; no external model or prompt input.
extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_geverna_presentation_ui_studio_MnnProbe_serializedModelInference(JNIEnv* env, jobject) {
    using namespace MNN::Express;
    try {
        MNN::BackendConfig config;
        auto executor = Executor::newExecutor(MNN_FORWARD_CPU, config, 1);
        if (!executor) return nullptr;
        ExecutorScope scope(executor);
        auto a = _Input({4}, NCHW);
        auto b = _Input({4}, NCHW);
        a->setName("probe_a");
        b->setName("probe_b");
        auto result = _Add(a, b);
        result->setName("probe_sum");
        const auto bytes = Variable::save({result});
        if (bytes.empty() || bytes.size() > 65536) return nullptr;
        std::unique_ptr<MNN::Interpreter, decltype(&MNN::Interpreter::destroy)> model(
            MNN::Interpreter::createFromBuffer(bytes.data(), bytes.size()),
            &MNN::Interpreter::destroy);
        if (!model) return nullptr;
        MNN::ScheduleConfig schedule;
        schedule.type = MNN_FORWARD_CPU;
        schedule.backupType = MNN_FORWARD_CPU;
        schedule.numThread = 1;
        auto session = model->createSession(schedule);
        if (!session) return nullptr;
        auto release = [&model](MNN::Session* session) { model->releaseSession(session); };
        std::unique_ptr<MNN::Session, decltype(release)> sessionGuard(session, release);
        auto inA = model->getSessionInput(session, "probe_a");
        auto inB = model->getSessionInput(session, "probe_b");
        auto out = model->getSessionOutput(session, "probe_sum");
        auto valid = [](const MNN::Tensor* t) {
            return t && t->shape() == std::vector<int>{4} &&
                t->getType().code == halide_type_float && t->getType().bits == 32 && t->getType().lanes == 1;
        };
        if (!valid(inA) || !valid(inB) || !valid(out)) return nullptr;
        MNN::Tensor hostA(inA, MNN::Tensor::CAFFE);
        MNN::Tensor hostB(inB, MNN::Tensor::CAFFE);
        MNN::Tensor hostOut(out, MNN::Tensor::CAFFE);
        if (!hostA.host<float>() || !hostB.host<float>() || !hostOut.host<float>()) return nullptr;
        const float av[2][4] = {{1,2,3,4}, {-2,0,4,8}};
        const float bv[2][4] = {{5,6,7,8}, {3,-1,-4,2}};
        jfloat output[8];
        for (int pass = 0; pass < 2; ++pass) {
            for (int i = 0; i < 4; ++i) {
                hostA.host<float>()[i] = av[pass][i];
                hostB.host<float>()[i] = bv[pass][i];
            }
            if (!inA->copyFromHostTensor(&hostA) || !inB->copyFromHostTensor(&hostB)) return nullptr;
            if (model->runSession(session) != MNN::NO_ERROR) return nullptr;
            if (!out->copyToHostTensor(&hostOut)) return nullptr;
            for (int i = 0; i < 4; ++i) {
                const float value = hostOut.host<float>()[i];
                if (!std::isfinite(value) || std::abs(value - (av[pass][i] + bv[pass][i])) > 0.0001f) return nullptr;
                output[pass * 4 + i] = value;
            }
        }
        sessionGuard.release();
        if (!model->releaseSession(session)) return nullptr;
        auto array = env->NewFloatArray(8);
        if (array) env->SetFloatArrayRegion(array, 0, 8, output);
        return array;
    } catch (...) { return nullptr; }
}
