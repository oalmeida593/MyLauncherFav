package com.example.data

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.core.LauncherSettings
import com.example.model.DailyForecast
import com.example.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL

object WeatherRepository {
    private const val KEY_WEATHER_JSON = "cached_weather_json"
    private const val KEY_WEATHER_FETCHED_AT = "cached_weather_fetched_at"
    private const val REFRESH_INTERVAL_MS = 30L * 60L * 1000L // 30 minutes

    // Fixed coordinates for Araraquara/SP — zero location permission required
    private const val OPEN_METEO_URL =
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=-21.7946&longitude=-48.1766" +
            "&current=temperature_2m,apparent_temperature,precipitation,weather_code,cloud_cover,relative_humidity_2m,wind_speed_10m,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,precipitation_sum" +
            "&timezone=America%2FSao_Paulo" +
            "&forecast_days=8"

    fun loadCached(context: Context): WeatherSnapshot? {
        val prefs = context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_WEATHER_JSON, null) ?: return null
        val fetchedAt = prefs.getLong(KEY_WEATHER_FETCHED_AT, 0L)
        return runCatching { parseJson(raw, fetchedAt) }.getOrNull()
    }

    fun isCacheStale(snapshot: WeatherSnapshot?, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (snapshot == null) return true
        return (nowMs - snapshot.fetchedAtMs) >= REFRESH_INTERVAL_MS
    }

    suspend fun fetchLatest(context: Context): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(OPEN_METEO_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("HTTP $code")
                }
                val body = conn.inputStream.bufferedReader().use(BufferedReader::readText)
                val nowMs = System.currentTimeMillis()
                val snapshot = parseJson(body, nowMs)
                context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_WEATHER_JSON, body)
                    .putLong(KEY_WEATHER_FETCHED_AT, nowMs)
                    .apply()
                snapshot
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun parseJson(raw: String, fetchedAtMs: Long): WeatherSnapshot {
        val root = JSONObject(raw)
        val current = root.getJSONObject("current")
        val dailyObj = root.optJSONObject("daily")
        val dailyList = mutableListOf<DailyForecast>()

        if (dailyObj != null) {
            val dates = dailyObj.optJSONArray("time")
            val codes = dailyObj.optJSONArray("weather_code")
            val maxs = dailyObj.optJSONArray("temperature_2m_max")
            val mins = dailyObj.optJSONArray("temperature_2m_min")
            val rises = dailyObj.optJSONArray("sunrise")
            val sets = dailyObj.optJSONArray("sunset")
            val probs = dailyObj.optJSONArray("precipitation_probability_max")
            val sums = dailyObj.optJSONArray("precipitation_sum")

            val count = dates?.length() ?: 0
            for (i in 0 until count) {
                dailyList.add(
                    DailyForecast(
                        dateIso = dates?.optString(i).orEmpty(),
                        weatherCode = codes?.optInt(i, 0) ?: 0,
                        tempMaxC = maxs?.optDouble(i, 0.0) ?: 0.0,
                        tempMinC = mins?.optDouble(i, 0.0) ?: 0.0,
                        sunriseIso = rises?.optString(i).orEmpty(),
                        sunsetIso = sets?.optString(i).orEmpty(),
                        precipitationProbMax = probs?.optInt(i, 0) ?: 0,
                        precipitationSumMm = sums?.optDouble(i, 0.0) ?: 0.0,
                    ),
                )
            }
        }

        val today = dailyList.firstOrNull()
        return WeatherSnapshot(
            temperatureC = current.optDouble("temperature_2m", 0.0),
            apparentTemperatureC = current.optDouble("apparent_temperature", 0.0),
            precipitationMm = current.optDouble("precipitation", 0.0),
            weatherCode = current.optInt("weather_code", 0),
            cloudCoverPercent = current.optInt("cloud_cover", 0),
            humidityPercent = current.optInt("relative_humidity_2m", 0),
            windSpeedKmh = current.optDouble("wind_speed_10m", 0.0),
            isDay = current.optInt("is_day", 1) == 1,
            sunriseIso = today?.sunriseIso.orEmpty(),
            sunsetIso = today?.sunsetIso.orEmpty(),
            daily = dailyList,
            fetchedAtMs = fetchedAtMs,
        )
    }

    fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Céu limpo"
        1 -> "Quase limpo"
        2 -> "Parcialmente nublado"
        3 -> "Nublado"
        45, 48 -> "Neblina"
        51, 53, 55 -> "Garoa"
        56, 57 -> "Garoa gelada"
        61 -> "Chuva fraca"
        63 -> "Chuva moderada"
        65 -> "Chuva forte"
        66, 67 -> "Chuva gelada"
        71, 73, 75, 77 -> "Neve"
        80, 81, 82 -> "Pancadas de chuva"
        85, 86 -> "Pancadas de neve"
        95 -> "Trovoada"
        96, 99 -> "Trovoada com granizo"
        else -> "Tempo variável"
    }

    fun iconForWmoCode(code: Int, isDay: Boolean): ImageVector = when (code) {
        0, 1 -> if (isDay) Icons.Outlined.WbSunny else Icons.Outlined.NightsStay
        2 -> Icons.Outlined.WbCloudy
        3, 45, 48 -> Icons.Outlined.Cloud
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Icons.Outlined.WaterDrop
        71, 73, 75, 77, 85, 86 -> Icons.Outlined.Grain
        95, 96, 99 -> Icons.Outlined.Thunderstorm
        else -> Icons.Outlined.Cloud
    }

    fun isRainyOrStormyCode(code: Int): Boolean = code in 51..67 || code in 80..82 || code in 95..99
    fun isFoggyCode(code: Int): Boolean = code == 45 || code == 48
    fun isSnowCode(code: Int): Boolean = code in 71..77 || code in 85..86
    fun isCloudyCode(code: Int): Boolean = code in 2..3
}
