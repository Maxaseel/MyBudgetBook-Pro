package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Bundle
import androidx.core.os.BundleCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.checkSealedStatus
import com.maxaseel.mybudgetpro.db2.loadAccount
import com.maxaseel.mybudgetpro.db2.markAsExported
import com.maxaseel.mybudgetpro.export.CsvExporter
import com.maxaseel.mybudgetpro.export.HtmlExporter
import com.maxaseel.mybudgetpro.export.PdfExporter
import com.maxaseel.mybudgetpro.export.PdfHeaderStyle
import com.maxaseel.mybudgetpro.export.PdfColumn
import com.maxaseel.mybudgetpro.export.XlsxExporter
import com.maxaseel.mybudgetpro.export.XlsxColumn
import com.maxaseel.mybudgetpro.export.xlsxHasAllColumns
import com.maxaseel.mybudgetpro.export.JSONExporter
import com.maxaseel.mybudgetpro.export.QifExporter
import com.maxaseel.mybudgetpro.export.createFileFailure
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.model.canResetAfterExport
import com.maxaseel.mybudgetpro.model.shouldMarkExported
import com.maxaseel.mybudgetpro.model2.Account
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.provider.DataBaseAccount
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_EXCLUDE_FROM_TOTALS
import com.maxaseel.mybudgetpro.provider.KEY_FLAG
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_STATUS
import com.maxaseel.mybudgetpro.provider.KEY_TYPE
import com.maxaseel.mybudgetpro.provider.STATUS_EXPORTED
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import com.maxaseel.mybudgetpro.provider.filter.KEY_FILTER
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.useAndMapToList
import com.maxaseel.mybudgetpro.util.AppDirHelper
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.io.displayName

class ExportViewModel(application: Application) : ContentResolvingAndroidViewModel(application) {
    companion object {
        const val KEY_FORMAT = "format"
        const val KEY_DATE_FORMAT = "dateFormat"
        const val KEY_TIME_FORMAT = "timeFormat"
        const val KEY_ENCODING = "encoding"
        const val KEY_DECIMAL_SEPARATOR = "export_decimal_separator"
        const val KEY_NOT_YET_EXPORTED_P = "notYetExportedP"
        const val KEY_DELETE_P = "deleteP"
        const val KEY_EXPORT_HANDLE_DELETED = "export_handle_deleted"
        const val KEY_FILE_NAME = "file_name"
        const val KEY_EXPORT_DIRECTORY = "export_directory"
        const val KEY_EXPORT_PERIOD = "export_period"
        const val KEY_DELIMITER = "export_delimiter"
        const val KEY_MERGE_P = "export_merge_accounts"
        const val KEY_EXPORT_ACCOUNTS = "export_accounts"
        const val KEY_EXPORT_FILTER = "export_extra_filter"
        const val KEY_EXPORT_NEWEST_FIRST = "export_newest_first"
        const val KEY_PDF_COLUMNS = "export_pdf_columns"
        const val KEY_XLSX_COLUMNS = "export_xlsx_columns"
        const val KEY_PDF_HEADER_COLOR = "export_pdf_header_color"
        const val KEY_PDF_HEADER_SIZE = "export_pdf_header_size"

        const val EXPORT_HANDLE_DELETED_DO_NOTHING = -1
        const val EXPORT_HANDLE_DELETED_UPDATE_BALANCE = 0
        const val EXPORT_HANDLE_DELETED_CREATE_HELPER = 1

        const val PRINT_TRANSACTION_LIST = 1
        const val PRINT_BALANCE_SHEET = 2
    }

    private val _publishProgress: MutableSharedFlow<String?> = MutableSharedFlow()
    private val _result: MutableStateFlow<Pair<ExportFormat, List<DocumentFile>>?> =
        MutableStateFlow(null)
    val publishProgress: SharedFlow<String?> = _publishProgress
    val result: StateFlow<Pair<ExportFormat, List<DocumentFile>>?> = _result

    fun startExport(args: Bundle) {
        viewModelScope.launch(coroutineDispatcher) {
            val format = BundleCompat.getSerializable(args, KEY_FORMAT, ExportFormat::class.java)!!
            _result.update {
                format to buildList {
                    val application = getApplication<MyApplication>()
                    val xlsxColumns = args.getStringArray(KEY_XLSX_COLUMNS)
                        ?.map { XlsxColumn.valueOf(it) }?.distinct() ?: XlsxColumn.entries
                    val partialXlsx = format == ExportFormat.XLSX && !xlsxHasAllColumns(xlsxColumns)
                    val deleteP = args.getBoolean(KEY_DELETE_P) && canResetAfterExport(
                        format,
                        BundleCompat.getParcelable(args, KEY_EXPORT_PERIOD, Criterion::class.java) != null,
                        BundleCompat.getParcelable(args, KEY_EXPORT_FILTER, Criterion::class.java) != null ||
                            partialXlsx
                    )
                    val notYetExportedP = args.getBoolean(KEY_NOT_YET_EXPORTED_P)
                    val mergeP = args.getBoolean(KEY_MERGE_P)
                    val dateFormat = args.getString(KEY_DATE_FORMAT)!!
                    val timeFormat = args.getString(KEY_TIME_FORMAT)
                    val decimalSeparator: Char = args.getChar(KEY_DECIMAL_SEPARATOR)
                    val accountId = args.getLong(KEY_ROWID)
                    val currency = if (args.containsKey(KEY_EXPORT_ACCOUNTS)) null else args.getString(KEY_CURRENCY)
                    val encoding = args.getString(KEY_ENCODING)!!
                    val handleDelete = args.getInt(KEY_EXPORT_HANDLE_DELETED)
                    val filter = BundleCompat.getParcelable(args, KEY_FILTER, Criterion::class.java)
                    val fileName = args.getString(KEY_FILE_NAME)!!
                    val delimiter = args.getChar(KEY_DELIMITER)
                    val flag = args.getLong(KEY_FLAG, -1)
                    val type = args.getLong(KEY_TYPE, -1)
                    val pdfColumns = args.getStringArray(KEY_PDF_COLUMNS)?.map { PdfColumn.valueOf(it) }?.distinct()
                        ?: emptyList()

                    val pdfHeaderStyle = PdfHeaderStyle(
                        args.getInt(KEY_PDF_HEADER_COLOR, PdfHeaderStyle.DEFAULT_COLOR),
                        args.getInt(KEY_PDF_HEADER_SIZE, PdfHeaderStyle.DEFAULT_FONT_SIZE)
                    )

                    val explicitAccounts = args.getLongArray(KEY_EXPORT_ACCOUNTS)
                    val accountIds = if (explicitAccounts != null) {
                        explicitAccounts.distinct()
                    } else if (accountId > 0L) {
                        listOf(accountId)
                    } else {
                        var selection = "$KEY_EXCLUDE_FROM_TOTALS = 0"
                        var selectionArgs: Array<String>? = null
                        if (currency != null) {
                            selection += " AND $KEY_CURRENCY = ?"
                            selectionArgs = arrayOf(currency)
                        } else if (flag != -1L) {
                            selection += " AND $KEY_FLAG = ?"
                            selectionArgs = arrayOf(flag.toString())
                        } else if (type != -1L) {
                            selection += " AND $KEY_TYPE = ?"
                            selectionArgs = arrayOf(type.toString())
                        }
                        //noinspection Recycle
                        application.contentResolver.query(
                            TransactionProvider.ACCOUNTS_URI,
                            arrayOf(KEY_ROWID),
                            selection,
                            selectionArgs,
                            null
                        )?.useAndMapToList {
                            it.getLong(KEY_ROWID)
                        } ?: throw IOException("Cursor was null")
                    }
                    val chosenDirectory = BundleCompat.getParcelable(args, KEY_EXPORT_DIRECTORY, Uri::class.java)
                    val directory = if (chosenDirectory == null) {
                        AppDirHelper.checkAppDir(application)
                    } else {
                        runCatching {
                            DocumentFile.fromTreeUri(application, chosenDirectory)
                                ?.takeIf(AppDirHelper::isWritableDirectory)
                                ?: throw IOException(localizedContext.getString(R.string.io_error_appdir_null))
                        }
                    }
                    directory.onFailure {
                        publishProgress(it.localizedMessage ?: localizedContext.getString(R.string.io_error_appdir_null))
                    }.onSuccess { appDir ->
                        var account: Account?
                        val oneFile = accountIds.size == 1 || mergeP
                        val destDir = if (oneFile) {
                            appDir
                        } else {
                            AppDirHelper.newDirectory(appDir, fileName)
                        }
                        if (destDir != null) {
                            val successfullyExported = ArrayList<Account>()
                            val simpleDateFormat = SimpleDateFormat("yyyMMdd-HHmmss", Locale.US)
                            val now = Date()
                            var append = false
                            val mergeXlsx = format == ExportFormat.XLSX && mergeP
                            val mergePdf = (format == ExportFormat.PDF || format == ExportFormat.PDF_SUMMARY) && mergeP
                            val mergeRows = mergeXlsx || mergePdf
                            val xlsxRows = mutableListOf<File>()
                            try {
                                for (i in accountIds.indices) {
                                    account = repository.loadAccount(accountIds[i])
                                    if (account == null) continue
                                    publishProgress(account.label + " ...")
                                    try {
                                        val fileNameForAccount =
                                            if (oneFile) {
                                                fileName
                                            } else {
                                                String.format(
                                                    "%s-%s",
                                                    Utils.escapeForFileName(account.label),
                                                    simpleDateFormat.format(now)
                                                )
                                            }
                                        val exporter = when (format) {
                                            ExportFormat.CSV -> {
                                                val withAmounts = prefHandler.getBoolean(
                                                    PrefKey.CSV_EXPORT_ORIGINAL_EQUIVALENT_AMOUNTS,
                                                    false
                                                )
                                                val homeCurrencyString =
                                                    currencyContext.homeCurrencyString
                                                val withAmountHeader =
                                                    withAmounts &&
                                                        (
                                                            account.currency !=
                                                                homeCurrencyString ||
                                                                (
                                                                    mergeP &&
                                                                        (
                                                                            currency ==
                                                                                null ||
                                                                                currency !=
                                                                                homeCurrencyString
                                                                            )
                                                                    )
                                                            )
                                                val withEquivalentAmount =
                                                    withAmounts &&
                                                        account.currency != homeCurrencyString
                                                CsvExporter(
                                                    account = account,
                                                    currencyContext = currencyContext,
                                                    filter = filter,
                                                    notYetExportedP = notYetExportedP,
                                                    dateFormat = dateFormat,
                                                    decimalSeparator = decimalSeparator,
                                                    encoding = encoding,
                                                    withHeader = !append,
                                                    delimiter = delimiter,
                                                    withAccountColumn = mergeP,
                                                    splitCategoryLevels = prefHandler.getBoolean(
                                                        PrefKey.CSV_EXPORT_SPLIT_CATEGORIES,
                                                        false
                                                    ),
                                                    splitAmount = prefHandler.getBoolean(
                                                        PrefKey.CSV_EXPORT_SPLIT_AMOUNT,
                                                        true
                                                    ),
                                                    timeFormat = timeFormat,
                                                    withOriginalAmount = withAmounts,
                                                    withEquivalentAmountHeader = withAmountHeader,
                                                    withEquivalentAmount = withEquivalentAmount,
                                                    categoryPathSeparator = prefHandler.requireString(
                                                        PrefKey.CSV_EXPORT_CATEGORY_SEPARATOR,
                                                        " > "
                                                    ),
                                                    withCurrencyColumn =
                                                        (explicitAccounts?.size ?: 0) > 1 ||
                                                            (accountId == 0L && currency == null)
                                                )
                                            }

                                            ExportFormat.QIF -> QifExporter(
                                                account,
                                                currencyContext,
                                                filter,
                                                notYetExportedP,
                                                dateFormat,
                                                decimalSeparator,
                                                encoding
                                            )

                                            ExportFormat.JSON -> JSONExporter(
                                                account,
                                                currencyContext,
                                                filter,
                                                notYetExportedP,
                                                dateFormat,
                                                decimalSeparator,
                                                encoding,
                                                preamble = if (mergeP && i == 0) "[" else "",
                                                appendix = if (mergeP) if (i <
                                                    accountIds.size - 1
                                                ) {
                                                    ","
                                                } else {
                                                    "]"
                                                } else {
                                                    ""
                                                }
                                            )

                                            ExportFormat.XLSX -> XlsxExporter(
                                                account, currencyContext, filter, notYetExportedP,
                                                dateFormat, decimalSeparator, xlsxColumns
                                            )

                                            ExportFormat.PDF, ExportFormat.PDF_SUMMARY -> PdfExporter(
                                                account, currencyContext, filter, notYetExportedP,
                                                dateFormat, decimalSeparator, format == ExportFormat.PDF_SUMMARY, pdfColumns, pdfHeaderStyle
                                            )

                                            ExportFormat.HTML -> HtmlExporter(
                                                account,
                                                currencyContext,
                                                filter,
                                                notYetExportedP,
                                                dateFormat,
                                                decimalSeparator,
                                                encoding
                                            )
                                        }
                                        exporter.newestFirst = args.getBoolean(KEY_EXPORT_NEWEST_FIRST)
                                        val result = if (mergeRows) {
                                            val rows = File.createTempFile("export-rows-", ".tmp", application.cacheDir)
                                            try {
                                                (if (mergeXlsx) (exporter as XlsxExporter).exportRows(localizedContext, rows)
                                                else (exporter as PdfExporter).exportRows(localizedContext, rows))
                                                    .onSuccess { xlsxRows.add(rows) }
                                                    .onFailure { rows.delete() }
                                            } catch (error: Exception) {
                                                rows.delete()
                                                throw error
                                            }
                                        } else {
                                            exporter.export(
                                                localizedContext,
                                                lazy {
                                                    AppDirHelper.buildFile(
                                                        destDir,
                                                        "$fileNameForAccount.${format.extension}",
                                                        format.mimeType,
                                                        append
                                                    )?.let { Result.success(it) }
                                                        ?: Result.failure(createFileFailure(localizedContext, destDir, fileName))
                                                },
                                                append
                                            )
                                        }
                                        result.onSuccess {
                                            if (!mergeRows) {
                                                if (!append) add(it)
                                                publishProgress(
                                                    "..." + localizedContext.getString(
                                                        R.string.export_sdcard_success, it.displayName
                                                    )
                                                )
                                            }
                                            successfullyExported.add(account)
                                            append = mergeP
                                        }.onFailure {
                                            publishProgress("... " + it.message)
                                        }
                                    } catch (e: IOException) {
                                        publishProgress(
                                            "... " + localizedContext.getString(
                                                R.string.export_sdcard_failure,
                                                appDir.name,
                                                e.message
                                            )
                                        )
                                    }
                                }
                                if (mergeRows && xlsxRows.isNotEmpty()) {
                                    val destination = lazy {
                                            AppDirHelper.buildFile(destDir, "$fileName.${format.extension}", format.mimeType, false)
                                                ?.let { Result.success(it) }
                                                ?: Result.failure(createFileFailure(localizedContext, destDir, fileName))
                                        }
                                    (if (mergeXlsx) XlsxExporter.writeWorkbook(
                                        localizedContext, destination, xlsxRows, xlsxColumns
                                    )
                                    else PdfExporter.writePdf(localizedContext, destination, xlsxRows, format == ExportFormat.PDF_SUMMARY, pdfColumns, decimalSeparator, pdfHeaderStyle)).onSuccess {
                                        add(it)
                                        publishProgress("..." + localizedContext.getString(R.string.export_sdcard_success, it.displayName))
                                    }.onFailure {
                                        successfullyExported.clear()
                                        publishProgress("... " + it.message)
                                    }
                                }
                            } finally {
                                xlsxRows.forEach { it.delete() }
                            }
                            for (a in successfullyExported) {
                                try {
                                    if (deleteP) {
                                        val cannotResetConditions: List<Int> = if (a.isSealed) {
                                            listOf(R.string.account_closed)
                                        } else {
                                            val (sealedTransfer, sealedDebt) =
                                                repository.checkSealedStatus(a.id)
                                                    .getOrThrow()
                                            listOfNotNull(
                                                if (sealedTransfer) {
                                                    R.string.object_sealed
                                                } else {
                                                    null
                                                },
                                                if (sealedDebt) {
                                                    R.string.object_sealed_debt
                                                } else {
                                                    null
                                                }
                                            )
                                        }
                                        if (cannotResetConditions.isNotEmpty()) {
                                            publishProgress(
                                                cannotResetConditions.joinToString {
                                                    getString(it)
                                                }
                                            )
                                        } else {
                                            reset(a, filter, handleDelete, fileName)
                                        }
                                    } else if (shouldMarkExported(format) && !partialXlsx) {
                                        repository.markAsExported(a.id, filter)
                                    }
                                } catch (e: Exception) {
                                    publishProgress("ERROR: " + e.message)
                                    CrashHandler.report(e)
                                }
                            }
                        } else {
                            publishProgress(
                                "ERROR: " + createFileFailure(
                                    localizedContext,
                                    appDir,
                                    fileName
                                ).message
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun publishProgress(string: String) {
        _publishProgress.emit(string)
    }

    fun resultProcessed() {
        _result.update {
            null
        }
    }

    fun hasExported(account: DataBaseAccount) = liveData(coroutineDispatcher) {
        contentResolver.query(
            account.uriForTransactionList(extended = false),
            arrayOf("count(*)"),
            "$KEY_STATUS = $STATUS_EXPORTED",
            null,
            null
        )?.use {
            it.moveToFirst()
            emit(it.getInt(0) > 0)
        }
    }
}
