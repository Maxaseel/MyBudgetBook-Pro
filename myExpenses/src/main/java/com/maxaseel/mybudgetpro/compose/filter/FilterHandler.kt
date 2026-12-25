package com.maxaseel.mybudgetpro.compose.filter

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.core.os.BundleCompat
import androidx.fragment.app.FragmentActivity
import kotlin.reflect.KClass
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.PickCategoryContract
import com.maxaseel.mybudgetpro.activity.PickPayeeContract
import com.maxaseel.mybudgetpro.activity.PickTagContract
import com.maxaseel.mybudgetpro.dialog.AmountFilterDialog
import com.maxaseel.mybudgetpro.dialog.DateFilterDialog
import com.maxaseel.mybudgetpro.dialog.KEY_RESULT_FILTER
import com.maxaseel.mybudgetpro.dialog.select.SelectAssetDialogFragment
import com.maxaseel.mybudgetpro.dialog.select.SelectCrStatusDialogFragment
import com.maxaseel.mybudgetpro.dialog.select.SelectMethodDialogFragment
import com.maxaseel.mybudgetpro.dialog.select.SelectMultipleAccountDialogFragment
import com.maxaseel.mybudgetpro.dialog.select.SelectTransferAccountDialogFragment
import com.maxaseel.mybudgetpro.provider.filter.AccountCriterion
import com.maxaseel.mybudgetpro.provider.filter.AmountCriterion
import com.maxaseel.mybudgetpro.provider.filter.AssetCriterion
import com.maxaseel.mybudgetpro.provider.filter.CategoryCriterion
import com.maxaseel.mybudgetpro.provider.filter.CommentCriterion
import com.maxaseel.mybudgetpro.provider.filter.CrStatusCriterion
import com.maxaseel.mybudgetpro.provider.filter.Criterion
import com.maxaseel.mybudgetpro.provider.filter.DateCriterion
import com.maxaseel.mybudgetpro.provider.filter.FtsCriterion
import com.maxaseel.mybudgetpro.provider.filter.MethodCriterion
import com.maxaseel.mybudgetpro.provider.filter.NotCriterion
import com.maxaseel.mybudgetpro.provider.filter.PayeeCriterion
import com.maxaseel.mybudgetpro.provider.filter.SimpleCriterion
import com.maxaseel.mybudgetpro.provider.filter.TagCriterion
import com.maxaseel.mybudgetpro.provider.filter.TransferCriterion
import com.maxaseel.mybudgetpro.viewmodel.data.PageAccount

interface FilterHandlerScope {
    fun handleAmountEdit(amountCriterion: AmountCriterion?)
    fun handleAssetEdit(assetCriterion: AssetCriterion?)
    fun handleCrStatusEdit(crStCriterion: CrStatusCriterion?)
    fun handleDateEdit(dateCriterion: DateCriterion?)
    fun handleAccountEdit(accountCriterion: AccountCriterion?)
    fun handleCategoryEdit(categoryCriterion: CategoryCriterion?)
    fun handleMethodEdit(methodCriterion: MethodCriterion?)
    fun handlePayeeEdit(payeeCriterion: PayeeCriterion?)
    fun handleTagEdit(tagCriterion: TagCriterion?)
    fun handleTransferEdit(transferCriterion: TransferCriterion?)
    fun handleCommentEdit(commentCriterion: CommentCriterion?)
    fun handleFtsEdit(ftsCriterion: FtsCriterion?)

    @Suppress("CyclomaticComplexMethod")
    fun handleEdit(criterion: Criterion) {
        when (criterion) {
            is NotCriterion -> handleEdit(criterion.criterion)
            is AccountCriterion -> handleAccountEdit(criterion)
            is AmountCriterion -> handleAmountEdit(criterion)
            is AssetCriterion -> handleAssetEdit(criterion)
            is CategoryCriterion -> handleCategoryEdit(criterion)
            is CommentCriterion -> handleCommentEdit(criterion)
            is CrStatusCriterion -> handleCrStatusEdit(criterion)
            is DateCriterion -> handleDateEdit(criterion)
            is FtsCriterion -> handleFtsEdit(criterion)
            is MethodCriterion -> handleMethodEdit(criterion)
            is PayeeCriterion -> handlePayeeEdit(criterion)
            is TagCriterion -> handleTagEdit(criterion)
            is TransferCriterion -> handleTransferEdit(criterion)
            else -> throw IllegalStateException("Nested complex not supported")
        }
    }

    fun handleEdit(clazz: KClass<out SimpleCriterion<*>>) {
        when (clazz) {
            AccountCriterion::class -> handleAccountEdit(null)
            AmountCriterion::class -> handleAmountEdit(null)
            AssetCriterion::class -> handleAssetEdit(null)
            CategoryCriterion::class -> handleCategoryEdit(null)
            CommentCriterion::class -> handleCommentEdit(null)
            CrStatusCriterion::class -> handleCrStatusEdit(null)
            DateCriterion::class -> handleDateEdit(null)
            FtsCriterion::class -> handleFtsEdit(null)
            MethodCriterion::class -> handleMethodEdit(null)
            PayeeCriterion::class -> handlePayeeEdit(null)
            TagCriterion::class -> handleTagEdit(null)
            TransferCriterion::class -> handleTransferEdit(null)
        }
    }
}

@Composable
fun FilterHandler(
    account: PageAccount,
    requestKey: String,
    onResult: (SimpleCriterion<*>?, SimpleCriterion<*>?) -> Unit,
    content: @Composable FilterHandlerScope.() -> Unit
) {
    val currentEdit: MutableState<SimpleCriterion<*>?> = rememberSaveable {
        mutableStateOf(null)
    }

    val getCategory = rememberLauncherForActivityResult(PickCategoryContract()) {
        onResult(currentEdit.value, it)
    }
    val getPayee = rememberLauncherForActivityResult(PickPayeeContract()) {
        onResult(currentEdit.value, it)
    }
    val getTags = rememberLauncherForActivityResult(PickTagContract()) {
        onResult(currentEdit.value, it)
    }

    var showCommentFilterPrompt by rememberSaveable { mutableStateOf<CommentCriterion?>(null) }
    var showFtsFilterPrompt by rememberSaveable { mutableStateOf<FtsCriterion?>(null) }

    val activity = LocalActivity.current as FragmentActivity

    val supportFragmentManager = activity.supportFragmentManager
    DisposableEffect(onResult) {
        supportFragmentManager.setFragmentResultListener(
            requestKey,
            activity
        ) { _, result ->
            onResult(
                currentEdit.value,
                BundleCompat.getParcelable(
                    result,
                    KEY_RESULT_FILTER,
                    SimpleCriterion::class.java
                )
            )
        }
        onDispose {
            supportFragmentManager.clearFragmentResultListener(requestKey)
        }
    }
    val handler = object : FilterHandlerScope {

        override fun handleEdit(criterion: Criterion) {
            currentEdit.value = criterion as? SimpleCriterion<*>
            super.handleEdit(criterion)
        }

        override fun handleAmountEdit(amountCriterion: AmountCriterion?) {
            AmountFilterDialog.newInstance(
                requestKey,
                account.currencyUnit,
                amountCriterion
            ).show(activity.supportFragmentManager, "AMOUNT_FILTER")
        }

        override fun handleAssetEdit(assetCriterion: AssetCriterion?) {
            SelectAssetDialogFragment.newInstance(
                requestKey,
                account.id,
                assetCriterion
            ).show(activity.supportFragmentManager, "ASSET_FILTER")
        }

        override fun handleCommentEdit(commentCriterion: CommentCriterion?) {
            showCommentFilterPrompt = commentCriterion ?: CommentCriterion("")
        }

        override fun handleFtsEdit(ftsCriterion: FtsCriterion?) {
            showFtsFilterPrompt = ftsCriterion ?: FtsCriterion("")
        }

        override fun handleCrStatusEdit(crStCriterion: CrStatusCriterion?) {
            SelectCrStatusDialogFragment.newInstance(requestKey, crStCriterion)
                .show(activity.supportFragmentManager, "STATUS_FILTER")
        }

        override fun handleDateEdit(dateCriterion: DateCriterion?) {
            DateFilterDialog.newInstance(requestKey, dateCriterion)
                .show(activity.supportFragmentManager, "DATE_FILTER")
        }

        override fun handleAccountEdit(accountCriterion: AccountCriterion?) {
            SelectMultipleAccountDialogFragment.newInstance(
                requestKey,
                if (account.isHomeAggregate) null else account.currency,
                accountCriterion
            )
                .show(activity.supportFragmentManager, "ACCOUNT_FILTER")
        }

        override fun handleCategoryEdit(categoryCriterion: CategoryCriterion?) {
            getCategory.launch(account to categoryCriterion)
        }

        override fun handleMethodEdit(methodCriterion: MethodCriterion?) {
            SelectMethodDialogFragment.newInstance(
                requestKey,
                account,
                methodCriterion
            ).show(activity.supportFragmentManager, "METHOD_FILTER")
        }

        override fun handlePayeeEdit(payeeCriterion: PayeeCriterion?) {
            getPayee.launch(account to payeeCriterion)
        }

        override fun handleTagEdit(tagCriterion: TagCriterion?) {
            getTags.launch(account to tagCriterion)
        }

        override fun handleTransferEdit(transferCriterion: TransferCriterion?) {
            SelectTransferAccountDialogFragment.newInstance(requestKey, account, transferCriterion)
                .show(activity.supportFragmentManager, "TRANSFER_FILTER")
        }
    }

    handler.content()

    showCommentFilterPrompt?.let { prompt ->
        var search by rememberSaveable { mutableStateOf(prompt.searchString) }

        val submit = {
            onResult(
                currentEdit.value,
                CommentCriterion(search?.takeIf { it.isNotBlank() })
            )
            showCommentFilterPrompt = null
        }

        AlertDialog(
            onDismissRequest = {
                showCommentFilterPrompt = null
                onResult(currentEdit.value, null)
            },
            confirmButton = {
                Button(onClick = submit) {
                    Text(stringResource(id = android.R.string.ok))
                }
            },
            text = {
                val focusRequester = remember { FocusRequester() }
                val keyboardController = LocalSoftwareKeyboardController.current
                OutlinedTextField(
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .onFocusChanged {
                            if (it.isFocused) {
                                keyboardController?.show()
                            }
                        },
                    value = search ?: "",
                    onValueChange = {
                        search = it
                    },
                    label = { Text(text = stringResource(R.string.search_comment)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() })
                )
                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                }
            }
        )
    }

    showFtsFilterPrompt?.let { prompt ->
        var search by rememberSaveable { mutableStateOf(prompt.searchString) }
        val isMalformed = FtsCriterion.isMalformedFtsQuery(search ?: "")
        val isBlank = search.isNullOrBlank()

        val submit = {
            if (!isMalformed && !isBlank) {
                onResult(
                    currentEdit.value,
                    FtsCriterion(search!!.trim())
                )
                showFtsFilterPrompt = null
            }
        }

        AlertDialog(
            onDismissRequest = {
                showFtsFilterPrompt = null
                onResult(currentEdit.value, null)
            },
            confirmButton = {
                Button(
                    enabled = !isMalformed && !isBlank,
                    onClick = submit
                ) {
                    Text(stringResource(id = android.R.string.ok))
                }
            },
            text = {
                val focusRequester = remember { FocusRequester() }
                val keyboardController = LocalSoftwareKeyboardController.current
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    FtsInputField(
                        modifier = Modifier.onFocusChanged {
                            if (it.isFocused) {
                                keyboardController?.show()
                            }
                        },
                        value = search ?: "",
                        onValueChange = { search = it },
                        onSubmit = submit,
                        focusRequester = focusRequester
                    )
                }
                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                }
            }
        )
    }
}
