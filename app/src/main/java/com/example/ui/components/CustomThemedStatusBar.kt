package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.StatusBarIconStyle
import com.example.core.WifiZoneTheme
import com.example.ui.theme.BatteryLowRed
import com.example.ui.theme.BatteryMidAmber
import com.example.ui.theme.HairlineOrange
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LauncherOrange
import com.example.ui.theme.LauncherOrangeContainer
import com.example.ui.theme.MobileDataCyanAccent
import com.example.ui.theme.MobileDataCyanContainer
import com.example.ui.theme.MobileDataWarmAccent
import com.example.ui.theme.MobileDataWarmContainer
import com.example.ui.theme.PillSurfaceTranslucent
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.WifiCyanAccent
import com.example.ui.theme.WifiCyanBorder
import com.example.ui.theme.WifiCyanContainer
import com.example.ui.theme.WifiEmeraldAccent
import com.example.ui.theme.WifiEmeraldBorder
import com.example.ui.theme.WifiEmeraldContainer
import com.example.ui.theme.WifiVioletAccent
import com.example.ui.theme.WifiVioletBorder
import com.example.ui.theme.WifiVioletContainer
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class StatusBarPalette(
    val wifiAccent: Color,
    val wifiContainer: Color,
    val border: Color,
    val dataAccent: Color,
    val dataContainer: Color,
)

private fun statusPaletteFor(theme: WifiZoneTheme): StatusBarPalette = when (theme) {
    WifiZoneTheme.CYAN -> StatusBarPalette(
        wifiAccent = WifiCyanAccent,
        wifiContainer = WifiCyanContainer,
        border = WifiCyanBorder,
        dataAccent = MobileDataWarmAccent,
        dataContainer = MobileDataWarmContainer,
    )
    WifiZoneTheme.EMERALD -> StatusBarPalette(
        wifiAccent = WifiEmeraldAccent,
        wifiContainer = WifiEmeraldContainer,
        border = WifiEmeraldBorder,
        dataAccent = MobileDataCyanAccent,
        dataContainer = MobileDataCyanContainer,
    )
    WifiZoneTheme.VIOLET -> StatusBarPalette(
        wifiAccent = WifiVioletAccent,
        wifiContainer = WifiVioletContainer,
        border = WifiVioletBorder,
        dataAccent = MobileDataCyanAccent,
        dataContainer = MobileDataCyanContainer,
    )
    WifiZoneTheme.AMBER -> StatusBarPalette(
        wifiAccent = LauncherOrange,
        wifiContainer = LauncherOrangeContainer,
        border = HairlineOrange,
        dataAccent = WifiCyanAccent,
        dataContainer = WifiCyanContainer,
    )
}

private data class LiveNetworkState(
    val wifiConnected: Boolean = false,
    val cellularConnected: Boolean = false,
    val cellularBars: Int = 0, // 0..4
)

private fun readNetworkState(context: Context): LiveNetworkState = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return@runCatching LiveNetworkState()
    var wifi = false
    var cell = false
    var cellBars = 0
    @Suppress("DEPRECATION")
    val networks = cm.allNetworks
    for (net in networks) {
        val caps = cm.getNetworkCapabilities(net) ?: continue
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            wifi = true
        }
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
            cell = true
            cellBars = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val dbm = caps.signalStrength
                when {
                    dbm == Int.MIN_VALUE || dbm == 0 -> 3
                    dbm >= -85 -> 4
                    dbm >= -98 -> 3
                    dbm >= -110 -> 2
                    else -> 1
                }
            } else {
                3
            }
        }
    }
    LiveNetworkState(
        wifiConnected = wifi,
        cellularConnected = cell,
        cellularBars = if (cell) cellBars else 0,
    )
}.getOrDefault(LiveNetworkState())

/**
 * Custom themed home-screen status bar (Wi-Fi, Cellular, Battery %, Clock).
 * Zero background drain: registers lightweight listeners strictly during ON_RESUME with screen ON.
 */
@Composable
fun CustomThemedStatusBar(
    theme: WifiZoneTheme,
    style: StatusBarIconStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerManager = remember(context) {
        context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val palette = remember(theme) { statusPaletteFor(theme) }

    var isActive by remember(lifecycleOwner, powerManager) {
        mutableStateOf(
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                powerManager?.isInteractive != false,
        )
    }

    var clockText by remember {
        mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
    }
    var batteryPercent by remember { mutableIntStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }
    var networkState by remember { mutableStateOf(readNetworkState(context.applicationContext)) }

    DisposableEffect(lifecycleOwner, powerManager) {
        val observer = LifecycleEventObserver { _, event ->
            isActive = when (event) {
                Lifecycle.Event.ON_RESUME -> powerManager?.isInteractive != false
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY,
                -> false
                else -> isActive
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Listen to battery & screen-off only while actively resumed
    DisposableEffect(context, isActive) {
        if (!isActive) return@DisposableEffect onDispose {}
        val appCtx = context.applicationContext
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                        if (level >= 0 && scale > 0) {
                            batteryPercent = ((level * 100f) / scale.toFloat()).roundToInt().coerceIn(0, 100)
                        }
                        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                        isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL
                    }
                    Intent.ACTION_SCREEN_OFF -> isActive = false
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        val sticky = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appCtx.registerReceiver(receiver, filter)
            }
        }.getOrNull()
        sticky?.let { intent ->
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) {
                batteryPercent = ((level * 100f) / scale.toFloat()).roundToInt().coerceIn(0, 100)
            }
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        }

        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                networkState = readNetworkState(appCtx)
            }
            override fun onLost(network: Network) {
                networkState = readNetworkState(appCtx)
            }
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                networkState = readNetworkState(appCtx)
            }
        }
        runCatching {
            networkState = readNetworkState(appCtx)
            cm?.registerDefaultNetworkCallback(networkCallback)
        }

        onDispose {
            runCatching { appCtx.unregisterReceiver(receiver) }
            runCatching { cm?.unregisterNetworkCallback(networkCallback) }
        }
    }

    // Minute-only clock tick strictly while resumed and screen is on
    LaunchedEffect(isActive) {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (isActive) {
            if (powerManager?.isInteractive == false) break
            val cal = Calendar.getInstance()
            clockText = fmt.format(cal.time)
            val waitSec = (60 - cal.get(Calendar.SECOND)).coerceAtLeast(1)
            delay(waitSec * 1000L)
        }
    }

    val batteryColor = when {
        isCharging -> StatusActiveGreen
        batteryPercent <= 20 -> BatteryLowRed
        batteryPercent <= 45 -> BatteryMidAmber
        else -> palette.wifiAccent
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 4.dp)
            .testTag("custom_status_bar"),
    ) {
        Text(
            text = clockText,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = InkPrimary.copy(alpha = 0.92f),
        )

        Box(
            contentAlignment = Alignment.CenterEnd,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("custom_status_bar_icons")
                .clickable(onClick = onClick),
        ) {
            when (style) {
                StatusBarIconStyle.PILL -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(PillSurfaceTranslucent)
                            .border(1.dp, palette.border, RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        WifiGlyph(connected = networkState.wifiConnected, accent = palette.wifiAccent)
                        CellularBarsGlyph(
                            connected = networkState.cellularConnected,
                            bars = networkState.cellularBars,
                            accent = palette.dataAccent,
                        )
                        BatteryGlyph(percent = batteryPercent, charging = isCharging, color = batteryColor)
                    }
                }
                StatusBarIconStyle.NEON -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        WifiGlyph(connected = networkState.wifiConnected, accent = palette.wifiAccent)
                        CellularBarsGlyph(
                            connected = networkState.cellularConnected,
                            bars = networkState.cellularBars,
                            accent = palette.dataAccent,
                        )
                        BatteryGlyph(percent = batteryPercent, charging = isCharging, color = batteryColor)
                    }
                }
                StatusBarIconStyle.BLOCKS -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        MiniChip(
                            bg = if (networkState.wifiConnected) palette.wifiContainer else PillSurfaceTranslucent,
                            border = if (networkState.wifiConnected) palette.border else HairlineSubtle,
                        ) {
                            WifiGlyph(connected = networkState.wifiConnected, accent = palette.wifiAccent)
                        }
                        MiniChip(
                            bg = if (networkState.cellularConnected) palette.dataContainer else PillSurfaceTranslucent,
                            border = if (networkState.cellularConnected) palette.dataAccent.copy(alpha = 0.45f) else HairlineSubtle,
                        ) {
                            CellularBarsGlyph(
                                connected = networkState.cellularConnected,
                                bars = networkState.cellularBars,
                                accent = palette.dataAccent,
                            )
                        }
                        MiniChip(
                            bg = batteryColor.copy(alpha = 0.16f),
                            border = batteryColor.copy(alpha = 0.50f),
                        ) {
                            BatteryGlyph(percent = batteryPercent, charging = isCharging, color = batteryColor)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniChip(
    bg: Color,
    border: Color,
    content: @Composable () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        content()
    }
}

@Composable
private fun WifiGlyph(
    connected: Boolean,
    accent: Color,
) {
    Icon(
        imageVector = if (connected) Icons.Outlined.Wifi else Icons.Outlined.WifiOff,
        contentDescription = if (connected) "Wi-Fi conectado" else "Wi-Fi desligado",
        tint = if (connected) accent else InkTertiary.copy(alpha = 0.65f),
        modifier = Modifier.size(15.dp),
    )
}

@Composable
private fun CellularBarsGlyph(
    connected: Boolean,
    bars: Int,
    accent: Color,
) {
    val activeBars = if (connected) bars.coerceIn(1, 4) else 0
    Canvas(modifier = Modifier.size(width = 14.dp, height = 12.dp)) {
        val barWidth = size.width / 6.2f
        val gap = (size.width - barWidth * 4f) / 3f
        for (i in 0 until 4) {
            val h = size.height * (0.34f + i * 0.22f)
            val left = i * (barWidth + gap)
            val top = size.height - h
            val color = if (i < activeBars) accent else InkTertiary.copy(alpha = 0.35f)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(2f, 2f),
            )
        }
    }
}

@Composable
private fun BatteryGlyph(
    percent: Int,
    charging: Boolean,
    color: Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(width = 19.dp, height = 10.dp)) {
                val capW = 2.dp.toPx()
                val bodyW = size.width - capW - 1.dp.toPx()
                val bodyH = size.height
                drawRoundRect(
                    color = color.copy(alpha = 0.85f),
                    topLeft = Offset.Zero,
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(3f, 3f),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                // Battery cap
                drawRoundRect(
                    color = color.copy(alpha = 0.85f),
                    topLeft = Offset(bodyW + 1.dp.toPx(), bodyH * 0.28f),
                    size = Size(capW, bodyH * 0.44f),
                    cornerRadius = CornerRadius(2f, 2f),
                )
                val innerPad = 2.dp.toPx()
                val maxFillW = (bodyW - innerPad * 2f).coerceAtLeast(1f)
                val fillW = maxFillW * (percent / 100f).coerceIn(0.08f, 1f)
                drawRoundRect(
                    color = color.copy(alpha = if (charging) 0.55f else 0.92f),
                    topLeft = Offset(innerPad, innerPad),
                    size = Size(fillW, bodyH - innerPad * 2f),
                    cornerRadius = CornerRadius(2f, 2f),
                )
            }
            if (charging) {
                Icon(
                    imageVector = Icons.Outlined.Bolt,
                    contentDescription = "Carregando",
                    tint = InkPrimary,
                    modifier = Modifier.size(9.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "$percent%",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = color,
        )
    }
}
