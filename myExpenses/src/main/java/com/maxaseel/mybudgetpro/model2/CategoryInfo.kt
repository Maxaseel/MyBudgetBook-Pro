package com.maxaseel.mybudgetpro.model2

import android.database.Cursor
import android.os.Parcelable
import androidx.annotation.Keep
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import com.maxaseel.mybudgetpro.provider.KEY_COLOR
import com.maxaseel.mybudgetpro.provider.KEY_ICON
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_TYPE
import com.maxaseel.mybudgetpro.provider.KEY_UUID
import com.maxaseel.mybudgetpro.provider.asSequence
import com.maxaseel.mybudgetpro.provider.getInt
import com.maxaseel.mybudgetpro.provider.getIntOrNull
import com.maxaseel.mybudgetpro.provider.getLongOrNull
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.getStringOrNull

interface ICategoryInfo : Parcelable {
    val uuid: String
    val label: String
    val icon: String?
    val color: Int?
    val type: Int?
}

@Keep
@Parcelize
data class Category(
    val id: Long? = null,
    val parentId: Long? = null,
    val uuid: String? = null,
    val label: String = "",
    val icon: String? = null,
    val color: Int? = null,
    val type: Byte? = null
) : Parcelable

@Keep
@Parcelize
@Serializable
data class CategoryInfo(
    override val uuid: String,
    override val label: String,
    override val icon: String? = null,
    override val color: Int? = null,
    override val type: Int? = null
) : ICategoryInfo {
    companion object {
        fun fromCursor(cursor: Cursor): CategoryPath =
            cursor.asSequence.map {
                CategoryInfo(
                    it.getString(KEY_UUID),
                    it.getString(KEY_LABEL),
                    it.getStringOrNull(KEY_ICON),
                    it.getIntOrNull(KEY_COLOR),
                    if (it.getLongOrNull(KEY_PARENTID) == null) {
                        it.getInt(KEY_TYPE)
                    } else {
                        null
                    }
                )
            }.toList().asReversed()
    }
}

typealias CategoryPath = List<CategoryInfo>

@Parcelize
@Serializable
data class CategoryExport(
    override val uuid: String,
    override val label: String,
    override val icon: String? = null,
    override val color: Int? = null,
    override val type: Int? = null,
    val children: List<CategoryExport>
) : ICategoryInfo
