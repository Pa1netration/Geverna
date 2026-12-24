package com.geverna.presentation.ui.chat

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.geverna.R
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun MediaThumbnail(path: String, modifier: Modifier = Modifier, maxDimension: Int = 256, scale: ContentScale = ContentScale.Crop) {
    val image by produceState<ImageBitmap?>(null, path, maxDimension) {
        value = null
        value = withContext(Dispatchers.IO) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) null else {
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDimension) sample *= 2
                    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
                }
            } catch (_: Exception) { null }
        }
    }
    val name = File(path).name
    val bitmap = image
    if (bitmap != null) Image(bitmap, contentDescription = name, modifier = modifier, contentScale = scale)
    else Icon(painterResource(R.drawable.ic_image), contentDescription = name, modifier = modifier, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun MediaImageViewer(path: String, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            androidx.compose.foundation.layout.Column {
                androidx.compose.material3.TextButton(onClick = onDismiss) { androidx.compose.material3.Text("Close") }
                MediaThumbnail(path, Modifier.weight(1f).fillMaxWidth(), maxDimension = 1536, scale = ContentScale.Fit)
                androidx.compose.material3.Text(File(path).name, modifier = Modifier.padding(16.dp), maxLines = 2)
            }
        }
    }
}
