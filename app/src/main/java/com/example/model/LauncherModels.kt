package com.example.model

import android.graphics.drawable.Drawable

data class AppItem(
    val packageName: String,
    val activityName: String,
    val originalLabel: String,
    val displayLabel: String,
    val icon: Drawable?,
    val usageCount: Int = 0,
    val isDisguisedAlias: Boolean = false,
) {
    val id: String get() = "$packageName/$activityName"
}

sealed class GridEntry {
    abstract val id: String

    data class SingleApp(val appId: String) : GridEntry() {
        override val id: String get() = appId
    }

    data class Folder(
        val folderId: String,
        val name: String,
        val appIds: List<String>,
    ) : GridEntry() {
        override val id: String get() = folderId
    }
}

data class DailyForecast(
    val dateIso: String,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val sunriseIso: String,
    val sunsetIso: String,
    val precipitationProbMax: Int,
    val precipitationSumMm: Double,
)

data class WeatherSnapshot(
    val temperatureC: Double,
    val apparentTemperatureC: Double,
    val precipitationMm: Double,
    val weatherCode: Int,
    val cloudCoverPercent: Int,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val isDay: Boolean,
    val sunriseIso: String,
    val sunsetIso: String,
    val daily: List<DailyForecast>,
    val fetchedAtMs: Long,
)

data class AutoLaunchConfig(
    val enabled: Boolean = false,
    val targetPackages: List<String> = emptyList(),
    val startMinute: Int = 22 * 60,
    val endMinute: Int = 6 * 60,
    val lastConsumedCycleKey: String? = null,
)

data class MacroStep(
    val x: Float,
    val y: Float,
    val delayMs: Long,
    val durationMs: Long,
)

data class MacroItem(
    val id: String,
    val name: String,
    val repeatCount: Int = 1, // 0 = infinite
    val speed: Float = 1.0f,  // 0.5f .. 2.0f
    val steps: List<MacroStep> = emptyList(),
)

enum class DropZone {
    CENTER,
    LEFT_SWAP,
    RIGHT_SWAP,
}

sealed class ActiveModal {
    data object None : ActiveModal()
    data object Settings : ActiveModal()
    data object Backdrop : ActiveModal()
    data object Weather : ActiveModal()
    data object AutoLaunch : ActiveModal()
    data object Macros : ActiveModal()
    data object WifiZones : ActiveModal()
    data object SleepMedia : ActiveModal()
    data class HiddenApps(val fromSettings: Boolean = false) : ActiveModal()
    data class FolderDetail(val folderId: String) : ActiveModal()
    data class AppMenu(
        val appId: String,
        val fromDockSlot: Int? = null,
        val fromGridIndex: Int? = null,
    ) : ActiveModal()
    data class MacroEditor(val macro: MacroItem) : ActiveModal()
}
