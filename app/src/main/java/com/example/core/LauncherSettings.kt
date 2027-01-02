package com.example.core

import android.content.Context
import android.content.SharedPreferences
import kotlin.math.min
import kotlin.math.roundToInt

enum class BackdropTimeMode(val key: String, val label: String) {
    AUTO("auto", "Auto"),
    DAY("day", "Dia"),
    AFTERNOON("afternoon", "Tarde"),
    NIGHT("night", "Noite");

    companion object {
        fun fromKey(key: String?): BackdropTimeMode = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class BackdropWeatherMode(val key: String, val label: String) {
    AUTO("auto", "Auto"),
    SUNNY("sunny", "Sol"),
    CLOUDY("cloudy", "Nuvem"),
    RAIN("rain", "Chuva"),
    HEAVY_RAIN("heavy_rain", "Forte");

    companion object {
        fun fromKey(key: String?): BackdropWeatherMode = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class StatusBarIconStyle(val key: String, val label: String) {
    PILL("pill", "Pílula"),
    NEON("neon", "Neon"),
    BLOCKS("blocks", "Blocos");

    companion object {
        fun fromKey(key: String?): StatusBarIconStyle =
            entries.firstOrNull { it.key == key } ?: PILL
    }
}

/**
 * Pure calculation rules and persistent storage for Launcher Lite settings.
 */
data class LauncherSettingsData(
    val gridPages: Int = LauncherSettings.DEFAULT_GRID_PAGES,
    val showMostUsedPage: Boolean = LauncherSettings.DEFAULT_SHOW_MOST_USED,
    val iconSizeDp: Int = LauncherSettings.DEFAULT_ICON_SIZE_DP,
    val backdropEnabled: Boolean = true,
    val tintByWeather: Boolean = true,
    val tintByTemperature: Boolean = true,
    val rainEnabled: Boolean = true,
    val rainThresholdMm: Float = LauncherSettings.DEFAULT_RAIN_THRESHOLD_MM,
    val backdropIntensityPercent: Int = LauncherSettings.DEFAULT_BACKDROP_INTENSITY_PERCENT,
    val backdropTimeMode: BackdropTimeMode = BackdropTimeMode.AUTO,
    val backdropWeatherMode: BackdropWeatherMode = BackdropWeatherMode.AUTO,
    val backdropAnimate: Boolean = true,
    val customStatusBarEnabled: Boolean = true,
    val statusBarStyle: StatusBarIconStyle = StatusBarIconStyle.PILL,
)

object LauncherSettings {
    const val PREFS_NAME = "launcher_lite_prefs"

    const val KEY_GRID_PAGES = "ui_grid_pages"
    const val KEY_SHOW_MOST_USED = "ui_show_most_used_page"
    const val KEY_ICON_SIZE_DP = "ui_icon_size_dp"

    const val KEY_BACKDROP_ENABLED = "backdrop_enabled"
    const val KEY_TINT_WEATHER = "backdrop_tint_weather"
    const val KEY_TINT_TEMP = "backdrop_tint_temp"
    const val KEY_RAIN_ENABLED = "backdrop_rain_enabled"
    const val KEY_RAIN_THRESHOLD_MM = "backdrop_rain_threshold_mm"
    const val KEY_BACKDROP_INTENSITY = "backdrop_intensity_percent"
    const val KEY_BACKDROP_TIME_MODE = "backdrop_time_mode"
    const val KEY_BACKDROP_WEATHER_MODE = "backdrop_weather_mode"
    const val KEY_BACKDROP_ANIMATE = "backdrop_animate"
    const val KEY_CUSTOM_STATUS_BAR = "custom_status_bar_enabled"
    const val KEY_STATUS_BAR_STYLE = "custom_status_bar_style"

    const val GRID_COLUMNS = 4
    const val GRID_ROWS = 6
    const val CELLS_PER_PAGE = GRID_COLUMNS * GRID_ROWS
    const val DOCK_SLOTS = 4

    const val MIN_GRID_PAGES = 1
    const val MAX_GRID_PAGES = 3
    const val DEFAULT_GRID_PAGES = 3

    const val DEFAULT_SHOW_MOST_USED = true

    const val MIN_ICON_SIZE_DP = 36
    const val MAX_ICON_SIZE_DP = 72
    const val ICON_SIZE_STEP_DP = 4
    const val DEFAULT_ICON_SIZE_DP = 48

    const val MIN_DOCK_HEIGHT_DP = 88
    const val DOCK_VERTICAL_PADDING_DP = 14
    const val LABEL_HEIGHT_ALLOWANCE_DP = 26

    const val DEFAULT_RAIN_THRESHOLD_MM = 1.0f
    const val MIN_RAIN_THRESHOLD_MM = 0.0f
    const val MAX_RAIN_THRESHOLD_MM = 5.0f

    const val DEFAULT_BACKDROP_INTENSITY_PERCENT = 100
    const val MIN_BACKDROP_INTENSITY_PERCENT = 0
    const val MAX_BACKDROP_INTENSITY_PERCENT = 200

    fun clampGridPages(pages: Int): Int = pages.coerceIn(MIN_GRID_PAGES, MAX_GRID_PAGES)

    fun clampIconSizeDp(dp: Int): Int {
        val clamped = dp.coerceIn(MIN_ICON_SIZE_DP, MAX_ICON_SIZE_DP)
        val stepsFromMin = ((clamped - MIN_ICON_SIZE_DP).toFloat() / ICON_SIZE_STEP_DP).roundToInt()
        return (MIN_ICON_SIZE_DP + stepsFromMin * ICON_SIZE_STEP_DP)
            .coerceIn(MIN_ICON_SIZE_DP, MAX_ICON_SIZE_DP)
    }

    fun clampRainThreshold(mm: Float): Float =
        ((mm.coerceIn(MIN_RAIN_THRESHOLD_MM, MAX_RAIN_THRESHOLD_MM) * 10f).roundToInt() / 10f)

    fun clampIntensityPercent(percent: Int): Int =
        percent.coerceIn(MIN_BACKDROP_INTENSITY_PERCENT, MAX_BACKDROP_INTENSITY_PERCENT)

    /** Label scales smoothly between 10sp and 13sp across icon sizes 36dp..72dp. */
    fun computeLabelSizeSp(iconSizeDp: Int): Float {
        val fraction = (clampIconSizeDp(iconSizeDp) - MIN_ICON_SIZE_DP).toFloat() /
            (MAX_ICON_SIZE_DP - MIN_ICON_SIZE_DP).toFloat()
        return 10f + fraction * 3f
    }

    /** Dock reserves enough vertical height for icon + label + padding, never below 88dp. */
    fun computeDockHeightDp(iconSizeDp: Int): Int {
        val clampedIcon = clampIconSizeDp(iconSizeDp)
        val estimated = clampedIcon + LABEL_HEIGHT_ALLOWANCE_DP + DOCK_VERTICAL_PADDING_DP
        return maxOf(MIN_DOCK_HEIGHT_DP, estimated)
    }

    /**
     * Fits the grid icon size inside the available grid height without clipping any row.
     */
    fun computeEffectiveGridIconDp(
        requestedIconSizeDp: Int,
        availableGridHeightDp: Float,
        rows: Int = GRID_ROWS,
    ): Float {
        val clampedRequest = clampIconSizeDp(requestedIconSizeDp).toFloat()
        if (availableGridHeightDp <= 0f || rows <= 0) return clampedRequest
        val maxCellHeight = availableGridHeightDp / rows
        val maxIconFit = (maxCellHeight - LABEL_HEIGHT_ALLOWANCE_DP).coerceAtLeast(24f)
        return min(clampedRequest, maxIconFit)
    }

    /**
     * Effective grid page count: never hides a page that still holds apps/folders.
     */
    fun computeEffectiveGridPageCount(
        configuredPages: Int,
        highestOccupiedPageIndex: Int,
    ): Int {
        val configured = clampGridPages(configuredPages)
        val neededForApps = (highestOccupiedPageIndex + 1).coerceAtLeast(1)
        return maxOf(configured, neededForApps).coerceAtMost(MAX_GRID_PAGES)
    }

    /**
     * Most used page only appears when gridPages >= 2, toggle is enabled, and at least 1 app was used.
     */
    fun shouldShowMostUsedPage(
        configuredGridPages: Int,
        showMostUsedToggle: Boolean,
        hasUsedApps: Boolean,
    ): Boolean = clampGridPages(configuredGridPages) >= 2 && showMostUsedToggle && hasUsedApps

    fun computeTotalPages(
        configuredGridPages: Int,
        highestOccupiedPageIndex: Int,
        showMostUsedToggle: Boolean,
        hasUsedApps: Boolean,
    ): Int {
        val grid = computeEffectiveGridPageCount(configuredGridPages, highestOccupiedPageIndex)
        val extra = if (shouldShowMostUsedPage(configuredGridPages, showMostUsedToggle, hasUsedApps)) 1 else 0
        return grid + extra
    }

    fun shouldDrawRain(
        backdropEnabled: Boolean,
        rainEnabled: Boolean,
        currentPrecipitationMm: Double,
        thresholdMm: Float,
    ): Boolean {
        if (!backdropEnabled || !rainEnabled) return false
        if (currentPrecipitationMm <= 0.0) return false
        return currentPrecipitationMm >= thresholdMm.toDouble()
    }

    fun load(context: Context): LauncherSettingsData =
        load(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    fun load(prefs: SharedPreferences): LauncherSettingsData = LauncherSettingsData(
        gridPages = clampGridPages(prefs.getInt(KEY_GRID_PAGES, DEFAULT_GRID_PAGES)),
        showMostUsedPage = prefs.getBoolean(KEY_SHOW_MOST_USED, DEFAULT_SHOW_MOST_USED),
        iconSizeDp = clampIconSizeDp(prefs.getInt(KEY_ICON_SIZE_DP, DEFAULT_ICON_SIZE_DP)),
        backdropEnabled = prefs.getBoolean(KEY_BACKDROP_ENABLED, true),
        tintByWeather = prefs.getBoolean(KEY_TINT_WEATHER, true),
        tintByTemperature = prefs.getBoolean(KEY_TINT_TEMP, true),
        rainEnabled = prefs.getBoolean(KEY_RAIN_ENABLED, true),
        rainThresholdMm = clampRainThreshold(
            prefs.getFloat(KEY_RAIN_THRESHOLD_MM, DEFAULT_RAIN_THRESHOLD_MM),
        ),
        backdropIntensityPercent = clampIntensityPercent(
            prefs.getInt(KEY_BACKDROP_INTENSITY, DEFAULT_BACKDROP_INTENSITY_PERCENT),
        ),
        backdropTimeMode = BackdropTimeMode.fromKey(prefs.getString(KEY_BACKDROP_TIME_MODE, null)),
        backdropWeatherMode = BackdropWeatherMode.fromKey(prefs.getString(KEY_BACKDROP_WEATHER_MODE, null)),
        backdropAnimate = prefs.getBoolean(KEY_BACKDROP_ANIMATE, true),
        customStatusBarEnabled = prefs.getBoolean(KEY_CUSTOM_STATUS_BAR, true),
        statusBarStyle = StatusBarIconStyle.fromKey(prefs.getString(KEY_STATUS_BAR_STYLE, null)),
    )

    fun save(context: Context, data: LauncherSettingsData) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putInt(KEY_GRID_PAGES, clampGridPages(data.gridPages))
            .putBoolean(KEY_SHOW_MOST_USED, data.showMostUsedPage)
            .putInt(KEY_ICON_SIZE_DP, clampIconSizeDp(data.iconSizeDp))
            .putBoolean(KEY_BACKDROP_ENABLED, data.backdropEnabled)
            .putBoolean(KEY_TINT_WEATHER, data.tintByWeather)
            .putBoolean(KEY_TINT_TEMP, data.tintByTemperature)
            .putBoolean(KEY_RAIN_ENABLED, data.rainEnabled)
            .putFloat(KEY_RAIN_THRESHOLD_MM, clampRainThreshold(data.rainThresholdMm))
            .putInt(KEY_BACKDROP_INTENSITY, clampIntensityPercent(data.backdropIntensityPercent))
            .putString(KEY_BACKDROP_TIME_MODE, data.backdropTimeMode.key)
            .putString(KEY_BACKDROP_WEATHER_MODE, data.backdropWeatherMode.key)
            .putBoolean(KEY_BACKDROP_ANIMATE, data.backdropAnimate)
            .putBoolean(KEY_CUSTOM_STATUS_BAR, data.customStatusBarEnabled)
            .putString(KEY_STATUS_BAR_STYLE, data.statusBarStyle.key)
            .apply()
    }
}
