package com.maxaseel.mybudgetpro.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.ContribInfoDialogActivity.Companion.getIntentFor
import com.maxaseel.mybudgetpro.activity.ExpenseEdit
import com.maxaseel.mybudgetpro.activity.SimpleToastActivity
import com.maxaseel.mybudgetpro.activity.TemplateSaver
import com.maxaseel.mybudgetpro.contract.TransactionsContract.Transactions
import com.maxaseel.mybudgetpro.db2.entities.Template.Action
import com.maxaseel.mybudgetpro.model.ContribFeature
import com.maxaseel.mybudgetpro.provider.KEY_TEMPLATEID
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.viewmodel.TemplateInfo
import com.maxaseel.mybudgetpro.widget.EXTRA_START_FROM_WIDGET
import com.maxaseel.mybudgetpro.widget.EXTRA_START_FROM_WIDGET_DATA_ENTRY

object ShortcutHelper {
    const val ID_TRANSACTION = "transaction"
    const val ID_TRANSFER = "transfer"
    const val ID_SPLIT = "split"
    fun idTemplate(templateId: Long) = "template-$templateId"

    fun createIntentForNewSplit(context: Context) =
        createIntentForNewTransaction(context, Transactions.TYPE_SPLIT)

    private fun createIntentForNewTransfer(context: Context) =
        createIntentForNewTransaction(context, Transactions.TYPE_TRANSFER)

    fun createIntentForNewTransaction(context: Context, operationType: Int) =
        Intent().apply {
            action = Intent.ACTION_MAIN
            component = ComponentName(
                context.packageName,
                ExpenseEdit::class.java.name
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            addFlags(Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)

            putExtras(
                Bundle().apply {
                    putBoolean(EXTRA_START_FROM_WIDGET, true)
                    putBoolean(EXTRA_START_FROM_WIDGET_DATA_ENTRY, true)
                    putInt(Transactions.OPERATION_TYPE, operationType)
                    putBoolean(ExpenseEdit.KEY_AUTOFILL_MAY_SET_ACCOUNT, true)
                }
            )
        }

    fun configureSplitShortcut(context: Context, contribEnabled: Boolean) {
        val intent: Intent = if (contribEnabled) {
            createIntentForNewSplit(context)
        } else {
            getIntentFor(context, ContribFeature.SPLIT_TRANSACTION)
        }
        val shortcut = ShortcutInfoCompat.Builder(context, ID_SPLIT)
            .setShortLabel(context.getString(R.string.split_transaction))
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_menu_split_shortcut))
            .setIntent(intent)
            .build()
        try {
            ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
        } catch (e: Exception) {
            CrashHandler.report(e)
        }
    }

    fun configureTransferShortcut(context: Context, transferEnabled: Boolean) {
        val intent: Intent = if (transferEnabled) {
            createIntentForNewTransfer(context)
        } else {
            Intent(context, SimpleToastActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .putExtra(
                    SimpleToastActivity.KEY_MESSAGE,
                    context.getString(R.string.dialog_command_disabled_insert_transfer)
                )
        }
        val shortcut = ShortcutInfoCompat.Builder(context, ID_TRANSFER)
            .setShortLabel(context.getString(R.string.transfer))
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_menu_forward_shortcut))
            .setIntent(intent)
            .build()
        try {
            ShortcutManagerCompat.pushDynamicShortcut(context, shortcut)
        } catch (e: Exception) {
            CrashHandler.report(e)
        }
    }

    fun buildTemplateIntent(context: Context, id: Long, templateAction: Action) =
        if (templateAction == Action.SAVE) {
            Intent(context, TemplateSaver::class.java).apply {
                action = Intent.ACTION_INSERT
                putExtra(KEY_TEMPLATEID, id)
            }
        } else {
            Intent(context, ExpenseEdit::class.java).apply {
                action = ExpenseEdit.ACTION_CREATE_FROM_TEMPLATE
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(KEY_TEMPLATEID, id)
                putExtra(EXTRA_START_FROM_WIDGET, true)
                putExtra(EXTRA_START_FROM_WIDGET_DATA_ENTRY, true)
            }
        }

    fun buildTemplateShortcut(context: Context, templateInfo: TemplateInfo): ShortcutInfoCompat {
        val title =
            templateInfo.title.takeIf { it.isNotEmpty() } ?: context.getString(R.string.template)
        return ShortcutInfoCompat.Builder(context, idTemplate(templateInfo.rowId))
            .setShortLabel(title)
            .setLongLabel(title)
            .setIntent(buildTemplateIntent(context, templateInfo.rowId, templateInfo.defaultAction))
            .setIcon(
                IconCompat.createWithResource(
                    context,
                    R.drawable.ic_menu_template_shortcut
                )
            )
            .build()
    }
}
