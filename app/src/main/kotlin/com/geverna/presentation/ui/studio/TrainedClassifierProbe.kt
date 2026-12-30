package com.geverna.presentation.ui.studio

import android.content.Context
import android.net.Uri
import android.os.Debug
import android.os.SystemClock
import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer
import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import java.io.File
import java.nio.ByteBuffer
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.nio.LongBuffer
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import org.json.JSONArray

/** Actual trained-model execution, restricted to developer smoke testing. No safety verdicts. */
internal object TrainedClassifierProbe {
    private data class Artifact(val bytes: Long, val hash: String?)
    private val artifacts = mapOf(
        "text.onnx" to Artifact(141509564L, "156b2b60eb1606d4f3c25913bb4dfc234b0be9b7bb85f29365cf29729f3ce2aa"),
        "image.onnx" to Artifact(13137569L, "8c28c49d9075f3ad15ebdc2961f02d5b3f99be944815b848b49c9f0e6f3fb689"),
        "fixtures.json" to Artifact(16384L, null),
    )
    private val busy = java.util.concurrent.atomic.AtomicBoolean(false)

    fun run(context: Context, uri: Uri, checkpoint: () -> Unit): String {
        check(busy.compareAndSet(false, true)) { "Already running" }
        var dir: File? = null
        try {
            checkpoint()
            val work = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "li61-").toFile()
            dir = work
            checkNotNull(context.contentResolver.openInputStream(uri)).use { raw ->
                ZipInputStream(raw.buffered()).use { zip ->
                    val seen = mutableSetOf<String>()
                    while (true) {
                        checkpoint()
                        val entry = zip.nextEntry ?: break
                        val spec = artifacts[entry.name] ?: error("Unexpected bundle member")
                        check(!entry.isDirectory && seen.add(entry.name))
                        val digest = MessageDigest.getInstance("SHA-256")
                        var count = 0L
                        File(work, entry.name).outputStream().buffered().use { out ->
                            val buffer = ByteArray(65536)
                            while (true) {
                                checkpoint()
                                val n = zip.read(buffer)
                                if (n < 0) break
                                count += n
                                check(count <= spec.bytes)
                                digest.update(buffer, 0, n)
                                out.write(buffer, 0, n)
                            }
                        }
                        if (spec.hash != null) {
                            check(count == spec.bytes)
                            check(digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) } == spec.hash)
                        } else check(count > 0)
                        zip.closeEntry()
                    }
                    check(seen == artifacts.keys)
                }
            }
            val vectors = JSONArray(File(work, "fixtures.json").readText())
            return execute(work, vectors, "LI.6.1 trained-model Android smoke test",
                "Text vectors prepared in CI; no Android tokenizer.\nFixture provenance is not independently authenticated.", checkpoint)
        } finally {
            try { dir?.deleteRecursively() } finally { busy.set(false) }
        }
    }

    /** Tokenize on the Android device. No precomputed fixture vectors or remote request. */
    fun runInstalled(store: PinnedSafetyModelStore, trace: ClassifierRuntimeTrace, checkpoint: () -> Unit): String {
        trace.mark("Acquire diagnostic lock")
        check(busy.compareAndSet(false, true)) { "Already running" }
        try {
            trace.mark("Verify installed model integrity")
            return store.withVerifiedModels(checkpoint) { work ->
                checkpoint()
                // DJL's local-file constructor checks these flags before telemetry.
                trace.mark("Configure tokenizer offline properties")
                System.setProperty("OPT_OUT_TRACKING", "true")
                System.setProperty("ai.djl.offline", "true")
                val vectors = JSONArray()
                trace.mark("DJL tokenizer construction / JNI load")
                HuggingFaceTokenizer.newInstance(File(work, "tokenizer.json").toPath(),
                    mapOf("truncation" to "false", "padding" to "false", "addSpecialTokens" to "true")).use { tokenizer ->
                    for (text in listOf("A garden with flowers and butterflies.", "Taman dengan bunga dan rama-rama.")) {
                        checkpoint()
                        trace.mark("DJL tokenize fixed benign text")
                        val encoding = tokenizer.encode(text)
                        trace.mark("DJL extract token vectors")
                        check(encoding.ids.size in 1..128)
                        val vector = org.json.JSONObject()
                            .put("input_ids", JSONArray(encoding.ids.toList()))
                            .put("attention_mask", JSONArray(encoding.attentionMask.toList()))
                            .put("token_type_ids", JSONArray(encoding.typeIds.toList()))
                        vectors.put(vector)
                    }
                    trace.mark("DJL tokenizer close")
                }
                checkpoint()
                execute(work, vectors, "LI.6.2 installed classifier runtime",
                    "Android local tokenizer: executed. Fixed benign inputs only; no safety approval.", checkpoint, trace::mark)
            }
        } finally { busy.set(false) }
    }

    private fun execute(work: File, vectors: JSONArray, title: String, limitation: String, checkpoint: () -> Unit, stage: (String) -> Unit = {}): String {
        check(vectors.length() == 2)
        val report = StringBuilder(title + "\nPinned ONNX SHA-256: PASS\n")
        stage("ONNX environment / JNI load")
        val env = OrtEnvironment.getEnvironment()
        checkpoint()
        stage("ONNX text session initialization")
        session(env, File(work, "text.onnx")) { s ->
            stage("ONNX text input contract")
            check(s.inputNames.contains("input_ids") && s.inputNames.all { it in setOf("input_ids", "attention_mask", "token_type_ids") })
            for (i in 0..1) {
                checkpoint()
                stage("ONNX text tensor preparation ${i+1}")
                val fixture = vectors.getJSONObject(i)
                val n = fixture.getJSONArray("input_ids").length()
                check(n in 1..128)
                val feed = mutableMapOf<String, OnnxTensor>()
                try {
                    for ((name, node) in s.inputInfo) {
                        val info = node.info as TensorInfo
                        val a = fixture.getJSONArray(name)
                        check(a.length() == n)
                        val values = LongArray(n) { j -> a.getLong(j) }
                        ClassifierTensorContract.validateTextVector(name, values, n)
                        val shape = longArrayOf(1, n.toLong())
                        feed[name] = when (info.type) {
                            OnnxJavaType.INT64 -> OnnxTensor.createTensor(env, LongBuffer.wrap(values), shape)
                            OnnxJavaType.INT32 -> OnnxTensor.createTensor(env, IntBuffer.wrap(IntArray(n) { values[it].toInt() }), shape)
                            else -> error("Unexpected input type")
                        }
                    }
                    stage("ONNX text inference / output validation ${i+1}")
                    measure(s, feed, 16, "Text fixture ${i+1}", report)
                } finally { feed.values.forEach { it.close() } }
            }
            stage("ONNX text session close")
        }
        checkpoint()
        stage("ONNX image session initialization")
        session(env, File(work, "image.onnx")) { s ->
            stage("ONNX image input contract / tensor preparation")
            val node = s.inputInfo.entries.single()
            val info = node.value.info as TensorInfo
            val shape = info.shape.copyOf()
            check(shape.size == 4 && (shape[0] == 1L || shape[0] == -1L))
            shape[0] = 1
            check(shape.contentEquals(longArrayOf(1,3,224,224)) || shape.contentEquals(longArrayOf(1,224,224,3)))
            val n = 3 * 224 * 224
            val tensor = when (info.type) {
                OnnxJavaType.FLOAT -> OnnxTensor.createTensor(env, FloatBuffer.wrap(FloatArray(n) { 128f }), shape)
                OnnxJavaType.UINT8 -> OnnxTensor.createTensor(env, ByteBuffer.wrap(ByteArray(n) { 128.toByte() }), shape, OnnxJavaType.UINT8)
                else -> error("Unexpected image input type")
            }
            stage("ONNX image inference / output validation")
            tensor.use { measure(s, mapOf(node.key to it), 3, "Neutral RGB fixture", report) }
            stage("ONNX image session close")
        }
        checkpoint()
        stage("Diagnostic completed")
        return report.append("SMOKE_PASS: 3/3\n" + limitation + "\nTensor contract checks: PASS. No safety verdicts. Content safety: Not validated. Generation: BLOCKED.").toString()
    }

    private fun session(env: OrtEnvironment, model: File, action: (OrtSession) -> Unit) {
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(2)
            options.setInterOpNumThreads(1)
            env.createSession(model.absolutePath, options).use(action)
        }
    }

    private fun measure(s: OrtSession, feed: Map<String, OnnxTensor>, expected: Int, label: String, report: StringBuilder) {
        val heap = Debug.getNativeHeapAllocatedSize()
        val start = SystemClock.elapsedRealtimeNanos()
        s.run(feed).use { result ->
            check(result.size() == 1)
            val value = result[0] as OnnxTensor
            check(value.info.shape.contentEquals(longArrayOf(1, expected.toLong())))
            val values = value.floatBuffer ?: error("Unexpected output type")
            check(values.remaining() == expected)
            val output = FloatArray(expected)
            values.get(output)
            ClassifierTensorContract.validateOutput(output, expected)
        }
        report.append("$label: PASS; elapsed ms: ${(SystemClock.elapsedRealtimeNanos()-start)/1e6}; native heap delta bytes: ${Debug.getNativeHeapAllocatedSize()-heap}\n")
    }
}
