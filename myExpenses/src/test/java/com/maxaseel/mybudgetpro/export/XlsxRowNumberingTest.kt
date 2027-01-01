package com.maxaseel.mybudgetpro.export

import com.google.common.truth.Truth.assertThat
import java.io.Reader
import java.io.StringReader
import java.io.StringWriter
import org.junit.Test

class XlsxRowNumberingTest {
    @Test
    fun substitutesCurrencyStylesAndNumbersAcrossSmallChunks() {
        val numbering = XlsxRowNumbering(true, mapOf("<currency-eur>" to "<style-1>",
            "<currency-usd>" to "<style-2>"))
        val source = "<row>$XLSX_ROW_NUMBER_MARKER<currency-eur><currency-usd></row>"
        val reader = object : Reader() {
            private val input = StringReader(source)
            override fun read(buffer: CharArray, offset: Int, length: Int): Int =
                input.read(buffer, offset, minOf(length, 3))
            override fun close() = input.close()
        }
        val result = StringWriter()
        reader.use { numbering.copy(it, result) }
        assertThat(result.toString()).isEqualTo(
            "<row><c t=\"n\"><v>1</v></c><style-1><style-2></row>"
        )
    }

    @Test
    fun numbersMarkersAcrossChunksAndFilesWithoutChangingOtherText() {
        val numbering = XlsxRowNumbering()
        val writer = StringWriter()
        fun copyInSmallChunks(text: String) {
            val reader = object : Reader() {
                private val source = StringReader(text)
                override fun read(buffer: CharArray, offset: Int, length: Int): Int =
                    source.read(buffer, offset, minOf(length, 3))
                override fun close() = source.close()
            }
            reader.use { numbering.copy(it, writer) }
        }
        copyInSmallChunks("<row>$XLSX_ROW_NUMBER_MARKER&lt;name&gt;</row>")
        copyInSmallChunks("<row>$XLSX_ROW_NUMBER_MARKER</row>")
        assertThat(writer.toString()).isEqualTo(
            """<row><c t="n"><v>1</v></c>&lt;name&gt;</row>""" +
                """<row><c t="n"><v>2</v></c></row>"""
        )
    }
}
