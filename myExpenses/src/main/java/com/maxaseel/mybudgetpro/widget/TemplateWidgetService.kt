package com.maxaseel.mybudgetpro.widget

import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.TextUtils
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import java.util.Locale
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.Money
import com.maxaseel.mybudgetpro.model.sort.Sort
import com.maxaseel.mybudgetpro.model.sort.Sort.Companion.preferredOrderByForTemplates
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNT_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_AMOUNT
import com.maxaseel.mybudgetpro.provider.KEY_COLOR
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_2
import com.maxaseel.mybudgetpro.provider.KEY_COMMENT_3
import com.maxaseel.mybudgetpro.provider.KEY_CURRENCY
import com.maxaseel.mybudgetpro.provider.KEY_PARENTID
import com.maxaseel.mybudgetpro.provider.KEY_PATH
import com.maxaseel.mybudgetpro.provider.KEY_PAYEE_NAME
import com.maxaseel.mybudgetpro.provider.KEY_PLANID
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.provider.KEY_SEALED
import com.maxaseel.mybudgetpro.provider.KEY_TITLE
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_ACCOUNT
import com.maxaseel.mybudgetpro.provider.KEY_TRANSFER_ACCOUNT_LABEL
import com.maxaseel.mybudgetpro.provider.TransactionProvider
import com.maxaseel.mybudgetpro.provider.getString
import com.maxaseel.mybudgetpro.provider.getStringOrNull
import com.maxaseel.mybudgetpro.provider.requireLong
import com.maxaseel.mybudgetpro.util.formatMoney
import com.maxaseel.mybudgetpro.viewmodel.data.RIGHT_ARROW

class TemplateWidgetService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = TemplateRemoteViewsFactory(
        this.applicationContext,
        intent
    )
}

class TemplateRemoteViewsFactory(
    val context: Context,
    intent: Intent
) : AbstractRemoteViewsFactory(context, intent) {

    init {
        context.injector.inject(this)
    }

    override fun buildCursor(): Cursor? = context.contentResolver.query(
        TransactionProvider.TEMPLATES_URI,
        null,
        String.format(
            Locale.ROOT,
            "%s is null AND %s is null AND %s = 0",
            KEY_PLANID,
            KEY_PARENTID,
            KEY_SEALED
        ),
        null,
        preferredOrderByForTemplates(prefHandler, Sort.TITLE, prefHandler.collate)
    )

    override fun RemoteViews.populate(cursor: Cursor) {
        setBackgroundColorSave(
            R.id.divider3,
            cursor.getInt(cursor.getColumnIndexOrThrow(KEY_COLOR))
        )
        val title = cursor.getString(KEY_TITLE)
        val currencyContext = context.injector.currencyContext()
        val currency = currencyContext[cursor.getString(KEY_CURRENCY)]
        val amount = Money(currency, cursor.requireLong(KEY_AMOUNT))
        val isTransfer = !(cursor.isNull(cursor.getColumnIndexOrThrow(KEY_TRANSFER_ACCOUNT)))

        val comment = listOfNotNull(cursor.getString(KEY_COMMENT), cursor.getString(KEY_COMMENT_2),
            cursor.getString(KEY_COMMENT_3)).filter { it.isNotBlank() }.joinToString(" / ")
        val payee = cursor.getString(KEY_PAYEE_NAME)
        setTextViewText(
            R.id.line1,
            title + " : " + context.injector.currencyFormatter().formatMoney(amount)
        )
        val commentSeparator = " / "
        val description = SpannableStringBuilder(
            if (isTransfer) {
                val accountLabel = cursor.getStringOrNull(KEY_ACCOUNT_LABEL)
                val transferAccountLabel = cursor.getStringOrNull(KEY_TRANSFER_ACCOUNT_LABEL)
                if (amount.amountMinor < 0) {
                    "$accountLabel $RIGHT_ARROW $transferAccountLabel"
                } else {
                    "$transferAccountLabel $RIGHT_ARROW $accountLabel"
                }
            } else {
                cursor.getString(KEY_PATH)
            }
        )
        if (!TextUtils.isEmpty(comment)) {
            if (description.isNotEmpty()) {
                description.append(commentSeparator)
            }
            description.append(comment)
            val before = description.length
            description.setSpan(
                StyleSpan(Typeface.ITALIC),
                before,
                description.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        if (!TextUtils.isEmpty(payee)) {
            if (description.isNotEmpty()) {
                description.append(commentSeparator)
            }
            description.append(payee)
            val before = description.length
            description.setSpan(
                UnderlineSpan(),
                before,
                description.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        setTextViewText(R.id.note, description)
        setOnClickFillInIntent(R.id.object_info, Intent())
        val templateId = cursor.getLong(cursor.getColumnIndexOrThrow(KEY_ROWID))
        configureButton(
            R.id.command1,
            R.drawable.ic_action_apply_save,
            CLICK_ACTION_SAVE,
            R.string.menu_create_instance_save,
            templateId,
            1
        )
        configureButton(
            R.id.command2,
            R.drawable.ic_action_apply_edit,
            CLICK_ACTION_EDIT,
            R.string.menu_create_instance_edit,
            templateId,
            2
        )
        setViewVisibility(R.id.command3, View.GONE)
    }

    private fun RemoteViews.configureButton(
        buttonId: Int,
        drawableResId: Int,
        action: String,
        contentDescriptionResId: Int,
        templateId: Long,
        position: Int
    ) {
        if (width < 48 * position) {
            setViewVisibility(buttonId, View.GONE)
        } else {
            setViewVisibility(buttonId, View.VISIBLE)
            setImageViewResource(buttonId, drawableResId)
            setContentDescription(buttonId, context.getString(contentDescriptionResId))
            setOnClickFillInIntent(
                buttonId,
                Intent().apply {
                    putExtra(KEY_ROWID, templateId)
                    putExtra(KEY_CLICK_ACTION, action)
                }
            )
        }
    }
}
