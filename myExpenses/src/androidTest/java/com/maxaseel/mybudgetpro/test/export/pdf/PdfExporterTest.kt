package com.maxaseel.mybudgetpro.test.export.pdf

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.documentfile.provider.DocumentFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.export.PdfExporter
import com.maxaseel.mybudgetpro.export.PdfColumn
import com.maxaseel.mybudgetpro.export.PdfHeaderStyle
import java.io.File
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfExporterTest {
    @Test
    fun pdfContainsOnlyTheSelectedColumns() {
        val context = ApplicationProvider.getApplicationContext<MyApplication>()
        val rows = File.createTempFile("pdf-private-test", ".jsonl", context.cacheDir)
        val output = File.createTempFile("pdf-private-test", ".pdf", context.cacheDir)
        try {
            rows.writeText(JSONObject().apply {
                put("date", "26/12/2026")
                put("name", "Alice")
                put("reference", "SECRET_REFERENCE")
                put("notes", "SECRET_NOTE")
                put("mainCategory", "Transport")
                put("subCategory", "Fuel")
                put("account", "Cash")
                put("amount", "-12.50")
                put("amountDisplay", "-12.50")
                put("currency", "USD")
                put("part", false)
                put("summary", true)
            }.toString() + "\n")
            PdfExporter.writePdf(context, lazy { Result.success(DocumentFile.fromFile(output)) },
                listOf(rows), false, listOf(PdfColumn.NAME, PdfColumn.AMOUNT)).getOrThrow()
            ParcelFileDescriptor.open(output, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { pdf ->
                    assertThat(pdf.pageCount).isAtLeast(1)
                    pdf.openPage(0).use { page ->
                        val textMethod = page.javaClass.methods.firstOrNull { it.name == "getTextContents" && it.parameterCount == 0 }
                        if (textMethod != null) {
                            val contents = textMethod.invoke(page) as List<*>
                            val text = contents.joinToString(" ") { item ->
                                item?.javaClass?.getMethod("getText")?.invoke(item)?.toString().orEmpty()
                            }
                            assertThat(text).contains("Alice")
                            assertThat(text).doesNotContain("SECRET_NOTE")
                            assertThat(text).doesNotContain("SECRET_REFERENCE")
                        }
                    }
                }
            }
        } finally {
            rows.delete()
            output.delete()
        }
    }

    @Test
    fun createsRenderablePdfWithArabicTextAndCategorySummary() {
        val context = ApplicationProvider.getApplicationContext<MyApplication>()
        val rows = File.createTempFile("pdf-export-test", ".jsonl", context.cacheDir)
        val output = File.createTempFile("pdf-export-test", ".pdf", context.cacheDir)
        try {
            rows.writeText(JSONObject().apply {
                put("date", "26/12/2026")
                put("name", "أحمد")
                put("reference", "123")
                put("notes", "ملاحظات عربية")
                put("mainCategory", "النقل")
                put("subCategory", "")
                put("account", "النقد")
                put("amount", "-12.50")
                put("amountDisplay", "-12.50")
                put("currency", "USD")
                put("part", false)
                put("summary", true)
            }.toString() + "\n")
            PdfExporter.writePdf(context, lazy { Result.success(DocumentFile.fromFile(output)) }, listOf(rows), true, PdfColumn.entries, headerStyle = PdfHeaderStyle(android.graphics.Color.MAGENTA, 16)).getOrThrow()
            assertThat(output.readBytes().take(4).toByteArray().toString(Charsets.US_ASCII)).isEqualTo("%PDF")
            ParcelFileDescriptor.open(output, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { pdf ->
                    assertThat(pdf.pageCount).isAtLeast(1)
                    pdf.openPage(0).use { page ->
                        val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val pixels = IntArray(bitmap.width * bitmap.height)
                        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                        assertThat(pixels.any { (it and 0x00ffffff) == 0x00ff00ff }).isTrue()
                        bitmap.recycle()
                    }
                }
            }
        } finally {
            rows.delete()
            output.delete()
        }
    }
}
