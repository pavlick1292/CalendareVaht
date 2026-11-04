package com.example.calendarevaht.domain

import java.time.LocalDate

enum class DayType {
    WORKING,
    SHORTENED_WORKING,
    TRANSFERRED_WORKING,
    WEEKEND,
    TRANSFERRED_DAY_OFF,
    PUBLIC_HOLIDAY,
    UNKNOWN;

    // Рабочий день по производственному календарю
    val isWorkingDay: Boolean
        get() = this == WORKING || this == SHORTENED_WORKING || this == TRANSFERRED_WORKING

    // Нерабочий день: выходной, перенос или праздник
    val isDayOff: Boolean
        get() = this == WEEKEND || this == TRANSFERRED_DAY_OFF || this == PUBLIC_HOLIDAY
}

data class WorkDayInfo(
    val date: LocalDate,
    val type: DayType,
    val isShortened: Boolean,
    val hours40h: Double,
    val holidayName: String? = null
)

data class MonthNorm(
    val month: Int,
    val calendarDays: Int,
    val workingDays: Int,
    val weekendDays: Int,
    val holidayDays: Int,
    val shortenedDays: Int,
    val normHours40h: Int
)
