package com.example.calendarevaht.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.calendarevaht.MainActivity
import com.example.calendarevaht.R
import com.example.calendarevaht.data.SettingsPreferences
import com.example.calendarevaht.data.ShiftPreferences
import com.example.calendarevaht.data.dataStore
import com.example.calendarevaht.domain.CycleCalculator
import com.example.calendarevaht.domain.ShiftEntry
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class NotifyKind { START, END }

data class NotifyEvent(val kind: NotifyKind, val shift: ShiftEntry)

object ShiftNotifyChecker {
    private const val CHANNEL_ID = "shift_events"
    private const val CHANNEL_NAME = "Вахты"
    private const val ID_START = 1101
    private const val ID_END = 1102

    private val lastStartKey = stringPreferencesKey("notify_last_start")
    private val lastEndKey = stringPreferencesKey("notify_last_end")
    private val dayFormat = DateTimeFormatter.ofPattern("dd.MM")

    /** Чистая логика без Android — проверяется JVM-тестом. */
    fun findEvents(entries: List<ShiftEntry>, today: LocalDate): List<NotifyEvent> {
        val tomorrow = today.plusDays(1)
        val result = mutableListOf<NotifyEvent>()

        entries.firstOrNull { it.start == tomorrow }?.let {
            result += NotifyEvent(NotifyKind.START, it)
        }
        entries.firstOrNull { it.start.isBefore(tomorrow) && it.end == tomorrow }?.let {
            result += NotifyEvent(NotifyKind.END, it)
        }
        return result
    }

    suspend fun run(context: Context, today: LocalDate = LocalDate.now()) {
        val settings = SettingsPreferences(context).settings.first()
        if (!settings.notifyShiftStart && !settings.notifyShiftEnd) return

        val template = ShiftPreferences(context).templates.first().firstOrNull { it.isMine } ?: return
        val entries = CycleCalculator.expandCycleToDays(
            template,
            today.minusDays(30),
            today.plusDays(90)
        )
        val events = findEvents(entries, today).filter { event ->
            when (event.kind) {
                NotifyKind.START -> settings.notifyShiftStart
                NotifyKind.END -> settings.notifyShiftEnd
            }
        }
        if (events.isEmpty()) return

        val stamp = today.toString()
        val prefs = context.dataStore.data.first()
        val lastStart = prefs[lastStartKey]
        val lastEnd = prefs[lastEndKey]

        val toShow = events.filter { event ->
            when (event.kind) {
                NotifyKind.START -> lastStart != stamp
                NotifyKind.END -> lastEnd != stamp
            }
        }
        if (toShow.isEmpty()) return

        ensureChannel(context)
        if (!canNotify(context)) return

        toShow.forEach { show(context, it) }

        // Запоминаем день, чтобы будильник и воркер не дали два уведомления
        context.dataStore.edit { editor ->
            toShow.forEach { event ->
                when (event.kind) {
                    NotifyKind.START -> editor[lastStartKey] = stamp
                    NotifyKind.END -> editor[lastEndKey] = stamp
                }
            }
        }
    }

    /** Кнопка «Проверить уведомление» в настройках: сразу показать образец. */
    fun notifyTest(context: Context): Boolean {
        ensureChannel(context)
        if (!canNotify(context)) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context, 1199, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Проверка уведомлений")
            .setContentText("Если вы это видите — напоминания о вахте работают")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(1199, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT)
        channel.description = "Напоминания о начале и конце вахты"
        manager.createNotificationChannel(channel)
    }

    private fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun show(context: Context, event: NotifyEvent) {
        val shift = event.shift
        val (id, title, text) = when (event.kind) {
            NotifyKind.START -> Triple(
                ID_START,
                "Завтра начинается вахта",
                "Выход ${shift.start.format(dayFormat)} — работа до ${shift.end.format(dayFormat)}"
            )
            NotifyKind.END -> Triple(
                ID_END,
                "Завтра последний день вахты",
                "Вахта заканчивается ${shift.end.format(dayFormat)}"
            )
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Разрешение отозвали — молча выходим
        }
    }
}
