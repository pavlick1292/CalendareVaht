package com.example.calendarevaht.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object CycleCalculator {

    fun expandCycleToDays(
        template: CycleTemplate,
        from: LocalDate,
        to: LocalDate
    ): List<ShiftEntry> {
        if (to.isBefore(from)) return emptyList()

        if (template.isOneTime) {
            val end = template.endDate ?: return emptyList()
            val realStart = maxOf(from, template.startDate)
            val realEnd = minOf(to, end)
            if (realEnd.isBefore(realStart)) return emptyList()
            return listOf(ShiftEntry(template.id, realStart, realEnd, template.baseColor, "вахта"))
        }

        // Генерируем базовую сетку ВСЕГДА от startDate до max(to, from + 5 лет)
        val generationEnd = maxOf(to, from.plusYears(5))
        val baseShifts = generateForwardShifts(template, template.startDate, generationEnd).toMutableList()

        if (baseShifts.isEmpty() && template.overrides.isEmpty()) return emptyList()

        val sortedOverrides = template.overrides.sortedBy { it.originalStart }

        // Насколько уже сдвинуты вахты после предыдущих изменений
        var cumulativeShift = 0L

        for (ov in sortedOverrides) {
            // Ищем вахту по исходной дате с учётом прежних сдвигов
            val targetStart = ov.originalStart.plusDays(cumulativeShift)
            val index = baseShifts.indexOfFirst { it.start == targetStart }
            if (index < 0) continue

            val original = baseShifts[index]
            baseShifts[index] = original.copy(
                start = ov.newStart,
                end = ov.newStart.plusDays(ov.workDays.toLong() - 1)
            )

            if (!ov.shiftSubsequent) continue

            // Новый ритм: отработали workDays, отдохнули restDays — дальше как раньше
            val nextStart = ov.newStart.plusDays((ov.workDays + ov.restDays).toLong())
            val nextOld = baseShifts.getOrNull(index + 1)?.start ?: continue
            val delta = ChronoUnit.DAYS.between(nextOld, nextStart)
            if (delta == 0L) continue

            for (i in index + 1 until baseShifts.size) {
                baseShifts[i] = baseShifts[i].let {
                    it.copy(start = it.start.plusDays(delta), end = it.end.plusDays(delta))
                }
            }
            cumulativeShift += delta
        }

        val sorted = baseShifts
            .filter { !it.end.isBefore(from) && !it.start.isAfter(to) }
            .sortedBy { it.start }

        if (sorted.isEmpty()) return emptyList()

        val merged = mutableListOf<ShiftEntry>()
        var current = sorted.first()
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (!next.start.isAfter(current.end.plusDays(1))) {
                current = current.copy(end = maxOf(current.end, next.end))
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    private fun generateForwardShifts(
        template: CycleTemplate,
        from: LocalDate,
        to: LocalDate
    ): List<ShiftEntry> {
        val list = mutableListOf<ShiftEntry>()
        val cycleLen = template.initialRule.workDays + template.initialRule.restDays
        if (cycleLen <= 0) return list

        // Жёстко стартуем от startDate шаблона, чтобы offset был корректным
        var d = maxOf(template.startDate, from)
        val endLimit = to

        while (!d.isAfter(endLimit)) {
            val offset = ChronoUnit.DAYS.between(template.startDate, d).toInt()
            val inCycle = ((offset % cycleLen) + cycleLen) % cycleLen
            val isWork = inCycle < template.initialRule.workDays

            if (isWork) {
                var end = d
                var next = d.plusDays(1)
                while (!next.isAfter(endLimit)) {
                    val off2 = ChronoUnit.DAYS.between(template.startDate, next).toInt()
                    val inCyc2 = ((off2 % cycleLen) + cycleLen) % cycleLen
                    if (inCyc2 < template.initialRule.workDays) {
                        end = next
                        next = next.plusDays(1)
                    } else break
                }
                list.add(ShiftEntry(template.id * 1000L + list.size, d, end, template.baseColor, "вахта"))
                d = end.plusDays(1)
            } else {
                d = d.plusDays(1)
            }
        }
        return list
    }
}