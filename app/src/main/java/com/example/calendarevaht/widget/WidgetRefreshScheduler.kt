package com.example.calendarevaht.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object WidgetRefreshScheduler {
    private const val REQ_CODE = 1001
    private const val WORK_NAME = "widget_backup_refresh"
    const val ACTION_REFRESH = "com.example.calendarevaht.widget.REFRESH"

    // Ресивер разблокировки экрана
    private var unlockReceiver: BroadcastReceiver? = null

    fun init(context: Context) {
        scheduleNextMidnight(context)
        registerUnlockReceiver(context)
        scheduleBackupWork(context)
    }

    fun destroy(context: Context) {
        cancelNextMidnight(context)
        unregisterUnlockReceiver(context)
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }

    // Страховка: если будильник потеряется, виджет всё равно обновится
    private fun scheduleBackupWork(context: Context) {
        val request = PeriodicWorkRequestBuilder<WidgetDailyWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private fun scheduleNextMidnight(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ShiftWidgetProvider::class.java).apply {
            action = ACTION_REFRESH
        }
        val pi = PendingIntent.getBroadcast(
            context, REQ_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(0, 5)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (e: SecurityException) {
            // Фоллбэк на неточный будильник, если система запретила точный
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    private fun cancelNextMidnight(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ShiftWidgetProvider::class.java).apply {
            action = ACTION_REFRESH
        }
        val pi = PendingIntent.getBroadcast(
            context, REQ_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    private fun registerUnlockReceiver(context: Context) {
        if (unlockReceiver != null) return
        unlockReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == Intent.ACTION_USER_PRESENT) {
                    val appContext = ctx.applicationContext
                    CoroutineScope(Dispatchers.IO).launch {
                        ShiftWidgetProvider.refreshAll(appContext)
                    }
                }
            }
        }
        context.registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT))
    }

    private fun unregisterUnlockReceiver(context: Context) {
        unlockReceiver?.let {
            try { context.unregisterReceiver(it) } catch (_: Exception) {}
        }
        unlockReceiver = null
    }
}