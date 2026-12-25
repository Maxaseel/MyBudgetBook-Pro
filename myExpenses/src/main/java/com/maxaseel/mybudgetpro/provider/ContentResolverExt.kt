package com.maxaseel.mybudgetpro.provider

import android.content.ContentResolver
import com.maxaseel.mybudgetpro.provider.TransactionProvider.ACCOUNTS_URI

fun ContentResolver.triggerAccountListRefresh() {
    notifyChange(ACCOUNTS_URI, null, false)
}
