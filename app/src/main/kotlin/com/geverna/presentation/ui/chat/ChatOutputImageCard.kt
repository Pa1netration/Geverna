package com.geverna.presentation.ui.chat

import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.geverna.data.network.ChatOutputImage
import com.geverna.data.network.ChatOutputImageStore
import com.geverna.data.network.OUTPUT_IMAGE_MAX_BYTES
import com.geverna.data.network.isRasterImage
import com.geverna.data.network.isStoredImageReference
import com.geverna.data.network.safeRemoteImageReference
import com.geverna.presentation.common.AuroraPanel
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.Proxy
import java.net.UnknownHostException
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request

// No credentials, redirects, cookies, proxies or local-network destinations.
// IPv4 only, deliberately conservative for model-supplied URLs.
private val imageClient by lazy {
    OkHttpClient.Builder().proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false)
        .callTimeout(20, TimeUnit.SECONDS)
        .dns(Dns { host ->
            val addresses = Dns.SYSTEM.lookup(host)
            val public = addresses.filter { address ->
                val b = address.address.map { it.toInt() and 255 }
                address is Inet4Address && !address.isAnyLocalAddress && !address.isLoopbackAddress &&
                    !address.isLinkLocalAddress && !address.isSiteLocalAddress && !address.isMulticastAddress &&
                    b[0] !in setOf(0, 127, 192, 198, 203) && b[0] < 224 &&
                    !(b[0] == 100 && b[1] in 64..127) && !(b[0] == 169 && b[1] == 254)
            }
            if (public.isEmpty()) throw UnknownHostException("No permitted public image address")
            public
        }).build()
}

private fun downloadImage(reference: String): ByteArray {
    require(safeRemoteImageReference(reference))
    imageClient.newCall(Request.Builder().url(reference).header("Accept", "image/png,image/jpeg,image/gif,image/webp,image/bmp,image/avif").build()).execute().use { response ->
        check(response.isSuccessful)
        val body = response.body ?: error("Missing image")
        check(body.contentLength() <= OUTPUT_IMAGE_MAX_BYTES)
        val bytes = body.byteStream().use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                check(out.size() + n <= OUTPUT_IMAGE_MAX_BYTES)
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        }
        check(isRasterImage(bytes))
        return bytes
    }
}

@Composable
internal fun ChatOutputImageCard(image: ChatOutputImage, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val stored = isStoredImageReference(image.reference)
    var requested by remember(image) { mutableStateOf(false) }
    var failed by remember(image) { mutableStateOf(false) }
    var drawable by remember(image) { mutableStateOf<Drawable?>(null) }
    LaunchedEffect(image, requested) {
        if (!requested) return@LaunchedEffect
        failed = false
        drawable = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = if (stored) ChatOutputImageStore(context.cacheDir.resolve("chat-output-images")).read(image.reference) ?: error("Image cache expired") else downloadImage(image.reference)
                ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    check(w in 1..8192 && h in 1..8192 && w.toLong() * h <= 24_000_000L)
                    val scale = minOf(1.0, 1280.0 / maxOf(w, h))
                    decoder.setTargetSize(maxOf(1, (w * scale).toInt()), maxOf(1, (h * scale).toInt()))
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
                }
            }.getOrNull()
        }
        failed = drawable == null
    }
    AuroraPanel(modifier.padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(image.label, style = MaterialTheme.typography.titleSmall)
            val display = drawable
            if (display != null) {
                AndroidView(factory = { ctx -> ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 360.dp),
                    update = { view ->
                        if (view.drawable !== display) { (view.drawable as? Animatable)?.stop(); view.setImageDrawable(display); (display as? Animatable)?.start() }
                        view.contentDescription = image.label
                    }, onReset = null, onRelease = { view -> (view.drawable as? Animatable)?.stop(); view.setImageDrawable(null) })
            } else if (failed) {
                Text("Image unavailable, unsupported, too large, or expired.")
                TextButton(onClick = { requested = false; failed = false }) { Text("Retry") }
            } else if (requested) {
                CircularProgressIndicator(Modifier.size(24.dp))
            } else {
                Text(if (stored) "Image returned by the API." else "External image. Loading it contacts its host without your API credentials.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { requested = true }) { Text("View image") }
            }
        }
    }
}
