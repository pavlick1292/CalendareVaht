package com.example.calendarevaht.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import androidx.core.graphics.toColorInt
import com.example.calendarevaht.BuildConfig
import com.example.calendarevaht.MainActivity
import com.example.calendarevaht.R
import com.example.calendarevaht.data.ShiftPreferences
import com.example.calendarevaht.domain.CycleCalculator
import com.example.calendarevaht.domain.CycleTemplate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class ShiftWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                appWidgetIds.forEach { id ->
                    updateWidget(appContext, appWidgetManager, id)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    // Этот метод можно оставить пустым, так как высоту мы зафиксировали
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidget(context.applicationContext, appWidgetManager, appWidgetId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshScheduler.init(context.applicationContext)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetRefreshScheduler.destroy(context.applicationContext)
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
                        refreshAll(appContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
            WidgetRefreshScheduler.ACTION_REFRESH -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        refreshAll(appContext)
                        WidgetRefreshScheduler.init(appContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        val ACTION_THEME = "${BuildConfig.APPLICATION_ID}.widget.THEME"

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

            val today = LocalDate.now()
            val result = calculateStatus(mine, today)
            val theme = WidgetTheme.getTheme(context)

            // Так как виджет только один (узкий), грузим layout по теме
            val layoutId = when (theme) {
                WidgetTheme.THEME_LIGHT -> R.layout.widget_light
                WidgetTheme.THEME_TRANSPARENT -> R.layout.widget_transparent
                else -> R.layout.widget_dark
            }

            val views = RemoteViews(context.packageName, layoutId)

            // 1. Основная цифра и подпись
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

            // 2. Цвета текста
            if (theme == WidgetTheme.THEME_LIGHT) {
                views.setTextColor(R.id.widgetToWork, "#121212".toColorInt())
                views.setTextColor(R.id.widgetLabelToWork, "#555555".toColorInt())
                views.setTextColor(R.id.widgetTitle, "#121212".toColorInt())
            } else {
                views.setTextColor(R.id.widgetToWork, Color.WHITE)
                views.setTextColor(R.id.widgetLabelToWork, "#CCCCCC".toColorInt())
                views.setTextColor(R.id.widgetTitle, Color.WHITE)
            }

            // 3. Клики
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

        private data class WidgetStatus(
            val daysToWork: Int?,
            val daysToHome: Int?,
            val title: String,
            val progress: Int,
            val endDate: LocalDate?
        )

        private fun calculateStatus(template: CycleTemplate?, today: LocalDate): WidgetStatus {
            if (template == null) return WidgetStatus(null, null, "Моя вахта", 0, null)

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
                val toHome = total - currentDay + 1
                val progress = ((currentDay.toFloat() / total) * 100).toInt()
                return WidgetStatus(null, toHome, "Идёт вахта", progress, currentShift.end)
            }

            val nextShift = entries.firstOrNull { it.start.isAfter(today) }
            val prevShift = entries.lastOrNull { it.end.isBefore(today) }

            if (nextShift != null && prevShift != null) {
                val totalRest = ChronoUnit.DAYS.between(prevShift.end, nextShift.start).toInt() - 1
                val currentRest = ChronoUnit.DAYS.between(prevShift.end, today).toInt()
                val toWork = ChronoUnit.DAYS.between(today, nextShift.start).toInt()
                val progress = if (totalRest > 0) ((currentRest.toFloat() / totalRest) * 100).toInt() else 0
                return WidgetStatus(toWork, null, "Отдых", progress, nextShift.start)
            } else if (nextShift != null) {
                val toWork = ChronoUnit.DAYS.between(today, nextShift.start).toInt()
                return WidgetStatus(toWork, null, "До вахты", 0, nextShift.start)
            }

            return WidgetStatus(null, null, "Нет данных", 0, null)
        }
    }
}