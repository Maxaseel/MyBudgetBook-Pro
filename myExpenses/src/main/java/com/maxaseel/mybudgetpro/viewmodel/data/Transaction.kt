package com.maxaseel.mybudgetpro.viewmodel.data

import android.annotation.SuppressLint
import android.content.Context
import android.database.Cursor
import java.time.ZonedDateTime
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.db2.FLAG_NEUTRAL
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.db2.entities.prettyTimeInfo
import com.maxaseel.mybudgetpro.db2.loadTagsForTransaction
import com.maxaseel.mybudgetpro.db2.loadTemplate
import com.maxaseel.mybudgetpro.db2.localizedLabelForPaymentMethod
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider.Companion.DEBT_LABEL_EXPRESSION
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider.Companion.KEY_DEBT_LABEL
import com.maxaseel.mybudgetpro.provider.DatabaseConstants.TRANSFER_CURRENCY
import com.maxaseel.mybudgetpro.provider.DbUtils.typeWithFallBack
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNT_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNT_TYPE
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT_HOME_EQUIVALENT
import com.maxaseel.mybudgetpro.provider.KEY_CATID
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_2
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_3
import com.maxaseel.mybudgetpro.provider.KEY_CR_STATUS
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_DATE
import com.maxaseel.mybudgetpro.provider.KEY_EXCHANGE_RATE
import com.maxaseel.mybudgetpro.provider.KEY_IBAN
import com.maxaseel.mybudgetpro.provider.KEY_ICON
import com.maxaseel.mybudgetpro.provider.KEY_IS_PORTFOLIO
import com.maxaseel.mybudgetpro.provider.KEY_METHODID
import com.maxaseel.mybudgetpro.provider.KEY_METHOD_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ORIGINAL_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_ORIGINAL_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_PATH
import com.maxaseel.mybudgetpro.provider.KEY_PAYEEID
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_REFERENCE_NUMBER
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.KEY_SHORT_NAME
import com.maxaseel.mybudgetpro.provider.KEY_STATUS
import com.maxaseel.mybudgetpro.provider.KEY_TEMPLATEID
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_ACCOUNT
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_ACCOUNT_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_PEER
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_PEER_IS_ARCHIVED
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_PEER_IS_PORTFOLIO
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_PEER_PARENT
import com.maxaseel.mybudgetpro.provider.KEY_TYPE
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.KEY_VALUE_DATE
import com.maxaseel.mybudgetpro.provider.SPLIT_CATID
import com.maxaseel.mybudgetpro.provider.STATUS_ARCHIVE
import com.maxaseel.mybudgetpro.provider.STATUS_NONE
import com.maxaseel.mybudgetpro.provider.TRANSFER_ACCOUNT_LABEL
import com.maxaseel.mybudgetpro.provider.effectiveTypeExpression
import com.maxaseel.mybudgetpro.provider.getBoolean
import com.maxaseel.mybudgetpro.provider.getInt
import com.maxaseel.mybudgetpro.provider.getLong
import com.maxaseel.mybudgetpro.provider.getLongOrNull
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.getStringOrNull
import com.maxaseel.mybudgetpro.provider.requireLong
import com.maxaseel.mybudgetpro.ui.DisplayParty
import com.maxaseel.mybudgetpro.util.enumValueOrDefault
import com.maxaseel.mybudgetpro.util.epoch2ZonedDateTime

const val RIGHT_ARROW = '▶'
const val LEFT_ARROW = '◀'
const val BI_ARROW = '⇄'

/**
 * @return if amount is negative, we transfer money into the transfer account, so we
 * return the in direction char (RIGHT_ARROW), otherwise LEFT_ARROW
 */
fun getIndicatorPrefixForLabel(amount: Long) = getIndicatorCharForLabel(amount < 0).toString() + " "

/**
 * @param direction true is in, false is out
 * @return RIGHT_ARROW for in, LEFT_ARROW for out
 */
fun getIndicatorCharForLabel(direction: Boolean) = if (direction) RIGHT_ARROW else LEFT_ARROW

data class Transaction(
    val id: Long,
    val accountId: Long,
    val amount: Money,
    val date: ZonedDateTime,
    val valueDate: Long,
    val comment: String?,
    val catId: Long?,
    val party: DisplayParty?,
    val methodLabel: String?,
    val categoryPath: String?,
    val transferAccount: String?,
    val transferPeer: Long?,
    val transferAmount: Money?,
    val transferPeerParent: Long?,
    val transferPeerIsArchived: Boolean,
    val transferPeerIsPortfolio: Boolean,
    val originalAmount: Money?,
    val equivalentAmount: Money?,
    val crStatus: CrStatus,
    val referenceNumber: String?,
    val originTemplate: String?,
    val isSealed: Boolean,
    val accountLabel: String,
    val accountType: AccountType?,
    val debtLabel: String?,
    val tags: List<Tag>,
    val icon: String? = null,
    val iban: String? = null,
    val status: Int = STATUS_NONE,
    val type: Byte = FLAG_NEUTRAL,
    val isPortfolio: Boolean = false,
    val comment2: String? = null,
    val comment3: String? = null
) {
    val isSameCurrency: Boolean
        get() = transferAmount?.let { amount.currencyUnit == it.currencyUnit } != false
    val isSplit
        get() = SPLIT_CATID == catId
    val isArchive
        get() = status == STATUS_ARCHIVE
    val isTransfer
        get() = transferAccount != null

    companion object {
        fun projection(
            context: Context,
            prefHandler: PrefHandler
        ) = arrayOf(
            KEY_ROWID,
            KEY_DATE,
            KEY_VALUE_DATE,
            KEY_AMOUNT,
            KEY_COMMENT,
            KEY_COMMENT_2,
            KEY_COMMENT_3,
            KEY_CATID,
            KEY_PATH,
            TRANSFER_ACCOUNT_LABEL,
            KEY_PAYEEID,
            KEY_PAYEE_NAME,
            KEY_SHORT_NAME,
            KEY_TRANSFER_PEER,
            KEY_TRANSFER_ACCOUNT,
            TRANSFER_CURRENCY,
            KEY_ACCOUNTID,
            KEY_METHODID,
            KEY_PARENTID,
            KEY_CR_STATUS,
            KEY_REFERENCE_NUMBER,
            KEY_CURRENCY,
            localizedLabelForPaymentMethod(
                context,
                KEY_METHOD_LABEL
            ) + " AS " + KEY_METHOD_LABEL,
            KEY_STATUS,
            KEY_TRANSFER_AMOUNT,
            KEY_TRANSFER_PEER_PARENT,
            KEY_TRANSFER_PEER_IS_ARCHIVED,
            KEY_TRANSFER_PEER_IS_PORTFOLIO,
            KEY_TEMPLATEID,
            KEY_UUID,
            KEY_ORIGINAL_AMOUNT,
            KEY_ORIGINAL_CURRENCY,
            KEY_AMOUNT_HOME_EQUIVALENT,
            KEY_ICON,
            KEY_SEALED,
            KEY_EXCHANGE_RATE,
            KEY_ACCOUNT_LABEL,
            KEY_ACCOUNT_TYPE,
            DEBT_LABEL_EXPRESSION,
            KEY_IBAN,
            "${effectiveTypeExpression(typeWithFallBack(prefHandler))} AS $KEY_TYPE",
            KEY_IS_PORTFOLIO
        )

        @SuppressLint("MissingPermission")
        fun Cursor.readTransaction(
            repository: Repository,
            currencyContext: CurrencyContext,
            homeCurrency: CurrencyUnit,
            accountType: AccountType? = null
        ): Transaction {
            val currencyUnit = currencyContext[getString(KEY_CURRENCY)]
            val transferAccountId = getLongOrNull(KEY_TRANSFER_ACCOUNT)
            val date: Long = getLong(KEY_DATE)
            val transferPeer = getLongOrNull(KEY_TRANSFER_PEER)
            val id = requireLong(KEY_ROWID)

            return Transaction(
                id = id,
                accountId = getLong(KEY_ACCOUNTID),
                amount = Money(currencyUnit, this.getLong(KEY_AMOUNT)),
                date = epoch2ZonedDateTime(date),
                valueDate = getLongOrNull(KEY_VALUE_DATE) ?: date,
                comment = getStringOrNull(KEY_COMMENT),
                comment2 = getStringOrNull(KEY_COMMENT_2),
                comment3 = getStringOrNull(KEY_COMMENT_3),
                catId = getLongOrNull(KEY_CATID),
                party = DisplayParty.fromCursor(this),
                methodLabel = getStringOrNull(KEY_METHOD_LABEL),
                categoryPath = getStringOrNull(KEY_PATH, allowEmpty = true),
                transferAccount = getStringOrNull(KEY_TRANSFER_ACCOUNT_LABEL),
                transferPeer = transferPeer,
                transferAmount = transferAccountId?.let {
                    Money(
                        currencyContext[getString(KEY_TRANSFER_CURRENCY)],
                        getLong(KEY_TRANSFER_AMOUNT)
                    )
                },
                originalAmount = getLongOrNull(KEY_ORIGINAL_AMOUNT)?.let {
                    Money(currencyContext[getString(KEY_ORIGINAL_CURRENCY)], it)
                },
                equivalentAmount = Money(homeCurrency, getLong(KEY_AMOUNT_HOME_EQUIVALENT)),
                crStatus = enumValueOrDefault(
                    getStringOrNull(KEY_CR_STATUS),
                    CrStatus.UNRECONCILED
                ),
                referenceNumber = getStringOrNull(KEY_REFERENCE_NUMBER),
                originTemplate = getLongOrNull(KEY_TEMPLATEID)?.let { templateId ->
                    repository.loadTemplate(templateId)?.takeIf { it.data.planId != 0L }?.let {
                        it.plan?.let { prettyTimeInfo(repository.context, it.rRule, it.dtStart) }
                            ?: repository.context.getString(R.string.plan_event_deleted)
                    }
                },
                isSealed = getInt(KEY_SEALED) > 0,
                accountLabel = getString(KEY_ACCOUNT_LABEL),
                accountType = accountType,
                transferPeerParent = getLongOrNull(KEY_TRANSFER_PEER_PARENT),
                transferPeerIsArchived = getBoolean(KEY_TRANSFER_PEER_IS_ARCHIVED),
                transferPeerIsPortfolio = getBoolean(KEY_TRANSFER_PEER_IS_PORTFOLIO),
                debtLabel = getStringOrNull(KEY_DEBT_LABEL),
                tags = repository.loadTagsForTransaction(id),
                icon = getStringOrNull(KEY_ICON),
                iban = getStringOrNull(KEY_IBAN),
                status = getInt(KEY_STATUS),
                type = getInt(KEY_TYPE).toByte(),
                isPortfolio = getBoolean(KEY_IS_PORTFOLIO)
            )
        }
    }
}
