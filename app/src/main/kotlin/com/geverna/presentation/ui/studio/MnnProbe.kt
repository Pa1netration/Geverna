package com.geverna.presentation.ui.studio

internal object MnnProbe {
    private external fun serializedModelInit(): Int
    private external fun serializedModelInference(): FloatArray?
    private external fun stagedModelInit(file: String): Int

    @Synchronized
    fun runStagedModelInit(cacheDir: java.io.File, checkpoint: () -> Unit): String {
        checkpoint()
        val version = run()
        val bytes = ControlledModelLoading.stageFixedGraph(cacheDir, checkpoint) { file ->
            stagedModelInit(file.absolutePath)
        }
        return "PASS: MNN $version fixed graph staged, byte-for-byte verified, initialized and released ($bytes bytes); temporary file removed. No external model or image inference."
    }


    @Synchronized
    fun runSerializedModelInference(): String {
        val version = run()
        val actual = checkNotNull(serializedModelInference()) { "Fixed serialized inference failed" }
        val expected = floatArrayOf(6f, 8f, 10f, 12f, 1f, -1f, 0f, 10f)
        check(actual.size == expected.size && actual.indices.all {
            actual[it].isFinite() && kotlin.math.abs(actual[it] - expected[it]) <= 0.0001f
        }) { "Serialized inference output mismatch" }
        return "PASS: MNN $version fixed serialized CPU inference (2/2 cases); session released\nExpected: ${expected.joinToString()}\nActual: ${actual.joinToString()}"
    }

    @Synchronized
    fun runSerializedModelInit(): String {
        val version = run()
        val bytes = serializedModelInit()
        check(bytes in 1..65536) { "Fixed serialized graph initialization failed" }
        return "PASS: MNN $version fixed serialized graph initialized and released ($bytes bytes); no inference or image model loaded"
    }

    private external fun tokenizer(file: String): String?

    @Synchronized
    fun runTokenizer(cacheDir: java.io.File): String {
        val version = run()
        val file = java.io.File.createTempFile("geverna-tokenizer-", ".txt", cacheDir)
        try {
            file.writeText("430 2\n0 0 0\n\n3\nW1VOS10=\naGVsbG8=\nd29ybGQ=\n", Charsets.US_ASCII)
            val actual = checkNotNull(tokenizer(file.absolutePath))
            check(actual == "Encoded: 1, 2\nDecoded: hello, world")
            return "PASS: MNN $version synthetic tokenizer encode/decode\n$actual"
        } finally {
            file.delete()
        }
    }

    private external fun version(): String?
    private external fun tensor(): FloatArray?
    private external fun diffusionLinked(): Boolean
    private external fun diffusionLifecycle(): Boolean
    private external fun reviewedDiffusionInit(directory: String): Boolean

    @Synchronized
    fun initializeReviewedDiffusion(store: DiffusionPackageStore, snapshot: () -> DiffusionPackageStore.Resources, checkpoint: () -> Unit): String {
        val version = run()
        store.initializeReviewed(snapshot, checkpoint) { directory ->
            check(reviewedDiffusionInit(directory.absolutePath)) { "MNN diffusion load failed" }
        }
        return "PASS: MNN $version reviewed diffusion model initialized and released. No prompt, inference or image output."
    }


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
