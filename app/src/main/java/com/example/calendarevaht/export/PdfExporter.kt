package com.example.calendarevaht.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.calendarevaht.domain.CycleCalculator
import com.example.calendarevaht.domain.CycleTemplate
import com.example.calendarevaht.domain.Person
import com.example.calendarevaht.domain.ShiftEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private const val MARGIN = 30f
private val RED_HOLIDAY = Color.rgb(229, 57, 53)
private val GRAY_EMPTY = Color.rgb(245, 245, 245)
private val GRAY_SHIFT_BG = Color.rgb(235, 235, 235)
private val BORDER_COLOR = Color.rgb(200, 200, 200)
private val BLACK_TEXT = Color.BLACK

private val MONTH_NAMES = listOf(
    "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
    "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)

fun exportCalendar(
    context: Context,
    year: Int,
    templates: List<CycleTemplate>,
    persons: List<Person>,
    holidays: Map<LocalDate, String>,
    shiftHours: Int,
    isLandscape: Boolean,
    withStats: Boolean,
    withChart: Boolean = true,
    withDetails: Boolean = true,
    withHolidaysList: Boolean = true
) {
    CoroutineScope(Dispatchers.IO).launch {
        runCatching {
            buildPdf(
                context, year, templates, persons, holidays, shiftHours,
                isLandscape, withStats, withChart, withDetails, withHolidaysList
            )
        }.onFailure {
            it.printStackTrace()
            CoroutineScope(Dispatchers.Main).launch {
                Toast.makeText(context, "Ошибка при создании PDF", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

private fun buildPdf(
    context: Context,
    year: Int,
    templates: List<CycleTemplate>,
    persons: List<Person>,
    holidays: Map<LocalDate, String>,
    shiftHours: Int,
    isLandscape: Boolean,
    withStats: Boolean,
    withChart: Boolean,
    withDetails: Boolean,
    withHolidaysList: Boolean
) {
    val doc = PdfDocument()

    val pageW = if (isLandscape) 842 else 595
    val pageH = if (isLandscape) 595 else 842

    var pageNum = 1

    if (withStats) {
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create()
        val page = doc.startPage(pageInfo)
        drawStatsPage(
            page.canvas, year, templates, persons, holidays, shiftHours,
            pageW.toFloat(), pageH.toFloat(), withChart, withDetails, withHolidaysList
        )
        doc.finishPage(page)
    }

    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
    val page = doc.startPage(pageInfo)
    drawCalendarPage(page.canvas, year, templates, persons, holidays, isLandscape, pageW.toFloat(), pageH.toFloat())
    doc.finishPage(page)

    val fileName = "CalendareVaht_${year}_${if (withStats) "report" else "calendar"}.pdf"
    val uri = savePdf(context, fileName, doc)
    doc.close()
    if (uri != null) {
        CoroutineScope(Dispatchers.Main).launch {
            sharePdf(context, uri)
        }
    }
}

private fun drawStatsPage(
    canvas: Canvas,
    year: Int,
    templates: List<CycleTemplate>,
    persons: List<Person>,
    holidays: Map<LocalDate, String>,
    shiftHours: Int,
    pageW: Float,
    pageH: Float,
    withChart: Boolean,
    withDetails: Boolean,
    withHolidaysList: Boolean
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var y = MARGIN + 20f

    paint.color = BLACK_TEXT
    paint.textSize = 22f
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.drawText("Статистика за $year год", MARGIN, y, paint)
    y += 30f

    // 1. Состав вахт
    paint.textSize = 14f
    canvas.drawText("Состав вахт:", MARGIN, y, paint)
    y += 18f

    paint.textSize = 10f
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    templates.forEach { t ->
        val names = t.assignedPersonIds.mapNotNull { id -> persons.find { it.id == id }?.fullName }
        paint.color = Color.parseColor(toHex(t.baseColor))
        canvas.drawRect(MARGIN, y - 8f, MARGIN + 10, y, paint)
        paint.color = BLACK_TEXT
        val label = t.title.ifBlank { "Без названия" }
        canvas.drawText("$label: ${names.joinToString(", ")}", MARGIN + 15f, y, paint)
        y += 14f
    }
    y += 10f

    // 2. Статистика по вахтам
    paint.textSize = 14f
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.drawText("Сводная статистика:", MARGIN, y, paint)
    y += 18f

    paint.textSize = 10f
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

    templates.forEach { t ->
        val days = mutableSetOf<LocalDate>()
        val holidaySet = mutableSetOf<LocalDate>()

        for (m in 1..12) {
            val ym = YearMonth.of(year, m)
            val monthDays = getShiftDaysForMonth(t, ym)
            days.addAll(monthDays)
            holidaySet.addAll(monthDays.filter { holidays.containsKey(it) })
        }

        val totalDays = days.size
        val totalHours = totalDays * shiftHours
        val totalWeekends = days.count { it.dayOfWeek.value >= 6 }
        val totalHolidays = holidaySet.size

        paint.color = Color.parseColor(toHex(t.baseColor))
        canvas.drawRect(MARGIN, y - 9f, MARGIN + 10, y, paint)
        paint.color = BLACK_TEXT
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(t.title.ifBlank { "Без названия" }, MARGIN + 15f, y, paint)

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = Color.DKGRAY
        val statsText = "Дней: $totalDays | Часов: $totalHours | Выходных: $totalWeekends | Праздников: $totalHolidays"
        canvas.drawText(statsText, MARGIN + 150f, y, paint)
        y += 16f
    }

    y += 10f

    // 3. Захваченные праздники
    if (withHolidaysList) {
        paint.textSize = 14f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.color = BLACK_TEXT
        canvas.drawText("Захваченные праздники:", MARGIN, y, paint)
        y += 18f

        paint.textSize = 9f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

        templates.forEach { t ->
            val days = mutableSetOf<LocalDate>()
            for (m in 1..12) {
                val ym = YearMonth.of(year, m)
                days.addAll(getShiftDaysForMonth(t, ym))
            }
            val capturedHolidays = days.filter { holidays.containsKey(it) }.sorted()
            if (capturedHolidays.isNotEmpty()) {
                paint.color = Color.parseColor(toHex(t.baseColor))
                canvas.drawRect(MARGIN, y - 8f, MARGIN + 8, y, paint)
                paint.color = BLACK_TEXT
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText(t.title.ifBlank { "Без названия" }, MARGIN + 12f, y, paint)
                y += 12f

                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                val grouped = capturedHolidays.groupBy { holidays[it] ?: "Праздник" }
                grouped.forEach { (name, dates) ->
                    val datesStr = dates.joinToString(", ") { it.format(DateTimeFormatter.ofPattern("dd.MM")) }
                    canvas.drawText("  • $name: $datesStr", MARGIN + 12f, y, paint)
                    y += 12f
                    if (y > pageH - MARGIN) return@drawStatsPage
                }
            }
        }
        y += 10f
    }

    // 4. График часов по месяцам
    if (withChart) {
        if (y < pageH - 200f) {
            paint.textSize = 14f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Отработано часов по месяцам:", MARGIN, y, paint)
            y += 20f

            paint.textSize = 9f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            var legendX = MARGIN
            templates.forEach { t ->
                paint.color = Color.parseColor(toHex(t.baseColor))
                canvas.drawRect(legendX, y - 7f, legendX + 8, y, paint)
                paint.color = BLACK_TEXT
                canvas.drawText(t.title.ifBlank { "Без названия" }, legendX + 12f, y, paint)
                legendX += 120f
            }
            y += 10f

            val chartStartX = MARGIN
            val chartWidth = pageW - 2 * MARGIN
            val chartHeight = 120f
            val chartTop = y
            val chartBottom = chartTop + chartHeight

            paint.color = Color.TRANSPARENT
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1f
            canvas.drawRect(chartStartX, chartTop, chartStartX + chartWidth, chartBottom, paint)
            paint.style = Paint.Style.FILL

            var maxVal = 0
            for (m in 1..12) {
                val ym = YearMonth.of(year, m)
                templates.forEach { t ->
                    val days = getShiftDaysForMonth(t, ym).size
                    if (days * shiftHours > maxVal) maxVal = days * shiftHours
                }
            }
            if (maxVal == 0) maxVal = 1

            val colW = chartWidth / 12f
            val barW = (colW - 16f) / templates.size.coerceAtLeast(1)

            for (m in 1..12) {
                val ym = YearMonth.of(year, m)
                val cx = chartStartX + (m - 1) * colW + 8f

                templates.forEachIndexed { idx, t ->
                    val days = getShiftDaysForMonth(t, ym).size
                    val hours = days * shiftHours
                    val barH = (hours.toFloat() / maxVal) * chartHeight

                    paint.color = Color.parseColor(toHex(t.baseColor))
                    canvas.drawRect(cx + idx * barW, chartBottom - barH, cx + (idx + 1) * barW - 2f, chartBottom, paint)
                }

                paint.color = BLACK_TEXT
                paint.textSize = 8f
                paint.textAlign = Paint.Align.CENTER
                canvas.drawText(MONTH_NAMES[m - 1].take(3), cx + colW / 2f - 4f, chartBottom + 10f, paint)
                paint.textAlign = Paint.Align.LEFT
            }
            y = chartBottom + 20f
        }
    }

    // 5. Детализация по месяцам
    if (withDetails) {
        if (y < pageH - MARGIN) {
            paint.textSize = 12f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Детализация по месяцам:", MARGIN, y, paint)
            y += 16f

            paint.textSize = 8f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("Месяц", MARGIN, y, paint)
            var offsetX = MARGIN + 60f
            templates.forEach { t ->
                canvas.drawText(t.title.take(10), offsetX, y, paint)
                offsetX += 100f
            }
            y += 10f
            canvas.drawLine(MARGIN, y, pageW - MARGIN, y, paint)
            y += 10f

            for (m in 1..12) {
                if (y > pageH - MARGIN) break
                val ym = YearMonth.of(year, m)
                paint.color = BLACK_TEXT
                canvas.drawText(MONTH_NAMES[m - 1], MARGIN, y, paint)

                var xPos = MARGIN + 60f
                templates.forEach { t ->
                    val days = getShiftDaysForMonth(t, ym)
                    val h = days.size * shiftHours
                    val w = days.count { it.dayOfWeek.value >= 6 }
                    val p = days.count { holidays.containsKey(it) }
                    canvas.drawText("$h ч ($w в, $p п)", xPos, y, paint)
                    xPos += 100f
                }
                y += 14f
            }
        }
    }
}

private fun drawCalendarPage(
    canvas: Canvas,
    year: Int,
    templates: List<CycleTemplate>,
    persons: List<Person>,
    holidays: Map<LocalDate, String>,
    isLandscape: Boolean,
    pageW: Float,
    pageH: Float
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.color = BLACK_TEXT
    paint.textSize = 18f
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.drawText("Календарь смен на $year год", MARGIN, MARGIN + 16f, paint)

    var startY = MARGIN + 36f

    // Легенда с составом
    paint.textSize = 9f
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    templates.forEach { t ->
        val names = t.assignedPersonIds.mapNotNull { id -> persons.find { it.id == id }?.fullName }.joinToString(", ")
        paint.color = Color.parseColor(toHex(t.baseColor))
        canvas.drawRect(MARGIN, startY - 8f, MARGIN + 10, startY, paint)
        paint.color = BLACK_TEXT
        val label = if (names.isBlank()) t.title else "${t.title} ($names)"
        canvas.drawText(label.ifBlank { "Без названия" }, MARGIN + 15f, startY, paint)
        startY += 12f
    }

    paint.color = RED_HOLIDAY
    canvas.drawRect(MARGIN, startY - 8f, MARGIN + 10, startY, paint)
    paint.color = BLACK_TEXT
    canvas.drawText("Выходной / Праздник", MARGIN + 15f, startY, paint)

    startY += 15f

    val allDays = expand(templates, year)

    val gapX = 10f
    val gapY = 10f

    if (isLandscape) {
        val colW = (pageW - 2 * MARGIN - 2 * gapX) / 3f
        val rowH = (pageH - startY - MARGIN - 3 * gapY) / 4f

        for (row in 0 until 4) {
            for (col in 0 until 3) {
                val monthIndex = row * 3 + col + 1
                val x0 = MARGIN + col * (colW + gapX)
                val y0 = startY + row * (rowH + gapY)
                drawMonth(canvas, paint, year, monthIndex, allDays, holidays, x0, y0, colW, rowH)
            }
        }
    } else {
        val colW = (pageW - 2 * MARGIN - gapX) / 2f
        val rowH = (pageH - startY - MARGIN - 5 * gapY) / 6f

        for (row in 0 until 6) {
            for (col in 0 until 2) {
                val monthIndex = row * 2 + col + 1
                val x0 = MARGIN + col * (colW + gapX)
                val y0 = startY + row * (rowH + gapY)
                drawMonth(canvas, paint, year, monthIndex, allDays, holidays, x0, y0, colW, rowH)
            }
        }
    }
}

private fun drawMonth(
    canvas: Canvas,
    paint: Paint,
    year: Int,
    month: Int,
    days: Map<LocalDate, List<ShiftEntry>>,
    holidays: Map<LocalDate, String>,
    x0: Float,
    y0: Float,
    w: Float,
    h: Float
) {
    val ym = YearMonth.of(year, month)

    paint.color = BLACK_TEXT
    paint.textSize = 11f
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    paint.textAlign = Paint.Align.CENTER
    canvas.drawText("${MONTH_NAMES[month - 1]} $year", x0 + w / 2f, y0 + 12f, paint)

    val cellW = w / 7f
    val headerY = y0 + 24f

    paint.textSize = 9f
    paint.textAlign = Paint.Align.CENTER
    val weekDays = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    weekDays.forEachIndexed { i, day ->
        canvas.drawText(day, x0 + i * cellW + cellW / 2f, headerY, paint)
    }

    val gridTop = headerY + 6f
    val availableH = h - (gridTop - y0) - 4f
    val cellH = availableH / 6f

    val first = ym.atDay(1)
    val leading = (first.dayOfWeek.value + 6) % 7
    val total = ym.lengthOfMonth()

    for (d in 1..total) {
        val idx = leading + d - 1
        val col = idx % 7
        val row = idx / 7

        val cx = x0 + col * cellW
        val cy = gridTop + row * cellH

        val date = ym.atDay(d)
        val isHoliday = holidays.containsKey(date)
        val isWeekend = date.dayOfWeek.value >= 6
        val dayShifts = days[date].orEmpty()

        // 1. Легкий серый фон для дней вахты
        if (dayShifts.isNotEmpty()) {
            paint.color = GRAY_SHIFT_BG
            canvas.drawRect(cx + 1f, cy + 1f, cx + cellW - 1f, cy + cellH - 1f, paint)
        }

        // 2. Рамка ячейки
        paint.color = BORDER_COLOR
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.5f
        canvas.drawRect(cx, cy, cx + cellW, cy + cellH, paint)
        paint.style = Paint.Style.FILL

        // 3. Цветная полоска внизу (как на экране)
        if (dayShifts.isNotEmpty()) {
            val distinct = dayShifts.map { it.color }.distinct().take(3)
            val stripH = 3f
            val stripY = cy + cellH - stripH - 1f
            val stripStartX = cx + cellW * 0.1f
            val stripEndX = cx + cellW * 0.9f
            val segW = (stripEndX - stripStartX) / distinct.size

            distinct.forEachIndexed { i, color ->
                paint.color = Color.parseColor(toHex(color))
                canvas.drawRect(
                    stripStartX + i * segW,
                    stripY,
                    stripStartX + (i + 1) * segW,
                    stripY + stripH,
                    paint
                )
            }
        }

        // 4. Цифра дня
        paint.color = if (isHoliday || isWeekend) RED_HOLIDAY else BLACK_TEXT
        paint.textSize = 10f
        paint.typeface = if (isHoliday || isWeekend || dayShifts.isNotEmpty()) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
        paint.textAlign = Paint.Align.CENTER
        val textY = cy + cellH / 2f + 3.5f
        canvas.drawText(d.toString(), cx + cellW / 2f, textY, paint)
    }

    paint.textAlign = Paint.Align.LEFT
}

private fun getShiftDaysForMonth(template: CycleTemplate, ym: YearMonth): Set<LocalDate> {
    val days = mutableSetOf<LocalDate>()
    CycleCalculator.expandCycleToDays(template, ym.atDay(1), ym.atEndOfMonth()).forEach { e ->
        var d = e.start
        while (!d.isAfter(e.end)) {
            if (!d.isBefore(ym.atDay(1)) && !d.isAfter(ym.atEndOfMonth())) {
                days.add(d)
            }
            d = d.plusDays(1)
        }
    }
    return days
}

private fun expand(templates: List<CycleTemplate>, year: Int): Map<LocalDate, List<ShiftEntry>> {
    val from = LocalDate.of(year, 1, 1)
    val to = LocalDate.of(year, 12, 31)
    val map = mutableMapOf<LocalDate, MutableList<ShiftEntry>>()
    templates.forEach { t ->
        CycleCalculator.expandCycleToDays(t, from, to).forEach { e ->
            var d = e.start
            while (!d.isAfter(e.end) && !d.isAfter(to)) {
                if (!d.isBefore(from)) map.getOrPut(d) { mutableListOf() }.add(e)
                d = d.plusDays(1)
            }
        }
    }
    return map
}

private fun toHex(color: Long): String = "#%06X".format(color and 0xFFFFFF)

private fun savePdf(context: Context, fileName: String, doc: PdfDocument): Uri? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/CalendareVaht")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { doc.writeTo(it) }
            uri
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "CalendareVaht")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { doc.writeTo(it) }
            FileProvider.getUriForFile(context, "${context.packageName}.file_provider", file)
        }
    } catch (e: Exception) { e.printStackTrace(); null }
}

private fun sharePdf(context: Context, uri: Uri) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Отправить PDF"))
}