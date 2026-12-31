package com.maxaseel.mybudgetpro.activity

import android.app.Activity
import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.os.BundleCompat
import com.maxaseel.mybudgetpro.fragment.TagList.Companion.KEY_TAG_LIST
import com.maxaseel.mybudgetpro.model.AccountGrouping
import com.maxaseel.mybudgetpro.model.KEY_ACCOUNT_GROUPING
import com.maxaseel.mybudgetpro.model.KEY_ACCOUNT_GROUPING_GROUP
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.filter.CategoryCriterion
import com.maxaseel.mybudgetpro.provider.filter.IdCriterion
import com.maxaseel.mybudgetpro.provider.filter.KEY_SELECTION
import com.maxaseel.mybudgetpro.provider.filter.NULL_ITEM_ID
import com.maxaseel.mybudgetpro.provider.filter.PayeeCriterion
import com.maxaseel.mybudgetpro.provider.filter.TagCriterion
import com.maxaseel.mybudgetpro.util.enumValueOrDefault
import com.maxaseel.mybudgetpro.viewmodel.data.PageAccount
import com.maxaseel.mybudgetpro.viewmodel.data.Tag

enum class Action {
    SELECT_MAPPING,
    SELECT_FILTER,
    MANAGE
}

const val HELP_VARIANT_MANGE = "manage"
const val HELP_VARIANT_SELECT_MAPPING = "select_mapping"
const val HELP_VARIANT_SELECT_FILTER = "select_filter"

val Intent.asAction get() = enumValueOrDefault(action, Action.SELECT_MAPPING)

abstract class PickObjectContract :
    ActivityResultContract<Pair<PageAccount?, IdCriterion?>, IdCriterion?>() {
    abstract val activityClass: Class<out Activity>
    override fun createIntent(context: Context, input: Pair<PageAccount?, IdCriterion?>) =
        Intent(context, activityClass).apply {
            action = Action.SELECT_FILTER.name
            input.first?.let { account ->
                if (account.id == 0L) {
                    putExtra(KEY_ACCOUNT_GROUPING, account.accountGrouping!!.name)
                    putExtra(
                        KEY_ACCOUNT_GROUPING_GROUP,
                        when (account.accountGrouping) {
                            AccountGrouping.CURRENCY -> account.currency
                            AccountGrouping.FLAG -> account.flag.id.toString()
                            AccountGrouping.TYPE -> account.type.id.toString()
                            else -> "Unit"
                        }
                    )
                } else {
                    putExtra(KEY_ACCOUNTID, account.id)
                }
            }
            putExtra(KEY_SELECTION, input.second?.values?.toLongArray())
        }

    protected fun extractObjects(resultCode: Int, extras: Bundle): Pair<String?, LongArray?> =
        extras.getString(KEY_LABEL) to if (resultCode == RESULT_OK) {
            longArrayOf(extras.getLong(KEY_ROWID))
        } else {
            extras.getLongArray(KEY_ROWID)
        }
}

class PickCategoryContract(private val allowCreation: Boolean = false) : PickObjectContract() {
    override val activityClass = ManageCategories::class.java

    override fun createIntent(context: Context, input: Pair<PageAccount?, IdCriterion?>) =
        super.createIntent(context, input).apply {
            if (allowCreation) action = Action.SELECT_MAPPING.name
        }

    override fun parseResult(resultCode: Int, intent: Intent?) = intent?.extras?.let {
        val (label, catIds) = extractObjects(resultCode, it)
        if (catIds != null && label != null) {
            if (catIds.size == 1 && catIds[0] == NULL_ITEM_ID) {
                CategoryCriterion()
            } else {
                CategoryCriterion(label, *catIds)
            }
        } else {
            null
        }
    }
}

class PickPayeeContract : PickObjectContract() {
    override val activityClass = ManageParties::class.java

    override fun parseResult(resultCode: Int, intent: Intent?) = intent?.extras?.let {
        val (label, catIds) = extractObjects(resultCode, it)
        if (catIds != null && label != null) {
            if (catIds.size == 1 && catIds[0] == NULL_ITEM_ID) {
                PayeeCriterion()
            } else {
                PayeeCriterion(label, *catIds)
            }
        } else {
            null
        }
    }
}

class PickTagContract : PickObjectContract() {
    override val activityClass = ManageTags::class.java

    override fun parseResult(resultCode: Int, intent: Intent?) = intent?.extras
        .takeIf { resultCode == RESULT_OK }
        ?.let { bundle ->
            BundleCompat.getParcelableArrayList(bundle, KEY_TAG_LIST, Tag::class.java)
                ?.takeIf { it.isNotEmpty() }
                ?.let { tagList ->
                    TagCriterion(
                        tagList.joinToString { it.label },
                        *tagList.map { it.id }.toLongArray()
                    )
                }
        }
}
