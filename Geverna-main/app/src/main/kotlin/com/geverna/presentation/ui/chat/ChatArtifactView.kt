package com.geverna.presentation.ui.chat

import com.geverna.presentation.common.AuroraPanel
import android.content.ClipData
import android.util.Base64
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontFamily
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
    var showCode by remember(artifact) { mutableStateOf(false) }
    var previewHeight by remember(artifact) { mutableStateOf(320.dp) }
    val density = LocalDensity.current.density
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val diagram = remember(artifact) { if (artifact.kind == "mermaid") parseChatDiagram(artifact.source) else null }
    val validation by produceState<ArtifactValidation?>(null, artifact) {
        if (artifact.kind != "mermaid") {
            value = null
            value = withContext(Dispatchers.Default) { validateArtifact(artifact) }
        }
    }
    AuroraPanel(modifier = modifier.padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text("${artifact.kind.uppercase()} artifact", style = MaterialTheme.typography.titleMedium)
            Text("Static preview · no scripts or network", style = MaterialTheme.typography.bodySmall)
            val html = validation?.html
            if (diagram != null) ChatDiagramView(diagram)
            else if (artifact.kind == "mermaid") Text("Unsupported Mermaid syntax. Original source is available.", style = MaterialTheme.typography.bodySmall)
            else if (html != null) {
                StaticArtifactWebView(html, Modifier.fillMaxWidth().height(previewHeight)) { pixels ->
                    previewHeight = (pixels / density).coerceIn(160f, 900f).dp
                }
                validation?.warnings.orEmpty().forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                Text("Open full screen for larger pages", style = MaterialTheme.typography.labelSmall)
            } else {
                Text(validation?.reason ?: "Checking markup…", style = MaterialTheme.typography.bodySmall)
            }
            Row {
                TextButton(onClick = { showCode = false; open = true }) { Text("Preview") }
                TextButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("artifact source", artifact.source))) } }) { Text("Copy code") }
            }
            TextButton(onClick = { showCode = true; open = true }) { Text("View code") }
        }
    }
    if (open) ArtifactDialog(artifact, showCode) { open = false }
}

@Composable
private fun ArtifactDialog(artifact: ChatArtifact, initialSource: Boolean, close: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var sourceTab by remember(artifact, initialSource) { mutableStateOf(initialSource) }
    val diagram = remember(artifact) { if (artifact.kind == "mermaid") parseChatDiagram(artifact.source) else null }
    val validation by produceState<ArtifactValidation?>(null, artifact) {
        if (artifact.kind != "mermaid") {
            value = null
            value = withContext(Dispatchers.Default) { validateArtifact(artifact) }
        }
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
                TabRow(selectedTabIndex = if (sourceTab) 1 else 0) {
                    Tab(selected = !sourceTab, onClick = { sourceTab = false }, text = { Text("Preview") })
                    Tab(selected = sourceTab, onClick = { sourceTab = true }, text = { Text("Source code") })
                }
                Text("Static allowlisted markup only. External resources and scripts are blocked.", style = MaterialTheme.typography.bodySmall)
                if (sourceTab) {
                    // Bounded chunks avoid huge single Compose text layouts.
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        items(sourceChunks) { chunk ->
                            Text(chunk, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), softWrap = true)
                        }
                    }
                } else {
                    val html = sanitized
                    if (diagram != null) Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) { ChatDiagramView(diagram) }
                    else if (artifact.kind == "mermaid") Box(Modifier.weight(1f).fillMaxWidth()) { Text("Unsupported Mermaid syntax. Source code remains available.") }
                    else if (html == null) Box(Modifier.weight(1f).fillMaxWidth()) {
                        Text(validation?.reason?.let { "$it Source code remains available." } ?: "Checking markup…")
                    } else {
                        validation?.warnings.orEmpty().forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                        StaticArtifactWebView(html, Modifier.weight(1f).fillMaxWidth())
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("artifact source", artifact.source))) } }) { Text("Copy code") }
                    if (artifact.kind != "mermaid") TextButton(enabled = sanitized != null, onClick = { exporter.launch("Geverna-artifact.html") }) { Text("Export HTML") }
                }
                if (exportStatus.isNotBlank()) Text(exportStatus, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun StaticArtifactWebView(html: String, modifier: Modifier, onHeight: ((Float) -> Unit)? = null) {
    val heightCallback by rememberUpdatedState(onHeight)
    val encoded = remember(html) { Base64.encodeToString(html.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) }
    var loadError by remember(html) { mutableStateOf(false) }
    Column(modifier) {
    AndroidView(
        modifier = Modifier.fillMaxWidth().weight(1f),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.WHITE)
                settings.javaScriptEnabled = false
                settings.defaultTextEncodingName = "UTF-8"
                settings.loadsImagesAutomatically = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = false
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
                    override fun onPageFinished(view: WebView, url: String?) {
                        view.postVisualStateCallback(0L, object : WebView.VisualStateCallback() {
                            override fun onComplete(requestId: Long) {
                                if (view.isAttachedToWindow && view.contentHeight > 0) {
                                    @Suppress("DEPRECATION")
                                    heightCallback?.invoke(view.contentHeight * view.scale)
                                }
                            }
                        })
                    }
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                        if (request?.isForMainFrame == true) loadError = true
                    }
                    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                        // Only the inline document and validated inline raster images. Never read files/network.
                        if (request?.url?.scheme == "data") {
                            if (request.isForMainFrame || request.url.toString().startsWith("data:image/png;base64,") || request.url.toString().startsWith("data:image/jpeg;base64,")) return null
                        }
                        return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(byteArrayOf()))
                    }
                }
                loadData(encoded, "text/html; charset=UTF-8", "base64")
                tag = html
            }
        },
        update = { view ->
            if (view.tag != html) {
                loadError = false
                view.loadData(encoded, "text/html; charset=UTF-8", "base64")
                view.tag = html
            }
        },
        onReset = null,
        onRelease = { view -> view.stopLoading(); view.destroy() }
    )
    if (loadError) Text("Preview could not load. Source code remains available.", style = MaterialTheme.typography.bodySmall)
    }
}
