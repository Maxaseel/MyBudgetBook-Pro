package com.maxaseel.mybudgetpro.db2

import android.content.ContentValues
import android.net.Uri
import android.os.Bundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.maxaseel.mybudgetpro.model.CommodityType
import com.maxaseel.mybudgetpro.model.CurrencyUnit
import com.maxaseel.mybudgetpro.provider.KEY_CODE
import com.maxaseel.mybudgetpro.provider.KEY_COMMODITY_TYPE
import com.maxaseel.mybudgetpro.provider.KEY_FRACTION_DIGITS
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SYMBOL
import com.maxaseel.mybudgetpro.provider.KEY_VALUES
import com.maxaseel.mybudgetpro.provider.TransactionProvider.CURRENCIES_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.DUAL_URI
import com.maxaseel.mybudgetpro.provider.TransactionProvider.KEY_RESULT
import com.maxaseel.mybudgetpro.provider.TransactionProvider.KEY_UPDATED_ACCOUNTS_COUNT
import com.maxaseel.mybudgetpro.provider.TransactionProvider.METHOD_CHECK_CURRENCY_IN_USE
import com.maxaseel.mybudgetpro.provider.TransactionProvider.METHOD_STORE_FRACTION_DIGITS
import com.maxaseel.mybudgetpro.provider.TransactionProvider.METHOD_UPDATE_CURRENCY
import com.maxaseel.mybudgetpro.provider.TransactionProvider.QUERY_PARAMETER_OLD_CODE
import com.maxaseel.mybudgetpro.provider.TransactionProvider.QUERY_PARAMETER_OLD_FRACTION_DIGITS

suspend fun Repository.insertCurrency(
    code: String,
    symbol: String,
    label: String?,
    fractionDigits: Int,
    type: CommodityType
): Uri? = withContext(Dispatchers.IO) {
    contentResolver.insert(
        CURRENCIES_URI,
        ContentValues().apply {
            put(KEY_CODE, code)
            put(KEY_SYMBOL, symbol)
            put(KEY_FRACTION_DIGITS, fractionDigits)
            put(KEY_LABEL, label)
            put(KEY_COMMODITY_TYPE, type.name)
        }
    )
}

suspend fun Repository.updateCurrency(
    id: Long,
    code: String,
    symbol: String,
    label: String?,
    fractionDigits: Int,
    oldCode: String?,
    commodityType: CommodityType?,
    oldFractionDigits: Int?
): Pair<Int, Int> = withContext(Dispatchers.IO) {
    val values = ContentValues().apply {
        put(KEY_CODE, code)
        put(KEY_SYMBOL, symbol)
        put(KEY_FRACTION_DIGITS, fractionDigits)
        put(KEY_LABEL, label)
        commodityType?.let {
            put(KEY_COMMODITY_TYPE, it.name)
        }
    }
    val extras = Bundle().apply {
        putLong(KEY_ROWID, id)
        putParcelable(KEY_VALUES, values)
        oldCode?.let { putString(QUERY_PARAMETER_OLD_CODE, it) }
        oldFractionDigits?.let { putInt(QUERY_PARAMETER_OLD_FRACTION_DIGITS, it) }
    }
    with(
        contentResolver.call(
            DUAL_URI,
            METHOD_UPDATE_CURRENCY,
            null,
            extras
        )!!
    ) {
        getInt(KEY_RESULT, 0) to getInt(KEY_UPDATED_ACCOUNTS_COUNT, 0)
    }
}

suspend fun Repository.deleteCurrency(code: String): Int =
    withContext(Dispatchers.IO) {
        contentResolver.delete(
            CURRENCIES_URI.buildUpon().appendPath(code).build(),
            null,
            null

        )
    }

suspend fun Repository.isCurrencyUsed(code: String): Boolean = withContext(Dispatchers.IO) {
    val result = contentResolver.call(
        DUAL_URI,
        METHOD_CHECK_CURRENCY_IN_USE,
        code,
        null
    )
    result?.getBoolean(KEY_RESULT, false) ?: false
}

suspend fun Repository.storeCustomFractionDigits(currencyCode: String, fractionDigits: Int?) {
    withContext(Dispatchers.IO) {
        storeCustomFractionDigitsSync(currencyCode, fractionDigits)
    }
}

fun Repository.storeCustomFractionDigitsSync(currencyUnit: CurrencyUnit) {
    storeCustomFractionDigitsSync(currencyUnit.code, currencyUnit.fractionDigits)
}

fun Repository.storeCustomFractionDigitsSync(currencyCode: String, fractionDigits: Int?) {
    contentResolver.call(
        DUAL_URI,
        METHOD_STORE_FRACTION_DIGITS,
        currencyCode,
        Bundle().apply {
            fractionDigits?.let { putInt(KEY_FRACTION_DIGITS, it) }
        }
    )
}
