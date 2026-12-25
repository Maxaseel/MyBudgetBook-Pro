package com.maxaseel.mybudgetpro.dialog

import android.os.Bundle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.activityViewModels
import com.maxaseel.mybudgetpro.R
import com.maxaseel.mybudgetpro.activity.BaseActivity
import com.maxaseel.mybudgetpro.compose.DateRangePickerScaffold
import com.maxaseel.mybudgetpro.injector
import com.maxaseel.mybudgetpro.provider.KEY_SOURCE
import com.maxaseel.mybudgetpro.retrofit.ExchangeRateApi
import com.maxaseel.mybudgetpro.util.safeMessage
import com.maxaseel.mybudgetpro.util.transformForUser
import com.maxaseel.mybudgetpro.viewmodel.PriceHistoryViewModel

class BatchPriceDownloadDialogFragment : ComposeBaseDialogFragment2() {

    private val viewmodel: PriceHistoryViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        injector.inject(this)
    }

    override val fullScreenIfNotLarge = true

    private val source: ExchangeRateApi
        get() = ExchangeRateApi.getByName(requireArguments().getString(KEY_SOURCE)!!)

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun BuildContent() {
        DateRangePickerScaffold(
            confirmButtonText = stringResource(R.string.batch_download),
            warning = if (source == ExchangeRateApi.Frankfurter) {
                null
            } else {
                getString(R.string.warning_batch_download_quota, source.host)
            }
        ) { (start, end) ->
            try {
                viewmodel.loadTimeSeries(source, start, end)
            } catch (e: Exception) {
                (requireActivity() as? BaseActivity)?.showSnackBar(
                    e.transformForUser(
                        requireContext(),
                        viewmodel.commodity,
                        viewmodel.homeCurrency
                    ).safeMessage
                )
            }
        }
    }

    companion object {
        fun newInstance(source: String) = BatchPriceDownloadDialogFragment().apply {
            arguments = Bundle().apply {
                putSerializable(KEY_SOURCE, source)
            }
        }
    }
}
