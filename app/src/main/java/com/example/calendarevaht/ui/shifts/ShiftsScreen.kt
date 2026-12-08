@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.calendarevaht.ui.shifts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.with
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.calendarevaht.domain.CycleCalculator
import com.example.calendarevaht.domain.CycleRule
import com.example.calendarevaht.domain.CycleTemplate
import com.example.calendarevaht.domain.Person
import com.example.calendarevaht.domain.ShiftEntry
import com.example.calendarevaht.domain.ShiftOverride
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val PaletteColors = listOf(
    0xFF4CAF50, 0xFF2196F3, 0xFFF44336, 0xFFFF9800,
    0xFF9C27B0, 0xFF00BCD4, 0xFFFFC107, 0xFF795548
)

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun ShiftsScreen(
    vm: ShiftsViewModel = viewModel()
) {
    val templates by vm.templates.collectAsState()
    val persons by vm.persons.collectAsState()

    val forecastMonths by vm.forecastMonths.collectAsState()
    // id, а не сам объект: диалог восстанавливается после поворота экрана
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    val editing = templates.firstOrNull { it.id == editingId }
    var creating by rememberSaveable { mutableStateOf(false) }
    var showForecastMenu by remember { mutableStateOf(false) }

    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var viewingPersonId by rememberSaveable { mutableStateOf<Long?>(null) }
    val viewingPerson = persons.firstOrNull { it.id == viewingPersonId }
    var creatingPerson by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        // Внешний Scaffold уже отдал отступы; второй раз их не добавляем
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Вахты") },
                actions = {
                    Box {
                        IconButton(onClick = { showForecastMenu = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Горизонт")
                        }
                        DropdownMenu(
                            expanded = showForecastMenu,
                            onDismissRequest = { showForecastMenu = false }
                        ) {
                            listOf(
                                3 to "3 месяца", 6 to "6 месяцев", 12 to "1 год",
                                24 to "2 года", 36 to "3 года"
                            ).forEach { (months, label) ->
                                DropdownMenuItem(
                                    text = { Text(if (forecastMonths == months) "$label (выбрано)" else label) },
                                    onClick = {
                                        vm.setForecastMonths(months)
                                        showForecastMenu = false
                                    }
                                )
                            }
                        }
                    }
                    if (selectedTab == 0) {
                        IconButton(onClick = { creating = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Добавить вахту")
                        }
                    } else {
                        IconButton(onClick = { creatingPerson = true }) {
                            Icon(Icons.Default.Add, contentDescription = "Добавить человека")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Вахты") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Люди") }
                )
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) with fadeOut(animationSpec = tween(300))
                },
                label = "TabsAnimation"
            ) { tabIndex ->
                if (tabIndex == 0) {
                    // Вкладка "Вахты"
                    if (templates.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("Вахт пока нет", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { creating = true }) { Text("Добавить первую вахту") }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(templates, key = { it.id }) { t ->
                                TemplateRow(
                                    template = t,
                                    persons = persons,
                                    onClick = { editingId = t.id }
                                )
                            }
                        }
                    }
                } else {
                    // Вкладка "Люди"
                    if (persons.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("Людей пока нет", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { creatingPerson = true }) { Text("Добавить первого человека") }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(persons, key = { it.id }) { person ->
                                val assignedShifts = templates.filter { person.id in it.assignedPersonIds }
                                PersonRow(
                                    person = person,
                                    assignedShiftNames = assignedShifts.map { it.title },
                                    onClick = { viewingPersonId = person.id }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Диалоги
    if (creating) {
        EditShiftDialog(
            initial = null,
            persons = persons,
            onDismiss = { creating = false },
            onSave = { t -> vm.add(t); creating = false },
            onDelete = null,
            onAddSpecificShiftChange = null
        )
    }

    editing?.let { template ->
        EditShiftDialog(
            initial = template,
            persons = persons,
            onDismiss = { editingId = null },
            onSave = { t -> vm.update(t); editingId = null },
            onDelete = { vm.remove(template.id); editingId = null },
            onAddSpecificShiftChange = { originalStart, newStart, work, rest, shiftSubsequent ->
                val base = vm.templates.value.firstOrNull { it.id == template.id } ?: template
                val filteredOverrides = base.overrides.filterNot { it.originalStart == originalStart }
                val newOverride = ShiftOverride(originalStart, newStart, work, rest, shiftSubsequent)
                val updatedTemplate = base.copy(overrides = (filteredOverrides + newOverride).sortedBy { it.originalStart })
                vm.update(updatedTemplate)
                editingId = updatedTemplate.id
            },
            onRemoveOverride = { originalStart ->
                val base = vm.templates.value.firstOrNull { it.id == template.id } ?: template
                val updatedTemplate = base.copy(overrides = base.overrides.filterNot { it.originalStart == originalStart })
                vm.update(updatedTemplate)
                editingId = updatedTemplate.id
            }
        )
    }

    viewingPerson?.let { person ->
        EditPersonDialog(
            person = person,
            allPersons = persons,
            allShifts = templates,
            onDismiss = { viewingPersonId = null },
            onSave = { updatedPerson, selectedShiftIds ->
                vm.updatePerson(updatedPerson, selectedShiftIds)
                viewingPersonId = null
            },
            onDelete = {
                vm.deletePerson(person.id)
                viewingPersonId = null
            }
        )
    }

    if (creatingPerson) {
        AddPersonDialog(
            allPersons = persons,
            allShifts = templates,
            onSave = { name, pos, isMe, selectedShiftIds ->
                vm.addPersonWithShifts(name, pos, isMe, selectedShiftIds)
                creatingPerson = false
            },
            onCancel = { creatingPerson = false }
        )
    }
}
// === ВСПОМОГАТЕЛЬНЫЕ КОМПОНЕНТЫ ===

@Composable
private fun PersonRow(
    person: Person,
    assignedShiftNames: List<String>,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(person.fullName.take(1).uppercase(), color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(person.fullName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (person.isMe) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.Star, contentDescription = "Это я", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(" Это я", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                    }
                }
                Text("Должность: ${person.position.ifBlank { "не указана" }}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (assignedShiftNames.isNotEmpty()) {
                    Text("Вахты: ${assignedShiftNames.joinToString(", ")}", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                } else {
                    Text("Без вахты", fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun TemplateRow(
    template: CycleTemplate,
    persons: List<Person>,
    onClick: () -> Unit
) {
    val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    val assignedNames = persons.filter { it.id in template.assignedPersonIds }.map { it.fullName }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(Color(template.baseColor)))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(template.title.ifBlank { "Без названия" }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    if (template.isMine) {
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Default.Star, contentDescription = "Моя", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                }
                if (template.isOneTime) {
                    Text("Разовая · ${template.startDate.format(fmt)} — ${template.endDate?.format(fmt) ?: "?"}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("Циклическая · с ${template.startDate.format(fmt)} · ${template.initialRule.workDays}/${template.initialRule.restDays}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (template.overrides.isNotEmpty()) {
                        Text("измененных вахт: ${template.overrides.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (assignedNames.isEmpty()) {
                    Text("Никто не прикреплён", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("Люди: ${assignedNames.joinToString(", ")}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AddPersonDialog(
    allPersons: List<Person>,
    allShifts: List<CycleTemplate>,
    onSave: (String, String, Boolean, List<Long>) -> Unit,
    onCancel: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var position by rememberSaveable { mutableStateOf("") }
    var isMe by rememberSaveable { mutableStateOf(false) }
    // Set не умеет сохраняться сам — храним список чисел
    var selectedShiftIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Новый человек") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ФИО") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = position,
                    onValueChange = { position = it },
                    label = { Text("Должность") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isMe, onCheckedChange = { isMe = it })
                    Text("Это я", fontSize = 14.sp)
                }
                Spacer(Modifier.height(12.dp))
                Text("Вахты:", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (allShifts.isEmpty()) {
                    Text("Вахт пока нет", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    allShifts.forEach { shift ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedShiftIds = if (shift.id in selectedShiftIds) selectedShiftIds - shift.id else selectedShiftIds + shift.id
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = shift.id in selectedShiftIds,
                                onCheckedChange = { checked ->
                                    selectedShiftIds = if (checked) selectedShiftIds + shift.id else selectedShiftIds - shift.id
                                }
                            )
                            Text(shift.title.ifBlank { "Без названия" }, fontSize = 14.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(name, position, isMe, selectedShiftIds.toList())
                    }
                },
                enabled = name.isNotBlank()
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Отмена") }
        }
    )
}

@Composable
private fun EditPersonDialog(
    person: Person,
    allPersons: List<Person>,
    allShifts: List<CycleTemplate>,
    onDismiss: () -> Unit,
    onSave: (Person, List<Long>) -> Unit,
    onDelete: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(person.fullName) }
    var position by rememberSaveable { mutableStateOf(person.position) }
    var isMe by rememberSaveable { mutableStateOf(person.isMe) }

    // Список id вместо Set: так переживает поворот экрана
    var selectedShiftIds by rememberSaveable {
        mutableStateOf(allShifts.filter { person.id in it.assignedPersonIds }.map { it.id })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Редактировать человека") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ФИО") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = position,
                    onValueChange = { position = it },
                    label = { Text("Должность") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isMe, onCheckedChange = { isMe = it })
                    Text("Это я", fontSize = 14.sp)
                }

                Spacer(Modifier.height(12.dp))
                Text("Вахты:", fontWeight = FontWeight.Bold, fontSize = 14.sp)

                if (allShifts.isEmpty()) {
                    Text("Вахт пока нет", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    allShifts.forEach { shift ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedShiftIds = if (shift.id in selectedShiftIds) {
                                    selectedShiftIds - shift.id
                                } else {
                                    selectedShiftIds + shift.id
                                }
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = shift.id in selectedShiftIds,
                                onCheckedChange = { checked ->
                                    selectedShiftIds = if (checked) selectedShiftIds + shift.id else selectedShiftIds - shift.id
                                }
                            )
                            Text(shift.title.ifBlank { "Без названия" }, fontSize = 14.sp)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                TextButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(4.dp))
                    Text("Удалить человека", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    onSave(person.copy(fullName = name, position = position, isMe = isMe), selectedShiftIds.toList())
                }
            }) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun DateField(
    label: String,
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = date.format(fmt),
            onValueChange = { },
            label = { Text(label) },
            readOnly = true,
            enabled = false,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Box(modifier = Modifier.matchParentSize().clickable { showPicker = true })
    }

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        onDateChange(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showPicker = false
                }) { Text("ОК") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Отмена") } }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun ColorPicker(selected: Long, onSelect: (Long) -> Unit) {
    Text("Цвет", fontSize = 13.sp, fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PaletteColors.forEach { c ->
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(c) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(c))
                        .then(if (c == selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    if (c == selected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EditShiftDialog(
    initial: CycleTemplate?,
    persons: List<Person>,
    onDismiss: () -> Unit,
    onSave: (CycleTemplate) -> Unit,
    onDelete: (() -> Unit)?,
    onAddSpecificShiftChange: ((LocalDate, LocalDate, Int, Int, Boolean) -> Unit)?,
    onRemoveOverride: ((LocalDate) -> Unit)? = null
) {
    val isEdit = initial != null
    var isOneTime by rememberSaveable { mutableStateOf(initial?.isOneTime ?: false) }
    var titleInput by rememberSaveable {
        mutableStateOf(
            initial?.title ?: run {
                val w = (initial?.initialRule?.workDays ?: 23).toString()
                val r = (initial?.initialRule?.restDays ?: 19).toString()
                "Вахта $w/$r"
            }
        )
    }
    var startDateEpoch by rememberSaveable { mutableStateOf((initial?.startDate ?: LocalDate.now()).toEpochDay()) }
    val startDate = LocalDate.ofEpochDay(startDateEpoch)
    var endDateEpoch by rememberSaveable { mutableStateOf((initial?.endDate ?: LocalDate.now().plusDays(14)).toEpochDay()) }
    val endDate = LocalDate.ofEpochDay(endDateEpoch)
    var workText by rememberSaveable { mutableStateOf((initial?.initialRule?.workDays ?: 23).toString()) }
    var restText by rememberSaveable { mutableStateOf((initial?.initialRule?.restDays ?: 19).toString()) }
    var isMine by rememberSaveable { mutableStateOf(initial?.isMine ?: false) }

    // Выбранные люди
    var selectedPersonIds by remember {
        mutableStateOf(initial?.assignedPersonIds?.toSet() ?: emptySet())
    }

    // Признак "это мой состав" (по факту выбора "себя")
    var hasMeSelected by rememberSaveable {
        mutableStateOf(initial?.assignedPersonIds?.any { id -> persons.find { it.id == id }?.isMe == true } ?: false)
    }

    var color by rememberSaveable { mutableStateOf(initial?.baseColor ?: PaletteColors[0]) }
    var showShiftSelection by rememberSaveable { mutableStateOf(false) }
    var selectedShiftToEdit by remember { mutableStateOf<ShiftEntry?>(null) }

    val currentOverrides: List<ShiftOverride> = initial?.overrides ?: emptyList()
    val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Редактировать вахту" else "Новая вахта") },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (isEdit && !isOneTime && onAddSpecificShiftChange != null) {
                    Button(
                        onClick = { showShiftSelection = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                    ) {
                        Text("Изменить конкретную вахту")
                    }
                    Spacer(Modifier.height(12.dp))
                }

                if (isEdit && onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Удалить вахту", color = MaterialTheme.colorScheme.error)
                    }
                }

                // Название вахты
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text(if (isOneTime) "Название (например, Командировка)" else "Название вахты") },
                    placeholder = { Text("Введите название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))

                ColorPicker(selected = color, onSelect = { color = it })
                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !isOneTime, onClick = { isOneTime = false }, label = { Text("Циклическая") })
                    FilterChip(selected = isOneTime, onClick = { isOneTime = true }, label = { Text("Разовая") })
                }
                Spacer(Modifier.height(8.dp))

                DateField(label = "Дата начала", date = startDate, onDateChange = { startDateEpoch = it.toEpochDay() })
                Spacer(Modifier.height(8.dp))

                if (isOneTime) {
                    DateField(label = "Дата конца", date = endDate, onDateChange = { endDateEpoch = it.toEpochDay() })
                } else {
                    OutlinedTextField(
                        value = workText,
                        onValueChange = { workText = it.filter { c -> c.isDigit() } },
                        label = { Text("Рабочих дней") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = restText,
                        onValueChange = { restText = it.filter { c -> c.isDigit() } },
                        label = { Text("Дней отдыха") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = hasMeSelected,
                            onCheckedChange = {
                                hasMeSelected = it
                                if (it) {
                                    val me = persons.find { p -> p.isMe }
                                    if (me != null) selectedPersonIds = selectedPersonIds + me.id
                                } else {
                                    val me = persons.find { p -> p.isMe }
                                    if (me != null) selectedPersonIds = selectedPersonIds - me.id
                                }
                            }
                        )
                        Text("Это мой состав", fontSize = 13.sp)
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Люди на вахте:", fontWeight = FontWeight.Bold, fontSize = 14.sp)

                if (persons.isEmpty()) {
                    Text("Людей пока нет — создайте их на вкладке «Люди»", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    persons.forEach { person ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedPersonIds = if (person.id in selectedPersonIds) {
                                    selectedPersonIds - person.id
                                } else {
                                    selectedPersonIds + person.id
                                }
                                // Синхронизируем чекбокс "это мой состав"
                                hasMeSelected = selectedPersonIds.any { id -> persons.find { it.id == id }?.isMe == true }
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = person.id in selectedPersonIds,
                                onCheckedChange = { checked ->
                                    selectedPersonIds = if (checked) selectedPersonIds + person.id else selectedPersonIds - person.id
                                    hasMeSelected = selectedPersonIds.any { id -> persons.find { it.id == id }?.isMe == true }
                                }
                            )
                            Text(person.fullName + if (person.isMe) " ⭐" else "", fontSize = 14.sp)
                        }
                    }
                }

                if (isEdit && currentOverrides.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Измененные вахты:", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    currentOverrides.sortedBy { it.originalStart }.forEach { ov ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Было: ${ov.originalStart.format(fmt)}", fontSize = 13.sp)
                                Text("Стало: ${ov.newStart.format(fmt)} · ${ov.workDays}/${ov.restDays}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { if (onRemoveOverride != null) onRemoveOverride(ov.originalStart) }) {
                                Icon(Icons.Default.Close, contentDescription = "Удалить")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val id = initial?.id ?: 0L
                    val newTemplate: CycleTemplate
                    if (isOneTime) {
                        if (endDate.isBefore(startDate) || titleInput.isBlank()) return@TextButton
                        newTemplate = CycleTemplate(
                            id = id,
                            title = titleInput,
                            initialRule = CycleRule(workDays = 1, restDays = 0),
                            startDate = startDate,
                            endDate = endDate,
                            isOneTime = true,
                            baseColor = color,
                            overrides = initial?.overrides ?: emptyList(),
                            countBackward = false,
                            backwardLimitMonths = 0,
                            isMine = hasMeSelected,
                            assignedPersonIds = selectedPersonIds.toList()
                        )
                    } else {
                        val work = workText.toIntOrNull() ?: return@TextButton
                        val rest = restText.toIntOrNull() ?: return@TextButton
                        if (work <= 0 || titleInput.isBlank()) return@TextButton
                        newTemplate = CycleTemplate(
                            id = id,
                            title = titleInput,
                            initialRule = CycleRule(workDays = work, restDays = rest),
                            startDate = startDate,
                            endDate = null,
                            isOneTime = false,
                            baseColor = color,
                            overrides = initial?.overrides ?: emptyList(),
                            countBackward = false,
                            backwardLimitMonths = 0,
                            isMine = hasMeSelected,
                            assignedPersonIds = selectedPersonIds.toList()
                        )
                    }
                    onSave(newTemplate)
                },
                enabled = titleInput.isNotBlank()
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )

    if (showShiftSelection && initial != null && onAddSpecificShiftChange != null) {
        ShiftSelectionDialog(
            template = initial,
            onDismiss = { showShiftSelection = false },
            onSelect = { shift -> selectedShiftToEdit = shift; showShiftSelection = false }
        )
    }

    if (selectedShiftToEdit != null && initial != null && onAddSpecificShiftChange != null) {
        EditSpecificShiftDialog(
            shift = selectedShiftToEdit!!,
            defaultWorkDays = initial.initialRule.workDays,
            defaultRestDays = initial.initialRule.restDays,
            onDismiss = { selectedShiftToEdit = null },
            onConfirm = { originalStart, newStart, work, rest, shiftSubsequent ->
                onAddSpecificShiftChange(originalStart, newStart, work, rest, shiftSubsequent)
                selectedShiftToEdit = null
            }
        )
    }
}

@Composable
private fun ShiftSelectionDialog(
    template: CycleTemplate,
    onDismiss: () -> Unit,
    onSelect: (ShiftEntry) -> Unit
) {
    val today = LocalDate.now()
    val horizon = today.plusMonths(36)

    val shifts = remember(template) {
        CycleCalculator.expandCycleToDays(template, today, horizon)
            .filter { !it.end.isBefore(today) }
    }
    val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Выберите вахту для изменения") },
        text = {
            if (shifts.isEmpty()) {
                Text("Будущих вахт не найдено. Проверьте настройки цикла.")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(shifts) { shift ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(shift) },
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    "С ${shift.start.format(fmt)} по ${shift.end.format(fmt)}",
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Длительность: ${shift.end.toEpochDay() - shift.start.toEpochDay() + 1} дн.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

@Composable
private fun EditSpecificShiftDialog(
    shift: ShiftEntry,
    defaultWorkDays: Int,
    defaultRestDays: Int,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, LocalDate, Int, Int, Boolean) -> Unit
) {
    var newStartEpoch by rememberSaveable { mutableStateOf(shift.start.toEpochDay()) }
    val newStartDate = LocalDate.ofEpochDay(newStartEpoch)
    var newEndEpoch by rememberSaveable { mutableStateOf(shift.end.toEpochDay()) }
    val newEndDate = LocalDate.ofEpochDay(newEndEpoch)

    var workText by rememberSaveable { mutableStateOf((shift.end.toEpochDay() - shift.start.toEpochDay() + 1).toString()) }
    var restText by rememberSaveable { mutableStateOf(defaultRestDays.toString()) }

    var showModeSelection by rememberSaveable { mutableStateOf(false) }
    val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    fun updateEndDateFromWork() {
        val w = workText.toIntOrNull() ?: return
        if (w > 0) {
            newEndEpoch = newStartDate.plusDays(w.toLong() - 1).toEpochDay()
        }
    }

    fun updateWorkFromEndDate() {
        val diff = java.time.temporal.ChronoUnit.DAYS.between(newStartDate, newEndDate) + 1
        if (diff > 0) {
            workText = diff.toString()
        }
    }

    if (!showModeSelection) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Изменить вахту") },
            text = {
                Column {
                    Text("Было: ${shift.start.format(fmt)} — ${shift.end.format(fmt)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))

                    DateField(
                        label = "Новая дата начала",
                        date = newStartDate,
                        onDateChange = {
                            newStartEpoch = it.toEpochDay()
                            updateEndDateFromWork()
                        }
                    )
                    Spacer(Modifier.height(8.dp))

                    DateField(
                        label = "Новая дата конца",
                        date = newEndDate,
                        onDateChange = {
                            newEndEpoch = it.toEpochDay()
                            updateWorkFromEndDate()
                        }
                    )
                    Spacer(Modifier.height(8.dp))

                    OutlinedTextField(
                        value = workText,
                        onValueChange = {
                            workText = it.filter { c -> c.isDigit() }
                            updateEndDateFromWork()
                        },
                        label = { Text("Рабочих дней") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = restText,
                        onValueChange = { restText = it.filter { c -> c.isDigit() } },
                        label = { Text("Дней отдыха") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val work = workText.toIntOrNull() ?: return@TextButton
                    val rest = restText.toIntOrNull() ?: return@TextButton
                    if (work <= 0) return@TextButton
                    showModeSelection = true
                }) { Text("Далее") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
        )
    } else {
        val work = workText.toIntOrNull() ?: 0
        val rest = restText.toIntOrNull() ?: 0

        AlertDialog(
            onDismissRequest = { showModeSelection = false },
            title = { Text("Как считать график после?") },
            text = {
                Column {
                    Text("Изменения вступают в силу с ${newStartDate.format(fmt)}.", fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = { onConfirm(shift.start, newStartDate, work, rest, true) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Сдвинуть весь график")
                    }
                    Text("Эта и все последующие вахты сдвинутся. Следующая начнется через $rest дней отдыха после этой.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = { onConfirm(shift.start, newStartDate, work, rest, false) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Сохранить старый ритм")
                    }
                    Text("Изменится только эта вахта. Следующая начнется в тот же день, что и по базовому графику.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { },
            dismissButton = { TextButton(onClick = { showModeSelection = false }) { Text("Назад") } }
        )
    }
}