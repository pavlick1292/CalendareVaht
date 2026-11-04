package com.example.calendarevaht.data

import android.content.Context
import android.util.Log
import com.example.calendarevaht.data.network.CalendarApi
import com.example.calendarevaht.domain.DayType
import com.example.calendarevaht.domain.MonthNorm
import com.example.calendarevaht.domain.ProductionCalendar
import com.example.calendarevaht.domain.WorkDayInfo
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.TimeUnit

class WorkCalendarRepository(context: Context) {
    private val prefs = ShiftPreferences(context)
    private val gson = Gson()

    /** Обновляет календарь текущего года, если он старше 30 дней. */
    suspend fun ensureCalendarLoaded(force: Boolean = false): Boolean {
        val year = LocalDate.now().year
        val updated = prefs.lastCalendarUpdate(year).first()
        val ageDays = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - updated)
        if (!force && updated > 0 && ageDays < 30) return true
        return download(year) != null
    }

    /**
     * Календарь за год: из кэша, при устаревании — из сети.
     * Если сети нет, данные дополняются вшитым официальным календарём.
     */
    suspend fun getWorkDays(year: Int = LocalDate.now().year): Map<LocalDate, WorkDayInfo> {
        val cached = prefs.workCalendarJson(year).first()
        val updated = prefs.lastCalendarUpdate(year).first()
        val ageDays = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - updated)
        val stale = year == LocalDate.now().year && ageDays >= 30

        val fromCache = cached?.let { WorkCalendarParser.parse(it) }.orEmpty()
        if (cached != null && !stale) return ProductionCalendar.merge(fromCache, year)

        val fresh = download(year)
        return ProductionCalendar.merge(fresh ?: fromCache, year)
    }

    private suspend fun download(year: Int): Map<LocalDate, WorkDayInfo>? = try {
        val response = CalendarApi.service.getYear(year)
        prefs.saveWorkCalendar(year, gson.toJson(response))
        WorkCalendarParser.parseResponse(response)
    } catch (e: Exception) {
        Log.e("CalendarRepo", "Не удалось скачать календарь за $year", e)
        null
    }

    suspend fun getMonthlyNorms(year: Int = LocalDate.now().year): List<MonthNorm> {
        val daysMap = getWorkDays(year)
        if (daysMap.isEmpty()) return emptyList()

        return (1..12).map { m ->
            val ym = YearMonth.of(year, m)
            val days = daysMap.filterKeys { YearMonth.from(it) == ym }.values

            MonthNorm(
                month = m,
                calendarDays = ym.lengthOfMonth(),
                workingDays = days.count { it.type.isWorkingDay },
                weekendDays = days.count { it.type == DayType.WEEKEND || it.type == DayType.TRANSFERRED_DAY_OFF },
                holidayDays = days.count { it.type == DayType.PUBLIC_HOLIDAY },
                shortenedDays = days.count { it.isShortened },
                normHours40h = days.sumOf { it.hours40h }.toInt()
            )
        }
    }
}
