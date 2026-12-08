package com.example.calendarevaht.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.calendarevaht.data.AppSettings
import com.example.calendarevaht.data.SettingsPreferences
import com.example.calendarevaht.domain.DayType
import com.example.calendarevaht.domain.ShiftEntry
import com.example.calendarevaht.domain.WorkDayInfo
import com.example.calendarevaht.export.exportCalendar
import com.example.calendarevaht.ui.theme.appPalette
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    vm: CalendarViewModel = viewModel()
) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val settingsPrefs = remember { SettingsPreferences(context) }
    val settings by settingsPrefs.settings.collectAsState(initial = AppSettings())
    val scope = rememberCoroutineScope()

    var showExportDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        // --- ПАНЕЛЬ УПРАВЛЕНИЯ ---
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.changeYear(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                }
                Text(state.year.toString(), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = { vm.changeYear(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }

            FilterChip(
                selected = settings.showOnlyMine,
                onClick = {
                    scope.launch { settingsPrefs.setShowOnlyMine(!settings.showOnlyMine) }
                },
                label = { Text(if (settings.showOnlyMine) "Моя" else "Все") }
            )
        }

        Spacer(Modifier.height(8.dp))

        // --- СЕТКА МЕСЯЦЕВ ---
        for (row in 0 until 4) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (col in 0 until 3) {
                    val monthIndex = row * 3 + col + 1
                    val yearMonth = YearMonth.of(state.year, monthIndex)

                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(0.8f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(modifier = Modifier.padding(6.dp)) {
                            MonthMiniGrid(
                                yearMonth = yearMonth,
                                days = state.days,
                                workDaysMap = state.workDaysMap,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // --- ПРАЗДНИКИ НА ВАХТЕ ---
        val capturedHolidays = remember(state.days, state.workDaysMap, state.templates) {
            val result = mutableMapOf<String, MutableSet<LocalDate>>()
            state.days.forEach { (date, shifts) ->
                val info = state.workDaysMap[date]
                if (info != null && (info.type == DayType.PUBLIC_HOLIDAY || info.holidayName != null)) {
                    val holidayName = info.holidayName ?: "Праздник"
                    shifts.forEach { _ ->
                        result.getOrPut(holidayName) { mutableSetOf() }.add(date)
                    }
                }
            }
            // Сортируем по самой ранней дате
            result.entries
                .sortedBy { it.value.minOrNull() }
                .associate { it.key to it.value }
        }

        if (capturedHolidays.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Праздники на вахте",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.height(8.dp))

                    // Убрали toSortedMap(), чтобы сохранить сортировку по датам
                    capturedHolidays.forEach { (name, dates) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .background(appPalette.holiday, CircleShape)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                val datesStr = dates.sorted().joinToString(", ") {
                                    it.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM"))
                                }
                                Text(
                                    text = datesStr,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        // --- ЛЕГЕНДА ПРАЗДНИКОВ (общая за год) ---
        val holidays = state.workDaysMap.filter { it.value.type == DayType.PUBLIC_HOLIDAY }
        if (holidays.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Все праздники ${state.year}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))

                    val groupedHolidays = holidays.values
                        .filter { it.holidayName != null }
                        .groupBy { it.holidayName!! }

                    groupedHolidays.forEach { (name, days) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .background(appPalette.holiday, CircleShape)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(text = name, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                val datesStr = days.sortedBy { it.date }.joinToString(", ") {
                                    it.date.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM"))
                                }
                                Text(
                                    text = datesStr,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        // --- СТАТИСТИКА ДНЕЙ ---
        val totalDaysOnShift = state.days.size
        val daysInYear = if (java.time.Year.isLeap(state.year.toLong())) 366 else 365
        val totalDaysHome = daysInYear - totalDaysOnShift

        Spacer(Modifier.height(8.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Статистика за ${state.year} год",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("На вахте", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$totalDaysOnShift дн.", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Дома", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$totalDaysHome дн.", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Button(onClick = { showExportDialog = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Экспорт в PDF")
        }
        Spacer(Modifier.height(12.dp))
    }

    // --- ДИАЛОГ ЭКСПОРТА ---
    if (showExportDialog) {
        ExportOptionsDialog(
            onDismiss = { showExportDialog = false },
            onExport = { isLandscape, withStats ->
                showExportDialog = false
                val holidayNames = state.workDaysMap
                    .filter { it.value.type == DayType.PUBLIC_HOLIDAY }
                    .mapValues { it.value.holidayName ?: "Праздник" }

                exportCalendar(
                    context = context,
                    year = state.year,
                    templates = state.templates,
                    persons = state.persons,
                    holidays = holidayNames,
                    shiftHours = state.shiftHours,
                    isLandscape = isLandscape,
                    withStats = withStats
                )
            }
        )
    }
}

@Composable
private fun MonthMiniGrid(
    yearMonth: YearMonth,
    days: Map<LocalDate, List<ShiftEntry>>,
    workDaysMap: Map<LocalDate, WorkDayInfo>,
    modifier: Modifier = Modifier
) {
    val monthNames = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    )
    val monthName = monthNames[yearMonth.monthValue - 1]
    val firstDay = yearMonth.atDay(1)
    val leadingEmpty = (firstDay.dayOfWeek.value + 6) % 7
    val totalDays = yearMonth.lengthOfMonth()
    val today = LocalDate.now()

    Column(modifier = modifier) {
        Text(
            text = monthName,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )

        for (row in 0 until 6) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                for (col in 0 until 7) {
                    val dayIndex = row * 7 + col - leadingEmpty + 1
                    if (dayIndex in 1..totalDays) {
                        val date = yearMonth.atDay(dayIndex)
                        val shifts = days[date].orEmpty()
                        val info = workDaysMap[date]

                        val isToday = date == today
                        val isHoliday = info?.holidayName != null || info?.type == DayType.PUBLIC_HOLIDAY
                        // Верим производственному календарю: бывают рабочие субботы
                        val isWeekend = if (info != null) {
                            info.type == DayType.WEEKEND || info.type == DayType.TRANSFERRED_DAY_OFF
                        } else {
                            date.dayOfWeek.value >= 6
                        }
                        val isShortened = info?.isShortened == true || info?.type == DayType.SHORTENED_WORKING

                        val textColor = when {
                            isHoliday -> appPalette.holiday
                            isWeekend -> appPalette.dayOff
                            isShortened -> appPalette.shortened
                            else -> MaterialTheme.colorScheme.onSurface
                        }

                        val uniqueShiftColors = shifts.map { Color(it.color) }.distinct().take(3)

                        val cellShape = RoundedCornerShape(3.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .padding(1.dp)
                                .background(
                                    when {
                                        uniqueShiftColors.isNotEmpty() ->
                                            uniqueShiftColors.first().copy(alpha = 0.22f)
                                        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                        else -> Color.Transparent
                                    },
                                    shape = cellShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .padding(bottom = if (uniqueShiftColors.isNotEmpty()) 2.dp else 0.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayIndex.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 10.sp,
                                    lineHeight = 11.sp,
                                    color = textColor,
                                    fontWeight = if (isHoliday || isWeekend || isShortened || isToday) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }

                            // Полоска цвета вахты: несколько цветов делят низ клетки
                            if (uniqueShiftColors.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(2.dp)
                                ) {
                                    uniqueShiftColors.forEach { color ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .background(color)
                                        )
                                    }
                                }
                            }

                            if (isToday) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .border(1.dp, MaterialTheme.colorScheme.primary, cellShape)
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportOptionsDialog(
    onDismiss: () -> Unit,
    onExport: (Boolean, Boolean) -> Unit
) {
    var isLandscape by remember { mutableStateOf(true) }
    var withStats by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Параметры экспорта") },
        text = {
            Column {
                Text("Ориентация листа:", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = isLandscape, onClick = { isLandscape = true })
                    Text("Альбомная (для печати)")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = !isLandscape, onClick = { isLandscape = false })
                    Text("Книжная (для телефона)")
                }

                Spacer(Modifier.height(16.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = withStats, onCheckedChange = { withStats = it })
                    Text("Добавить страницу со статистикой")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onExport(isLandscape, withStats) }) {
                Text("Создать PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}