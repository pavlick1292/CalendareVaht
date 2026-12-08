package com.example.calendarevaht.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.calendarevaht.ui.components.SectionCard
import com.example.calendarevaht.ui.theme.AppTheme
import com.example.calendarevaht.ui.theme.specFor
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

// Образец темы: фон, основной цвет, цвет праздника
@Composable
private fun ThemeSwatch(theme: AppTheme) {
    val spec = specFor(theme, isSystemInDarkTheme())
    Row(
        Modifier
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
    ) {
        Box(Modifier.size(14.dp).background(spec.scheme.background))
        Box(Modifier.size(14.dp).background(spec.scheme.primary))
        Box(Modifier.size(14.dp).background(spec.palette.holiday))
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    currentTheme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    vm: SettingsViewModel = viewModel()
) {
    val settings by vm.settings.collectAsState()
    val message by vm.message.collectAsState()
    val options by vm.options.collectAsState()

    // Поля переживают поворот экрана; начальное значение — из настроек
    var place by rememberSaveable { mutableStateOf(settings.shiftPlace) }
    var hours by rememberSaveable { mutableStateOf(settings.shiftHours.toString()) }

    // Автоматический поиск при вводе города (с задержкой)
    LaunchedEffect(Unit) {
        snapshotFlow { place }
            .debounce(500L)
            .distinctUntilChanged()
            .collect { query ->
                if (query.length >= 2 && query != settings.shiftPlace) {
                    vm.savePlace(query)
                }
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
            }
            Text("Настройки", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(12.dp))

        // Тема
        SectionCard(title = "Тема оформления") {
            AppTheme.entries.forEach { t ->
                val selected = t == currentTheme
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent
                        )
                        .clickable { onThemeChange(t) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ThemeSwatch(t)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            t.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (selected) {
                        Icon(Icons.Default.Check, contentDescription = "Выбрано", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Вахта
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("Вахта", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = place,
                    onValueChange = { place = it },
                    label = { Text("Место вахты (город)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(6.dp))

                // Выпадающий список найденных городов
                options.forEach { opt ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { vm.selectOption(opt) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            opt.label,
                            modifier = Modifier.padding(8.dp),
                            fontSize = 13.sp
                        )
                    }
                }

                message?.let {
                    Text(
                        it,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (settings.latitude != null && settings.longitude != null) {
                    Text(
                        "Сохранено: ${"%.4f".format(settings.latitude)}, ${"%.4f".format(settings.longitude)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = hours,
                    onValueChange = { hours = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Часов в смену") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Сохранить часы",
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val v = hours.toIntOrNull() ?: return@clickable
                            vm.saveHours(v)
                        }
                        // Кнопка-текст: высота не меньше 48dp, чтобы попадать пальцем
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // --- КАЛЕНДАРЬ (НОВОЕ) ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("Календарь", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Подробности дня", fontSize = 14.sp)
                        Text(
                            "Показывать плашку при нажатии на день в календаре",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.showDayDetailsOnClick,
                        onCheckedChange = { vm.setShowDayDetails(it) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // --- УВЕДОМЛЕНИЯ (НОВОЕ) ---
        val context = androidx.compose.ui.platform.LocalContext.current
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { }
        val askPermission: () -> Unit = {
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text("Уведомления", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("О начале вахты", fontSize = 14.sp)
                        Text("Напомнить за день до первого рабочего дня", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.notifyShiftStart,
                        onCheckedChange = {
                            vm.setNotifyShiftStart(it)
                            if (it) askPermission()
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("О конце вахты", fontSize = 14.sp)
                        Text("Напомнить за день до последнего рабочего дня", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.notifyShiftEnd,
                        onCheckedChange = {
                            vm.setNotifyShiftEnd(it)
                            if (it) askPermission()
                        }
                    )
                }

                androidx.compose.material3.TextButton(
                    onClick = {
                        askPermission()
                        if (!com.example.calendarevaht.notify.ShiftNotifyChecker.notifyTest(context)) {
                            android.widget.Toast.makeText(
                                context,
                                "Разрешите уведомления в настройках Android",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp)
                ) {
                    Text("Проверить уведомление", fontSize = 12.sp)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}