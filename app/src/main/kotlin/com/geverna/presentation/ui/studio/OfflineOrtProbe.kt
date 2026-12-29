package com.geverna.presentation.ui.studio

import android.content.Context
import android.os.Debug
import android.os.SystemClock
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import java.security.MessageDigest

/** Fixed arithmetic graph only. Never accepts external models or user content. */
internal object OfflineOrtProbe {
    fun run(context: Context): String {
        val start = SystemClock.elapsedRealtimeNanos()
        val heap = Debug.getNativeHeapAllocatedSize()
        val bytes = context.assets.open("geverna-diagnostics/fixed-add.onnx").use { it.readBytes() }
        check(bytes.size == SIZE && MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 255) } == HASH)
        val env = OrtEnvironment.getEnvironment()
        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(1)
            options.setInterOpNumThreads(1)
            env.createSession(bytes, options).use { session ->
                check(session.inputNames == setOf("x", "y") && session.outputNames == setOf("z"))
                OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(1f, 2f)), longArrayOf(2)).use { x ->
                    OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(3f, 4f)), longArrayOf(2)).use { y ->
                        session.run(mapOf("x" to x, "y" to y)).use { result ->
                            val actual = result[0].value as? FloatArray ?: error("Unexpected result type")
                            check(actual.contentEquals(floatArrayOf(4f, 6f)))
                        }
                    }
                }
            }
        }
        return "PASS: ONNX CPU fixed arithmetic; expected and actual [4, 6].\n" +
            "Elapsed ms: ${(SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0}\n" +
            "Native heap delta bytes (boundary samples only): ${Debug.getNativeHeapAllocatedSize() - heap}\n" +
            "Classifier inference: NOT RUN. Content safety: Not validated. Generation: BLOCKED."
    }
    private const val SIZE = 114
    private const val HASH = "29aaede48a5a0c589f3668e2774cbc0e0171be6e31e1b938cd19d79f6dc12a2b"
}
