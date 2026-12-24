package com.geverna.data.image

import android.graphics.BitmapFactory
import android.util.Base64
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.utils.io.readAvailable
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray

internal enum class StudioModel(val title: String, val provider: String, val modelId: String, val ratios: List<String>) {
    PHOENIX("Phoenix 1.0", "Cloudflare", "@cf/leonardo/phoenix-1.0", listOf("1:1", "16:9", "9:16", "4:3")),
    FLUX("FLUX.1 Schnell", "Cloudflare", "@cf/black-forest-labs/flux-1-schnell", listOf("1:1")),
    GOOGLE("Gemini 2.5 Flash Image", "Google", "gemini-2.5-flash-image", listOf("1:1", "16:9", "9:16", "4:3")),
    OPENAI("GPT Image 2.6 Flare", "OpenAI", "gpt-image-2.6-flare", listOf("1:1", "3:2", "2:3"));

    val secretRef get() = "image_studio_${provider.lowercase(java.util.Locale.ROOT)}"
}

internal data class StudioRequest(val url: String, val json: JSONObject)
internal data class StudioImage(val bytes: ByteArray, val extension: String, val mime: String, val width: Int, val height: Int)
internal class StudioFailure(message: String) : Exception(message)

internal object StudioEngine {
    private const val MAX_RESPONSE = 24 * 1024 * 1024
    private const val MAX_IMAGE = 16 * 1024 * 1024

    fun request(model: StudioModel, account: String, prompt: String, ratio: String): StudioRequest {
        require(prompt.isNotBlank() && prompt.length <= (if (model == StudioModel.FLUX) 2048 else 4000))
        require(ratio in model.ratios)
        val body = JSONObject()
        val url = when (model.provider) {
            "Cloudflare" -> {
                require(account.matches(Regex("[a-fA-F0-9]{32}"))) { "Enter a valid Cloudflare account ID." }
                val (w,h) = when (ratio) { "16:9" -> 1024 to 576; "9:16" -> 576 to 1024; "4:3" -> 1024 to 768; else -> 1024 to 1024 }
                body.put("prompt", prompt)
                if (model != StudioModel.FLUX) body.put("width", w).put("height", h)
                "https://api.cloudflare.com/client/v4/accounts/$account/ai/run/${model.modelId}"
            }
            "Google" -> {
                body.put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                body.put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("IMAGE"))
                    .put("imageConfig", JSONObject().put("aspectRatio", ratio)))
                "https://generativelanguage.googleapis.com/v1beta/models/${model.modelId}:generateContent"
            }
            else -> {
                val size = when (ratio) { "3:2" -> "1536x1024"; "2:3" -> "1024x1536"; else -> "1024x1024" }
                body.put("model", model.modelId).put("prompt", prompt).put("n", 1).put("size", size).put("output_format", "png")
                "https://api.openai.com/v1/images/generations"
            }
        }
        return StudioRequest(url, body)
    }

    suspend fun generate(model: StudioModel, account: String, key: String, prompt: String, ratio: String): StudioImage = withContext(Dispatchers.IO) {
        val req = request(model, account, prompt, ratio)
        val client = HttpClient(OkHttp) {
            followRedirects = false
            expectSuccess = false
            engine {
                config {
                    followRedirects(false)
                    followSslRedirects(false)
                    retryOnConnectionFailure(false)
                    connectTimeout(20, TimeUnit.SECONDS)
                    readTimeout(180, TimeUnit.SECONDS)
                    callTimeout(210, TimeUnit.SECONDS)
                }
            }
        }
        try {
            client.preparePost(req.url) {
                contentType(ContentType.Application.Json)
                if (model.provider == "Google") header("x-goog-api-key", key)
                else header(HttpHeaders.Authorization, "Bearer $key")
                setBody(req.json.toString())
            }.execute { response ->
                if (!response.status.isSuccess()) throw StudioFailure(StudioDiagnostics.message(response.status.value, model.provider, response.headers[HttpHeaders.RetryAfter]))
                val channel = response.bodyAsChannel()
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val n = channel.readAvailable(buffer, 0, buffer.size)
                    if (n < 0) break
                    if (out.size() + n > MAX_RESPONSE) throw StudioFailure("Image response exceeds the memory limit.")
                    out.write(buffer, 0, n)
                }
                decode(model, out.toByteArray(), response.headers[HttpHeaders.ContentType].orEmpty())
            }
        } finally { client.close() }
    }

    fun decode(model: StudioModel, raw: ByteArray, contentType: String): StudioImage {
        val bytes = if (contentType.startsWith("image/", ignoreCase = true)) raw else {
            val obj = JSONObject(raw.toString(Charsets.UTF_8))
            val encoded = when (model.provider) {
                "Cloudflare" -> obj.optJSONObject("result")?.optString("image")
                "Google" -> {
                    val candidates = obj.optJSONArray("candidates") ?: JSONArray()
                    var found: String? = null
                    for (i in 0 until candidates.length()) {
                        val parts = candidates.optJSONObject(i)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
                        for (j in 0 until parts.length()) {
                            val part = parts.optJSONObject(j) ?: continue
                            if (part.optBoolean("thought")) continue
                            val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data") ?: continue
                            val mime = inline.optString("mimeType", inline.optString("mime_type"))
                            if (mime.startsWith("image/")) { found = inline.optString("data"); break }
                        }
                        if (!found.isNullOrBlank()) break
                    }
                    found
                }
                else -> obj.optJSONArray("data")?.optJSONObject(0)?.optString("b64_json")
            }
            if (encoded.isNullOrBlank()) throw StudioFailure("No image returned. The provider may have declined the prompt or the model may be unavailable.")
            if (encoded.length > MAX_RESPONSE) throw StudioFailure("Encoded image exceeds the memory limit.")
            Base64.decode(encoded, Base64.DEFAULT)
        }
        if (bytes.isEmpty() || bytes.size > MAX_IMAGE) throw StudioFailure("Image exceeds the file size limit or is empty.")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val (extension, mime) = when (bounds.outMimeType) {
            "image/png" -> "png" to "image/png"
            "image/jpeg" -> "jpg" to "image/jpeg"
            "image/webp" -> "webp" to "image/webp"
            else -> throw StudioFailure("Unsupported image returned by provider.")
        }
        if (bounds.outWidth !in 1..4096 || bounds.outHeight !in 1..4096 || bounds.outWidth.toLong() * bounds.outHeight > 16_777_216L) throw StudioFailure("Image dimensions exceed the supported limit.")
        // Validate actual decode using a sampled bitmap to avoid retaining full-size pixels.
        val sample = BitmapFactory.Options().apply { inSampleSize = 4 }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, sample) ?: throw StudioFailure("Invalid image returned by provider.")
        bitmap.recycle()
        return StudioImage(bytes, extension, mime, bounds.outWidth, bounds.outHeight)
    }
}
