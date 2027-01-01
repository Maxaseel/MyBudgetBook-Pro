package com.maxaseel.mybudgetpro.export

import java.io.EOFException
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.Reader
import java.io.Writer
import java.util.zip.ZipOutputStream

// This XML fragment cannot occur in escaped user text or other generated cells.
internal const val XLSX_ROW_NUMBER_MARKER = "<c t=\"n\"><v>__XLSX_ROW_NUMBER__</v></c>"

internal fun writeXlsxRows(
    rows: List<File>,
    zip: ZipOutputStream,
    numbered: Boolean,
    hasTotals: Boolean,
    replacements: Map<String, String> = emptyMap()
) {
    fun input(file: File): InputStream {
        val length = if (hasTotals) XlsxTotals.contentLength(file) else file.length()
        return XlsxLimitedInputStream(file.inputStream(), length)
    }
    if (numbered || replacements.isNotEmpty()) {
        val numbering = XlsxRowNumbering(numbered, replacements)
        val writer = zip.writer(Charsets.UTF_8).buffered()
        rows.forEach { file ->
            input(file).reader(Charsets.UTF_8).use { numbering.copy(it, writer) }
        }
        writer.flush()
    } else {
        rows.forEach { file -> input(file).use { it.copyTo(zip) } }
    }
}

private class XlsxLimitedInputStream(input: InputStream, private var remaining: Long) :
    FilterInputStream(input) {
    override fun read(): Int {
        if (remaining == 0L) return -1
        val value = super.read()
        if (value < 0) throw EOFException("Truncated Excel rows")
        remaining--
        return value
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0 || remaining == 0L) return if (length == 0) 0 else -1
        val count = super.read(buffer, offset, minOf(length.toLong(), remaining).toInt())
        if (count < 0) throw EOFException("Truncated Excel rows")
        if (count > 0) remaining -= count
        return count
    }
}

/** Numbers staged rows across all accounts without loading them into memory. */
internal class XlsxRowNumbering(
    private val numbered: Boolean = true,
    private val replacements: Map<String, String> = emptyMap()
) {
    private var nextNumber = 1L

    private fun writeChunk(text: String, final: Boolean, markers: Collection<String>,
        maxMarkerLength: Int, output: Writer): String {
        val safeEnd = if (final) text.length else (text.length - maxMarkerLength + 1).coerceAtLeast(0)
        var start = 0
        while (true) {
            val match = markers.mapNotNull { marker ->
                text.indexOf(marker, start).takeIf { it >= 0 && it < safeEnd }?.let { it to marker }
            }.minByOrNull { it.first } ?: break
            output.write(text, start, match.first - start)
            output.write(if (match.second == XLSX_ROW_NUMBER_MARKER && numbered) {
                "<c t=\"n\"><v>${nextNumber++}</v></c>"
            } else replacements.getValue(match.second))
            start = match.first + match.second.length
        }
        val end = maxOf(start, safeEnd)
        output.write(text, start, end - start)
        return text.substring(end)
    }

    fun copy(input: Reader, output: Writer) {
        val buffer = CharArray(DEFAULT_BUFFER_SIZE)
        var pending = ""
        val markers = replacements.keys + if (numbered) listOf(XLSX_ROW_NUMBER_MARKER) else emptyList()
        val maxMarkerLength = markers.maxOfOrNull { it.length } ?: 1
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            pending = writeChunk(pending + String(buffer, 0, count), false, markers, maxMarkerLength, output)
        }
        writeChunk(pending, true, markers, maxMarkerLength, output)
    }
}
