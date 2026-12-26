package com.geverna.presentation.ui.studio

internal object MnnProbe {
    private external fun version(): String?
    private external fun tensor(): FloatArray?
    private external fun diffusionLinked(): Boolean
    private external fun diffusionLifecycle(): Boolean

    @Synchronized
    fun runDiffusionLifecycle(): String {
        val version = run()
        check(diffusionLifecycle()) { "Diffusion lifecycle failed" }
        return "PASS: MNN $version diffusion instance created and released (no model loaded)"
    }

    @Synchronized
    fun runDiffusionLinkage(): String {
        val version = run()
        check(diffusionLinked()) { "Diffusion API linkage failed" }
        return "PASS: MNN $version diffusion factory linked (no engine instance or model loaded)"
    }

    @Synchronized
    fun runTensor(): String {
        val version = run()
        val actual = checkNotNull(tensor())
        val expected = floatArrayOf(6f, 8f, 10f, 12f)
        check(actual.size == expected.size && actual.indices.all { actual[it].isFinite() && kotlin.math.abs(actual[it] - expected[it]) < 0.0001f }) { "Tensor mismatch" }
        return "PASS: MNN $version CPU tensor Add\nExpected: ${expected.joinToString()}\nActual: ${actual.joinToString()}"
    }

    @Synchronized
    fun run(): String {
        check(NativeProbe.run() == "arm64-v8a") { "ARM64 process required" }
        System.loadLibrary("MNN")
        System.loadLibrary("geverna_mnn_probe")
        val actual = checkNotNull(version())
        check(actual == "3.6.1" || actual.startsWith("3.6.1-") || actual.startsWith("3.6.1+")) {
            "Unexpected MNN version"
        }
        return actual
    }
}
