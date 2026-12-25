package com.maxaseel.mybudgetpro.viewmodel

import android.app.Application
import android.database.Cursor
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import android.os.Parcelable
import androidx.annotation.StringRes
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.BundleCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.asFlow
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.SavedStateHandleSaveableApi
import androidx.lifecycle.viewmodel.compose.saveable
import arrow.core.flatMap
import java.io.FileNotFoundException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.deleteCategory
import com.maxaseel.mybudgetpro.db2.ensureCategoryTree
import com.maxaseel.mybudgetpro.db2.mergeCategories
import com.maxaseel.mybudgetpro.db2.moveCategory
import com.maxaseel.mybudgetpro.db2.saveCategory
import com.maxaseel.mybudgetpro.export.CategoryExporter
import com.maxaseel.mybudgetpro.export.createFileFailure
import com.maxaseel.mybudgetpro.model.ExportFormat
import com.maxaseel.mybudgetpro.model.sort.Sort
import com.maxaseel.mybudgetpro.model2.CategoryExport
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider.Companion.ACCOUNTS_MINIMAL_URI_WITH_AGGREGATES
import com.maxaseel.mybudgetpro.provider.KEY_CATID
import com.maxaseel.mybudgetpro.provider.KEY_COLOR
import com.maxaseel.mybudgetpro.provider.KEY_HAS_DESCENDANTS
import com.maxaseel.mybudgetpro.provider.KEY_ICON
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_BUDGETS
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_TEMPLATES
import com.maxaseel.mybudgetpro.provider.KEY_MAPPED_TRANSACTIONS
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_TYPE
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.TABLE_BUDGETS
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.TransactionProvider.BUDGETS_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.CATEGORIES_URI
import com.maxaseel.mybudgetpro.provider.filter.AndCriterion
import com.maxaseel.mybudgetpro.provider.filter.CategoryCriterion
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import com.maxaseel.mybudgetpro.provider.filter.FilterPersistence
import com.maxaseel.mybudgetpro.provider.filter.KEY_FILTER
import com.maxaseel.mybudgetpro.provider.filter.NotCriterion
import com.maxaseel.mybudgetpro.provider.filter.Operation
import com.maxaseel.mybudgetpro.provider.filter.OrCriterion
import com.maxaseel.mybudgetpro.provider.getIntOrNull
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getLongOrNull
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.getStringOrNull
import com.maxaseel.mybudgetpro.sync.GenericAccountService
import com.maxaseel.mybudgetpro.util.AppDirHelper
import com.maxaseel.mybudgetpro.util.Utils
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.failure
import com.maxaseel.mybudgetpro.util.io.displayName
import com.maxaseel.mybudgetpro.util.replace
import com.maxaseel.mybudgetpro.util.safeMessage
import com.maxaseel.mybudgetpro.viewmodel.data.Category
import timber.log.Timber

class ManageCategoriesViewModel(application: Application, savedStateHandle: SavedStateHandle) :
    CategoryViewModel(application, savedStateHandle) {

    sealed class DialogState : Parcelable

    @Parcelize
    data object NoShow : DialogState()

    @Parcelize
    data class Edit(
        val category: Category? = null,
        val parent: Category? = null,
        val saving: Boolean = false,
        val error: Boolean = false
    ) : DialogState() {
        val isNew: Boolean
            get() = category == null || category.id == 0L
    }

    @Parcelize
    data class Merge(
        val categories: List<Category>,
        val saving: Boolean = false
    ) : DialogState()

    sealed class DeleteResult {
        class OperationPending(
            val categories: List<Category>,
            val mappedToBudgets: Int,
            val hasDescendants: Int
        ) : DeleteResult()

        class OperationComplete(
            val deleted: Int,
            val mappedToTransactions: Int,
            val mappedToTemplates: Int
        ) : DeleteResult()
    }

    @OptIn(SavedStateHandleSaveableApi::class)
    var dialogState: DialogState by savedStateHandle.saveable { mutableStateOf(NoShow) }

    private val _mergeResult: MutableStateFlow<Unit?> = MutableStateFlow(null)
    private val _deleteResult: MutableStateFlow<Result<DeleteResult>?> = MutableStateFlow(null)
    private val _moveResult: MutableStateFlow<Boolean?> = MutableStateFlow(null)
    private val _importResult: MutableStateFlow<Pair<Int, Int>?> = MutableStateFlow(null)
    private val _exportResult: MutableStateFlow<Result<Pair<Uri, String>>?> = MutableStateFlow(null)
    val deleteResult: StateFlow<Result<DeleteResult>?> = _deleteResult.asStateFlow()
    val moveResult: StateFlow<Boolean?> = _moveResult.asStateFlow()
    val importResult: StateFlow<Pair<Int, Int>?> = _importResult.asStateFlow()
    val exportResult: StateFlow<Result<Pair<Uri, String>>?> = _exportResult.asStateFlow()
    val mergeResult: Flow<Unit?> = _mergeResult.asStateFlow()

    val defaultSort = Sort.USAGES
    val sortOrder = MutableStateFlow(defaultSort)
    fun setSortOrder(sort: Sort) {
        sortOrder.value = sort
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val categoryTree = combine(
        typeFilterLiveData.asFlow(),
        savedStateHandle.getLiveData(KEY_FILTER, "").asFlow(),
        sortOrder
    ) { type, filter, sort ->
        Timber.d("new emission: $type/$filter/$sort")
        Triple(type, filter, sort)
    }.flatMapLatest { (type, filter, sortOrder) ->
        val (selection, selectionArgs) = joinQueryAndAccountFilter(
            null,
            savedStateHandle,
            KEY_CATID,
            "_Tree_"
        )
        val normalizedFilter = Utils.normalize(filter)
        categoryTree(
            selection = selection,
            selectionArgs = selectionArgs?.let { it + it } ?: emptyArray(),
            sortOrder = sortOrder.toOrderByWithDefault(defaultSort, collate),
            queryParameter = type?.let { mapOf(KEY_TYPE to type.toString()) } ?: emptyMap(),
            projection = null,
            keepCriterion = if (normalizedFilter.isNullOrEmpty()) {
                null
            } else {
                { Utils.normalize(it.label)?.contains(normalizedFilter) == true }
            },
            withColors = false
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribedWithTimeout, LoadingState.Loading)

    val categoryTreeForSelect: Flow<LoadingState> by lazy {
        categoryTree(sortOrder = sortOrder.value.toOrderByWithDefault(defaultSort, collate))
    }

    fun saveCategory(label: String, icon: String?, typeFlags: Byte, parentId: Long? = null) {
        viewModelScope.launch(context = coroutineContext()) {
            (dialogState as? Edit)?.takeIf { !it.saving }?.let { edit ->
                val category = com.maxaseel.mybudgetpro.model2.Category(
                    id = edit.category?.id?.takeIf { it != 0L },
                    label = label,
                    icon = icon,
                    parentId = parentId,
                    type = typeFlags
                )
                dialogState = edit.copy(saving = true)
                dialogState = if (repository.saveCategory(category) == null) {
                    edit.copy(error = true)
                } else {
                    NoShow
                }
            }
        }
    }

    fun mergeCategories(keepIndex: Int) {
        viewModelScope.launch(context = coroutineContext()) {
            (dialogState as? Merge)?.takeIf { !it.saving }?.let { merge ->
                dialogState = merge.copy(saving = true)
                val idList = merge.categories.map { it.id }.toMutableList()
                val kept = idList.removeAt(keepIndex)
                repository.mergeCategories(idList, kept)
                updateCategoryFilters(idList.toSet(), kept)
                updateCategoryBudgets(idList.toSet(), kept)
                dialogState = NoShow
                _mergeResult.update { }
            }
        }
    }

    private suspend fun updateCategoryFilters(old: Set<Long>, new: Long) {
        contentResolver.query(ACCOUNTS_MINIMAL_URI_WITH_AGGREGATES, null, null, null, null)
            ?.use { cursor ->
                updateFilterHelper(old, new, cursor, MyExpensesViewModel::prefNameForCriteria)
            }
    }

    private suspend fun updateCategoryBudgets(old: Set<Long>, new: Long) {
        contentResolver.query(
            BUDGETS_URI,
            arrayOf("$TABLE_BUDGETS.$KEY_ROWID"),
            null,
            null,
            null
        )?.use { cursor ->
            updateFilterHelper(old, new, cursor, BudgetViewModel::prefNameForCriteria)
        }
    }

    private suspend fun updateFilterHelper(
        old: Set<Long>,
        new: Long,
        cursor: Cursor,
        prefNameCreator: (Long) -> String
    ) {
        cursor.moveToFirst()
        while (!cursor.isAfterLast) {
            val id = cursor.getLong(KEY_ROWID)
            val filterKey = prefNameCreator(id)
            val filterPersistence = FilterPersistence(dataStore, filterKey)
            filterPersistence.getValue()?.let {
                val newValue = updateCriterion(it, old, new)
                if (newValue != it) {
                    Timber.i("updating categories in filter %s: %s -> %s", filterKey, it, newValue)
                    filterPersistence.persist(newValue)
                }
            }
            cursor.moveToNext()
        }
    }

    private fun updateCriterion(
        criterion: Criterion,
        old: Set<Long>,
        new: Long
    ): Criterion = when (criterion) {
        is CategoryCriterion -> {
            val oldSet = criterion.values.toSet()
            val newSet: Set<Long> = oldSet.replace(old, new)
            if (oldSet != newSet) {
                val labelList = mutableListOf<String>()
                contentResolver.query(
                    CATEGORIES_URI,
                    arrayOf(KEY_LABEL),
                    "$KEY_ROWID IN (${newSet.joinToString()})",
                    null,
                    null
                )?.use {
                    it.moveToFirst()
                    while (!it.isAfterLast) {
                        labelList.add(it.getString(0))
                        it.moveToNext()
                    }
                }
                CategoryCriterion(
                    labelList.joinToString(","),
                    *newSet.toLongArray()
                )
            } else {
                criterion
            }
        }

        is NotCriterion -> NotCriterion(updateCriterion(criterion.criterion, old, new))

        is AndCriterion -> AndCriterion(
            criterion.criteria.map { updateCriterion(it, old, new) }
                .toSet()
        )

        is OrCriterion -> OrCriterion(
            criterion.criteria.map { updateCriterion(it, old, new) }
                .toSet()
        )

        else -> criterion
    }

    fun deleteCategories(categories: List<Category>) {
        viewModelScope.launch(context = coroutineContext()) {
            mappedObjectQuery(
                arrayOf(KEY_MAPPED_BUDGETS, KEY_HAS_DESCENDANTS),
                categories.map { it.id },
                true
            )?.use { cursor ->
                cursor.moveToFirst()
                val mappedBudgets = cursor.getInt(0)
                val hasDescendants = cursor.getInt(1)
                _deleteResult.update {
                    Result.success(
                        DeleteResult.OperationPending(
                            categories,
                            mappedBudgets,
                            hasDescendants
                        )
                    )
                }
            }
        }
    }

    fun deleteCategoriesDo(ids: List<Long>) {
        viewModelScope.launch(context = coroutineContext()) {
            _deleteResult.update {
                try {
                    mappedObjectQuery(
                        arrayOf(KEY_ROWID, KEY_MAPPED_TRANSACTIONS, KEY_MAPPED_TEMPLATES),
                        ids,
                        false
                    ).use { cursor ->
                        if (cursor == null) {
                            failure(R.string.db_error_cursor_null)
                        } else {
                            var deleted = 0
                            var mappedToTransaction = 0
                            var mappedToTemplate = 0
                            if (cursor.moveToFirst()) {
                                while (!cursor.isAfterLast) {
                                    var deletable = true
                                    if (cursor.getInt(1) > 0) {
                                        deletable = false
                                        mappedToTransaction++
                                    }
                                    if (cursor.getInt(2) > 0) {
                                        deletable = false
                                        mappedToTemplate++
                                    }
                                    if (deletable) {
                                        if (repository.deleteCategory(cursor.getLong(0))) {
                                            deleted++
                                        }
                                    }
                                    cursor.moveToNext()
                                }
                                Result.success(
                                    DeleteResult.OperationComplete(
                                        deleted,
                                        mappedToTransaction,
                                        mappedToTemplate
                                    )
                                )
                            } else {
                                failure(R.string.db_error_cursor_empty)
                            }
                        }
                    }
                } catch (e: SQLiteConstraintException) {
                    CrashHandler.reportWithDbSchema(contentResolver, e)
                    Result.failure(e)
                }
            }
        }
    }

    private fun mappedObjectQuery(projection: Array<String>, ids: List<Long>, aggregate: Boolean) =
        contentResolver.query(
            CATEGORIES_URI.buildUpon()
                .appendQueryParameter(
                    TransactionProvider.QUERY_PARAMETER_MAPPED_OBJECTS,
                    if (aggregate) "2" else "1"
                )
                .build(),
            projection,
            "$KEY_ROWID ${Operation.IN.getOp(ids.size)}",
            ids.map { it.toString() }.toTypedArray(),
            null
        )

    private fun <T> failure(
        @StringRes resId: Int,
        vararg formatArgs: Any?
    ) = Result.failure<T>(getApplication(), resId, formatArgs)

    fun moveCategory(source: Long, target: Long?) {
        viewModelScope.launch(context = coroutineContext()) {
            _moveResult.update {
                repository.moveCategory(source, target)
            }
        }
    }

    fun importCats() {
        viewModelScope.launch(context = coroutineContext()) {
            _importResult.update {
                contentResolver.call(
                    TransactionProvider.DUAL_URI,
                    TransactionProvider.METHOD_SETUP_CATEGORIES,
                    null,
                    null
                )?.getSerializable(TransactionProvider.KEY_RESULT) as? Pair<Int, Int> ?: (0 to 0)
            }
        }
    }

    fun exportCats(encoding: String) {
        viewModelScope.launch(context = coroutineContext()) {
            val context = getApplication<MyApplication>()
            val fileName = "categories"
            _exportResult.update {
                AppDirHelper.getAppDir(context).mapCatching { destDir ->
                    CategoryExporter.export(
                        getApplication(),
                        encoding,
                        lazy {
                            AppDirHelper.timeStampedFile(
                                destDir,
                                fileName,
                                ExportFormat.QIF.mimeType,
                                "qif"
                            )?.let {
                                Result.success(it)
                            } ?: Result.failure(createFileFailure(context, destDir, fileName))
                        }
                    ).getOrThrow()
                }.mapCatching {
                    it.uri to it.displayName
                }
            }
        }
    }

    override fun messageShown() {
        super.messageShown()
        _deleteResult.update { null }
        _moveResult.update { null }
        _importResult.update { null }
        _mergeResult.update { null }
        _exportResult.update { null }
    }

    fun checkImportableCategories(): LiveData<Category> = liveData(context = coroutineContext()) {
        contentResolver.call(
            TransactionProvider.DUAL_URI,
            TransactionProvider.METHOD_SETUP_CATEGORIES_DRY_RUN,
            null,
            null
        )!!.let {
            emit(
                BundleCompat.getParcelable(
                    it,
                    TransactionProvider.KEY_RESULT,
                    Category::class.java
                )!!
            )
        }
    }

    fun syncCatsExport(accountName: String) {
        viewModelScope.launch(context = coroutineContext()) {
            GenericAccountService.getSyncBackendProvider(localizedContext, accountName)
                .mapCatching { backend ->
                    contentResolver.query(
                        BaseTransactionProvider.CATEGORY_TREE_URI,
                        null,
                        null,
                        null,
                        null
                    )?.use {
                        fun ingest(
                            cursor: Cursor,
                            parentId: Long?
                        ): List<CategoryExport> =
                            buildList {
                                while (!cursor.isAfterLast) {
                                    val nextId = cursor.getLong(KEY_ROWID)
                                    val nextParent = cursor.getLongOrNull(KEY_PARENTID)
                                    val nextLabel = cursor.getString(KEY_LABEL)
                                    val nextColor = cursor.getIntOrNull(KEY_COLOR)
                                    val nextIcon = cursor.getStringOrNull(KEY_ICON)
                                    val nextUuid = cursor.getString(KEY_UUID)
                                    val nextType =
                                        if (parentId ==
                                            null
                                        ) {
                                            cursor.getIntOrNull(KEY_TYPE)
                                        } else {
                                            null
                                        }
                                    if (nextParent == parentId) {
                                        cursor.moveToNext()
                                        add(
                                            CategoryExport(
                                                nextUuid,
                                                nextLabel,
                                                nextIcon,
                                                nextColor,
                                                nextType,
                                                ingest(cursor, nextId)
                                            )
                                        )
                                    } else {
                                        return@buildList
                                    }
                                }
                            }
                        if (it.moveToFirst()) {
                            ingest(it, null)
                        } else {
                            null
                        }
                    }?.let {
                        "${backend.writeCategories(it)} -> $accountName"
                    }
                }.fold(
                    onSuccess = { it },
                    onFailure = {
                        CrashHandler.report(it)
                        getString(R.string.write_fail_reason_cannot_write) + ": " + it.message
                    }
                )?.let(::publishSyncResult)
        }
    }

    fun syncCatsImport(accountName: String) {
        viewModelScope.launch(context = coroutineContext()) {
            GenericAccountService.getSyncBackendProvider(getApplication(), accountName)
                .flatMap { it.categories }
                .fold(
                    onSuccess = { list ->
                        try {
                            "Imported ${list.sumOf {
                                repository.ensureCategoryTree(it)
                            }} categories"
                        } catch (e: Exception) {
                            e.safeMessage
                        }
                    },
                    onFailure = {
                        if (it !is FileNotFoundException) {
                            CrashHandler.report(it)
                        }
                        it.safeMessage
                    }
                ).let(::publishSyncResult)
        }
    }
}
