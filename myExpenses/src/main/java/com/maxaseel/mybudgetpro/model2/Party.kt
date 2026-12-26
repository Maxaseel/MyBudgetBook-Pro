package com.maxaseel.mybudgetpro.model2

import android.content.ContentValues
import com.maxaseel.mybudgetpro.provider.KEY_BIC
import com.maxaseel.mybudgetpro.provider.KEY_IBAN
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME_NORMALIZED
import com.maxaseel.mybudgetpro.provider.KEY_SHORT_NAME
import com.maxaseel.mybudgetpro.util.Utils

data class Party(
    val id: Long = 0L,
    val name: String,
    val shortName: String? = null,
    val iban: String? = null,
    val bic: String? = null,
    val parentId: Long? = null
) {

    val asContentValues
        get() = ContentValues().apply {
            put(KEY_PAYEE_NAME, name.trim())
            put(KEY_PAYEE_NAME_NORMALIZED, Utils.normalize(name))
            put(KEY_SHORT_NAME, shortName?.takeIf { it.isNotEmpty() })
            put(KEY_IBAN, iban)
            put(KEY_BIC, bic)
            put(KEY_PARENTID, parentId)
        }

    companion object {
        const val SELECTION =
            "($KEY_PAYEE_NAME_NORMALIZED LIKE ? OR $KEY_PAYEE_NAME_NORMALIZED GLOB ?)"

        fun selectionArgs(search: String): Array<String> = arrayOf(
            "$search%",
            "*[ (.;,]$search*"
        )

        fun completionSelection(input: String, fullText: Boolean): Pair<String, Array<String>> {
            val search = Utils.escapeSqlLikeExpression(Utils.normalize(input))
            return if (fullText) {
                "$KEY_PAYEE_NAME_NORMALIZED LIKE ? ESCAPE '\\'" to arrayOf("%$search%")
            } else SELECTION to selectionArgs(search)
        }

        fun validate(name: String) = name.trim().takeIf { it.isNotEmpty() }

        fun create(
            name: String,
            shortName: String? = null,
            id: Long = 0,
            iban: String? = null,
            bic: String? = null,
            parentId: Long? = null
        ) = validate(name)?.let { createInternal(name, shortName, id, iban, bic, parentId) }

        private fun createInternal(
            name: String,
            shortName: String? = null,
            id: Long = 0,
            iban: String? = null,
            bic: String? = null,
            parentId: Long? = null
        ) =
            Party(
                id = id,
                name = name,
                shortName = shortName?.trim(),
                iban = iban,
                bic = bic,
                parentId = parentId
            )
    }
}
