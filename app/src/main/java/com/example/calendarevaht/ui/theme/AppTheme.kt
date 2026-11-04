package com.example.calendarevaht.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

enum class AppTheme(val title: String, val description: String) {
    SYSTEM("Как в телефоне", "Светлая днём, тёмная вечером"),
    LIGHT("Светлая", "Мягкая светлая тема"),
    DARK("Тёмная", "Спокойные серо-синие тона"),
    INDUSTRIAL("Индустриальная", "Чёрный с жёлтым, как на технике"),
    OCEAN("Морская", "Глубокий синий с бирюзой"),
    FOREST("Тайга", "Тёмно-зелёная, мягкая для глаз"),
    CONTRAST("Высокая контрастность", "Для яркого солнца и слабого зрения");

    val isAlwaysDark: Boolean
        get() = this == DARK || this == INDUSTRIAL || this == OCEAN || this == FOREST
}

@Composable
fun CalendareVahtTheme(theme: AppTheme, content: @Composable () -> Unit) {
    val spec = specFor(theme, isSystemInDarkTheme())

    CompositionLocalProvider(LocalAppPalette provides spec.palette) {
        MaterialTheme(
            colorScheme = spec.scheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

/** Цвета приложения: праздники, сокращённые дни, цвета вахт. */
val appPalette: AppPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalAppPalette.current
