package com.example.calendarevaht

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.calendarevaht.data.ThemePreferences
import com.example.calendarevaht.ui.MainScreen
import com.example.calendarevaht.ui.theme.AppTheme
import com.example.calendarevaht.ui.theme.CalendareVahtTheme
import com.example.calendarevaht.notify.ShiftNotifyChecker
import com.example.calendarevaht.notify.ShiftNotifyScheduler
import com.example.calendarevaht.widget.WidgetRefreshScheduler
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Контент рисуется под системными полосами, отступы дают Scaffold и insets
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Заводим будильник виджета при каждом запуске приложения
        WidgetRefreshScheduler.init(applicationContext)
        // Проверка уведомлений о вахте: будильник на 09:00 + «догон» при запуске
        ShiftNotifyScheduler.init(applicationContext)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            ShiftNotifyChecker.run(applicationContext)
        }

        setContent {
            val context = LocalContext.current
            val themePrefs = remember { ThemePreferences(context) }
            val currentTheme by themePrefs.theme.collectAsState(initial = AppTheme.SYSTEM)

            // Создаем скоуп для запуска корутин (сохранения темы)
            val scope = rememberCoroutineScope()

            CalendareVahtTheme(theme = currentTheme) {
                SystemBarIcons()
                MainScreen(
                    currentTheme = currentTheme,
                    onThemeChange = { newTheme ->
                        // Запускаем сохранение в фоне
                        scope.launch {
                            themePrefs.save(newTheme)
                        }
                    }
                )
            }
        }
    }
}

/** Цвет значков в системных полосах: тёмный на светлой теме, светлый на тёмной. */
@androidx.compose.runtime.Composable
private fun SystemBarIcons() {
    val view = LocalView.current
    val background = MaterialTheme.colorScheme.background
    val lightBackground = background.luminance() > 0.5f

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = lightBackground
            controller.isAppearanceLightNavigationBars = lightBackground
        }
    }
}