package com.geverna.presentation.ui.chat

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.InputStream
import java.io.Writer

internal fun readPdfText(context: Context, input: InputStream): String {
    val bytes = readBoundedDocument(input, MAX_BINARY_DOCUMENT_BYTES)
    require(bytes.take(5).toByteArray().contentEquals("%PDF-".toByteArray())) { "Invalid PDF header." }
    PDFBoxResourceLoader.init(context.applicationContext)
    val output = DocumentText()
    var hasText = false
    PDDocument.load(bytes.inputStream(), MemoryUsageSetting.setupMixed(8L * 1024 * 1024, 32L * 1024 * 1024).setTempDir(context.cacheDir)).use { doc ->
        require(!doc.isEncrypted && doc.currentAccessPermission.canExtractContent()) { "Protected PDF is not supported." }
        require(doc.numberOfPages in 1..30) { "PDF must contain 1–30 pages." }
        val stripper = PDFTextStripper().apply { sortByPosition = true }
        for (page in 1..doc.numberOfPages) {
            output.append("\nPage $page\n")
            stripper.startPage = page
            stripper.endPage = page
            stripper.writeText(doc, object : Writer() {
                override fun write(cbuf: CharArray, off: Int, len: Int) {
                    val text = String(cbuf, off, len)
                    if (text.isNotBlank()) hasText = true
                    output.append(text)
                }
                override fun flush() {}
                override fun close() {}
            })
        }
    }
    require(hasText) { "No extractable PDF text. Scanned PDFs need OCR." }
    return output.toString()
}
