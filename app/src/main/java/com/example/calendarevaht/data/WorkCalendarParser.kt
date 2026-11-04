package com.example.calendarevaht.data

import com.example.calendarevaht.data.network.WorkCalendarResponse
import com.example.calendarevaht.domain.DayType
import com.example.calendarevaht.domain.WorkDayInfo
import com.google.gson.Gson
import java.time.LocalDate

/** Разбор производственного календаря. Отдельно от хранилища, чтобы можно было проверять тестами. */
object WorkCalendarParser {

    private val gson = Gson()

    fun parse(json: String): Map<LocalDate, WorkDayInfo> {
        val response = try {
            gson.fromJson(json, WorkCalendarResponse::class.java)
        } catch (e: Exception) {
            null
        }
        return parseResponse(response)
    }

    fun parseResponse(response: WorkCalendarResponse?): Map<LocalDate, WorkDayInfo> {
        val result = mutableMapOf<LocalDate, WorkDayInfo>()
        response?.days?.forEach { dto ->
            val raw = dto.date ?: return@forEach
            val date = try {
                LocalDate.parse(raw)
            } catch (e: Exception) {
                return@forEach
            }
            result[date] = WorkDayInfo(
                date = date,
                type = typeOf(dto.type),
                isShortened = dto.shortened ?: false,
                hours40h = dto.hours?.h40 ?: 0.0,
                holidayName = dto.holidayName?.trim()?.takeIf { it.isNotEmpty() }
            )
        }
        return result
    }

    fun typeOf(raw: String?): DayType = when (raw) {
        "WORKING" -> DayType.WORKING
        "SHORTENED_WORKING" -> DayType.SHORTENED_WORKING
        "TRANSFERRED_WORKING" -> DayType.TRANSFERRED_WORKING
        "WEEKEND" -> DayType.WEEKEND
        "TRANSFERRED_DAY_OFF" -> DayType.TRANSFERRED_DAY_OFF
        "PUBLIC_HOLIDAY" -> DayType.PUBLIC_HOLIDAY
        else -> DayType.UNKNOWN
    }
}
