package com.maxaseel.mybudgetpro.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.annotation.RequiresPermission
import androidx.core.app.ActivityCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import app.cash.copper.flow.mapToOne
import app.cash.copper.flow.observeQuery
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.provider.DbUtils
import com.maxaseel.mybudgetpro.provider.INVALID_CALENDAR_ID
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNT_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_DATE
import com.maxaseel.mybudgetpro.provider.KEY_PLANID
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.PlannerUtils.Companion.checkLocalCalendar
import com.maxaseel.mybudgetpro.provider.PlannerUtils.Companion.deleteLocalCalendar
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.TransactionProvider.DUAL_URI
import com.maxaseel.mybudgetpro.provider.asSequence
import com.maxaseel.mybudgetpro.provider.filter.Operation
import com.maxaseel.mybudgetpro.util.AppDirHelper
import com.maxaseel.mybudgetpro.util.FileInfo
import com.maxaseel.mybudgetpro.util.ICurrencyFormatter
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.convAmount
import com.maxaseel.mybudgetpro.util.io.displayName

class SettingsViewModel(
    application: Application,
    val savedStateHandle: SavedStateHandle
) : ContentResolvingAndroidViewModel(application) {

    data class AppDirInfo(
        val documentFile: DocumentFile,
        val displayName: String,
        val isWriteable: Boolean,
        val isDefault: Boolean
    )

    data class DatabaseInfo(
        val sqliteVersion: String,
        val cipherVersion: String?,
        val plainDatabase: Boolean,
    )

    private val _appDirInfo: MutableLiveData<Result<AppDirInfo>> = MutableLiveData()
    val appDirInfo: LiveData<Result<AppDirInfo>> = _appDirInfo

    private val _appData: MutableLiveData<List<FileInfo>> = MutableLiveData()
    val appData: LiveData<List<FileInfo>> = _appData

    val hasStaleImages: Flow<Boolean>
        get() = contentResolver.observeQuery(
            TransactionProvider.STALE_IMAGES_URI,
            arrayOf("count(*)"),
            null,
            null,
            null,
            true
        ).mapToOne { cursor -> cursor.getInt(0) > 0 }

    fun logData() = liveData(context = coroutineContext()) {
        getApplication<MyApplication>().getExternalFilesDir(null)?.let { dir ->
            File(dir, "logs").listFiles()
                ?.filter { it.length() > 0 }
                ?.sortedByDescending { it.lastModified() }
                ?.map { it.name }
                ?.let {
                    emit(it.toTypedArray())
                }
        }
    }

    fun loadAppData() {
        viewModelScope.launch(coroutineContext()) {
            AppDirHelper.getAppDirFiles(getApplication()).onSuccess { list ->
                _appData.postValue(list)
            }
        }
    }

    private fun corruptedIdList(): LongArray? = contentResolver.call(
        DUAL_URI,
        TransactionProvider.METHOD_CHECK_CORRUPTED_DATA_987,
        null,
        null
    )?.getLongArray(TransactionProvider.KEY_RESULT)

    fun getDatabaseInfo(): LiveData<DatabaseInfo> = liveData(kotlinx.coroutines.Dispatchers.IO) {
        val bundle = try {
            contentResolver.call(DUAL_URI, TransactionProvider.METHOD_GET_DATABASE_INFO, null, null)
        } catch (failure: RuntimeException) {
            if (failure is kotlinx.coroutines.CancellationException) throw failure
            null
        }
        emit(
            DatabaseInfo(
                bundle?.getString(TransactionProvider.KEY_SQLITE_VERSION) ?: "Unknown",
                bundle?.getString(TransactionProvider.KEY_CIPHER_VERSION)?.takeIf { it.isNotBlank() },
                bundle?.getBoolean(TransactionProvider.KEY_PLAIN_DATABASE) == true,
            )
        )
    }

    fun dataCorrupted() = liveData(context = coroutineContext()) {
        corruptedIdList()?.let {
            emit(it.size)
        }
    }

    fun shouldOfferCalendarRemoval() = liveData(context = coroutineContext()) {
        val localCalendar = if (ActivityCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.READ_CALENDAR
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            contentResolver.checkLocalCalendar()
        } else {
            null
        }
        emit(
            (localCalendar != null && localCalendar != INVALID_CALENDAR_ID) &&
                (
                    localCalendar != prefHandler.requireString(
                        PrefKey.PLANNER_CALENDAR_ID,
                        INVALID_CALENDAR_ID
                    ) ||
                        repository.count(
                            TransactionProvider.TEMPLATES_URI,
                            "$KEY_PLANID IS NOT NULL"
                        ) == 0
                    )
        )
    }

    fun prettyPrintCorruptedData(currencyFormatter: ICurrencyFormatter) =
        liveData(context = coroutineContext()) {
            corruptedIdList()?.let { longs ->
                contentResolver.query(
                    TransactionProvider.EXTENDED_URI,
                    arrayOf(KEY_DATE, KEY_AMOUNT, KEY_CURRENCY, KEY_ACCOUNT_LABEL),
                    "$KEY_ROWID ${Operation.IN.getOp(longs.size)}",
                    longs.map { it.toString() }.toTypedArray(),
                    null
                )?.use { cursor ->
                    cursor.asSequence.joinToString("\n") {
                        "(${it.getString(3)}): " +
                            Utils.convDateTime(
                                it.getLong(0),
                                Utils.ensureDateFormatWithShortYear(getApplication())
                            ) + " " + currencyFormatter.convAmount(
                                it.getLong(1),
                                currencyContext[it.getString(2)]
                            )
                    }
                }?.let { emit(it) }
            }
        }

    fun loadAppDirInfo() {
        viewModelScope.launch(context = coroutineContext()) {
            _appDirInfo.postValue(
                AppDirHelper.getAppDirWithDefault(getApplication())
                    .map { (documentFile, isDefault) ->
                        AppDirInfo(
                            documentFile,
                            documentFile.displayName,
                            AppDirHelper.isWritableDirectory(documentFile),
                            isDefault
                        )
                    }
            )
        }
    }

    fun storeSetting(key: String, value: String) = liveData(context = coroutineContext()) {
        emit(
            doAndWait(
                shouldWait = { it } // in case of error we show a new snackbar, so no need to delay
            ) {
                DbUtils.storeSetting(
                    contentResolver,
                    key,
                    value
                ) != null
            }
        )
    }

    private suspend inline fun <T> doAndWait(
        delayMillis: Long = 1000,
        shouldWait: (T) -> Boolean = { true },
        block: () -> T
    ): T {
        val start = System.nanoTime()
        val result = block()
        if (shouldWait(result)) {
            delay(
                (
                    delayMillis - TimeUnit.NANOSECONDS.toMillis(
                        System.nanoTime() - start
                    )
                    ).milliseconds
            )
        }
        return result
    }

    fun deleteAppFiles(files: Array<String>) = liveData(context = coroutineContext()) {
        with(appDirInfo.value?.getOrThrow()!!.documentFile) {
            emit(
                files.sumOf {
                    findFile(it)?.delete()
                    1
                }
            )
        }
        loadAppData()
    }

    @RequiresPermission(
        allOf = [Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR]
    )
    fun deleteLocalCalendar() = liveData(context = coroutineContext()) {
        emit(contentResolver.deleteLocalCalendar())
    }
}
