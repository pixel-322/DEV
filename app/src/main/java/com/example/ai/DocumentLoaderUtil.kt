package com.example.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

const val MIME_PDF = "application/pdf"
const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
const val MIME_PPTX = "application/vnd.openxmlformats-officedocument.presentationml.presentation"

val SUPPORTED_DOCUMENT_MIME_TYPES = arrayOf(MIME_PDF, MIME_DOCX, MIME_XLSX, MIME_PPTX)

private const val MAX_DOCUMENT_BYTES = 15 * 1024 * 1024 // Keep safely under 20MB inline limit
private const val MAX_EXTRACTED_CHARS = 45_000

data class PreparedDocument(
    val displayName: String,
    val mimeType: String,
    val typeBadge: String,
    val pdfBytes: ByteArray?,
    val extractedText: String?,
    val sizeBytes: Long
) {
    val isPdf: Boolean get() = mimeType == MIME_PDF
}

sealed interface DocumentLoadResult {
    data class Success(val document: PreparedDocument) : DocumentLoadResult
    data class Error(val message: String) : DocumentLoadResult
}

object DocumentLoaderUtil {

    suspend fun loadDocument(context: Context, uri: Uri): DocumentLoadResult = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val (name, reportedSize) = queryDisplayNameAndSize(context, uri)
            val rawMime = resolver.getType(uri).orEmpty().ifBlank { inferMimeFromName(name) }
            val mimeType = normalizeMimeType(rawMime, name)
                ?: return@withContext DocumentLoadResult.Error("Unsupported file type. Pick a PDF, Word, Excel, or PowerPoint file.")

            if (reportedSize > MAX_DOCUMENT_BYTES) {
                return@withContext DocumentLoadResult.Error("File exceeds the 15 MB limit.")
            }

            val bytes = resolver.openInputStream(uri)?.use { input ->
                val data = input.readBytes()
                if (data.size > MAX_DOCUMENT_BYTES) {
                    return@withContext DocumentLoadResult.Error("File exceeds the 15 MB limit.")
                }
                data
            } ?: return@withContext DocumentLoadResult.Error("Could not read the selected file.")

            val badge = when (mimeType) {
                MIME_PDF -> "PDF"
                MIME_DOCX -> "DOCX"
                MIME_XLSX -> "XLSX"
                MIME_PPTX -> "PPTX"
                else -> "FILE"
            }

            if (mimeType == MIME_PDF) {
                DocumentLoadResult.Success(
                    PreparedDocument(
                        displayName = name,
                        mimeType = mimeType,
                        typeBadge = badge,
                        pdfBytes = bytes,
                        extractedText = null,
                        sizeBytes = bytes.size.toLong()
                    )
                )
            } else {
                val extracted = extractOfficeXmlText(bytes, mimeType)
                if (extracted.isBlank()) {
                    return@withContext DocumentLoadResult.Error("No readable text found inside $name.")
                }
                DocumentLoadResult.Success(
                    PreparedDocument(
                        displayName = name,
                        mimeType = mimeType,
                        typeBadge = badge,
                        pdfBytes = null,
                        extractedText = extracted.take(MAX_EXTRACTED_CHARS),
                        sizeBytes = bytes.size.toLong()
                    )
                )
            }
        } catch (e: Exception) {
            DocumentLoadResult.Error(e.localizedMessage ?: "Failed to load document.")
        }
    }

    private fun queryDisplayNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
        var name = "document"
        var size = -1L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx)?.ifBlank { name } ?: name
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        return name to size
    }

    private fun inferMimeFromName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> MIME_PDF
        "docx" -> MIME_DOCX
        "xlsx" -> MIME_XLSX
        "pptx" -> MIME_PPTX
        else -> ""
    }

    private fun normalizeMimeType(mime: String, name: String): String? = when {
        mime == MIME_PDF || name.endsWith(".pdf", ignoreCase = true) -> MIME_PDF
        mime == MIME_DOCX || name.endsWith(".docx", ignoreCase = true) -> MIME_DOCX
        mime == MIME_XLSX || name.endsWith(".xlsx", ignoreCase = true) -> MIME_XLSX
        mime == MIME_PPTX || name.endsWith(".pptx", ignoreCase = true) -> MIME_PPTX
        else -> null
    }

    private fun extractOfficeXmlText(bytes: ByteArray, mimeType: String): String {
        val entries = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val path = entry.name
                val relevant = when (mimeType) {
                    MIME_DOCX -> path == "word/document.xml" || path.startsWith("word/header") || path.startsWith("word/footer")
                    MIME_XLSX -> path == "xl/sharedStrings.xml" || (path.startsWith("xl/worksheets/sheet") && path.endsWith(".xml"))
                    MIME_PPTX -> path.startsWith("ppt/slides/slide") && path.endsWith(".xml")
                    else -> false
                }
                if (relevant && !entry.isDirectory) {
                    entries[path] = zis.readBytes().toString(Charsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val tagRegex = Regex("<[^>]+>")
        val wsRegex = Regex("\\s+")
        val result = StringBuilder()

        when (mimeType) {
            MIME_DOCX -> {
                val xml = entries["word/document.xml"].orEmpty()
                val paragraphs = xml.split("</w:p>")
                paragraphs.forEach { p ->
                    val cleaned = decodeXmlEntities(tagRegex.replace(p, " ")).replace(wsRegex, " ").trim()
                    if (cleaned.isNotEmpty()) result.appendLine(cleaned)
                }
            }
            MIME_XLSX -> {
                val sharedStrings = mutableListOf<String>()
                entries["xl/sharedStrings.xml"]?.let { ssXml ->
                    Regex("<si[^>]*>(.*?)</si>", RegexOption.DOT_MATCHES_ALL).findAll(ssXml).forEach { m ->
                        val text = decodeXmlEntities(tagRegex.replace(m.groupValues[1], "")).replace(wsRegex, " ").trim()
                        sharedStrings.add(text)
                    }
                }
                val sheets = entries.filterKeys { it.startsWith("xl/worksheets/sheet") }
                    .toList()
                    .sortedBy { (k, _) ->
                        k.substringAfter("sheet").substringBefore(".xml").toIntOrNull() ?: Int.MAX_VALUE
                    }
                val sharedStringAttrRegex = Regex("""\bt\s*=\s*["']s["']""")
                val valRegex = Regex("<v>(.*?)</v>", RegexOption.DOT_MATCHES_ALL)
                val inlineTextRegex = Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
                sheets.forEach { (sheetPath, sheetXml) ->
                    result.appendLine("--- ${sheetPath.substringAfterLast('/').removeSuffix(".xml")} ---")
                    Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL).findAll(sheetXml).forEach { rowMatch ->
                        val cells = Regex("<c([^>]*)>(.*?)</c>", RegexOption.DOT_MATCHES_ALL)
                            .findAll(rowMatch.groupValues[1])
                            .mapNotNull { cellMatch ->
                                val attrs = cellMatch.groupValues[1]
                                val body = cellMatch.groupValues[2]
                                val valMatch = valRegex.find(body)?.groupValues?.get(1)
                                    ?: inlineTextRegex.find(body)?.groupValues?.get(1)
                                    ?: return@mapNotNull null
                                if (sharedStringAttrRegex.containsMatchIn(attrs)) {
                                    val idx = valMatch.trim().toIntOrNull()
                                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else valMatch
                                } else {
                                    decodeXmlEntities(valMatch)
                                }
                            }
                            .toList()
                        if (cells.isNotEmpty()) result.appendLine(cells.joinToString(" | "))
                    }
                }
            }
            MIME_PPTX -> {
                val slides = entries.filterKeys { it.startsWith("ppt/slides/slide") }
                    .toList()
                    .sortedBy { (k, _) -> k.substringAfter("slide").substringBefore(".xml").toIntOrNull() ?: 999 }
                slides.forEachIndexed { idx, (_, slideXml) ->
                    val slideText = Regex("<a:t[^>]*>(.*?)</a:t>", RegexOption.DOT_MATCHES_ALL)
                        .findAll(slideXml)
                        .map { decodeXmlEntities(it.groupValues[1]).trim() }
                        .filter { it.isNotEmpty() }
                        .joinToString(" ")
                    if (slideText.isNotBlank()) {
                        result.appendLine("Slide ${idx + 1}: $slideText")
                    }
                }
            }
        }
        return result.toString().trim()
    }

    private fun decodeXmlEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
}
