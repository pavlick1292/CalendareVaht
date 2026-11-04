# CalendareVaht — календарь вахт

Приложение для Android: график вахт по циклу «рабочие дни / дни отдыха», производственный
календарь России, сводка по отработанным часам, отчёт в PDF и виджет с текущим статусом вахты.

## Как собрать

Сборка идёт **только на Java 21**. Встроенная в Android Studio Java 25 ломает Gradle
(ошибка выглядит как «compileSdkVersion is not specified»).

```powershell
$env:JAVA_HOME = "C:\Users\Pavel\.jdks\jbr-21.0.11"
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Проверки расчётов

```powershell
$env:JAVA_HOME = "C:\Users\Pavel\.jdks\jbr-21.0.11"
.\gradlew.bat testDebugUnitTest
```

Тесты проверяют две вещи:

- расчёт вахт на настоящем графике 23/19 (сдвиг вахты, изменение отдыха, несколько изменений подряд);
- производственный календарь: вшитые данные сравниваются с официальными файлами-образцами
  в `app/src/test/resources/calendars` (полный год, все 365 дней).

Правка любого расчёта, которая что-то сломает, сразу видна по тестам.

## Ключ погоды

Ключ API Яндекс.Погоды в коде не хранится. Он читается из `local.properties` (файл в git не попадает):

```
weatherApiKey=ваш-ключ
```

Если ключа нет, погода просто не показывается, всё остальное работает.

## Где что лежит

| Что | Где |
| --- | --- |
| Расчёт вахт | `domain/CycleCalculator.kt` |
| Производственный календарь (запас на случай без интернета) | `domain/ProductionCalendar.kt` |
| Разбор календаря из сети | `data/WorkCalendarParser.kt` |
| Хранилище настроек и данных | `data/*Preferences.kt` (DataStore) |
| Экраны | `ui/` (home, shifts, summary, calendar, settings, more) |
| Темы оформления | `ui/theme/AppTheme.kt`, `ui/theme/Palettes.kt` |
| Общие элементы интерфейса | `ui/components/` |
| Отчёт PDF | `export/PdfExporter.kt` |
| Виджет | `widget/` |

## Ключ подписи

Файл `my-release-key` намеренно **не** хранится в git (он в `.gitignore`), потому что им подписана
опубликованная версия. Резервная копия лежит вне проекта: `default-workspace\backup-calendarevaht`.
Не удаляйте этот файл — иначе обновления приложения нельзя будет подписать тем же ключом.
