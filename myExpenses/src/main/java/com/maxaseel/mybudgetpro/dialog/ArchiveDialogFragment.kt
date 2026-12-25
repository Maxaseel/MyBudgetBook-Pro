package com.maxaseel.mybudgetpro.dialog

import android.os.Bundle
import android.os.Parcelable
import androidx.compose.material3.DateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.setFragmentResult
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.compose.DateRangePickerScaffold
import com.maxaseel.mybudgetpro.compose.rememberDefaultDateRangePickerState
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.db2.archive
import com.maxaseel.mybudgetpro.db2.canBeArchived
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.model.AccountType
import com.maxaseel.mybudgetpro.model.CrStatus
import com.maxaseel.mybudgetpro.provider.KEY_ACCOUNTID
import com.maxaseel.mybudgetpro.provider.KEY_LABEL
import com.maxaseel.mybudgetpro.provider.KEY_ROWID
import com.maxaseel.mybudgetpro.util.epochMillis2LocalDate
import com.maxaseel.mybudgetpro.viewmodel.data.FullAccount

@Parcelize
data class ArchiveInfo(
    val count: Int,
    val hasNested: Boolean,
    val statuses: List<CrStatus>,
    val accountType: AccountType
) : Parcelable {
    val canArchive: Boolean
        get() = count > 0 &&
            !hasNested &&
            (
                !accountType.supportsReconciliation ||
                    statuses.filter { it != CrStatus.VOID }.size <= 1
                )
}

class ArchiveDialogFragment : ComposeBaseDialogFragment2() {
    @Inject
    lateinit var repository: Repository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        injector.inject(this)
    }

    override val fullScreenIfNotLarge = true

    val accountId: Long
        get() = requireArguments().getLong(KEY_ACCOUNTID)

    val DateRangePickerState.range: Pair<LocalDate, LocalDate>?
        get() = selectedStartDateMillis?.let { start ->
            selectedEndDateMillis?.let { end ->
                epochMillis2LocalDate(start, ZoneOffset.UTC) to
                    epochMillis2LocalDate(end, ZoneOffset.UTC)
            }
        }

    @Composable
    override fun BuildContent() {
        val state = rememberDefaultDateRangePickerState()

        var archiveInfo by remember { mutableStateOf<ArchiveInfo?>(null) }

        LaunchedEffect(state) {
            snapshotFlow { state.range }.collect {
                archiveInfo = null
                it?.let { range ->
                    archiveInfo = withContext(Dispatchers.IO) {
                        repository.canBeArchived(accountId, range)
                    }
                }
            }
        }
        DateRangePickerScaffold(
            confirmButtonText = stringResource(R.string.archive),
            state = state,
            warning = archiveInfo?.let { info ->
                when {
                    info.canArchive -> stringResource(R.string.archive_warning, info.count)

                    info.hasNested -> stringResource(R.string.warning_nested_archives)

                    info.count == 0 -> stringResource(R.string.warning_empty_archive)

                    info.statuses.size > 1 -> stringResource(
                        R.string.warning_archive_inconsistent_state,
                        info.statuses.joinToString {
                            getString(it.toStringRes())
                        }
                    )

                    else -> throw IllegalStateException()
                }
            },
            enabled = archiveInfo?.canArchive == true
        ) { range ->
            val archiveId = repository.archive(accountId, range)
            setFragmentResult(ARCHIVE_REQUEST, Bundle().apply { putLong(KEY_ROWID, archiveId) })
        }
    }

    companion object {
        const val ARCHIVE_REQUEST = "archiveRequest"

        fun newInstance(account: FullAccount) = ArchiveDialogFragment().apply {
            arguments = Bundle().apply {
                putLong(KEY_ACCOUNTID, account.id)
                putString(KEY_LABEL, account.label)
            }
        }
    }
}
