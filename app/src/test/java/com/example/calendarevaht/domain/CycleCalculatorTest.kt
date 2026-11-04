package com.example.calendarevaht.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// Проверки расчёта вахт на настоящих данных: цикл 23/19, старт 24.12.2025
class CycleCalculatorTest {

    private fun template(overrides: List<ShiftOverride> = emptyList()) = CycleTemplate(
        id = 1L,
        title = "Вахта 23/19",
        initialRule = CycleRule(workDays = 23, restDays = 19),
        startDate = LocalDate.of(2025, 12, 24),
        baseColor = 0xFF4CAF50,
        overrides = overrides,
        isMine = true,
        assignedPersonIds = listOf(1L)
    )

    private fun shiftAt(entries: List<ShiftEntry>, date: LocalDate) =
        entries.firstOrNull { !date.isBefore(it.start) && !date.isAfter(it.end) }

    private fun expand(
        overrides: List<ShiftOverride> = emptyList(),
        from: LocalDate = LocalDate.of(2026, 1, 1),
        to: LocalDate = LocalDate.of(2027, 12, 31)
    ) = CycleCalculator.expandCycleToDays(template(overrides), from, to)

    @Test
    fun withoutOverrides_3November2026_isDay21Of23() {
        val today = LocalDate.of(2026, 11, 3)
        val current = shiftAt(expand(), today)!!

        assertEquals(LocalDate.of(2026, 10, 14), current.start)
        assertEquals(LocalDate.of(2026, 11, 5), current.end)
        assertEquals(21, ChronoUnit.DAYS.between(current.start, today).toInt() + 1)
    }

    @Test
    fun withoutOverrides_restAfterShiftIs19Days() {
        val entries = expand(to = LocalDate.of(2026, 12, 31))
        // Вахта, которая идёт 1 ноября: 14.10 - 05.11
        val current = shiftAt(entries, LocalDate.of(2026, 11, 1))!!

        assertEquals(LocalDate.of(2026, 10, 14), current.start)
        assertEquals(LocalDate.of(2026, 11, 5), current.end)
        // Отдых 06.11 - 24.11 (19 дней), следующая вахта - 25.11
        val next = entries.first { it.start.isAfter(current.start) }
        assertEquals(LocalDate.of(2026, 11, 25), next.start)
        assertEquals(20, ChronoUnit.DAYS.between(current.end, next.start).toInt())
    }

    @Test
    fun override_movesShiftAndAllFollowing() {
        val ov = ShiftOverride(
            originalStart = LocalDate.of(2027, 1, 6),
            newStart = LocalDate.of(2027, 1, 13),
            workDays = 23,
            restDays = 19,
            shiftSubsequent = true
        )
        val entries = expand(listOf(ov), LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30))

        val moved = entries.first { it.start == LocalDate.of(2027, 1, 13) }
        assertEquals(LocalDate.of(2027, 2, 4), moved.end)
        // Старой даты больше нет
        assertNull(entries.firstOrNull { it.start == LocalDate.of(2027, 1, 6) })
        // Следующая вахта сдвинута на те же 7 дней: было 17.02, стало 24.02
        assertEquals(LocalDate.of(2027, 2, 24), entries.first { it.start.isAfter(moved.start) }.start)
    }

    // Изменение вахты задаёт новый ритм: отработали workDays, отдохнули restDays
    @Test
    fun override_restDaysChangesRestAfterShift() {
        val ov = ShiftOverride(
            originalStart = LocalDate.of(2027, 1, 6),
            newStart = LocalDate.of(2027, 1, 13),
            workDays = 23,
            restDays = 5,
            shiftSubsequent = true
        )
        val entries = expand(listOf(ov), LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 30))
        val moved = entries.first { it.start == LocalDate.of(2027, 1, 13) }

        assertEquals(LocalDate.of(2027, 2, 4), moved.end)
        // Отдых 5 дней: следующая вахта 10.02, а не 24.02
        assertEquals(LocalDate.of(2027, 2, 10), entries.first { it.start.isAfter(moved.start) }.start)
    }

    // Второе изменение применяется, хотя первое уже сдвинуло весь график
    @Test
    fun secondOverrideIsAppliedAfterFirstShift() {
        val first = ShiftOverride(
            originalStart = LocalDate.of(2027, 1, 6),
            newStart = LocalDate.of(2027, 1, 13),
            workDays = 23,
            restDays = 19,
            shiftSubsequent = true
        )
        val second = ShiftOverride(
            originalStart = LocalDate.of(2027, 3, 31),
            newStart = LocalDate.of(2027, 4, 5),
            workDays = 23,
            restDays = 19,
            shiftSubsequent = true
        )
        val entries = expand(listOf(first, second), LocalDate.of(2026, 12, 1), LocalDate.of(2027, 8, 31))

        // Вторая изменённая вахта сдвинулась с 07.04 на 05.04
        val moved = entries.first { it.start == LocalDate.of(2027, 4, 5) }
        assertEquals(LocalDate.of(2027, 4, 27), moved.end)
        assertNull(entries.firstOrNull { it.start == LocalDate.of(2027, 3, 31) })
        // И следующая за ней: было 19.05, стало 17.05 (отдых 19 дней)
        assertEquals(LocalDate.of(2027, 5, 17), entries.first { it.start.isAfter(moved.start) }.start)
    }

    // Длинная вахта при "сохранить старый ритм" срастается со следующей в один блок
    @Test
    fun longShiftWithoutShiftingSubsequent_mergesWithNext() {
        val ov = ShiftOverride(
            originalStart = LocalDate.of(2027, 1, 6),
            newStart = LocalDate.of(2027, 1, 6),
            workDays = 50,
            restDays = 19,
            shiftSubsequent = false
        )
        val entries = expand(listOf(ov), LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30))
        val merged = shiftAt(entries, LocalDate.of(2027, 2, 20))!!

        assertEquals(LocalDate.of(2027, 1, 6), merged.start)
        assertEquals(LocalDate.of(2027, 3, 11), merged.end)
    }
}
