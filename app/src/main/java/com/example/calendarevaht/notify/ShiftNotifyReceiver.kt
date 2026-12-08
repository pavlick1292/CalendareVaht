package com.example.calendarevaht.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ShiftNotifyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                ShiftNotifyChecker.run(appContext)
            } finally {
                // Ставим следующий будильник на завтра
                ShiftNotifyScheduler.scheduleNext(appContext)
                pendingResult.finish()
            }
        }
    }
}
