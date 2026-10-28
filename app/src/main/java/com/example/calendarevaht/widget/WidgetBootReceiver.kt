package com.example.calendarevaht.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WidgetBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Перепланируем будильник и обновляем виджет
                WidgetRefreshScheduler.init(appContext)
                ShiftWidgetProvider.refreshAll(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }
}