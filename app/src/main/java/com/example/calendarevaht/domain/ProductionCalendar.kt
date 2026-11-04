package com.example.calendarevaht.domain

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Производственный календарь, вшитый в программу.
 * Нужен, когда нет интернета: сеть всегда важнее, эти данные только дополняют её.
 * 2027 год — постановление Правительства РФ от 17.09.2026 N 1187.
 */
object ProductionCalendar {

    private const val WORK_HOURS = 8.0
    private const val SHORT_HOURS = 7.0

    private fun d(year: Int, month: Int, day: Int) = LocalDate.of(year, month, day)

    private val years: Set<Int> = setOf(2026, 2027)

    private val holidays: Map<Int, Map<LocalDate, String>> = mapOf(
        2026 to holidayMap(2026),
        2027 to holidayMap(2027)
    )

    // Перенесённые выходные
    private val daysOff: Map<Int, Set<LocalDate>> = mapOf(
        2026 to setOf(d(2026, 1, 9), d(2026, 3, 9), d(2026, 5, 11), d(2026, 12, 31)),
        2027 to setOf(d(2027, 2, 22), d(2027, 5, 3), d(2027, 5, 10), d(2027, 6, 14), d(2027, 11, 5), d(2027, 12, 31))
    )

    // Выходные, объявленные рабочими днями
    private val workingWeekend: Map<Int, Set<LocalDate>> = mapOf(
        2027 to setOf(d(2027, 2, 20))
    )

    // Сокращённые рабочие дни
    private val shortened: Map<Int, Set<LocalDate>> = mapOf(
        2026 to setOf(d(2026, 4, 30), d(2026, 5, 8), d(2026, 6, 11), d(2026, 11, 3)),
        2027 to setOf(d(2027, 4, 30), d(2027, 6, 11), d(2027, 11, 3))
    )

    private fun holidayMap(year: Int): Map<LocalDate, String> {
        val map = mutableMapOf<LocalDate, String>()
        for (day in 1..6) map[d(year, 1, day)] = "Новогодние каникулы"
        map[d(year, 1, 7)] = "Рождество Христово"
        map[d(year, 1, 8)] = "Новогодние каникулы"
        map[d(year, 2, 23)] = "День защитника Отечества"
        map[d(year, 3, 8)] = "Международный женский день"
        map[d(year, 5, 1)] = "Праздник Весны и Труда"
        map[d(year, 5, 9)] = "День Победы"
        map[d(year, 6, 12)] = "День России"
        map[d(year, 11, 4)] = "День народного единства"
        return map
    }

    fun hasYear(year: Int): Boolean = years.contains(year)

    /** Весь год целиком: выходные по дням недели плюс официальные исключения. */
    fun days(year: Int): Map<LocalDate, WorkDayInfo> {
        if (!hasYear(year)) return emptyMap()

        val result = mutableMapOf<LocalDate, WorkDayInfo>()
        var date = LocalDate.of(year, 1, 1)
        while (date.year == year) {
            val weekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
            result[date] = WorkDayInfo(
                date = date,
                type = if (weekend) DayType.WEEKEND else DayType.WORKING,
                isShortened = false,
                hours40h = if (weekend) 0.0 else WORK_HOURS
            )
            date = date.plusDays(1)
        }

        workingWeekend[year]?.forEach { day ->
            result[day] = WorkDayInfo(day, DayType.TRANSFERRED_WORKING, true, SHORT_HOURS)
        }
        shortened[year]?.forEach { day ->
            result[day] = WorkDayInfo(day, DayType.SHORTENED_WORKING, true, SHORT_HOURS)
        }
        daysOff[year]?.forEach { day ->
            result[day] = WorkDayInfo(day, DayType.TRANSFERRED_DAY_OFF, false, 0.0)
        }
        holidays[year]?.forEach { (day, name) ->
            result[day] = WorkDayInfo(day, DayType.PUBLIC_HOLIDAY, false, 0.0, name)
        }
        return result
    }

    /** Дополняет данные из сети: их значения не трогаем, добавляем только пропущенное. */
    fun merge(map: Map<LocalDate, WorkDayInfo>, year: Int): Map<LocalDate, WorkDayInfo> {
        if (!hasYear(year)) return map
        val result = map.toMutableMap()
        days(year).forEach { (date, info) ->
            val known = result[date]
            if (known == null || known.type == DayType.UNKNOWN) result[date] = info
        }
        return result
    }
}
