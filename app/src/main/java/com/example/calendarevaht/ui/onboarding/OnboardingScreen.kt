package com.example.calendarevaht.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.InsertChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

data class OnboardingPage(
    val title: String,
    val text: String,
    val icon: ImageVector,
    val highlightText: String? = null
)

private val pages = listOf(
    OnboardingPage(
        title = "Добро пожаловать!",
        text = "Это приложение для учёта вахтовых смен. Оно покажет ваш график, посчитает часы и напомнит о начале и конце вахты.",
        icon = Icons.Outlined.Dashboard,
        highlightText = "Сразу после установки добавьте виджет на рабочий стол, чтобы всегда видеть дни до дома!"
    ),
    OnboardingPage(
        title = "Виджет на экран",
        text = "Зажмите палец на свободном месте рабочего стола, выберите «Виджеты» и найдите «CalendareVaht».\n\nВиджет автоматически подстраивается под размер: от компактной полоски до большого блока с датой и прогрессом.",
        icon = Icons.Outlined.Widgets
    ),
    OnboardingPage(
        title = "Ваши вахты",
        text = "Во вкладке «Вахты» создайте свой график. Укажите дату начала, рабочие и выходные дни. \n\nОтметьте «Мой состав», чтобы приложение знало, по какой вахте считать прогресс.",
        icon = Icons.Outlined.CalendarMonth
    ),
    OnboardingPage(
        title = "Главный экран",
        text = "Здесь видно погоду, статус вахты и календарь на месяц. Свайпайте календарь влево/вправо, чтобы менять месяцы.\n\nНажмите на день, чтобы увидеть детали.",
        icon = Icons.Outlined.Settings // или иконка календаря
    ),
    OnboardingPage(
        title = "Сводка и Статистика",
        text = "В разделе «Сводка» смотрите отчет за месяц. Экспортируйте данные в PDF, чтобы поделиться с коллегами.\n\nВ «Статистике» сравнивайте свои часы и сменщика.",
        icon = Icons.Outlined.InsertChart
    )
)
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE000000)), // Чуть темнее фон
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(24.dp)) {

                // Кнопка Пропустить
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onFinish) {
                        Text("Пропустить", fontSize = 14.sp)
                    }
                }

                // Pager с контентом
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f)
                ) { index ->
                    val page = pages[index]
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = page.icon,
                            contentDescription = null,
                            modifier = Modifier.size(72.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(24.dp))
                        Text(
                            page.title,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            page.text,
                            fontSize = 17.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 24.sp
                        )

                        // Акцентный блок (если есть)
                        if (page.highlightText != null) {
                            Spacer(Modifier.height(24.dp))
                            Box(
                                modifier = Modifier
                                    .background(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .padding(12.dp)
                            ) {
                                Text(
                                    page.highlightText,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))

                // Индикаторы страниц
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    pages.indices.forEach { i ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (i == pagerState.currentPage) 24.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (i == pagerState.currentPage) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))

                // Кнопка Далее
                Button(
                    onClick = {
                        if (pagerState.currentPage < pages.size - 1) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else {
                            onFinish()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        if (pagerState.currentPage < pages.size - 1) "Далее" else "Начать",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}