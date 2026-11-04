package com.example.calendarevaht.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calendarevaht.data.SettingsPreferences
import com.example.calendarevaht.data.WeatherInfo
import com.example.calendarevaht.data.WeatherRepository
import com.example.calendarevaht.data.WorkCalendarRepository
import com.example.calendarevaht.domain.DayType
import com.example.calendarevaht.domain.WorkDayInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val workCalendarRepo = WorkCalendarRepository(app)
    private val settingsPrefs = SettingsPreferences(app)
    private val weatherRepo = WeatherRepository()

    // Дни производственного календаря по всем показанным годам
    val workDaysMap = MutableStateFlow<Map<LocalDate, WorkDayInfo>>(emptyMap())

    // Праздники и перенесённые выходные по годам — для списка под календарём
    private val _holidays = MutableStateFlow<Map<Int, Map<LocalDate, String>>>(emptyMap())
    val holidays: StateFlow<Map<Int, Map<LocalDate, String>>> = _holidays.asStateFlow()

    private val _weather = MutableStateFlow<WeatherInfo?>(null)
    val weather: StateFlow<WeatherInfo?> = _weather.asStateFlow()

    private val loadedYears = mutableSetOf<Int>()
    private var lastFetchTime = 0L

    init {
        viewModelScope.launch { workCalendarRepo.ensureCalendarLoaded() }

        viewModelScope.launch {
            settingsPrefs.settings.collect { settings ->
                val lat = settings.latitude
                val lon = settings.longitude
                if (lat != null && lon != null) {
                    val now = System.currentTimeMillis()
                    if (now - lastFetchTime > TimeUnit.MINUTES.toMillis(30) || _weather.value == null) {
                        _weather.value = weatherRepo.fetch(lat.toDouble(), lon.toDouble())
                        lastFetchTime = now
                    }
                } else {
                    _weather.value = null
                }
            }
        }
    }

    /** Грузит календарь за показанный год — один раз за запуск программы. */
    fun ensureWorkDays(year: Int) {
        if (!loadedYears.add(year)) return
        viewModelScope.launch {
            val map = workCalendarRepo.getWorkDays(year)
            workDaysMap.value = workDaysMap.value + map
            _holidays.value = _holidays.value + (year to holidayNames(map, year))
        }
    }

    // Праздники и переносы года: из них собирается список под календарём
    private fun holidayNames(map: Map<LocalDate, WorkDayInfo>, year: Int): Map<LocalDate, String> =
        map.filterKeys { it.year == year }
            .filter { it.value.type == DayType.PUBLIC_HOLIDAY || it.value.type == DayType.TRANSFERRED_DAY_OFF }
            .mapValues { it.value.holidayName ?: "Выходной (перенос)" }

    fun refreshWeather() {
        viewModelScope.launch {
            val settings = settingsPrefs.settings.first()
            val lat = settings.latitude
            val lon = settings.longitude
            if (lat != null && lon != null) {
                _weather.value = weatherRepo.fetch(lat.toDouble(), lon.toDouble())
                lastFetchTime = System.currentTimeMillis()
            }
        }
    }
}
