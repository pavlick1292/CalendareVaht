package com.example.calendarevaht.widget
import com.example.calendarevaht.R
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import androidx.core.graphics.toColorInt
import androidx.work.*
import com.example.calendarevaht.MainActivity
import com.example.calendarevaht.data.ShiftPreferences
import com.example.calendarevaht.domain.CycleCalculator
import com.example.calendarevaht.domain.CycleTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

class ShiftWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        // goAsync() даёт нам время дочитать prefs, даже если процесс попытаются убить
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { id ->
                    updateWidget(appContext, appWidgetManager, id)
                }
                scheduleDailyRefresh(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appContext = context.applicationContext

        when (intent.action) {
            ACTION_THEME -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val current = WidgetTheme.getTheme(appContext)
                        WidgetTheme.setTheme(appContext, WidgetTheme.nextTheme(current))
                        refreshAll(appContext)   // suspend, дожидаемся
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        // ВАЖНО: пакет с одним "a" — как namespace/applicationId
        const val ACTION_THEME = "com.example.calendarevaht.widget.THEME"
        private const val DAILY_WORK_NAME = "ShiftWidgetDailyRefresh"

        /** Перерисовывает все экземпляры виджета. suspend — можно дождаться. */
        suspend fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, ShiftWidgetProvider::class.java)
            )
            ids.forEach { updateWidget(context, manager, it) }
        }

        private suspend fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) = withContext(Dispatchers.IO) {
            val prefs = ShiftPreferences(context)
            val templates = prefs.templates.first()
            val mine = templates.firstOrNull { it.isMine }

            val result = calculateStatus(mine, LocalDate.now())
            val theme = WidgetTheme.getTheme(context)

            val layoutId = when (theme) {
                WidgetTheme.THEME_LIGHT -> R.layout.widget_light
                WidgetTheme.THEME_TRANSPARENT -> R.layout.widget_transparent
                else -> R.layout.widget_dark
            }

            val views = RemoteViews(context.packageName, layoutId)

            when {
                result.daysToHome != null -> {
                    views.setTextViewText(R.id.widgetToWork, result.daysToHome.toString())
                    views.setTextViewText(R.id.widgetLabelToWork, "до дома")
                }
                result.daysToWork != null -> {
                    views.setTextViewText(R.id.widgetToWork, result.daysToWork.toString())
                    views.setTextViewText(R.id.widgetLabelToWork, "до вахты")
                }
                else -> {
                    views.setTextViewText(R.id.widgetToWork, "—")
                    views.setTextViewText(R.id.widgetLabelToWork, "нет данных")
                }
            }

            views.setTextViewText(R.id.widgetTitle, result.title)
            views.setProgressBar(R.id.widgetProgress, 100, result.progress, false)

            if (theme == WidgetTheme.THEME_LIGHT) {
                views.setTextColor(R.id.widgetToWork, "#121212".toColorInt())
                views.setTextColor(R.id.widgetLabelToWork, "#555555".toColorInt())
                views.setTextColor(R.id.widgetTitle, "#121212".toColorInt())
            } else {
                views.setTextColor(R.id.widgetToWork, Color.WHITE)
                views.setTextColor(R.id.widgetLabelToWork, "#CCCCCC".toColorInt())
                views.setTextColor(R.id.widgetTitle, Color.WHITE)
            }

            val openIntent = Intent(context, MainActivity::class.java)
            val openPending = PendingIntent.getActivity(
                context, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetRoot, openPending)

            val themeIntent = Intent(context, ShiftWidgetProvider::class.java).apply {
                action = ACTION_THEME
            }
            val themePending = PendingIntent.getBroadcast(
                context, 2, themeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetTheme, themePending)

            manager.updateAppWidget(widgetId, views)
        }

        /**
         * Планирует ежедневное обновление.
         * UPDATE (а не KEEP) — чтобы при изменении интервала/constraints
         * старое задание заменялось новым.
         */
        fun scheduleDailyRefresh(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
                .setRequiresBatteryNotLow(false)
                .build()

            val dailyWork = PeriodicWorkRequestBuilder<WidgetDailyWorker>(
                24, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .setInitialDelay(calculateInitialDelay(), TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                DAILY_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                dailyWork
            )
        }

        /** Задержка до ближайшего 00:05 (чтобы виджет обновился сразу после полуночи). */
        private fun calculateInitialDelay(): Long {
            val now = LocalDateTime.now()
            val next = now.toLocalDate().atTime(0, 5)
            var delay = Duration.between(now, next).toMillis()
            if (delay <= 0) delay += TimeUnit.DAYS.toMillis(1)
            return delay
        }

        private data class WidgetStatus(
            val daysToWork: Int?,
            val daysToHome: Int?,
            val title: String,
            val progress: Int
        )

        private fun calculateStatus(template: CycleTemplate?, today: LocalDate): WidgetStatus {
            if (template == null) return WidgetStatus(null, null, "Моя вахта", 0)

            val horizon = today.plusDays(365)
            val entries = CycleCalculator.expandCycleToDays(
                template, today.minusDays(365), horizon
            )

            val currentShift = entries.firstOrNull {
                !today.isBefore(it.start) && !today.isAfter(it.end)
            }
            if (currentShift != null) {
                val total = ChronoUnit.DAYS.between(currentShift.start, currentShift.end).toInt() + 1
                val currentDay = ChronoUnit.DAYS.between(currentShift.start, today).toInt() + 1
                val toHome = total - currentDay + 1 // <-- ВОТ ТУТ + 1
                val progress = ((currentDay.toFloat() / total) * 100).toInt()
                return WidgetStatus(null, toHome, "Идёт вахта", progress)
            }

            val nextShift = entries.firstOrNull { it.start.isAfter(today) }
            val prevShift = entries.lastOrNull { it.end.isBefore(today) }

            if (nextShift != null && prevShift != null) {
                val totalRest = ChronoUnit.DAYS.between(prevShift.end, nextShift.start).toInt() - 1
                val currentRest = ChronoUnit.DAYS.between(prevShift.end, today).toInt()
                val toWork = ChronoUnit.DAYS.between(today, nextShift.start).toInt()
                val progress = if (totalRest > 0) {
                    ((currentRest.toFloat() / totalRest) * 100).toInt()
                } else 0
                return WidgetStatus(toWork, null, "Отдых", progress)
            } else if (nextShift != null) {
                val toWork = ChronoUnit.DAYS.between(today, nextShift.start).toInt()
                return WidgetStatus(toWork, null, "До вахты", 0)
            }

            return WidgetStatus(null, null, "Нет данных", 0)
        }
    }
}