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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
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
        if (artifact.kind != "mermaid") value = withContext(Dispatchers.Default) { validateArtifact(artifact) }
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
    var sourceTab by remember { mutableStateOf(initialSource) }
    val diagram = remember(artifact) { if (artifact.kind == "mermaid") parseChatDiagram(artifact.source) else null }
    val validation by produceState<ArtifactValidation?>(null, artifact) {
        if (artifact.kind != "mermaid") value = withContext(Dispatchers.Default) { validateArtifact(artifact) }
    }
    val sanitized = validation?.html
    var exportStatus by remember { mutableStateOf("") }
    val sourceLines = remember(artifact) { artifactCodeLines(artifact.source) }
    var resetZoom by remember(artifact) { mutableIntStateOf(0) }
    val svgExport by produceState<String?>(null, artifact) {
        if (artifact.kind == "svg") value = withContext(Dispatchers.Default) { standaloneSanitizedSvg(artifact) }
    }
    val svgExporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/svg+xml")) { uri ->
        val svg = svgExport
        if (uri != null && svg != null) scope.launch {
            exportStatus = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri, "w")?.use { it.write(svg.toByteArray(Charsets.UTF_8)) }
                        ?: error("No stream")
                    "Exported sanitized SVG"
                } catch (_: Exception) { "SVG export failed" }
            }
        }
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
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Artifact Viewer", style = MaterialTheme.typography.titleLarge)
                        Text("${artifact.kind.uppercase()} · Static artifact", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = close) { Text("Close") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!sourceTab) Button(onClick = { sourceTab = false }, modifier = Modifier.weight(1f)) { Text("Preview") }
                    else OutlinedButton(onClick = { sourceTab = false }, modifier = Modifier.weight(1f)) { Text("Preview") }
                    if (sourceTab) Button(onClick = { sourceTab = true }, modifier = Modifier.weight(1f)) { Text("Source code") }
                    else OutlinedButton(onClick = { sourceTab = true }, modifier = Modifier.weight(1f)) { Text("Source code") }
                }
                if (sourceTab) {
                    Text("${artifact.source.count { it == '\n' } + 1} lines · ${artifact.source.length} characters", style = MaterialTheme.typography.labelSmall)
                    Surface(Modifier.weight(1f).fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(sourceLines) { line ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(line.number?.toString().orEmpty(), modifier = Modifier.width(48.dp).padding(end = 6.dp), textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
                                    if (line.text.isEmpty()) Spacer(Modifier.height(24.dp))
                                    else ArtifactSourceChunk(line.text, if (artifact.kind == "svg") "xml" else artifact.kind, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    val html = sanitized
                    if (diagram != null) Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) { ChatDiagramView(diagram) }
                    else if (artifact.kind == "mermaid") Box(Modifier.weight(1f).fillMaxWidth()) { Text("Unsupported Mermaid syntax. Source code remains available.") }
                    else if (html == null) Column(Modifier.weight(1f).fillMaxWidth()) {
                        if (validation == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(validation?.reason?.let { "$it Source code remains available." } ?: "Checking markup…")
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Pinch to zoom · drag to pan", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                            TextButton(onClick = { resetZoom++ }) { Text("Reset zoom") }
                        }
                        key(resetZoom) { StaticArtifactWebView(html, Modifier.weight(1f).fillMaxWidth(), zoomEnabled = true) }
                    }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("artifact source", artifact.source))); exportStatus = "Source copied" } }, modifier = Modifier.weight(1f)) { Text("Copy code") }
                    if (artifact.kind != "mermaid") Button(enabled = sanitized != null, onClick = { exporter.launch("Geverna-artifact.html") }, modifier = Modifier.weight(1f)) { Text("Export HTML") }
                }
                if (artifact.kind == "svg") OutlinedButton(enabled = svgExport != null, onClick = { svgExporter.launch("Geverna-artifact.svg") }, modifier = Modifier.fillMaxWidth()) { Text("Export SVG") }
                if (exportStatus.isNotBlank()) Text(exportStatus, style = MaterialTheme.typography.bodySmall)
                Text("Static preview · scripts and external resources blocked", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StaticArtifactWebView(html: String, modifier: Modifier, zoomEnabled: Boolean = false, onHeight: ((Float) -> Unit)? = null) {
    val heightCallback by rememberUpdatedState(onHeight)
    val encoded = remember(html) { Base64.encodeToString(html.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) }
    var loadError by remember(html) { mutableStateOf(false) }
    var loading by remember(html) { mutableStateOf(true) }
    Column(modifier) {
    if (loading && zoomEnabled) LinearProgressIndicator(Modifier.fillMaxWidth())
    AndroidView(
        modifier = Modifier.fillMaxWidth().weight(1f),
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.WHITE)
                settings.javaScriptEnabled = false
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = false
                settings.setSupportZoom(zoomEnabled)
                settings.builtInZoomControls = zoomEnabled
                settings.displayZoomControls = false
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
                                loading = false
                                if (view.isAttachedToWindow && view.contentHeight > 0) {
                                    @Suppress("DEPRECATION")
                                    heightCallback?.invoke(view.contentHeight * view.scale)
                                }
                            }
                        })
                    }
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                        if (request?.isForMainFrame == true) { loadError = true; loading = false }
                    }
                    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                        // Allow the inline document and validator-approved raster data; no external or local resource reads.
                        if (request?.isForMainFrame == true && request.url.scheme == "data") return null
                        if (request?.isForMainFrame == false && request.url.scheme == "data" && request.url.toString().let { it.startsWith("data:image/png;base64,") || it.startsWith("data:image/jpeg;base64,") || it.startsWith("data:image/webp;base64,") }) return null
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
                loading = true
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
