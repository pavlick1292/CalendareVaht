package com.example.calendarevaht.ui.calendar

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.calendarevaht.domain.DayType
import com.example.calendarevaht.domain.ShiftEntry
import com.example.calendarevaht.domain.WorkDayInfo
import com.example.calendarevaht.export.exportCalendar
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
    var showExportDialog by remember { mutableStateOf(false) }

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
                selected = state.showOnlyMine,
                onClick = { vm.toggleShowOnlyMine() },
                label = { Text(if (state.showOnlyMine) "Моя" else "Все") }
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

        // --- ЛЕГЕНДА ПРАЗДНИКОВ ---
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
                        text = "Праздники ${state.year}",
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
                                    .background(Color(0xFFE53935), CircleShape)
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
    val monthName = yearMonth.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
    val firstDay = yearMonth.atDay(1)
    val leadingEmpty = (firstDay.dayOfWeek.value + 6) % 7
    val totalDays = yearMonth.lengthOfMonth()
    val today = LocalDate.now()

    Column(modifier = modifier) {
        Text(
            text = monthName,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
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
                        val shifts = days[date].orEmpty() // Вот тут берутся вахты
                        val info = workDaysMap[date]

                        val isToday = date == today
                        val isHoliday = info?.holidayName != null || info?.type == DayType.PUBLIC_HOLIDAY
                        val isWeekend = (info?.type == DayType.WEEKEND || info?.type == DayType.TRANSFERRED_DAY_OFF || date.dayOfWeek.value >= 6) && !isHoliday
                        val isShortened = info?.isShortened == true || info?.type == DayType.SHORTENED_WORKING

                        val textColor = when {
                            isHoliday || isWeekend -> Color(0xFFE53935)
                            isShortened -> Color(0xFFFFB300)
                            else -> MaterialTheme.colorScheme.onSurface
                        }

                        val uniqueShiftColors = shifts.map { Color(it.color) }.distinct().take(3)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(0.85f),
                            contentAlignment = Alignment.Center
                        ) {
                            // 1. НЕЙТРАЛЬНЫЙ ФОН ДЛЯ ДНЕЙ ВАХТЫ
                            if (uniqueShiftColors.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), // Легкий серый/белый фон
                                            shape = RoundedCornerShape(4.dp)
                                        )
                                )
                            }

                            // 2. Подсветка текущего дня
                            if (isToday) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                )
                            }

                            // 3. Цифра дня
                            Text(
                                text = dayIndex.toString(),
                                fontSize = 11.sp,
                                color = textColor,
                                fontWeight = if (isHoliday || isWeekend || isShortened || isToday) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.align(Alignment.Center)
                            )

                            // 4. ЦВЕТНАЯ ПОЛОСКА (Сделал толще и ниже)
                            if (uniqueShiftColors.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth(0.8f) // Ширина 80%
                                        .height(3.dp)       // Толщина 3dp
                                        .padding(bottom = 1.dp), // Отступ от края
                                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    uniqueShiftColors.forEach { color ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .background(color, RoundedCornerShape(1.dp))
                                        )
                                    }
                                }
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
                Text("Сформировать")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}