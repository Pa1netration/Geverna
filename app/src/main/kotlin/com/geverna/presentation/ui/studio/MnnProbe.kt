package com.geverna.presentation.ui.studio

internal object MnnProbe {
    private external fun version(): String?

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
