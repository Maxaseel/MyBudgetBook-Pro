package com.maxaseel.mybudgetpro

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.maxaseel.mybudgetpro.service.AutoBackupWorker
import com.maxaseel.mybudgetpro.service.DailyExchangeRateDownloadService
import com.maxaseel.mybudgetpro.service.PlanExecutor
import com.maxaseel.mybudgetpro.sync.GenericAccountService
import com.maxaseel.mybudgetpro.util.doAsync

class ExecutionTrigger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        doAsync {
            val prefHandler = MyApplication.instance.prefHandler
            when (intent.action) {
                "TRIGGER_SYNC" -> GenericAccountService.requestSync(
                    intent.getStringExtra("ACCOUNT")!!
                )

                "TRIGGER_PLANNER" -> PlanExecutor.enqueueSelf(context, prefHandler, true)

                "TRIGGER_BACKUP" -> AutoBackupWorker.enqueue(context)

                "TRIGGER_EXCHANGE_RATE_DOWNLOAD" -> DailyExchangeRateDownloadService.enqueue(
                    context
                )
            }
        }
    }
}
