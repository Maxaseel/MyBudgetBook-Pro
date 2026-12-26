package com.maxaseel.mybudgetpro.export

import android.content.Context
import android.view.View
import androidx.documentfile.provider.DocumentFile
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.model.TransactionDTO
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Streams transaction rows into an Office Open XML workbook. */
class XlsxExporter(
    account: Account,
    currencyContext: CurrencyContext,
    filter: Criterion?,
    notYetExportedP: Boolean,
    dateFormat: String,
    decimalSeparator: Char
) : AbstractExporter(account, currencyContext, filter, notYetExportedP, dateFormat, decimalSeparator, ENCODING_UTF_8) {
    override val format = ExportFormat.XLSX
    override val useCategoryOfFirstPartForParent = false
    override fun header(context: Context): String? = null
    override fun recordDelimiter(isLastLine: Boolean): String? = null

    override fun TransactionDTO.marshall(categoryPaths: Map<Long, List<String>>): String =
        buildString {
            fun appendRow(dto: TransactionDTO, splitPart: Boolean) {
                append("<row>")
                listOf(
                    if (splitPart) "-" else if (dto.splits != null) "*" else "",
                    dateFormatter.format(dto.date),
                    dto.payee.orEmpty(),
                    dto.transferAccount?.let { "[$it]" }
                        ?: dto.catId?.let { categoryPaths[it]?.joinToString(" > ") }.orEmpty(),
                    account.label
                ).forEach { append(textCell(it)) }
                append("<c t=\"n\"><v>").append(dto.amount.toPlainString()).append("</v></c>")
                listOf(
                    dto.currency, dto.comment.orEmpty(), dto.methodLabel.orEmpty(),
                    dto.status?.name.orEmpty(), dto.referenceNumber.orEmpty(),
                    dto.attachmentFileNames?.joinToString(", ").orEmpty(),
                    dto.tagList?.joinToString(", ").orEmpty()
                ).forEach { append(textCell(it)) }
                append("</row>")
                dto.splits?.forEach { appendRow(it, true) }
            }
            appendRow(this@marshall, false)
        }

    fun exportRows(context: Context, rows: File): Result<DocumentFile> =
        super.export(context, lazy { Result.success(DocumentFile.fromFile(rows)) }, false)

    override fun export(
        context: Context,
        outputStream: Lazy<Result<DocumentFile>>,
        append: Boolean
    ): Result<DocumentFile> {
        require(!append) { "A workbook cannot be appended in place" }
        val rows = File.createTempFile("xlsx-rows-", ".xml", context.cacheDir)
        return try {
            exportRows(context, rows).fold(
                onSuccess = { writeWorkbook(context, outputStream, listOf(rows)) },
                onFailure = { Result.failure(it) }
            )
        } finally {
            rows.delete()
        }
    }

    companion object {
        private fun xmlText(input: String): String = buildString {
            input.codePoints().forEach { cp ->
                when (cp) {
                    0x26 -> append("&amp;")
                    0x3c -> append("&lt;")
                    0x3e -> append("&gt;")
                    0x09, 0x0a, 0x0d -> appendCodePoint(cp)
                    in 0x20..0xd7ff, in 0xe000..0xfffd, in 0x10000..0x10ffff -> appendCodePoint(cp)
                }
            }
        }

        // Inline strings never become formulas, including text starting with "=".
        private fun textCell(text: String) =
            "<c t=\"inlineStr\"><is><t xml:space=\"preserve\">${xmlText(text)}</t></is></c>"

        fun writeWorkbook(
            context: Context,
            output: Lazy<Result<DocumentFile>>,
            rows: List<File>
        ): Result<DocumentFile> = runCatching {
            val file = output.value.getOrThrow()
            val stream = context.contentResolver.openOutputStream(file.uri, "w")
                ?: throw IOException("openOutputStream returned null")
            ZipOutputStream(stream.buffered()).use { zip ->
                fun put(name: String, content: String) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
                put("[Content_Types].xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                      <Default Extension="xml" ContentType="application/xml"/>
                      <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                      <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                    </Types>
                """.trimIndent())
                put("_rels/.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    </Relationships>
                """.trimIndent())
                put("xl/workbook.xml", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets><sheet name="Transactions" sheetId="1" r:id="rId1"/></sheets>
                    </workbook>
                """.trimIndent())
                put("xl/_rels/workbook.xml.rels", """
                    <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                    </Relationships>
                """.trimIndent())
                zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
                fun write(text: String) = zip.write(text.toByteArray(Charsets.UTF_8))
                write("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
                write("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
                if (context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) {
                    write("<sheetViews><sheetView workbookViewId=\"0\" rightToLeft=\"1\"/></sheetViews>")
                }
                write("<sheetData><row>")
                listOf(
                    R.string.split_transaction, R.string.date, R.string.payer_or_payee,
                    R.string.category, R.string.account, R.string.amount, R.string.currency,
                    R.string.notes, R.string.method, R.string.status, R.string.reference_number,
                    R.string.attachments, R.string.tags
                ).forEach { write(textCell(context.getString(it))) }
                write("</row>")
                rows.forEach { it.inputStream().use { input -> input.copyTo(zip) } }
                write("</sheetData></worksheet>")
                zip.closeEntry()
            }
            file
        }
    }
}
