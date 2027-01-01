package com.maxaseel.mybudgetpro.io

import java.io.StringReader
import java.io.StringWriter
import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVParser
import org.apache.commons.csv.CSVPrinter
import org.apache.commons.csv.CSVRecord

/** Replace a cell while retaining the source record number used by import errors. */
internal fun replaceCsvCell(row: CSVRecord, column: Int, value: String): CSVRecord {
    val cells = row.toList().toMutableList().apply { this[column] = value }
    val format = CSVFormat.DEFAULT.withDelimiter(';')
    val output = StringWriter()
    CSVPrinter(output, format).use { it.printRecord(cells) }
    return CSVParser.builder().setReader(StringReader(output.toString())).setFormat(format)
        .setRecordNumber(row.recordNumber).get().use { it.records.single() }
}
