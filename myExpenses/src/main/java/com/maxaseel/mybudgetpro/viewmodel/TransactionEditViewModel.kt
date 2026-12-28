package com.maxaseel.mybudgetpro.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.ContentUris
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.annotation.RequiresPermission
import androidx.annotation.WorkerThread
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.content.pm.ShortcutManagerCompat.FLAG_MATCH_PINNED
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.application
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import app.cash.copper.flow.mapToList
import app.cash.copper.flow.observeQuery
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions.TYPE_SPLIT
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions.TYPE_TRANSFER
import com.maxaseel.mybudgetpro.db2.RepositoryTemplate
import com.maxaseel.mybudgetpro.db2.addAttachments
import com.maxaseel.mybudgetpro.db2.createPlan
import com.maxaseel.mybudgetpro.db2.createTemplate
import com.maxaseel.mybudgetpro.db2.createTransaction
import com.maxaseel.mybudgetpro.db2.deleteAttachments
import com.maxaseel.mybudgetpro.db2.entities.Plan
import com.maxaseel.mybudgetpro.db2.entities.Recurrence
import com.maxaseel.mybudgetpro.db2.entities.Template
import com.maxaseel.mybudgetpro.db2.getCurrencyUnitForAccount
import com.maxaseel.mybudgetpro.db2.getLastUsedOpenAccount
import com.maxaseel.mybudgetpro.db2.linkTemplateWithTransaction
import com.maxaseel.mybudgetpro.db2.loadAccount
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.db2.loadActiveTagsForAccount
import com.maxaseel.mybudgetpro.db2.extractTagId
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.util.InputMediaFolder
import com.maxaseel.mybudgetpro.util.INPUT_WATCH_TAG
import com.maxaseel.mybudgetpro.viewmodel.data.Tag
import com.maxaseel.mybudgetpro.db2.loadAttachments
import com.maxaseel.mybudgetpro.db2.loadPlan
import com.maxaseel.mybudgetpro.db2.loadTemplate
import com.maxaseel.mybudgetpro.db2.loadTransaction
import com.maxaseel.mybudgetpro.db2.requireParty
import com.maxaseel.mybudgetpro.db2.savePrice
import com.maxaseel.mybudgetpro.db2.updateNewPlanEnabled
import com.maxaseel.mybudgetpro.db2.updatePlan
import com.maxaseel.mybudgetpro.db2.updateTemplate
import com.maxaseel.mybudgetpro.db2.updateTransaction
import com.maxaseel.mybudgetpro.exception.UnknownPictureSaveException
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.model.generateUuid
import com.maxaseel.mybudgetpro.model.sort.Sort
import com.maxaseel.mybudgetpro.preference.PrefKey
import com.maxaseel.mybudgetpro.preference.enumValueOrDefault
import com.maxaseel.mybudgetpro.provider.CalendarProviderProxy
import com.maxaseel.mybudgetpro.provider.DatabaseConstants.CATEGORY_ICON
import com.maxaseel.mybudgetpro.provider.DatabaseConstants.CAT_AS_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_CATID
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_2
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_3
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_DEBT_ID
import com.maxaseel.mybudgetpro.provider.KEY_ICON
import com.maxaseel.mybudgetpro.provider.KEY_IS_PORTFOLIO
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_METHODID
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_PLANID
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.KEY_TITLE
import com.maxaseel.mybudgetpro.provider.PORTFOLIO_NONE
import com.maxaseel.mybudgetpro.provider.PlannerUtils
import com.maxaseel.mybudgetpro.provider.ProviderUtils
import com.maxaseel.mybudgetpro.provider.SPLIT_CATID
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.TransactionProvider.ACCOUNTS_FULL_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.QUERY_PARAMETER_ACCOUNT_TYPE_LIST
import com.maxaseel.mybudgetpro.provider.fileName
import com.maxaseel.mybudgetpro.provider.getLongIfExists
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.getStringIfExists
import com.maxaseel.mybudgetpro.provider.isDebugAsset
import com.maxaseel.mybudgetpro.retrofit.ExchangeRateSource
import com.maxaseel.mybudgetpro.service.PlanExecutor
import com.maxaseel.mybudgetpro.ui.DisplayParty
import com.maxaseel.mybudgetpro.util.ExchangeRateHandler
import com.maxaseel.mybudgetpro.util.ICurrencyFormatter
import com.maxaseel.mybudgetpro.util.ImageOptimizer
import com.maxaseel.mybudgetpro.util.PictureDirHelper
import com.maxaseel.mybudgetpro.util.ShortcutHelper
import com.maxaseel.mybudgetpro.util.asExtension
import com.maxaseel.mybudgetpro.util.io.FileCopyUtils
import com.maxaseel.mybudgetpro.util.io.getFileExtension
import com.maxaseel.mybudgetpro.util.io.getNameWithoutExtension
import com.maxaseel.mybudgetpro.viewmodel.data.Account
import com.maxaseel.mybudgetpro.viewmodel.data.InitialPlanData
import com.maxaseel.mybudgetpro.viewmodel.data.PaymentMethod
import com.maxaseel.mybudgetpro.viewmodel.data.PlanLoadedData
import com.maxaseel.mybudgetpro.viewmodel.data.Template as DataTemplate
import com.maxaseel.mybudgetpro.viewmodel.data.TemplateEditData
import com.maxaseel.mybudgetpro.viewmodel.data.TransactionEditData
import com.maxaseel.mybudgetpro.viewmodel.data.TransactionEditResult
import com.maxaseel.mybudgetpro.viewmodel.data.TransferEditData
import com.maxaseel.mybudgetpro.viewmodel.data.mapper.TransactionMapper

class TransactionEditViewModel(application: Application, savedStateHandle: SavedStateHandle) :
    TagHandlingViewModel(application, savedStateHandle) {

    @Inject
    lateinit var plannerUtils: PlannerUtils

    @Inject
    lateinit var exchangeRateHandler: ExchangeRateHandler

    @Inject
    lateinit var currencyFormatter: ICurrencyFormatter

    private var loadMethodJob: Job? = null

    private val _autoFillData: MutableStateFlow<AutoFillData?> = MutableStateFlow(null)
    val autoFillData: StateFlow<AutoFillData?> = _autoFillData

    private val methods = MutableLiveData<List<PaymentMethod>>()
    fun getMethods(): LiveData<List<PaymentMethod>> = methods

    val accounts: Flow<List<Account>>
        get() = contentResolver.observeQuery(
            uri = ACCOUNTS_FULL_URI,
            selection =
                "$KEY_SEALED = 0 AND $KEY_IS_PORTFOLIO = $PORTFOLIO_NONE AND $KEY_PARENTID IS NULL"
        ).mapToList {
            Account.fromCursor(it, currencyContext)
        }

    val templates: Flow<List<DataTemplate>>
        get() = contentResolver.observeQuery(
            uri = TransactionProvider.TEMPLATES_URI.buildUpon()
                .build(),
            projection = arrayOf(KEY_ROWID, KEY_TITLE),
            selection = "$KEY_PLANID is null AND $KEY_PARENTID is null AND $KEY_SEALED = 0",
            sortOrder = Sort.preferredOrderByForTemplatesWithPlans(
                prefHandler,
                Sort.USAGES,
                collate
            )
        ).mapToList { DataTemplate.fromCursor(it) }

    @RequiresPermission(
        allOf = [Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR]
    )
    fun plan(planId: Long): LiveData<PlanLoadedData?> = liveData(context = coroutineContext()) {
        emit(repository.loadPlan(planId)?.let { TransactionMapper.mapPlan(it) })
    }

    fun loadMethods(isIncome: Boolean, type: AccountType) {
        loadMethodJob?.cancel()
        loadMethodJob = viewModelScope.launch {
            contentResolver.observeQuery(
                TransactionProvider.METHODS_URI.buildUpon()
                    .appendPath(TransactionProvider.URI_SEGMENT_TYPE_FILTER)
                    .appendPath(if (isIncome) "1" else "-1")
                    .appendQueryParameter(QUERY_PARAMETER_ACCOUNT_TYPE_LIST, type.id.toString())
                    .build(),
                null,
                null,
                null,
                null,
                false
            )
                .mapToList { PaymentMethod.from(it) }
                .collect {
                    methods.postValue(it)
                }
        }
    }

    private fun maybeCreateInitialPlan(
        transaction: TransactionEditData,
        initialPlan: InitialPlanData
    ): Pair<String, Plan?> {
        val title = initialPlan.title
            ?: transaction.party?.name
            ?: transaction.categoryPath?.takeIf { it.isNotEmpty() }
            ?: transaction.comment?.takeIf { it.isNotEmpty() }
            ?: localizedContext.getString(R.string.menu_create_template)
        //noinspection MissingPermission
        return title to if (initialPlan.recurrence != Recurrence.NONE) {
            repository.createPlan(
                title,
                transaction.compileDescription(
                    localizedContext,
                    currencyFormatter,
                    initialPlan.uuid
                ),
                initialPlan.date,
                initialPlan.recurrence
            )
        } else {
            null
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun save(
        transaction: TransactionEditData,
        userSetExchangeRate: BigDecimal?
    ): Result<TransactionEditResult> {
        val originalList = originalUris.toList()
        val currentList = attachmentUris.value.toList()
        return withContext(coroutineContext()) {
            runCatching {
                doSave(transaction, userSetExchangeRate, originalList, currentList)
            }
        }
    }

    @WorkerThread
    private fun doSave(
        transaction: TransactionEditData,
        userSetExchangeRate: BigDecimal?,
        originalUrisList: List<Uri>,
        attachmentUrisList: List<Uri>
    ): TransactionEditResult {
        val transactionWithParty = transaction.copy(
            party = transaction.party?.let {
                (it.id ?: repository.requireParty(it.name))
                    ?.let { id -> DisplayParty(id, it.name) }
            }
        )
        val result = if (transactionWithParty.isTemplate) {
            saveTemplate(transactionWithParty)
        } else {
            val saved = saveTransaction(transactionWithParty)
            saved.copy(attachmentCopyFailed = !saveAttachments(transactionWithParty.id, originalUrisList, attachmentUrisList, saved))
        }

        updateTemplateShortcut(transactionWithParty)
        saveUserExchangeRate(transactionWithParty, userSetExchangeRate)
        return result
    }

    private fun saveTemplate(transaction: TransactionEditData): TransactionEditResult {
        val initialPlanId = transaction.initialPlan?.let {
            maybeCreateInitialPlan(
                transaction,
                it
            ).second?.id
        }
        val template = TransactionMapper.mapTemplate(transaction).let {
            if (initialPlanId != null) {
                it.copy(data = it.data.copy(planId = initialPlanId))
            } else {
                it
            }
        }
        val id = if (transaction.id == 0L) {
            val id = repository.createTemplate(template).id
            repository.updateNewPlanEnabled(licenceHandler)
            if (initialPlanId != null) {
                PlanExecutor.enqueueSelf(application, prefHandler, forceImmediate = true)
            }
            id
        } else {
            repository.updateTemplate(template)
            if (transaction.planId != null) {
                repository.updatePlan(
                    transaction.planId,
                    template.title,
                    transaction.compileDescription(localizedContext, currencyFormatter)
                )
            }
            transaction.id
        }
        return TransactionEditResult(
            id = id,
            amount = template.data.amount,
            initialPlanId = initialPlanId
        )
    }

    private fun saveTransaction(transaction: TransactionEditData): TransactionEditResult {
        val repositoryTransaction = TransactionMapper.mapTransaction(transaction)
        val saved = if (transaction.id == 0L) {
            repository.createTransaction(repositoryTransaction)
        } else {
            repository.updateTransaction(repositoryTransaction)
            repositoryTransaction
        }
        val initialPlanId = transaction.initialPlan
            ?.let { maybeCreateInitialPlan(transaction, it) }
            ?.also { (title, plan) ->
                val template = repository.createTemplate(
                    RepositoryTemplate.fromTransaction(
                        repositoryTransaction,
                        title,
                        transaction.initialPlan.uuid
                    ).let {
                        if (plan?.id != null) {
                            it.copy(data = it.data.copy(planId = plan.id))
                        } else {
                            it
                        }
                    }
                )
                if (plan != null) {
                    repository.linkTemplateWithTransaction(
                        template.id,
                        saved.id,
                        CalendarProviderProxy.calculateId(plan.dtStart)
                    )
                }
                repository.updateNewPlanEnabled(licenceHandler)
            }?.second?.id
        if (transaction.planInstanceId != null && transaction.originTemplate != null) {
            repository.linkTemplateWithTransaction(
                transaction.originTemplate.templateId,
                saved.id,
                transaction.planInstanceId
            )
        }
        return TransactionEditResult(
            id = saved.id,
            amount = repositoryTransaction.data.amount,
            transferPeer = saved.transferPeer?.id,
            transferAmount = repositoryTransaction.transferPeer?.amount,
            initialPlanId = initialPlanId
        )
    }

    private fun saveAttachments(
        transactionId: Long,
        originalUrisList: List<Uri>,
        attachmentUrisList: List<Uri>,
        result: TransactionEditResult
    ): Boolean {
        (originalUrisList - attachmentUrisList.toSet()).takeIf { it.isNotEmpty() }?.let {
            repository.deleteAttachments(transactionId, it)
        }
        val newAttachmentUris =
            (attachmentUrisList - originalUrisList.toSet()).map(::prepareUriForSave)
        repository.addAttachments(result.id, newAttachmentUris)
        result.transferPeer?.let {
            repository.addAttachments(it, newAttachmentUris)
        }
        val app = getApplication<MyApplication>()
        if (app.isProtected || prefHandler.encryptDatabase || InputMediaFolder.uri(app) == null) return true
        var copiesSaved = true
        newAttachmentUris.forEach { source ->
            runCatching {
                val mime = contentResolver.getType(source)
                if (mime?.startsWith("image/") == true || mime == "application/pdf") {
                    InputMediaFolder.copy(app, source, mime, source.fileName(app))
                }
            }.onFailure { copiesSaved = false }
        }
        return copiesSaved
    }

    private fun updateTemplateShortcut(transaction: TransactionEditData) {
        if (transaction.templateEditData != null && transaction.id != 0L) {
            if (
                ShortcutManagerCompat.getShortcuts(getApplication(), FLAG_MATCH_PINNED)
                    .any {
                        it.id == ShortcutHelper.idTemplate(transaction.id)
                    }
            ) {
                ShortcutManagerCompat.updateShortcuts(
                    getApplication(),
                    listOf(
                        ShortcutHelper.buildTemplateShortcut(
                            getApplication(),
                            TemplateInfo.fromTemplate(
                                transaction.id,
                                transaction.templateEditData.title,
                                transaction.templateEditData.defaultAction
                            )
                        )
                    )
                )
            }
        }
    }

    private fun saveUserExchangeRate(
        transaction: TransactionEditData,
        userSetExchangeRate: BigDecimal?
    ) {
        val date = transaction.date.toLocalDate()
        if (date <= LocalDate.now()) {
            userSetExchangeRate
                ?.takeIf { it > BigDecimal.ZERO }
                ?.let {
                    repository.savePrice(
                        currencyContext.homeCurrencyUnit,
                        transaction.amount.currencyUnit,
                        date,
                        ExchangeRateSource.User,
                        it
                    )
                }
        }
    }

    private val shouldCopyExternalUris
        get() = prefHandler.getBoolean(PrefKey.COPY_ATTACHMENT, true)

    private fun prepareUriForSave(uri: Uri): Uri {
        val pictureUriBase: String = PictureDirHelper.getPictureUriBase(false, getApplication())
        return if (uri.toString().startsWith(pictureUriBase) || uri.isDebugAsset) {
            uri
        } else {
            val pictureUriTemp = PictureDirHelper.getPictureUriBase(true, getApplication())
            val isInTempFolder = uri.toString().startsWith(pictureUriTemp)
            val isExternal = !isInTempFolder

            if (isExternal && !shouldCopyExternalUris) {
                uri
            } else {
                val result = if (contentResolver.getType(uri)?.startsWith("image") == true &&
                    prefHandler.getBoolean(PrefKey.OPTIMIZE_PICTURE, true)
                ) {
                    val format = prefHandler.enumValueOrDefault(
                        PrefKey.OPTIMIZE_PICTURE_FORMAT,
                        Bitmap.CompressFormat.WEBP
                    )

                    val homeUri = PictureDirHelper.getOutputMediaUri(
                        false,
                        getApplication(),
                        extension = format.asExtension
                    )
                    try {
                        val maxSize =
                            prefHandler.getInt(PrefKey.OPTIMIZE_PICTURE_MAX_SIZE, 1000)
                        val quality = prefHandler.getInt(PrefKey.OPTIMIZE_PICTURE_QUALITY, 80)
                            .coerceAtLeast(0).coerceAtMost(100)
                        ImageOptimizer.optimize(
                            contentResolver,
                            uri,
                            homeUri,
                            format,
                            maxSize,
                            maxSize,
                            quality
                        )
                    } catch (e: IOException) {
                        throw UnknownPictureSaveException(uri, homeUri, e)
                    }
                    homeUri
                } else {
                    val fileName = uri.fileName(getApplication())
                    val homeUri = PictureDirHelper.getOutputMediaUri(
                        false,
                        getApplication(),
                        fileName = getNameWithoutExtension(fileName),
                        extension = getFileExtension(fileName)
                    )
                    FileCopyUtils.copy(contentResolver, uri, homeUri)
                    homeUri
                }
                if (isInTempFolder) {
                    contentResolver.delete(uri, null, null)
                }
                result
            }
        }
    }

    fun loadActiveTags(id: Long) = viewModelScope.launch(coroutineContext()) {
        if (!userHasUpdatedTags) {
            val active = repository.loadActiveTagsForAccount(id).filterNot { it.label == INPUT_WATCH_TAG }
            updateTags((active + listOfNotNull(defaultGroup())).distinctBy { it.id }, false)
        }
    }

    suspend fun newTemplate(
        operationType: Int,
        parentId: Long?,
        defaultAction: Template.Action
    ): TransactionEditData? = withContext(coroutineContext()) {
        repository.getLastUsedOpenAccount()?.let {
            TransactionEditData(
                amount = Money(it.second, 0L),
                accountId = it.first,
                transferEditData = if (operationType == TYPE_TRANSFER) TransferEditData() else null,
                categoryId = if (operationType == TYPE_SPLIT) SPLIT_CATID else null,
                templateEditData = TemplateEditData(
                    defaultAction = defaultAction
                ),
                parentId = parentId,
                uuid = generateUuid()
            ).applyDefaultTransferCategory()
        }
    }

    private suspend fun ensureLoadData(
        accountId: Long,
        currencyUnit: CurrencyUnit?
    ): Pair<Long, CurrencyUnit>? = if (accountId > 0 && currencyUnit != null) {
        accountId to currencyUnit
    } else {
        withContext(coroutineContext()) {
            (
                if (accountId > 0) {
                    repository.getCurrencyUnitForAccount(accountId)?.let {
                        accountId to it
                    }
                } else {
                    val defaultId = prefHandler.getString(PrefKey.DEFAULT_TRANSACTION_ACCOUNT, "")?.toLongOrNull()
                    defaultId?.takeIf { it > 0 }?.let { repository.loadAccount(it) }
                        ?.takeIf { !it.isSealed && it.parentId == null && it.portfolioRole == PORTFOLIO_NONE }
                        ?.let { it.id to currencyContext[it.currency] }
                }
                ) ?: repository.getLastUsedOpenAccount()
        }
    }

    private fun defaultPerson(): DisplayParty? {
        if (!prefHandler.getBoolean(PrefKey.INPUT_PERSON, true)) return null
        val id = prefHandler.getString(PrefKey.DEFAULT_TRANSACTION_PERSON, "")?.toLongOrNull() ?: return null
        if (id <= 0) return null
        return contentResolver.query(
            ContentUris.withAppendedId(TransactionProvider.PAYEES_URI, id),
            arrayOf(KEY_PAYEE_NAME), "$KEY_PARENTID IS NULL", null, null
        )?.use { if (it.moveToFirst()) DisplayParty(id, it.getString(0)) else null }
    }

    private fun defaultExpenseMethod(accountId: Long): Pair<Long, String>? {
        if (!prefHandler.getBoolean(PrefKey.INPUT_PAYMENT, true)) return null
        val id = prefHandler.getString(PrefKey.DEFAULT_TRANSACTION_METHOD, "")?.toLongOrNull() ?: return null
        val typeId = repository.loadAccount(accountId)?.type?.id ?: return null
        val uri = TransactionProvider.METHODS_URI.buildUpon()
            .appendPath(TransactionProvider.URI_SEGMENT_TYPE_FILTER).appendPath("-1")
            .appendQueryParameter(QUERY_PARAMETER_ACCOUNT_TYPE_LIST, typeId.toString()).build()
        return contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            var result: Pair<Long, String>? = null
            while (cursor.moveToNext()) {
                val method = PaymentMethod.from(cursor)
                if (method.id == id) { result = method.id to method.label; break }
            }
            result
        }
    }

    private fun defaultGroup(): Tag? {
        if (!prefHandler.getBoolean(PrefKey.INPUT_GROUP, false)) return null
        val id = prefHandler.getString(PrefKey.INPUT_GROUP_DEFAULT)?.toLongOrNull() ?: return null
        return contentResolver.query(TransactionProvider.TAGS_URI,
            arrayOf(KEY_ROWID, com.maxaseel.mybudgetpro.provider.KEY_LABEL),
            "$KEY_ROWID = ? AND ${com.maxaseel.mybudgetpro.provider.KEY_LABEL} != ?",
            arrayOf(id.toString(), INPUT_WATCH_TAG), null
        )?.use { if (it.moveToFirst()) Tag(id, it.getString(1)) else null }
    }

    private fun inputClearingStatus(accountId: Long): CrStatus =
        if (prefHandler.getBoolean(PrefKey.INPUT_CLEARING, true) &&
            prefHandler.getBoolean(PrefKey.INPUT_CLEARED_DEFAULT, false) &&
            repository.loadAccount(accountId)?.type?.supportsReconciliation == true
        ) CrStatus.CLEARED else CrStatus.UNRECONCILED

    fun toggleWatch(): kotlinx.coroutines.Job = viewModelScope.launch {
        val current = tagsLiveData.value.orEmpty()
        val watched = current.firstOrNull { it.label == INPUT_WATCH_TAG }
        if (watched != null) {
            removeTag(watched)
        } else {
            val id = withContext(coroutineContext()) { repository.extractTagId(INPUT_WATCH_TAG) }
            updateTags((tagsLiveData.value.orEmpty() + Tag(id, INPUT_WATCH_TAG)).distinctBy { it.id }, true)
        }
    }

    suspend fun newTransaction(
        accountId: Long,
        currencyUnit: CurrencyUnit?,
        parentId: Long?
    ): TransactionEditData? =
        ensureLoadData(accountId, currencyUnit)?.let { (accountId, currencyUnit) ->
            withContext(coroutineContext()) {
                val person = if (parentId == null) defaultPerson() else null
                val method = if (parentId == null) defaultExpenseMethod(accountId) else null
                TransactionEditData(
                    amount = Money(currencyUnit, 0L),
                    accountId = accountId,
                    party = person,
                    methodId = method?.first,
                    methodLabel = method?.second,
                    crStatus = if (parentId == null) inputClearingStatus(accountId) else CrStatus.UNRECONCILED,
                    tags = if (parentId == null) listOfNotNull(defaultGroup()) else emptyList(),
                    parentId = parentId,
                    uuid = generateUuid()
                )
            }
        }

    suspend fun newTransfer(
        accountId: Long,
        currencyUnit: CurrencyUnit?,
        transferAccountId: Long,
        parentId: Long?
    ): TransactionEditData? =
        ensureLoadData(accountId, currencyUnit)?.let { (accountId, currencyUnit) ->
            TransactionEditData(
                amount = Money(currencyUnit, 0L),
                accountId = accountId,
                parentId = parentId,
                uuid = generateUuid(),
                crStatus = if (parentId == null) inputClearingStatus(accountId) else CrStatus.UNRECONCILED,
                tags = if (parentId == null) listOfNotNull(defaultGroup()) else emptyList(),
                transferEditData = TransferEditData(transferAccountId = transferAccountId)
            ).applyDefaultTransferCategory()
        }

    suspend fun newSplit(accountId: Long, currencyUnit: CurrencyUnit?): TransactionEditData? =
        ensureLoadData(accountId, currencyUnit)?.let { (accountId, currencyUnit) ->
            TransactionEditData(
                amount = Money(currencyUnit, 0L),
                accountId = accountId,
                categoryId = SPLIT_CATID,
                uuid = generateUuid()
            )
        }

    /**
     * as a side effect sets attachments
     */
    suspend fun read(
        rowId: Long,
        task: InstantiationTask,
        clone: Boolean,
        extras: Bundle?
    ): TransactionEditData? = withContext(context = coroutineContext()) {
        if (task == InstantiationTask.TRANSACTION) {
            val uriList = repository.loadAttachments(rowId)
            // If we clone a transaction the attachments need to be considered new for the clone in order to get saved
            if (clone) {
                addAttachmentUris(*uriList.toTypedArray())
            } else {
                originalUris = ArrayList(uriList)
            }
        }

        when (task) {
            InstantiationTask.TEMPLATE -> repository.loadTemplate(rowId, withTags = true)?.let {
                TransactionMapper.map(it, currencyContext)
            }

            InstantiationTask.TRANSACTION_FROM_TEMPLATE -> {
                val template = repository.loadTemplate(rowId, withTags = true, require = false)
                template?.instantiate(currencyContext, exchangeRateHandler)?.let {
                    TransactionMapper.map(it, currencyContext).copy(
                        originTemplate = TransactionMapper.mapTemplateEditData(template)
                    )
                }
            }

            InstantiationTask.TRANSACTION -> repository.loadTransaction(rowId, withTags = true)
                .let {
                    val withCurrentDate =
                        if (clone && prefHandler.getBoolean(
                                PrefKey.CLONE_WITH_CURRENT_DATE,
                                true
                            )
                        ) {
                            ZonedDateTime.now().toEpochSecond()
                        } else {
                            null
                        }
                    TransactionMapper.map(
                        if (clone) {
                            it.copy(
                                data = it.data.copy(
                                    id = 0L,
                                    uuid = generateUuid(),
                                    date = withCurrentDate ?: it.data.date,
                                    valueDate = withCurrentDate ?: it.data.valueDate
                                )
                            )
                        } else {
                            it
                        },
                        currencyContext
                    )
                }

            InstantiationTask.FROM_INTENT_EXTRAS ->
                ProviderUtils.buildFromExtras(repository, extras!!)

            InstantiationTask.TEMPLATE_FROM_TRANSACTION -> RepositoryTemplate.fromTransaction(
                repository.loadTransaction(rowId, withTransfer = true, withTags = true)
            ).let {
                TransactionMapper.map(it, currencyContext)
            }
        }
    }

    companion object {
        private const val KEY_ATTACHMENT_URIS = "attachmentUris"
        private const val KEY_ORIGINAL_URIS = "originalUris"
    }

    fun startAutoFill(id: Long, overridePreferences: Boolean, autoFillAccountFromExtra: Boolean) {
        val dataToLoad = buildList {
            val autoFillAccountFromPreference =
                prefHandler.getString(PrefKey.AUTO_FILL_ACCOUNT, "aggregate")
            val mayLoadAccount =
                (overridePreferences && autoFillAccountFromExtra) ||
                    (autoFillAccountFromPreference == "always") ||
                    ((autoFillAccountFromPreference == "aggregate") && autoFillAccountFromExtra)
            if (overridePreferences || prefHandler.getBoolean(PrefKey.AUTO_FILL_AMOUNT, true)) {
                add(KEY_CURRENCY)
                add(KEY_AMOUNT)
            }
            if (overridePreferences || prefHandler.getBoolean(
                    PrefKey.AUTO_FILL_CATEGORY,
                    true
                )
            ) {
                add(KEY_CATID)
                add(CAT_AS_LABEL)
                add(CATEGORY_ICON)
            }
            if (overridePreferences || prefHandler.getBoolean(
                    PrefKey.AUTO_FILL_COMMENT,
                    true
                )
            ) {
                add(KEY_COMMENT)
                add(KEY_COMMENT_2)
                add(KEY_COMMENT_3)
            }
            if (prefHandler.getBoolean(PrefKey.INPUT_PAYMENT, true) &&
                (overridePreferences || prefHandler.getBoolean(PrefKey.AUTO_FILL_METHOD, true))) {
                add(KEY_METHODID)
            }
            if (overridePreferences || prefHandler.getBoolean(PrefKey.AUTO_FILL_DEBT, true)) {
                add(KEY_DEBT_ID)
            }
            if (mayLoadAccount) {
                add(KEY_ACCOUNTID)
            }
        }
        viewModelScope.launch(coroutineContext()) {
            contentResolver.query(
                ContentUris.withAppendedId(TransactionProvider.AUTOFILL_URI, id),
                dataToLoad.toTypedArray(),
                null,
                null,
                null
            )?.use {
                if (it.moveToFirst()) {
                    _autoFillData.tryEmit(AutoFillData.fromCursor(it, currencyContext))
                }
            }
        }
    }

    fun autoFillDone() {
        _autoFillData.tryEmit(null)
    }

    private var originalUris: ArrayList<Uri>
        get() = savedStateHandle[KEY_ORIGINAL_URIS] ?: ArrayList()
        set(value) {
            savedStateHandle[KEY_ORIGINAL_URIS] = value
            addAttachmentUris(*value.toTypedArray())
        }

    val attachmentUris: StateFlow<ArrayList<Uri>> =
        savedStateHandle.getStateFlow(KEY_ATTACHMENT_URIS, ArrayList())

    fun addAttachmentUris(vararg uris: Uri) {
        savedStateHandle[KEY_ATTACHMENT_URIS] = ArrayList(
            mutableSetOf<Uri>().apply {
                addAll(attachmentUris.value)
                addAll(uris)
            }
        )
    }

    fun removeAttachmentUri(uri: Uri) {
        savedStateHandle[KEY_ATTACHMENT_URIS] = ArrayList<Uri>().apply {
            addAll(attachmentUris.value.filterNot { it == uri })
        }
    }

    data class AutoFillData(
        val catId: Long?,
        val label: String?,
        val icon: String?,
        val comment: String?,
        val amount: Money?,
        val methodId: Long?,
        val accountId: Long?,
        val debtId: Long?,
        val comment2: String? = null,
        val comment3: String? = null
    ) {
        companion object {
            fun fromCursor(cursor: Cursor, currencyContext: CurrencyContext) = AutoFillData(
                catId = cursor.getLongIfExists(KEY_CATID),
                label = cursor.getStringIfExists(KEY_LABEL),
                icon = cursor.getStringIfExists(KEY_ICON),
                comment = cursor.getStringIfExists(KEY_COMMENT),
                comment2 = cursor.getStringIfExists(KEY_COMMENT_2),
                comment3 = cursor.getStringIfExists(KEY_COMMENT_3),
                amount = cursor.getLongIfExists(KEY_AMOUNT)?.let {
                    Money(currencyContext[cursor.getString(KEY_CURRENCY)], it)
                },
                methodId = cursor.getLongIfExists(KEY_METHODID),
                accountId = cursor.getLongIfExists(KEY_ACCOUNTID),
                debtId = cursor.getLongIfExists(KEY_DEBT_ID)
            )
        }
    }

    enum class InstantiationTask {
        TRANSACTION,
        TEMPLATE,
        TRANSACTION_FROM_TEMPLATE,
        FROM_INTENT_EXTRAS,
        TEMPLATE_FROM_TRANSACTION
    }
}
