package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.AddressCandidate
import com.example.core.LauncherSettings
import com.example.core.WifiZoneConfig
import com.example.core.WifiZoneLogic
import com.example.core.WifiZonePlace
import com.example.core.WifiZoneTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

object WifiZoneRepository {
    private const val KEY_CONFIG = "wifi_zone_config_v1"
    private const val CHANNEL_ID = "wifi_zone_alerts"
    private const val NOTIFICATION_ID = 4201

    fun load(context: Context): WifiZoneConfig {
        val prefs = context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CONFIG, null) ?: return WifiZoneConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val defaultRadius = WifiZoneLogic.clampRadiusMeters(
                obj.optInt("defaultRadiusMeters", WifiZoneLogic.DEFAULT_RADIUS_METERS),
            )
            val placesArr = obj.optJSONArray("places") ?: JSONArray()
            val places = mutableListOf<WifiZonePlace>()
            for (i in 0 until placesArr.length()) {
                val p = placesArr.optJSONObject(i) ?: continue
                val id = p.optString("id")
                val label = p.optString("label")
                val address = p.optString("address")
                val lat = p.optDouble("lat", Double.NaN)
                val lon = p.optDouble("lon", Double.NaN)
                val radius = WifiZoneLogic.clampRadiusMeters(p.optInt("radiusMeters", defaultRadius))
                if (id.isNotBlank() && !lat.isNaN() && !lon.isNaN()) {
                    places.add(
                        WifiZonePlace(
                            id = id,
                            label = label.ifBlank { "Local" },
                            address = address.ifBlank { formatCoords(lat, lon) },
                            latitude = lat,
                            longitude = lon,
                            radiusMeters = radius,
                        ),
                    )
                }
            }
            val lastInside = if (obj.has("lastInsideState") && !obj.isNull("lastInsideState")) {
                obj.optBoolean("lastInsideState")
            } else {
                null
            }
            WifiZoneConfig(
                enabled = obj.optBoolean("enabled", false),
                notifyOnTransition = obj.optBoolean("notifyOnTransition", true),
                manageMobileData = obj.optBoolean("manageMobileData", true),
                defaultRadiusMeters = defaultRadius,
                places = places,
                lastInsideState = lastInside,
                lastMatchedPlaceLabel = obj.optString("lastMatchedPlaceLabel").takeIf { it.isNotBlank() },
                theme = WifiZoneTheme.fromKey(obj.optString("themeKey", null)),
            )
        }.getOrDefault(WifiZoneConfig())
    }

    fun save(context: Context, config: WifiZoneConfig) {
        val arr = JSONArray()
        config.places.forEach { place ->
            arr.put(
                JSONObject()
                    .put("id", place.id)
                    .put("label", place.label)
                    .put("address", place.address)
                    .put("lat", place.latitude)
                    .put("lon", place.longitude)
                    .put("radiusMeters", WifiZoneLogic.clampRadiusMeters(place.radiusMeters)),
            )
        }
        val obj = JSONObject()
            .put("enabled", config.enabled)
            .put("notifyOnTransition", config.notifyOnTransition)
            .put("manageMobileData", config.manageMobileData)
            .put("defaultRadiusMeters", WifiZoneLogic.clampRadiusMeters(config.defaultRadiusMeters))
            .put("places", arr)
            .put("lastMatchedPlaceLabel", config.lastMatchedPlaceLabel ?: "")
            .put("themeKey", config.theme.key)
        if (config.lastInsideState != null) {
            obj.put("lastInsideState", config.lastInsideState)
        } else {
            obj.put("lastInsideState", JSONObject.NULL)
        }

        context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CONFIG, obj.toString())
            .apply()
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isWifiEnabled(context: Context): Boolean = runCatching {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        wifi?.isWifiEnabled == true
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun getBestLastKnownLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        var best: Location? = null
        for (provider in providers) {
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time || (loc.time == best.time && loc.accuracy < best.accuracy)) {
                best = loc
            }
        }
        return best
    }

    @Suppress("DEPRECATION")
    suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        val fromGeocoder = runCatching {
            if (!Geocoder.isPresent()) return@runCatching null
            val geocoder = Geocoder(context, Locale("pt", "BR"))
            val results = geocoder.getFromLocation(lat, lon, 1)
            results?.firstOrNull()?.getAddressLine(0)
        }.getOrNull()
        if (!fromGeocoder.isNullOrBlank()) return@withContext fromGeocoder

        // Fallback to OpenStreetMap Nominatim reverse endpoint
        val fromNominatim = runCatching {
            val url = URL(
                "https://nominatim.openstreetmap.org/reverse?format=json&lat=$lat&lon=$lon&zoom=17&accept-language=pt-BR",
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", "LauncherLite/1.0")
            }
            try {
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    JSONObject(body).optString("display_name").takeIf { it.isNotBlank() }
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
        fromNominatim ?: formatCoords(lat, lon)
    }

    @Suppress("DEPRECATION")
    suspend fun searchAddresses(context: Context, query: String): List<AddressCandidate> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 3) return@withContext emptyList()

        val geocoderResults = runCatching {
            if (!Geocoder.isPresent()) return@runCatching emptyList()
            val geocoder = Geocoder(context, Locale("pt", "BR"))
            geocoder.getFromLocationName(trimmed, 4).orEmpty().mapNotNull { addr ->
                val line = addr.getAddressLine(0) ?: listOfNotNull(addr.thoroughfare, addr.subLocality, addr.locality)
                    .joinToString(", ")
                    .takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                AddressCandidate(line, addr.latitude, addr.longitude)
            }
        }.getOrDefault(emptyList())

        if (geocoderResults.isNotEmpty()) return@withContext geocoderResults

        // Public Nominatim fallback (no API key needed)
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = URL(
                "https://nominatim.openstreetmap.org/search?format=json&limit=4&accept-language=pt-BR&q=$encoded",
            )
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", "LauncherLite/1.0")
            }
            try {
                if (conn.responseCode != 200) return@runCatching emptyList()
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val display = item.optString("display_name")
                        val lat = item.optString("lat").toDoubleOrNull() ?: continue
                        val lon = item.optString("lon").toDoubleOrNull() ?: continue
                        if (display.isNotBlank()) add(AddressCandidate(display, lat, lon))
                    }
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Toggles Wi-Fi directly on Android 9 and below; on Android 10+ (including Samsung A26)
     * Android forbids silent toggling by third-party apps, so we return false to indicate
     * the system Wi-Fi panel should be opened instead.
     */
    @Suppress("DEPRECATION")
    fun tryToggleWifiDirectly(context: Context, enable: Boolean): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return false
        return runCatching {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return false
            wifi.setWifiEnabled(enable)
        }.getOrDefault(false)
    }

    fun buildWifiPanelIntent(includeMobileData: Boolean = true): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(
                if (includeMobileData) Settings.Panel.ACTION_INTERNET_CONNECTIVITY
                else Settings.Panel.ACTION_WIFI,
            )
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openWifiPanel(context: Context, includeMobileData: Boolean = true): Boolean {
        val opened = runCatching {
            context.startActivity(buildWifiPanelIntent(includeMobileData))
            true
        }.getOrDefault(false)
        if (!opened) {
            return runCatching {
                context.startActivity(
                    Intent(
                        if (includeMobileData) Settings.ACTION_WIRELESS_SETTINGS
                        else Settings.ACTION_WIFI_SETTINGS,
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
                true
            }.getOrDefault(false)
        }
        return true
    }

    fun openMobileDataSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_DATA_ROAMING_SETTINGS),
            Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
            Intent(Settings.ACTION_WIRELESS_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    fun postWifiAlertNotification(
        context: Context,
        turnOnWifi: Boolean,
        includeMobileData: Boolean,
        placeLabel: String?,
    ) {
        if (!hasNotificationPermission(context)) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wi-Fi e dados por localização",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Avisos para alternar Wi-Fi e dados móveis ao entrar ou sair dos endereços salvos."
            }
            nm.createNotificationChannel(channel)
        }

        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            buildWifiPanelIntent(includeMobileData),
            pendingFlags,
        )

        val title = if (turnOnWifi) {
            "Você chegou em ${placeLabel ?: "uma área salva"}"
        } else {
            "Você saiu da área de ${placeLabel ?: "casa"}"
        }
        val text = when {
            turnOnWifi && includeMobileData -> "Toque para ligar o Wi-Fi e desligar os dados móveis."
            turnOnWifi -> "Toque para ligar o Wi-Fi."
            includeMobileData -> "Toque para desligar o Wi-Fi e ligar os dados móveis."
            else -> "Toque para desligar o Wi-Fi."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()

        runCatching { nm.notify(NOTIFICATION_ID, notification) }
    }

    fun formatCoords(lat: Double, lon: Double): String =
        String.format(Locale.US, "%.5f, %.5f", lat, lon)
}
