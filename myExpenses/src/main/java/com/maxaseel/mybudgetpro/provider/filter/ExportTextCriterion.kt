package com.maxaseel.mybudgetpro.provider.filter

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_PAYEEID
import com.maxaseel.mybudgetpro.provider.KEY_REFERENCE_NUMBER
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.TABLE_PAYEES
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ExportTextField { NAME, REFERENCE }

@Parcelize
@Serializable
@SerialName("export_text")
data class ExportTextCriterion(
    override val searchString: String?,
    val textField: ExportTextField
) : TextCriterion() {
    @IgnoredOnParcel
    override val id = R.id.FILTER_COMMENT_COMMAND
    override val column: String get() = if (textField == ExportTextField.NAME) KEY_PAYEE_NAME else KEY_REFERENCE_NUMBER
    override val displayInfo: DisplayInfo get() = ExportTextCriterion
    override val shouldApplyToSplitTransactions get() = false

    override fun getSelection(forExport: Boolean): String =
        if (forExport && textField == ExportTextField.NAME && searchString != null) {
            "$KEY_PAYEEID IN (SELECT $KEY_ROWID FROM $TABLE_PAYEES WHERE $KEY_PAYEE_NAME ${operation.getOp(selectionArgs.size)})"
        } else super.getSelection(forExport)

    companion object : DisplayInfo {
        override val title = R.string.transaction_person_name
        override val extendedTitle = R.string.transaction_person_name
        override val icon = Icons.Default.Search
        override val isPartial = true
        override val clazz = ExportTextCriterion::class
    }
}
