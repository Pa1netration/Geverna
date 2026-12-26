package com.geverna.presentation.ui.chat

import android.content.ClipData
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

@Composable
internal fun ChatArtifactCard(artifact: ChatArtifact, modifier: Modifier = Modifier) {
    var open by remember(artifact) { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val validation by produceState<ArtifactValidation?>(null, artifact) {
        value = withContext(Dispatchers.Default) { validateArtifact(artifact) }
    }
    OutlinedCard(modifier = modifier.padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text("${artifact.kind.uppercase()} artifact", style = MaterialTheme.typography.titleMedium)
            Text("Static preview · no scripts or network. Original code follows below.", style = MaterialTheme.typography.bodySmall)
            val html = validation?.html
            if (html != null) {
                StaticArtifactWebView(html, Modifier.fillMaxWidth().height(220.dp))
                Text("Scroll preview or open full screen", style = MaterialTheme.typography.labelSmall)
            } else {
                Text(validation?.reason ?: "Checking markup…", style = MaterialTheme.typography.bodySmall)
            }
            Row {
                TextButton(onClick = { open = true }) { Text("Open artifact") }
                TextButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("artifact source", artifact.source))) } }) { Text("Copy source") }
            }
        }
    }
    if (open) ArtifactDialog(artifact) { open = false }
}

@Composable
private fun ArtifactDialog(artifact: ChatArtifact, close: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var sourceTab by remember { mutableStateOf(false) }
    val validation by produceState<ArtifactValidation?>(null, artifact) {
        value = withContext(Dispatchers.Default) { validateArtifact(artifact) }
    }
    val sanitized = validation?.html
    var exportStatus by remember { mutableStateOf("") }
    val sourceChunks = remember(artifact) {
        // Same bounded slicing policy as long assistant answers, without Markdown interpretation.
        val parts = mutableListOf<String>()
        var start = 0
        while (start < artifact.source.length) {
            var end = minOf(start + TEXT_CHUNK_MAX_CHARS, artifact.source.length)
            var breaks = 0
            for (i in start until end) if (artifact.source[i] == '\n' && ++breaks >= TEXT_CHUNK_MAX_NEWLINES) { end = i + 1; break }
            if (end < artifact.source.length && Character.isHighSurrogate(artifact.source[end - 1]) && Character.isLowSurrogate(artifact.source[end])) end--
            parts += artifact.source.substring(start, end)
            start = end
        }
        parts
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        val html = sanitized
        if (uri != null && html != null) scope.launch {
            exportStatus = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri, "w")?.use { it.write(html.toByteArray(Charsets.UTF_8)) }
                        ?: error("No stream")
                    "Exported sanitized HTML"
                } catch (_: Exception) { "Export failed" }
            }
        }
    }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Artifact · ${artifact.kind.uppercase()}", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = close) { Text("Close") }
                }
                Row {
                    TextButton(onClick = { sourceTab = false }, enabled = sourceTab) { Text("Preview") }
                    TextButton(onClick = { sourceTab = true }, enabled = !sourceTab) { Text("Source code") }
                }
                Text("Static allowlisted markup only. External resources and scripts are blocked.", style = MaterialTheme.typography.bodySmall)
                if (sourceTab) {
                    // Bounded chunks avoid huge single Compose text layouts.
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        items(sourceChunks) { ArtifactSourceChunk(it, artifact.kind, Modifier.fillMaxWidth()) }
                    }
                } else {
                    val html = sanitized
                    if (html == null) Box(Modifier.weight(1f).fillMaxWidth()) {
                        Text(validation?.reason?.let { "$it Source code remains available." } ?: "Checking markup…")
                    } else StaticArtifactWebView(html, Modifier.weight(1f).fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("artifact source", artifact.source))) } }) { Text("Copy source") }
                    TextButton(enabled = sanitized != null, onClick = { exporter.launch("Geverna-artifact.html") }) { Text("Export HTML") }
                }
                if (exportStatus.isNotBlank()) Text(exportStatus, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun StaticArtifactWebView(html: String, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = true
                settings.blockNetworkImage = true
                settings.domStorageEnabled = false
                settings.databaseEnabled = false
                settings.setSupportMultipleWindows(false)
                settings.setGeolocationEnabled(false)
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse =
                        WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(byteArrayOf()))
                }
                loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                tag = html
            }
        },
        update = { view ->
            if (view.tag != html) {
                view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                view.tag = html
            }
        },
        onReset = null,
        onRelease = { view -> view.stopLoading(); view.destroy() }
    )
}
