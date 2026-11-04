package com.example.calendarevaht.domain

import com.example.calendarevaht.data.WorkCalendarParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Проверка производственного календаря: вшитые данные должны совпадать
 * с официальным календарём (файлы-образцы лежат в test/resources/calendars).
 */
class ProductionCalendarTest {

    private fun official(year: Int): Map<LocalDate, WorkDayInfo> {
        val stream = javaClass.classLoader!!.getResourceAsStream("calendars/RU-FEDERAL-$year.json")
        assertNotNull("нет файла-образца за $year", stream)
        return WorkCalendarParser.parse(stream!!.bufferedReader().readText())
    }

    @Test
    fun fallbackMatchesOfficialCalendar2026() {
        val official = official(2026)
        val fallback = ProductionCalendar.days(2026)
        assertEquals(365, fallback.size)
        official.forEach { (date, expected) ->
            val actual = fallback[date]
            assertNotNull("нет дня $date", actual)
            assertEquals("тип дня $date", expected.type, actual!!.type)
            assertEquals("сокращённый $date", expected.isShortened, actual.isShortened)
            assertEquals("часы $date", expected.hours40h, actual.hours40h, 0.001)
        }
    }

    @Test
    fun fallbackMatchesOfficialCalendar2027() {
        val official = official(2027)
        val fallback = ProductionCalendar.days(2027)
        assertEquals(365, fallback.size)
        official.forEach { (date, expected) ->
            val actual = fallback[date]
            assertNotNull("нет дня $date", actual)
            assertEquals("тип дня $date", expected.type, actual!!.type)
            assertEquals("сокращённый $date", expected.isShortened, actual.isShortened)
            assertEquals("часы $date", expected.hours40h, actual.hours40h, 0.001)
        }
    }

    @Test
    fun february2027_workingSaturdayCountedAsWorkingDay() {
        val days = ProductionCalendar.days(2027)
        val saturday = days[LocalDate.of(2027, 2, 20)]!!
        assertEquals(DayType.TRANSFERRED_WORKING, saturday.type)
        assertTrue("суббота 20.02.2027 должна считаться рабочей", saturday.type.isWorkingDay)
        assertEquals(7.0, saturday.hours40h, 0.001)

        val february = days.filterKeys { it.year == 2027 && it.monthValue == 2 }.values
        assertEquals("рабочих дней в феврале 2027", 19, february.count { it.type.isWorkingDay })
        assertEquals("норма часов февраля 2027", 151, february.sumOf { it.hours40h }.toInt())
    }

    @Test
    fun february2027_transferredDayOffIsNotWorkingDay() {
        val monday = ProductionCalendar.days(2027)[LocalDate.of(2027, 2, 22)]!!
        assertEquals(DayType.TRANSFERRED_DAY_OFF, monday.type)
        assertTrue(monday.type.isDayOff)
    }

    @Test
    fun year2027_totalsMatchOfficialCalendar() {
        val days = ProductionCalendar.days(2027).values
        assertEquals(247, days.count { it.type.isWorkingDay })
        assertEquals(14, days.count { it.type == DayType.PUBLIC_HOLIDAY })
        assertEquals(1972, days.sumOf { it.hours40h }.toInt())
    }

    @Test
    fun mergeKeepsNetworkDataAndFillsGaps() {
        val network = mapOf(
            LocalDate.of(2027, 2, 20) to WorkDayInfo(LocalDate.of(2027, 2, 20), DayType.WORKING, false, 8.0),
            LocalDate.of(2027, 3, 1) to WorkDayInfo(LocalDate.of(2027, 3, 1), DayType.UNKNOWN, false, 0.0)
        )
        val merged = ProductionCalendar.merge(network, 2027)

        // Данные сети не перезаписываются
        assertEquals(DayType.WORKING, merged[LocalDate.of(2027, 2, 20)]!!.type)
        // Неизвестный день заменяется официальным
        assertEquals(DayType.WORKING, merged[LocalDate.of(2027, 3, 1)]!!.type)
        // Пропущенный праздник добавляется
        assertEquals(DayType.PUBLIC_HOLIDAY, merged[LocalDate.of(2027, 1, 7)]!!.type)
        // Год, которого нет в запасе, не выдумываем
        assertTrue(ProductionCalendar.merge(emptyMap(), 2028).isEmpty())
    }
}
