package com.example.calendarevaht.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.map

data class AppSettings(
    val shiftPlace: String = "",
    val shiftHours: Int = 11,
    val latitude: Float? = null,
    val longitude: Float? = null,
    val showOnlyMine: Boolean = false,
    val showDayDetailsOnClick: Boolean = true,
    val notifyShiftStart: Boolean = true,
    val notifyShiftEnd: Boolean = true
)

class SettingsPreferences(private val context: Context) {
    private val placeKey = stringPreferencesKey("shift_place")
    private val hoursKey = intPreferencesKey("shift_hours")
    private val latKey = floatPreferencesKey("shift_lat")
    private val lonKey = floatPreferencesKey("shift_lon")
    private val showOnlyMineKey = booleanPreferencesKey("show_only_mine")
    private val showDayDetailsKey = booleanPreferencesKey("show_day_details") // <--- НОВОЕ
    private val notifyStartKey = booleanPreferencesKey("notify_shift_start")
    private val notifyEndKey = booleanPreferencesKey("notify_shift_end")

    val settings = context.dataStore.data.map { prefs ->
        AppSettings(
            shiftPlace = prefs[placeKey] ?: "",
            shiftHours = prefs[hoursKey] ?: 11,
            latitude = prefs[latKey],
            longitude = prefs[lonKey],
            showOnlyMine = prefs[showOnlyMineKey] ?: false,
            showDayDetailsOnClick = prefs[showDayDetailsKey] ?: true, // <--- НОВОЕ
            notifyShiftStart = prefs[notifyStartKey] ?: true,
            notifyShiftEnd = prefs[notifyEndKey] ?: true
        )
    }

    suspend fun savePlace(value: String) {
        context.dataStore.edit {
            it[placeKey] = value
            if (value.isBlank()) {
                it.remove(latKey)
                it.remove(lonKey)
            }
        }
    }

    suspend fun saveCoordinates(lat: Double, lon: Double) {
        context.dataStore.edit {
            it[latKey] = lat.toFloat()
            it[lonKey] = lon.toFloat()
        }
    }

    suspend fun saveHours(value: Int) {
        context.dataStore.edit { it[hoursKey] = value.coerceIn(1, 24) }
    }

    suspend fun setShowOnlyMine(value: Boolean) {
        context.dataStore.edit { it[showOnlyMineKey] = value }
    }

    suspend fun setShowDayDetails(value: Boolean) { // <--- НОВОЕ
        context.dataStore.edit { it[showDayDetailsKey] = value }
    }

    suspend fun setNotifyShiftStart(value: Boolean) {
        context.dataStore.edit { it[notifyStartKey] = value }
    }

    suspend fun setNotifyShiftEnd(value: Boolean) {
        context.dataStore.edit { it[notifyEndKey] = value }
    }
}