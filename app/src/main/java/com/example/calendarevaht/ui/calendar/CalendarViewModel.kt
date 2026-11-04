package com.example.calendarevaht.ui.calendar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calendarevaht.data.SettingsPreferences
import com.example.calendarevaht.data.ShiftPreferences
import com.example.calendarevaht.data.WorkCalendarRepository
import com.example.calendarevaht.domain.CycleCalculator
import com.example.calendarevaht.domain.CycleTemplate
import com.example.calendarevaht.domain.Person
import com.example.calendarevaht.domain.ShiftEntry
import com.example.calendarevaht.domain.WorkDayInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Year

data class CalendarUiState(
    val year: Int = Year.now().value,
    val templates: List<CycleTemplate> = emptyList(),
    val persons: List<Person> = emptyList(),
    val days: Map<LocalDate, List<ShiftEntry>> = emptyMap(),
    val workDaysMap: Map<LocalDate, WorkDayInfo> = emptyMap(),
    val shiftHours: Int = 11
)

class CalendarViewModel(app: Application) : AndroidViewModel(app) {
    private val shiftPrefs = ShiftPreferences(app)
    private val settingsPrefs = SettingsPreferences(app)
    private val workCalendarRepo = WorkCalendarRepository(app)

    private val _state = MutableStateFlow(CalendarUiState())
    val state: StateFlow<CalendarUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Слушаем изменения настроек (включая фильтр "Моя/Все")
            settingsPrefs.settings.collect { settings ->
                reload(_state.value.year, settings.showOnlyMine)
            }
        }
    }

    fun changeYear(delta: Int) {
        viewModelScope.launch {
            val currentSettings = settingsPrefs.settings.first()
            reload(_state.value.year + delta, currentSettings.showOnlyMine)
        }
    }

    fun reload(year: Int = _state.value.year, showOnlyMine: Boolean = false) {
        viewModelScope.launch {
            val templates = shiftPrefs.templates.first()
            val persons = shiftPrefs.persons.first()
            val settings = settingsPrefs.settings.first()

            val activeTemplates = if (showOnlyMine) {
                templates.filter { it.isMine }
            } else {
                templates
            }

            val from = LocalDate.of(year, 1, 1)
            val to = LocalDate.of(year, 12, 31)
            val queryFrom = from.minusDays(10)
            val queryTo = to.plusDays(10)

            val map = mutableMapOf<LocalDate, MutableList<ShiftEntry>>()
            activeTemplates.forEach { t ->
                CycleCalculator.expandCycleToDays(t, queryFrom, queryTo).forEach { e ->
                    var d = e.start
                    while (!d.isAfter(e.end)) {
                        if (!d.isBefore(from) && !d.isAfter(to)) {
                            map.getOrPut(d) { mutableListOf() }.add(e)
                        }
                        d = d.plusDays(1)
                    }
                }
            }

            val workDaysMap = workCalendarRepo.getWorkDays(year)

            _state.value = _state.value.copy(
                year = year,
                // В отчёт PDF уходит то же, что видно на экране (с учётом фильтра «Моя/Все»)
                templates = activeTemplates,
                persons = persons,
                days = map.mapValues { it.value.toList() },
                workDaysMap = workDaysMap,
                shiftHours = settings.shiftHours
            )
        }
    }
}