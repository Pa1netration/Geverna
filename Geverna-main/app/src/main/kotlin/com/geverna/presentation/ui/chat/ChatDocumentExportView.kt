package com.geverna.presentation.ui.chat

import com.geverna.presentation.common.AuroraPanel
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/** Native A4 text PDF. Text is laid out with Android font fallback and paginated at line boundaries. */
internal fun generateTextPdf(body: String): ByteArray {
    val width = 595
    val height = 842
    val margin = 48
    val availableHeight = height - margin * 2 - 24
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 12f
        typeface = Typeface.DEFAULT
    }
    val layout = StaticLayout.Builder.obtain(body, 0, body.length, paint, width - margin * 2)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(3f, 1f)
        .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
        .setIncludePad(true)
        .build()
    val pages = mutableListOf<Pair<Int, Int>>()
    var first = 0
    while (first < layout.lineCount) {
        var end = first + 1
        val top = layout.getLineTop(first)
        require(layout.getLineTop(end) - top <= availableHeight) { "PDF contains an oversized line." }
        while (end < layout.lineCount && layout.getLineTop(end + 1) - top <= availableHeight) end++
        pages += top to layout.getLineTop(end)
        require(pages.size <= 30) { "PDF exceeds 30 pages. Request a shorter document." }
        first = end
    }
    val out = ByteArrayOutputStream()
    val pdf = PdfDocument()
    try {
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }
        pages.forEachIndexed { index, (top, bottom) ->
            val page = pdf.startPage(PdfDocument.PageInfo.Builder(width, height, index + 1).create())
            try {
                val canvas = page.canvas
                canvas.save()
                canvas.clipRect(margin.toFloat(), margin.toFloat(), (width - margin).toFloat(), (margin + bottom - top).toFloat())
                canvas.translate(margin.toFloat(), (margin - top).toFloat())
                layout.draw(canvas)
                canvas.restore()
                canvas.drawText("${index + 1} / ${pages.size}", (width - margin).toFloat(), (height - margin).toFloat(), footerPaint)
            } finally {
                pdf.finishPage(page)
            }
        }
        pdf.writeTo(out)
    } finally {
        pdf.close()
    }
    return out.toByteArray()
}

private fun prepareSharedDocument(context: Context, document: ChatDocumentExport): File {
    val root = File(context.cacheDir, "document_exports")
    require(root.isDirectory || root.mkdirs()) { "Cannot create export cache." }
    val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    root.listFiles().orEmpty().filter { it.isDirectory && it.lastModified() < cutoff }.forEach { it.deleteRecursively() }
    require(root.listFiles().orEmpty().size < 32) { "Export cache is full. Save directly or clear the app cache." }
    val bytes = generateDocumentExport(document, ::generateTextPdf)
    val folder = File(root, UUID.randomUUID().toString())
    require(folder.mkdir()) { "Cannot create export folder." }
    return try {
        File(folder, document.name).apply { writeBytes(bytes) }
    } catch (e: Exception) {
        folder.deleteRecursively()
        throw e
    }
}

@Composable
internal fun ChatDocumentExportCard(source: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val validation = remember(source) { runCatching { parseDocumentExport(source) } }
    val document = validation.getOrNull()
    var showPreview by remember(source) { mutableStateOf(false) }
    var busy by remember(source) { mutableStateOf(false) }
    var status by remember(source) { mutableStateOf("") }
    var pendingSave by rememberSaveable(source) { mutableStateOf(false) }
    var pendingBytes by remember(source) { mutableStateOf<ByteArray?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(document?.format?.mime ?: "application/octet-stream")) { uri ->
        val requested = document?.takeIf { pendingSave }
        val prepared = pendingBytes
        pendingSave = false
        pendingBytes = null
        if (uri == null || requested == null) {
            busy = false
            status = "Save cancelled."
        } else {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val bytes = prepared ?: generateDocumentExport(requested, ::generateTextPdf)
                        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("Cannot open output file.")
                    }
                    status = "Saved ${requested.name}"
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    status = "Save failed. The destination may be incomplete. ${if (e is IllegalArgumentException) e.message.orEmpty() else "Check file access."}"
                } finally {
                    busy = false
                }
            }
        }
    }
    fun openOrShare(share: Boolean) {
        val selected = document ?: return
        if (busy || pendingSave) return
        busy = true
        status = "Preparing document…"
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) { prepareSharedDocument(context, selected) }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(if (share) Intent.ACTION_SEND else Intent.ACTION_VIEW).apply {
                    if (share) {
                        type = selected.format.mime
                        putExtra(Intent.EXTRA_STREAM, uri)
                    } else setDataAndType(uri, selected.format.mime)
                    clipData = ClipData.newRawUri("Geverna document", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, if (share) "Share document" else "Open document"))
                status = "Document prepared."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = if (e is IllegalArgumentException) e.message.orEmpty() else "Could not open or share the document. Check installed apps."
            } finally {
                busy = false
            }
        }
    }
    AuroraPanel(modifier = modifier.padding(vertical = 4.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(document?.name ?: "Document artifact", style = MaterialTheme.typography.titleMedium)
            Text(
                document?.let { "${it.format.extension.uppercase()} · ${it.body.length} characters · generated on device" }
                    ?: validation.exceptionOrNull()?.message ?: "Invalid document.",
                style = MaterialTheme.typography.bodySmall
            )
            if (document != null && document.rows.isNotEmpty()) {
                Text("${document.rows.size} rows · ${document.rows.first().size} columns", style = MaterialTheme.typography.bodySmall)
            }
            Row {
                TextButton(onClick = { showPreview = true }) { Text(if (document == null) "View source" else "Preview") }
                TextButton(onClick = {
                    scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("document source", source))) }
                }) { Text("Copy source") }
            }
            if (document != null) {
                Row {
                    TextButton(enabled = !busy && !pendingSave, onClick = {
                        busy = true
                        status = "Preparing document…"
                        scope.launch {
                            try {
                                pendingBytes = withContext(Dispatchers.IO) { generateDocumentExport(document, ::generateTextPdf) }
                                pendingSave = true
                                status = "Choose a destination…"
                                saver.launch(document.name)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                pendingBytes = null
                                pendingSave = false
                                status = if (e is IllegalArgumentException) e.message.orEmpty() else "Could not prepare the file or open the picker."
                            } finally {
                                busy = false
                            }
                        }
                    }) { Text("Save") }
                    TextButton(enabled = !busy && !pendingSave, onClick = { openOrShare(false) }) { Text("Open") }
                    TextButton(enabled = !busy && !pendingSave, onClick = { openOrShare(true) }) { Text("Share") }
                }
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (showPreview) {
        val preview = document?.body ?: source
        val ends = remember(preview) { chunkEndOffsets(preview) }
        Dialog(onDismissRequest = { showPreview = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(document?.name ?: "Document source", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { showPreview = false }) { Text("Close") }
                    }
                    Text("Content preview · not the final page layout", style = MaterialTheme.typography.bodySmall)
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        items(count = ends.size, key = { it }) { index ->
                            val start = if (index == 0) 0 else ends[index - 1]
                            Text(preview.substring(start, ends[index]), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
