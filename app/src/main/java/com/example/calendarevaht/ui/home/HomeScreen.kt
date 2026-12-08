@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example.calendarevaht.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.calendarevaht.data.AppSettings
import com.example.calendarevaht.data.SettingsPreferences
import com.example.calendarevaht.domain.CycleCalculator
import com.example.calendarevaht.domain.CycleTemplate
import com.example.calendarevaht.domain.DayType
import com.example.calendarevaht.domain.ShiftEntry
import com.example.calendarevaht.domain.WorkDayInfo
import com.example.calendarevaht.ui.components.DayCell
import com.example.calendarevaht.ui.components.Hint
import com.example.calendarevaht.ui.components.LegendBar
import com.example.calendarevaht.ui.components.LegendDot
import com.example.calendarevaht.ui.components.PillToggle
import com.example.calendarevaht.ui.components.SectionCard
import com.example.calendarevaht.ui.groupHolidaysForDisplay
import com.example.calendarevaht.ui.shifts.ShiftsViewModel
import com.example.calendarevaht.ui.theme.ElevatedCard
import com.example.calendarevaht.ui.theme.appPalette
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.absoluteValue

private const val TODAY_PAGE = 120

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSummaryCalendar: () -> Unit,
    vm: ShiftsViewModel = viewModel(),
    hvm: HomeViewModel = viewModel()
) {
    val templates by vm.templates.collectAsState()
    val holidaysByYear by hvm.holidays.collectAsState()
    val weather by hvm.weather.collectAsState()
    val today = remember { LocalDate.now() }
    // Выбранный день переживает поворот экрана (сохраняем как номер дня от 1970 года)
    val daySaver = Saver<LocalDate?, Long>(
        save = { it?.toEpochDay() ?: -1L },
        restore = { saved -> if (saved >= 0) LocalDate.ofEpochDay(saved) else null }
    )
    var selectedDay by rememberSaveable(stateSaver = daySaver) { mutableStateOf<LocalDate?>(null) }

    val context = LocalContext.current
    val settingsPrefs = remember { SettingsPreferences(context) }
    val settings by settingsPrefs.settings.collectAsState(initial = AppSettings())

    val startMonth = remember { YearMonth.now().minusMonths(TODAY_PAGE.toLong()) }
    val monthsCount = 240

    val pagerState = rememberPagerState(
        initialPage = TODAY_PAGE,
        pageCount = { monthsCount }
    )
    val scope = rememberCoroutineScope()

    val currentMonth = startMonth.plusMonths(pagerState.currentPage.toLong())

    LaunchedEffect(today.year) { hvm.ensureWorkDays(today.year) }
    LaunchedEffect(currentMonth.year) { hvm.ensureWorkDays(currentMonth.year) }

    val status = remember(templates, today) { computeStatus(templates, today) }

    val workDays by hvm.workDaysMap.collectAsState()
    val holidaysThisYear = holidaysByYear[currentMonth.year].orEmpty()

    val activeTemplates = remember(templates, settings.showOnlyMine) {
        if (settings.showOnlyMine) templates.filter { it.isMine } else templates
    }

    val events = remember(activeTemplates, currentMonth, today, holidaysThisYear) {
        val monthStart = currentMonth.atDay(1)
        val monthEnd = currentMonth.atEndOfMonth()

        upcomingEvents(activeTemplates, today.minusDays(365), today, 100)
            .filter { !it.date.isBefore(monthStart) && !it.date.isAfter(monthEnd) }
            .take(6)
    }

    val holidaysThisMonth = remember(holidaysThisYear, currentMonth) {
        holidaysThisYear
            .filterKeys { YearMonth.from(it) == currentMonth }
            .toSortedMap()
    }

    val shortenedThisMonth = remember(workDays, currentMonth) {
        workDays.values
            .filter {
                YearMonth.from(it.date) == currentMonth &&
                        (it.isShortened || it.type == DayType.SHORTENED_WORKING)
            }
            .sortedBy { it.date }
    }

    val overridesHash = remember(templates) {
        templates.fold(0) { acc, t -> 31 * acc + t.overrides.hashCode() }
    }
    val templatesHash = remember(activeTemplates) { activeTemplates.hashCode() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // --- Шапка: место и погода в одной строке ---
        ElevatedCard {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Hint("Место вахты")
                    Text(
                        settings.shiftPlace.ifBlank { "не задано" },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (weather != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "${weather!!.icon} ${weather!!.temperature}°",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (weather!!.description.isNotBlank()) {
                            Hint(weather!!.description)
                        }
                    }
                }
                IconButton(
                    onClick = { hvm.refreshWeather() }
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Обновить погоду",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // --- Статус вахты ---
        ElevatedCard {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(status.title, style = MaterialTheme.typography.titleMedium)
                if (status.progress > 0f) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(status.progress)
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                if (status.subtitle.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Hint(status.subtitle)
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // --- Месяц: стрелки, название, «Сегодня» ---
        val monthNames = listOf(
            "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
            "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
        )
        val monthTitle = monthNames[currentMonth.monthValue - 1] + " " + currentMonth.year

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } }) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Предыдущий месяц")
            }

            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(monthTitle, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.width(2.dp))
                // Подпись-подсказка: тут открывается календарь всего года и экспорт в PDF
                TextButton(
                    onClick = onOpenSummaryCalendar,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Icon(
                        Icons.Default.DateRange,
                        contentDescription = "Открыть календарь на год",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "весь год",
                        fontSize = 11.sp,
                        maxLines = 1,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Следующий месяц")
            }
        }

        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PillToggle(
                text = "Моя вахта",
                selected = settings.showOnlyMine,
                onClick = { scope.launch { settingsPrefs.setShowOnlyMine(true) } }
            )
            PillToggle(
                text = "Все вахты",
                selected = !settings.showOnlyMine,
                onClick = { scope.launch { settingsPrefs.setShowOnlyMine(false) } }
            )
            TextButton(onClick = { scope.launch { pagerState.animateScrollToPage(TODAY_PAGE) } }) {
                Text("Сегодня", style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }

        Spacer(Modifier.height(8.dp))

        // --- Календарь месяца ---
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Клетка подстраивается под ширину экрана и масштаб шрифта
            val cellSize = minOf((maxWidth - 32.dp) / 7f, 52.dp)
            val gridHeight = cellSize * 6.9f + 44.dp

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().height(gridHeight),
                key = { page -> page },
                pageSpacing = 16.dp
            ) { page ->
                val month = startMonth.plusMonths(page.toLong())
                val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                val absOffset = pageOffset.absoluteValue

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            cameraDistance = 12f * density
                            rotationY = pageOffset * 20f
                            transformOrigin = TransformOrigin(
                                pivotFractionX = if (pageOffset > 0) 1f else 0f,
                                pivotFractionY = 0.5f
                            )
                            val scale = 1f - (absOffset * 0.08f).coerceIn(0f, 0.08f)
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - (absOffset * 0.5f).coerceIn(0f, 0.5f)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        MonthGrid(
                            month = month,
                            today = today,
                            templates = activeTemplates,
                            workDaysMap = workDays,
                            overridesHash = overridesHash,
                            templatesHash = templatesHash,
                            cellSize = cellSize,
                            onDayClick = { date ->
                                if (settings.showDayDetailsOnClick) {
                                    selectedDay = date
                                }
                            }
                        )
                    }
                }
            }
        }

        DayLegend()

        Spacer(Modifier.height(14.dp))

        // --- Праздники и выходные месяца ---
        if (holidaysThisMonth.isNotEmpty() || shortenedThisMonth.isNotEmpty()) {
            SectionCard(title = "Отмечено в месяце") {
                val grouped = groupHolidaysForDisplay(holidaysThisMonth)
                grouped.forEach { text ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                        Box(Modifier.size(9.dp).background(appPalette.holiday, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                shortenedThisMonth.forEach { info ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                        Box(Modifier.size(9.dp).background(appPalette.shortened, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Сокращённый день · " + info.date.format(DateTimeFormatter.ofPattern("dd.MM")),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // --- Ближайшие события ---
        SectionCard(title = "Ближайшие события") {
            if (events.isEmpty()) {
                Hint("В этом месяце событий нет")
            } else {
                val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
                events.forEachIndexed { index, e ->
                    if (index > 0) Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(9.dp).clip(CircleShape)
                                .background(Color(e.color))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("${e.label} · ${e.date.format(fmt)}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
    }

    // --- Карточка дня ---
    if (selectedDay != null && settings.showDayDetailsOnClick) {
        val date = selectedDay!!
        val info = workDays[date]
        val dayShifts = remember(date, activeTemplates) {
            val list = mutableListOf<ShiftEntry>()
            activeTemplates.forEach { t ->
                CycleCalculator.expandCycleToDays(t, date, date).forEach { e ->
                    if (!date.isBefore(e.start) && !date.isAfter(e.end)) {
                        list.add(e)
                    }
                }
            }
            list
        }

        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { selectedDay = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
            ) {
                Text(
                    text = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")) +
                            " · " + weekdayName(date),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                if (dayShifts.isNotEmpty()) {
                    Text("Вахта", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    dayShifts.forEach { s ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(s.color)))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = s.start.format(DateTimeFormatter.ofPattern("dd.MM")) +
                                        " — " + s.end.format(DateTimeFormatter.ofPattern("dd.MM")),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                } else {
                    // Не путать с календарём государства: это расписание вахты
                    Text("Не на вахте", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(Modifier.height(12.dp))

                val dayMark = when {
                    info?.type == DayType.PUBLIC_HOLIDAY -> "Праздник" + (info.holidayName?.let { ": $it" } ?: "")
                    info?.type == DayType.TRANSFERRED_DAY_OFF -> "Перенесённый выходной"
                    // Рабочая суббота важнее пометки «короткий день»: она и есть перенос
                    info?.type == DayType.TRANSFERRED_WORKING ->
                        if (info.isShortened) "Рабочая суббота (перенос), короткий день"
                        else "Рабочая суббота (перенос)"
                    info?.isShortened == true -> "Сокращённый рабочий день"
                    info?.type == DayType.WEEKEND -> "Выходной"
                    info == null -> null
                    info.type == DayType.WORKING -> "Рабочий день"
                    else -> null
                }
                if (dayMark != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val markColor = when {
                            info?.type == DayType.PUBLIC_HOLIDAY -> appPalette.holiday
                            info?.isShortened == true -> appPalette.shortened
                            info?.type == DayType.WEEKEND || info?.type == DayType.TRANSFERRED_DAY_OFF -> appPalette.dayOff
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Box(Modifier.size(9.dp).background(markColor, CircleShape))
                        Spacer(Modifier.width(8.dp))
                        Text(dayMark, style = MaterialTheme.typography.bodyLarge, color = markColor)
                    }
                }

                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = { selectedDay = null },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("Закрыть")
                }
            }
        }
    }
}

// Легенда: что означают точки и полоски в календаре
@Composable
private fun DayLegend() {
    val palette = appPalette
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, start = 4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(palette.holiday, "праздник")
            LegendDot(palette.shortened, "сокращённый день", outlined = true)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendBar(palette.holiday, "праздник")
            LegendBar(palette.dayOff, "выходной")
        }
    }
}

private fun weekdayName(date: LocalDate): String = when (date.dayOfWeek.value) {
    1 -> "понедельник"
    2 -> "вторник"
    3 -> "среда"
    4 -> "четверг"
    5 -> "пятница"
    6 -> "суббота"
    else -> "воскресенье"
}

private data class TodayStatus(
    val title: String,
    val subtitle: String = "",
    val progress: Float = 0f
)

private data class Event(
    val date: LocalDate,
    val label: String,
    val color: Long,
    val isHoliday: Boolean = false
)

private fun computeStatus(
    templates: List<CycleTemplate>,
    today: LocalDate
): TodayStatus {
    val mine = templates.firstOrNull { it.isMine }
        ?: return TodayStatus("Мой состав не выбран", "Загляните в «Вахты» и отметьте свой состав")

    if (mine.isOneTime) {
        val end = mine.endDate ?: return TodayStatus("Разовая вахта без конца")
        return when {
            today.isBefore(mine.startDate) -> {
                val days = ChronoUnit.DAYS.between(today, mine.startDate).toInt()
                TodayStatus(
                    title = "До вахты $days дн.",
                    subtitle = "Начало ${mine.startDate.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))}"
                )
            }
            today.isAfter(end) -> TodayStatus("Разовая вахта завершена")
            else -> {
                val total = ChronoUnit.DAYS.between(mine.startDate, end).toInt() + 1
                val day = ChronoUnit.DAYS.between(mine.startDate, today).toInt() + 1
                TodayStatus(
                    title = "Идёт вахта: $day/$total",
                    subtitle = "Осталось ${total - day + 1} дн.",
                    progress = day.toFloat() / total
                )
            }
        }
    }

    val shifts = CycleCalculator.expandCycleToDays(mine, today.minusDays(60), today.plusDays(60))

    val currentShift = shifts.firstOrNull { !today.isBefore(it.start) && !today.isAfter(it.end) }

    if (currentShift != null) {
        val total = ChronoUnit.DAYS.between(currentShift.start, currentShift.end).toInt() + 1
        val day = ChronoUnit.DAYS.between(currentShift.start, today).toInt() + 1
        return TodayStatus(
            title = "Идёт вахта: $day/$total",
            subtitle = "Осталось ${total - day + 1} дн. · до " +
                    currentShift.end.format(DateTimeFormatter.ofPattern("dd.MM")),
            progress = day.toFloat() / total
        )
    }

    val nextShift = shifts.firstOrNull { it.start.isAfter(today) }
    if (nextShift != null) {
        val daysToShift = ChronoUnit.DAYS.between(today, nextShift.start).toInt()
        val prevShift = shifts.lastOrNull { it.end.isBefore(today) }
        if (prevShift != null) {
            val totalRest = ChronoUnit.DAYS.between(prevShift.end, nextShift.start).toInt() - 1
            val currentRest = ChronoUnit.DAYS.between(prevShift.end, today).toInt()
            return TodayStatus(
                title = "Отдых: $currentRest/$totalRest",
                subtitle = "До вахты $daysToShift дн. · с " +
                        nextShift.start.format(DateTimeFormatter.ofPattern("dd.MM")),
                progress = if (totalRest > 0) currentRest.toFloat() / totalRest else 0f
            )
        } else {
            return TodayStatus(
                title = "До вахты $daysToShift дн.",
                subtitle = "Начало ${nextShift.start.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))}"
            )
        }
    }

    return TodayStatus("Нет данных о вахте")
}

private fun upcomingEvents(
    templates: List<CycleTemplate>,
    historyStart: LocalDate,
    today: LocalDate,
    limit: Int
): List<Event> {
    val horizon = today.plusDays(90)
    val result = mutableListOf<Event>()

    templates.forEach { t ->
        val entries = CycleCalculator.expandCycleToDays(t, historyStart, horizon)
        val sorted = entries.sortedBy { it.start }

        sorted.forEachIndexed { index, s ->
            if (!s.start.isBefore(today)) {
                result.add(Event(s.start, "Начало вахты", t.baseColor))
            }
            val isLastPiece = (index == sorted.lastIndex) || sorted[index + 1].start.isAfter(s.end.plusDays(1))
            if (isLastPiece && !s.end.isBefore(today)) {
                result.add(Event(s.end, "Конец вахты", t.baseColor))
            }
        }
    }

    return result.sortedBy { it.date }.distinctBy { it.date to it.label }.take(limit)
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    today: LocalDate,
    templates: List<CycleTemplate>,
    workDaysMap: Map<LocalDate, WorkDayInfo>,
    overridesHash: Int,
    templatesHash: Int,
    cellSize: Dp,
    onDayClick: (LocalDate) -> Unit
) {
    val shiftsByDay = remember(month, templatesHash, overridesHash) {
        val days = mutableMapOf<LocalDate, MutableList<ShiftEntry>>()
        val monthStart = month.atDay(1)
        val monthEnd = month.atEndOfMonth()
        templates.forEach { t ->
            CycleCalculator.expandCycleToDays(t, monthStart.minusDays(10), monthEnd.plusDays(10))
                .forEach { s ->
                    var d = s.start
                    while (!d.isAfter(s.end)) {
                        if (!d.isBefore(monthStart) && !d.isAfter(monthEnd)) {
                            days.getOrPut(d) { mutableListOf() }.add(s)
                        }
                        d = d.plusDays(1)
                    }
                }
        }
        days
    }

    val firstDay = month.atDay(1)
    val lead = (firstDay.dayOfWeek.value + 6) % 7
    val daysInMonth = month.lengthOfMonth()

    Column(Modifier.fillMaxSize()) {
        val dowLabels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            dowLabels.forEachIndexed { index, label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (index >= 5) FontWeight.Bold else FontWeight.Normal,
                    color = if (index >= 5) appPalette.dayOff else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        var cell = 0
        // Всегда шесть недель — месяц не «прыгает» при перелистывании
        val weeks = maxOf((lead + daysInMonth + 6) / 7, 6)
        repeat(weeks) { weekIndex ->
            if (weekIndex > 0) Spacer(Modifier.height(5.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                repeat(7) {
                    val dayNumber = cell - lead + 1
                    cell++
                    if (dayNumber !in 1..daysInMonth) {
                        Spacer(Modifier.size(cellSize))
                        return@repeat
                    }
                    val date = month.atDay(dayNumber)
                    val info = workDaysMap[date]
                    val isHoliday = info?.type == DayType.PUBLIC_HOLIDAY
                    // Если календарь на этот год известен, верим ему: бывают рабочие субботы
                    val isWeekend = if (info != null) {
                        info.type == DayType.WEEKEND || info.type == DayType.TRANSFERRED_DAY_OFF
                    } else {
                        date.dayOfWeek.value >= 6
                    }
                    val isShortened = info?.isShortened == true ||
                            info?.type == DayType.SHORTENED_WORKING

                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        DayCell(
                            date = date,
                            isToday = date == today,
                            isHoliday = isHoliday,
                            isWeekend = isWeekend,
                            isShortened = isShortened,
                            shifts = shiftsByDay[date]?.toList() ?: emptyList(),
                            cellSize = cellSize,
                            onDayClick = { onDayClick(date) }
                        )
                    }
                }
            }
        }
    }
}
