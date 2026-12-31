package com.geverna.presentation.ui.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

/** Private fixed fixture; only the verified fixed fixture can be delivered; production remains blocked. */
internal object SyntheticImageAndroid {
    data class Result(val checks: List<SyntheticImagePipeline.Check>, val pngBytes: Int, val sha256: String?, val elapsedMs: Double, private val fixturePng: ByteArray? = null) {
        val passed get() = checks.isNotEmpty() && checks.all { it.passed }
        fun verifiedPng(): ByteArray? = if (passed && checks.size == 25) fixturePng?.copyOf() else null
        fun report() = buildString {
            appendLine("Geverna 1.6.3-E — fixed synthetic image pipeline")
            checks.forEach { appendLine("${if (it.passed) "PASS" else "FAIL"}: ${it.name}") }
            appendLine("PNG bytes: $pngBytes; SHA-256: ${sha256 ?: "Unavailable"}")
            appendLine("Elapsed ms: $elapsedMs")
            appendLine("Production generation: Disabled; content safety: Not validated")
        }
    }
    fun run(guard: () -> Boolean): Result {
        val start = System.nanoTime()
        val checks = SyntheticImagePipeline.selfTests().toMutableList()
        var size = 0
        var hash: String? = null
        var fixturePng: ByteArray? = null
        var original: Bitmap? = null
        var decoded: Bitmap? = null
        fun verify(name: String, condition: Boolean) {
            checks.add(SyntheticImagePipeline.Check(name, condition))
            check(condition)
        }
        try {
            verify("Resource preflight", guard())
            check(checks.all { it.passed })
            val w = SyntheticImagePipeline.WIDTH
            val h = SyntheticImagePipeline.HEIGHT
            val pixels = SyntheticImagePipeline.pixels(w,h,3,SyntheticImagePipeline.fixedTensor())
            val bitmap = Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888)
            original = bitmap
            verify("Bitmap dimensions", bitmap.width == w && bitmap.height == h)
            val bytes = ByteArrayOutputStream().use { out ->
                verify("PNG encoding", bitmap.compress(Bitmap.CompressFormat.PNG,100,out))
                out.toByteArray()
            }
            size = bytes.size
            verify("PNG header and size", SyntheticImagePipeline.pngHeaderValid(bytes))
            verify("Resource guard before decode", guard())
            val roundTrip = checkNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
            decoded = roundTrip
            verify("Decoded dimensions", roundTrip.width == w && roundTrip.height == h)
            val actual = IntArray(w*h)
            roundTrip.getPixels(actual,0,w,0,0,w,h)
            verify("Lossless RGB round trip", actual.contentEquals(pixels))
            hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
            verify("Output fingerprint", hash.length == 64)
            fixturePng = bytes
        } catch (_: Exception) {
            checks.add(SyntheticImagePipeline.Check("Pipeline completed", false))
        } finally {
            decoded?.recycle()
            original?.recycle()
            checks.add(SyntheticImagePipeline.Check("Bitmap cleanup", (decoded?.isRecycled != false) && (original?.isRecycled != false)))
        }
        checks.add(SyntheticImagePipeline.Check("Post-run resource guard", runCatching { guard() }.getOrDefault(false)))
        return Result(checks.toList(),size,hash,(System.nanoTime()-start)/1e6, fixturePng)
    }
}
