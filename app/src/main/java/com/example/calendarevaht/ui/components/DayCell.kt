package com.example.calendarevaht.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calendarevaht.domain.ShiftEntry
import com.example.calendarevaht.ui.theme.appPalette
import java.time.LocalDate

/**
 * Ячейка дня: цвет вахты, красная точка — праздник, жёлтая — сокращённый день,
 * полоска снизу — выходной или праздник.
 */
@Composable
fun DayCell(
    date: LocalDate,
    shifts: List<ShiftEntry>,
    isHoliday: Boolean,
    isWeekend: Boolean,
    isShortened: Boolean,
    isToday: Boolean = false,
    cellSize: Dp = 48.dp,
    onDayClick: () -> Unit = {}
) {
    val palette = appPalette
    val shape = RoundedCornerShape(8.dp)
    val distinct = shifts.distinctBy { it.color }
    val onShift = distinct.isNotEmpty()

    val baseColor = when {
        onShift -> Color(distinct[0].color)
        isHoliday -> palette.holiday.copy(alpha = 0.16f)
        isWeekend -> palette.dayOff.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    Box(
        modifier = Modifier
            .size(cellSize)
            .clip(shape)
            .background(baseColor)
            .then(if (isToday) Modifier.border(2.dp, palette.today, shape) else Modifier)
            .clickable { onDayClick() },
        contentAlignment = Alignment.Center
    ) {
        if (distinct.size >= 2) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth().background(Color(distinct[0].color)))
                Box(Modifier.weight(1f).fillMaxWidth().background(Color(distinct[1].color)))
            }
        }

        // Полоска снизу: праздник — ярко-красная, обычный выходной — бледнее
        if (isHoliday || isWeekend) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(if (isHoliday) palette.holiday else palette.dayOff)
            )
        }

        // Красная точка — праздник
        if (isHoliday) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 5.dp, end = 5.dp)
                    .size(7.dp)
                    .background(palette.holiday, CircleShape)
            )
        }

        // Жёлтая точка — сокращённый день
        if (isShortened) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 5.dp, start = 5.dp)
                    .size(8.dp)
                    .background(palette.shortened, CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.surface.copy(alpha = 0.7f), CircleShape)
            )
        }

        val textColor: Color
        val shadow: Shadow?

        if (onShift) {
            // На светлых цветах вахты белый текст не читается — берём тёмный
            val lightCell = baseColor.luminance() > 0.55f
            textColor = if (lightCell) Color(0xE6000000) else palette.onShiftText
            shadow = if (lightCell) null else Shadow(
                color = Color.Black.copy(alpha = 0.6f),
                offset = Offset(1f, 1f),
                blurRadius = 2f
            )
        } else {
            textColor = when {
                isHoliday -> palette.holiday
                isWeekend -> palette.dayOff
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            shadow = null
        }

        Text(
            text = date.dayOfMonth.toString(),
            fontSize = (cellSize.value * 0.35f).sp,
            fontWeight = if (isToday || isHoliday || isWeekend) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            style = TextStyle(shadow = shadow)
        )
    }
}
