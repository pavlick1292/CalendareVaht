package com.example.calendarevaht.notify

import com.example.calendarevaht.domain.CycleCalculator
import com.example.calendarevaht.domain.CycleRule
import com.example.calendarevaht.domain.CycleTemplate
import com.example.calendarevaht.domain.ShiftEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

// Проверки «завтра начало / конец вахты» на настоящем цикле 23/19 (старт 24.12.2025)
class ShiftNotifyCheckerTest {

    private fun template() = CycleTemplate(
        id = 1L,
        title = "Вахта 23/19",
        initialRule = CycleRule(workDays = 23, restDays = 19),
        startDate = LocalDate.of(2025, 12, 24),
        baseColor = 0xFF4CAF50,
        overrides = emptyList(),
        isMine = true,
        assignedPersonIds = listOf(1L)
    )

    private fun eventsAt(today: LocalDate): List<NotifyEvent> {
        val entries = CycleCalculator.expandCycleToDays(
            template(),
            today.minusDays(30),
            today.plusDays(90)
        )
        return ShiftNotifyChecker.findEvents(entries, today)
    }

    @Test
    fun dayBeforeStart_givesStartEvent() {
        // Отдых 06.11–24.11, вахта начинается 25.11.2026
        val events = eventsAt(LocalDate.of(2026, 11, 24))

        assertEquals(1, events.size)
        assertEquals(NotifyKind.START, events[0].kind)
        assertEquals(LocalDate.of(2026, 11, 25), events[0].shift.start)
    }

    @Test
    fun dayBeforeEnd_givesEndEvent() {
        // Вахта 14.10–05.11.2026, последний день 05.11
        val events = eventsAt(LocalDate.of(2026, 11, 4))

        assertEquals(1, events.size)
        assertEquals(NotifyKind.END, events[0].kind)
        assertEquals(LocalDate.of(2026, 11, 5), events[0].shift.end)
    }

    @Test
    fun middleOfShift_givesNothing() {
        assertTrue(eventsAt(LocalDate.of(2026, 11, 1)).isEmpty())
    }

    @Test
    fun restDay_givesNothing() {
        assertTrue(eventsAt(LocalDate.of(2026, 11, 10)).isEmpty())
    }

    @Test
    fun singleDayShift_givesOnlyStart() {
        val entries = listOf(ShiftEntry(1L, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10), 0xFF4CAF50))
        val events = ShiftNotifyChecker.findEvents(entries, LocalDate.of(2026, 12, 9))

        assertEquals(1, events.size)
        assertEquals(NotifyKind.START, events[0].kind)
    }
}
