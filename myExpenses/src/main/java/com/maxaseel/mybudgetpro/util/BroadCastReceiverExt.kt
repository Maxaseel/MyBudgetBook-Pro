package com.maxaseel.mybudgetpro.util

import android.content.BroadcastReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler

fun BroadcastReceiver.doAsync(
    block: suspend () -> Unit
) {
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            block()
        } finally {
            try {
                pendingResult.finish()
            } catch (e: Exception) {
                CrashHandler.report(e)
            }
        }
    }
}
