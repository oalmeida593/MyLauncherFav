package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.BackdropTimeMode
import com.example.core.BackdropWeatherMode
import com.example.core.LauncherSettings
import com.example.core.LauncherSettingsData
import com.example.core.LunarPhase
import com.example.core.LunarPhaseInfo
import com.example.core.WeatherTime
import com.example.data.WeatherRepository
import com.example.model.WeatherSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private enum class ResolvedTimePhase {
    DAY,
    AFTERNOON,
    NIGHT,
}

private enum class ResolvedWeatherScene {
    SUNNY,
    CLOUDY,
    RAIN,
    HEAVY_RAIN,
}

private data class RainDrop(
    val xFraction: Float,
    val yOffset: Float,
    val speedFactor: Float,
    val lengthFactor: Float,
)

private data class StarSeed(
    val xFraction: Float,
    val yFraction: Float,
    val sizeFactor: Float,
    val phaseOffset: Float,
    val isSparkle: Boolean,
)

private data class CloudSeed(
    val startX: Float,
    val yFraction: Float,
    val scale: Float,
    val speed: Float,
    val alphaFactor: Float,
)

@Composable
fun WeatherBackdrop(
    settings: LauncherSettingsData,
    weather: WeatherSnapshot?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val powerManager = remember(context) {
        context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    // Track strictly RESUMED + interactive screen + power-save state so zero Choreographer frames
    // or CPU loops run when paused, locked, covered by overlays, or in Power Saving Mode.
    var isLifecycleResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var isScreenOn by remember(powerManager) {
        mutableStateOf(powerManager?.isInteractive != false)
    }
    var isPowerSave by remember(powerManager) {
        mutableStateOf(powerManager?.isPowerSaveMode == true)
    }

    DisposableEffect(lifecycleOwner, powerManager) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isLifecycleResumed = true
                    isScreenOn = powerManager?.isInteractive != false
                    isPowerSave = powerManager?.isPowerSaveMode == true
                }
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY,
                -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context, powerManager) {
        val appCtx = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> isScreenOn = false
                    Intent.ACTION_SCREEN_ON -> isScreenOn = true
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED ->
                        isPowerSave = powerManager?.isPowerSaveMode == true
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appCtx.registerReceiver(receiver, filter)
            }
        }
        onDispose { runCatching { appCtx.unregisterReceiver(receiver) } }
    }

    val isActiveForDraw = isLifecycleResumed && isScreenOn

    // Minute + lunar phase ticker paused while hidden or screen is off
    var currentMinuteOfDay by remember {
        mutableIntStateOf(
            Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) },
        )
    }
    var lunarPhase by remember {
        mutableStateOf(LunarPhase.compute(System.currentTimeMillis()))
    }
    val shouldTickClock = isActiveForDraw && settings.backdropEnabled
    LaunchedEffect(shouldTickClock) {
        while (shouldTickClock) {
            if (powerManager?.isInteractive == false) break
            val cal = Calendar.getInstance()
            currentMinuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            lunarPhase = LunarPhase.compute(cal.timeInMillis)
            val secsUntilNextMin = (60 - cal.get(Calendar.SECOND)).coerceAtLeast(1)
            delay(secsUntilNextMin * 1000L)
        }
    }

    val sunrise = WeatherTime.parseIsoMinutes(weather?.sunriseIso) ?: (6 * 60)
    val sunset = WeatherTime.parseIsoMinutes(weather?.sunsetIso) ?: (18 * 60)

    val (timePhase, arcProgress) = remember(settings.backdropTimeMode, currentMinuteOfDay, sunrise, sunset) {
        resolveTimePhaseAndArc(
            mode = settings.backdropTimeMode,
            minuteOfDay = currentMinuteOfDay,
            sunrise = sunrise,
            sunset = sunset,
        )
    }

    val weatherScene = remember(
        settings.backdropWeatherMode,
        settings.backdropEnabled,
        settings.rainEnabled,
        settings.rainThresholdMm,
        weather,
    ) {
        resolveWeatherScene(settings, weather)
    }

    val rainActive = settings.backdropEnabled &&
        (weatherScene == ResolvedWeatherScene.RAIN || weatherScene == ResolvedWeatherScene.HEAVY_RAIN)
    val heavyRainActive = settings.backdropEnabled &&
        weatherScene == ResolvedWeatherScene.HEAVY_RAIN

    // Sleeping coroutine clock (replaces continuous 120 Hz withFrameNanos loop):
    // - Eliminates continuous Choreographer VSYNC wakeups (fixes 70% CPU & frameRate=NaN log spam on 120 Hz One UI)
    // - Still immune to animator_duration_scale == 0
    // - Read ONLY inside Canvas draw lambda (zero Compose recompositions per tick)
    // - Stops completely when paused, screen off, in Power Saving Mode, or when static mode is selected
    val elapsedSec = remember { mutableDoubleStateOf(0.0) }
    val shouldAnimate = isActiveForDraw && settings.backdropEnabled && settings.backdropAnimate && !isPowerSave
    val frameIntervalMs = when (weatherScene) {
        ResolvedWeatherScene.HEAVY_RAIN, ResolvedWeatherScene.RAIN -> 66L // ~15 fps fluid rain
        ResolvedWeatherScene.CLOUDY -> 160L                                // ~6 fps drifting clouds
        ResolvedWeatherScene.SUNNY -> 250L                                 // 4 fps gentle sky/stars/sun
    }
    LaunchedEffect(shouldAnimate, frameIntervalMs) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastMs = SystemClock.elapsedRealtime()
        while (isActive) {
            delay(frameIntervalMs)
            if (powerManager?.isInteractive == false) break
            val nowMs = SystemClock.elapsedRealtime()
            val dtSec = ((nowMs - lastMs) / 1000.0).coerceIn(0.0, 0.5)
            lastMs = nowMs
            elapsedSec.doubleValue += dtSec
        }
    }

    val rainDrops = remember {
        val rng = Random(42)
        List(64) {
            RainDrop(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                speedFactor = 0.80f + rng.nextFloat() * 0.65f,
                lengthFactor = 0.72f + rng.nextFloat() * 0.75f,
            )
        }
    }

    val stars = remember {
        val rng = Random(17)
        List(24) { idx ->
            StarSeed(
                xFraction = 0.05f + rng.nextFloat() * 0.90f,
                yFraction = 0.03f + rng.nextFloat() * 0.36f,
                sizeFactor = 0.68f + rng.nextFloat() * 0.92f,
                phaseOffset = rng.nextFloat(),
                isSparkle = idx % 4 == 0,
            )
        }
    }

    val clouds = remember {
        listOf(
            CloudSeed(startX = 0.12f, yFraction = 0.14f, scale = 1.05f, speed = 1.00f, alphaFactor = 0.88f),
            CloudSeed(startX = 0.64f, yFraction = 0.21f, scale = 0.84f, speed = 0.70f, alphaFactor = 0.75f),
            CloudSeed(startX = 0.38f, yFraction = 0.27f, scale = 1.20f, speed = 0.48f, alphaFactor = 0.65f),
            CloudSeed(startX = 0.90f, yFraction = 0.11f, scale = 0.95f, speed = 0.88f, alphaFactor = 0.80f),
        )
    }

    // Reusable vector Paths (zero per-frame allocation)
    val moonLitPath = remember { Path() }
    val starPath = remember { Path() }
    val cloudPath = remember { Path() }
    val lightningPath = remember { Path() }
    val horizonPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        if (!settings.backdropEnabled) {
            drawRect(color = Color.Black)
            return@Canvas
        }

        val t = elapsedSec.doubleValue
        val ambientPhase = ((t / 16.0) % 1.0).toFloat()
        val rainPeriodSec = if (heavyRainActive) 0.64 else 0.96
        val rainPhase = ((t / rainPeriodSec) % 1.0).toFloat()
        val lightningPhase = ((t / 5.8) % 1.0).toFloat()

        val intensity = (settings.backdropIntensityPercent / 100f).coerceIn(0f, 2f)
        val isNight = timePhase == ResolvedTimePhase.NIGHT
        val isAfternoon = timePhase == ResolvedTimePhase.AFTERNOON

        // 1. Base Sky Gradient (Dia / Tarde / Noite fading cleanly to AMOLED dark below)
        var (topColor, midColor, bottomColor) = when (timePhase) {
            ResolvedTimePhase.DAY -> Triple(
                Color(0xFF0E2C4D),
                Color(0xFF091B30),
                Color(0xFF04060A),
            )
            ResolvedTimePhase.AFTERNOON -> Triple(
                Color(0xFF3E1C16),
                Color(0xFF6B2A10),
                Color(0xFF0C0504),
            )
            ResolvedTimePhase.NIGHT -> Triple(
                Color(0xFF060B1A),
                Color(0xFF040712),
                Color(0xFF000000),
            )
        }

        // Weather atmosphere tint
        when (weatherScene) {
            ResolvedWeatherScene.CLOUDY -> {
                topColor = lerp(topColor, if (isAfternoon) Color(0xFF2E2223) else Color(0xFF1A222D), 0.45f)
                midColor = lerp(midColor, Color(0xFF11161E), 0.45f)
            }
            ResolvedWeatherScene.RAIN -> {
                topColor = lerp(topColor, Color(0xFF0C1826), 0.62f)
                midColor = lerp(midColor, Color(0xFF07101A), 0.60f)
                bottomColor = lerp(bottomColor, Color(0xFF020408), 0.50f)
            }
            ResolvedWeatherScene.HEAVY_RAIN -> {
                topColor = lerp(topColor, Color(0xFF080D16), 0.78f)
                midColor = lerp(midColor, Color(0xFF050810), 0.78f)
                bottomColor = lerp(bottomColor, Color(0xFF010204), 0.65f)
            }
            ResolvedWeatherScene.SUNNY -> Unit
        }

        // Optional temperature tint when in AUTO mode
        if (settings.tintByTemperature && weather != null && settings.backdropWeatherMode == BackdropWeatherMode.AUTO) {
            val temp = weather.temperatureC
            if (temp >= 26.0) {
                val warmT = ((temp - 26.0) / 14.0).toFloat().coerceIn(0f, 1f)
                topColor = lerp(topColor, Color(0xFF471E07), warmT * 0.35f)
            } else if (temp <= 15.0) {
                val coldT = ((15.0 - temp) / 14.0).toFloat().coerceIn(0f, 1f)
                topColor = lerp(topColor, Color(0xFF092442), coldT * 0.35f)
            }
        }

        val topAlpha = (0.94f * intensity.coerceAtMost(1.06f)).coerceIn(0f, 1f)
        val midAlpha = (0.92f * intensity.coerceAtMost(1.08f)).coerceIn(0f, 1f)
        val bottomAlpha = (0.98f * intensity.coerceAtMost(1.02f)).coerceIn(0f, 1f)

        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to topColor.copy(alpha = topAlpha),
                    0.40f to midColor.copy(alpha = midAlpha),
                    0.78f to bottomColor.copy(alpha = bottomAlpha),
                    1.0f to Color.Black.copy(alpha = bottomAlpha),
                ),
            ),
        )

        // Subtle lightning sky glow pulse in heavy storm
        val flashAlpha = computeLightningPulse(lightningPhase, heavyRainActive)
        if (flashAlpha > 0.01f && intensity > 0.05f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFCDE6FF).copy(alpha = (flashAlpha * 0.28f * intensity).coerceAtMost(0.36f)),
                        Color(0xFF7CB4FF).copy(alpha = (flashAlpha * 0.10f * intensity).coerceAtMost(0.14f)),
                        Color.Transparent,
                    ),
                ),
            )
        }

        if (intensity <= 0.04f) return@Canvas

        // 2. Twinkling Vector Stars (Night only, dimmed during rain/heavy clouds)
        if (isNight) {
            val starVisibility = when (weatherScene) {
                ResolvedWeatherScene.SUNNY -> 1.0f
                ResolvedWeatherScene.CLOUDY -> 0.45f
                ResolvedWeatherScene.RAIN -> 0.18f
                ResolvedWeatherScene.HEAVY_RAIN -> 0.0f
            } * intensity.coerceAtMost(1.25f)

            if (starVisibility > 0.04f) {
                val twinkleTime = (t / 3.2).toFloat()
                stars.forEach { star ->
                    val wave = 0.5f + 0.5f * sin((twinkleTime + star.phaseOffset) * 2f * PI.toFloat())
                    val alpha = ((0.20f + 0.72f * wave) * starVisibility).coerceIn(0f, 0.92f)
                    val sx = star.xFraction * size.width
                    val sy = star.yFraction * size.height
                    val r = size.minDimension * 0.0044f * star.sizeFactor * (0.82f + 0.30f * wave)
                    if (star.isSparkle) {
                        drawSparkleStar(starPath, sx, sy, r * 2.1f, Color(0xFFE6EEFF).copy(alpha = alpha))
                    } else {
                        drawCircle(color = Color(0xFFDCE8FF).copy(alpha = alpha), radius = r, center = Offset(sx, sy))
                    }
                }
            }
        }

        // 3. Crisp Vector Celestial Body (Sun with rotating rays OR Sunset Sun OR Crescent Moon)
        val celestialVisibility = when (weatherScene) {
            ResolvedWeatherScene.SUNNY -> 1.0f
            ResolvedWeatherScene.CLOUDY -> 0.70f
            ResolvedWeatherScene.RAIN -> 0.24f
            ResolvedWeatherScene.HEAVY_RAIN -> 0.10f
        }
        val angle = PI * (1.0 - arcProgress)
        val cx = size.width * (0.5f + 0.34f * cos(angle).toFloat())
        val cy = if (isAfternoon) {
            size.height * (0.28f - 0.07f * sin(angle).toFloat())
        } else {
            size.height * (0.24f - 0.11f * sin(angle).toFloat())
        }
        val gentleBobY = sin((t / 4.2) * 2.0 * PI).toFloat() * (size.minDimension * 0.006f)

        if (isNight) {
            drawPhasedMoon(
                litPath = moonLitPath,
                center = Offset(cx, cy + gentleBobY),
                radius = size.minDimension * 0.072f,
                phaseInfo = lunarPhase,
                alpha = (0.94f * celestialVisibility * intensity.coerceAtMost(1.15f)).coerceIn(0f, 0.96f),
            )
        } else {
            val pulse = 1f + 0.06f * sin((t / 3.8) * 2.0 * PI).toFloat()
            drawVectorSun(
                center = Offset(cx, cy + gentleBobY),
                radius = size.minDimension * if (isAfternoon) 0.088f else 0.076f,
                isAfternoon = isAfternoon,
                rotationRad = ambientPhase * 2f * PI.toFloat(),
                pulseFactor = pulse,
                alpha = (celestialVisibility * intensity.coerceAtMost(1.2f)).coerceIn(0f, 1f),
            )
        }

        // 4. Layered Vector Clouds (drifting clearly across the upper sky)
        val visibleCloudCount = when (weatherScene) {
            ResolvedWeatherScene.SUNNY -> 0
            ResolvedWeatherScene.CLOUDY -> 4
            ResolvedWeatherScene.RAIN -> 4
            ResolvedWeatherScene.HEAVY_RAIN -> 4
        }
        val (cloudFillBase, cloudRimColor) = when {
            weatherScene == ResolvedWeatherScene.HEAVY_RAIN ->
                Color(0xFF1A2230) to Color(0xFF4F6482)
            weatherScene == ResolvedWeatherScene.RAIN ->
                Color(0xFF28374A) to Color(0xFF6B85A3)
            isAfternoon ->
                Color(0xFF6E3524) to Color(0xFFFFA564)
            isNight ->
                Color(0xFF1A2438) to Color(0xFF607EB0)
            else ->
                Color(0xFF547496) to Color(0xFFDCEBFF)
        }
        val cloudAlphaBase = when (weatherScene) {
            ResolvedWeatherScene.SUNNY -> 0f
            ResolvedWeatherScene.CLOUDY -> 0.52f
            ResolvedWeatherScene.RAIN -> 0.65f
            ResolvedWeatherScene.HEAVY_RAIN -> 0.82f
        }

        for (i in 0 until visibleCloudCount) {
            val seed = clouds[i]
            val drift = ((seed.startX + ambientPhase * seed.speed) % 1.48f) - 0.24f
            val cloudX = drift * size.width
            val cloudY = seed.yFraction * size.height + sin((t / 5.5 + i) * 2.0 * PI).toFloat() * 4f
            val baseWidth = size.minDimension * 0.42f * seed.scale
            val alpha = (cloudAlphaBase * seed.alphaFactor * intensity.coerceAtMost(1.15f)).coerceIn(0f, 0.88f)
            drawVectorCloud(
                path = cloudPath,
                center = Offset(cloudX, cloudY),
                width = baseWidth,
                fillColor = cloudFillBase.copy(alpha = alpha),
                rimColor = cloudRimColor.copy(alpha = (alpha * 0.58f).coerceIn(0f, 0.58f)),
            )
        }

        // 5. Crisp Vector Lightning Bolt during Heavy Storm
        if (heavyRainActive && flashAlpha > 0.16f) {
            drawLightningBolt(
                path = lightningPath,
                startX = size.width * 0.62f,
                startY = size.height * 0.15f,
                boltHeight = size.height * 0.30f,
                alpha = (flashAlpha * 0.88f * intensity.coerceAtMost(1.1f)).coerceIn(0f, 0.92f),
            )
        }

        // 6. Rain / Heavy Rain Vector Streaks + Subtle Horizon Splashes
        if (rainActive) {
            val isHeavy = weatherScene == ResolvedWeatherScene.HEAVY_RAIN
            val activeDrops = if (isHeavy) rainDrops.size else 36
            val slant = if (isHeavy) 0.22f else 0.13f
            val baseLen = if (isHeavy) 64f else 40f
            val strokeWidth = if (isHeavy) 2.2f else 1.6f
            val streakColor = if (isHeavy) {
                Color(0xFFC9E6FF).copy(alpha = (0.46f * intensity.coerceAtMost(1.25f)).coerceIn(0f, 0.66f))
            } else {
                Color(0xFFAAD4FA).copy(alpha = (0.34f * intensity.coerceAtMost(1.25f)).coerceIn(0f, 0.52f))
            }

            for (i in 0 until activeDrops) {
                val drop = rainDrops[i]
                val progress = (drop.yOffset + rainPhase * drop.speedFactor) % 1f
                val startX = drop.xFraction * (size.width * 1.18f) - progress * size.width * slant
                val startY = progress * (size.height + 90f) - 45f
                val length = baseLen * drop.lengthFactor
                drawLine(
                    color = streakColor,
                    start = Offset(startX, startY),
                    end = Offset(startX - length * slant, startY + length),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }

            // Subtle raindrop splash ripples near bottom horizon
            val splashCount = if (isHeavy) 8 else 4
            val splashYBase = size.height * 0.86f
            for (i in 0 until splashCount) {
                val drop = rainDrops[i]
                val ripple = ((t / 0.85) + drop.yOffset).toFloat() % 1f
                val sx = drop.xFraction * size.width
                val sy = splashYBase + (i % 3) * 14f
                val rw = (12f + ripple * (if (isHeavy) 34f else 22f))
                val rh = rw * 0.24f
                val sAlpha = ((1f - ripple) * (if (isHeavy) 0.30f else 0.18f) * intensity).coerceIn(0f, 0.36f)
                drawOval(
                    color = streakColor.copy(alpha = sAlpha),
                    topLeft = Offset(sx - rw / 2f, sy - rh / 2f),
                    size = Size(rw, rh),
                    style = Stroke(width = 1.2f),
                )
            }
        }

        // 7. Subtle Minimalist Horizon Curve (keeps dock & lower icons high-contrast AMOLED)
        horizonPath.reset()
        val hY = size.height * 0.84f
        horizonPath.moveTo(0f, hY)
        horizonPath.quadraticTo(size.width * 0.28f, hY - size.height * 0.032f, size.width * 0.56f, hY + size.height * 0.008f)
        horizonPath.quadraticTo(size.width * 0.82f, hY + size.height * 0.036f, size.width, hY - size.height * 0.014f)
        horizonPath.lineTo(size.width, size.height)
        horizonPath.lineTo(0f, size.height)
        horizonPath.close()

        val horizonTint = when {
            isAfternoon -> Color(0xFF140804)
            weatherScene == ResolvedWeatherScene.HEAVY_RAIN -> Color(0xFF020408)
            isNight -> Color(0xFF010205)
            else -> Color(0xFF04070D)
        }
        drawPath(
            path = horizonPath,
            color = horizonTint.copy(alpha = (0.72f * intensity.coerceAtMost(1.2f)).coerceIn(0f, 0.90f)),
        )
    }
}

private fun resolveTimePhaseAndArc(
    mode: BackdropTimeMode,
    minuteOfDay: Int,
    sunrise: Int,
    sunset: Int,
): Pair<ResolvedTimePhase, Float> = when (mode) {
    BackdropTimeMode.DAY -> ResolvedTimePhase.DAY to 0.48f
    BackdropTimeMode.AFTERNOON -> ResolvedTimePhase.AFTERNOON to 0.86f
    BackdropTimeMode.NIGHT -> ResolvedTimePhase.NIGHT to 0.36f
    BackdropTimeMode.AUTO -> {
        val afternoonStart = (sunset - 150).coerceAtLeast(sunrise + 60)
        val nightStart = sunset + 45
        when {
            minuteOfDay in sunrise until afternoonStart -> {
                val p = (minuteOfDay - sunrise).toFloat() / (sunset - sunrise).coerceAtLeast(1)
                ResolvedTimePhase.DAY to p.coerceIn(0.05f, 0.72f)
            }
            minuteOfDay in afternoonStart until nightStart -> {
                val p = (minuteOfDay - afternoonStart).toFloat() / (nightStart - afternoonStart).coerceAtLeast(1)
                ResolvedTimePhase.AFTERNOON to (0.72f + p * 0.24f).coerceIn(0.72f, 0.96f)
            }
            else -> {
                val nightLen = (1440 - nightStart + sunrise).coerceAtLeast(1)
                val elapsed = if (minuteOfDay >= nightStart) minuteOfDay - nightStart else (1440 - nightStart + minuteOfDay)
                ResolvedTimePhase.NIGHT to (elapsed.toFloat() / nightLen).coerceIn(0.08f, 0.92f)
            }
        }
    }
}

private fun resolveWeatherScene(
    settings: LauncherSettingsData,
    weather: WeatherSnapshot?,
): ResolvedWeatherScene {
    return when (settings.backdropWeatherMode) {
        BackdropWeatherMode.SUNNY -> ResolvedWeatherScene.SUNNY
        BackdropWeatherMode.CLOUDY -> ResolvedWeatherScene.CLOUDY
        BackdropWeatherMode.RAIN -> ResolvedWeatherScene.RAIN
        BackdropWeatherMode.HEAVY_RAIN -> ResolvedWeatherScene.HEAVY_RAIN
        BackdropWeatherMode.AUTO -> {
            if (weather == null) {
                ResolvedWeatherScene.SUNNY
            } else {
                val shouldRain = LauncherSettings.shouldDrawRain(
                    backdropEnabled = settings.backdropEnabled,
                    rainEnabled = settings.rainEnabled,
                    currentPrecipitationMm = weather.precipitationMm,
                    thresholdMm = settings.rainThresholdMm,
                )
                val code = weather.weatherCode
                when {
                    shouldRain && (weather.precipitationMm >= 4.0 || code in listOf(65, 67, 82, 95, 96, 99)) ->
                        ResolvedWeatherScene.HEAVY_RAIN
                    shouldRain ->
                        ResolvedWeatherScene.RAIN
                    code == 0 ->
                        ResolvedWeatherScene.SUNNY
                    WeatherRepository.isRainyOrStormyCode(code) ||
                        WeatherRepository.isCloudyCode(code) ||
                        WeatherRepository.isFoggyCode(code) ||
                        weather.cloudCoverPercent >= 55 ->
                        ResolvedWeatherScene.CLOUDY
                    else -> ResolvedWeatherScene.SUNNY
                }
            }
        }
    }
}

private fun computeLightningPulse(phase: Float, active: Boolean): Float {
    if (!active) return 0f
    // Two gentle brief pulses around 0.24..0.34 in the 5.8s cycle
    val p1 = abs(phase - 0.25f)
    val p2 = abs(phase - 0.31f)
    val v1 = if (p1 < 0.028f) 1f - (p1 / 0.028f) else 0f
    val v2 = if (p2 < 0.020f) 0.72f * (1f - (p2 / 0.020f)) else 0f
    return maxOf(v1, v2)
}

private fun DrawScope.drawVectorSun(
    center: Offset,
    radius: Float,
    isAfternoon: Boolean,
    rotationRad: Float,
    pulseFactor: Float,
    alpha: Float,
) {
    val haloColor = if (isAfternoon) Color(0xFFFF6D1A) else Color(0xFFFFB74D)
    val coreTop = if (isAfternoon) Color(0xFFFFA03A) else Color(0xFFFFE58F)
    val coreBottom = if (isAfternoon) Color(0xFFFF5118) else Color(0xFFFF9800)

    // Wide breathing atmospheric glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                haloColor.copy(alpha = 0.36f * alpha),
                haloColor.copy(alpha = 0.13f * alpha),
                Color.Transparent,
            ),
            center = center,
            radius = radius * 4.4f * pulseFactor,
        ),
        radius = radius * 4.4f * pulseFactor,
        center = center,
    )

    // 12 crisp rotating vector rays
    val rayCount = 12
    val innerR = radius * 1.28f
    val outerBase = radius * (if (isAfternoon) 1.74f else 1.64f) * pulseFactor
    val rayColor = coreTop.copy(alpha = 0.50f * alpha)
    for (i in 0 until rayCount) {
        val a = rotationRad + i * (2f * PI.toFloat() / rayCount)
        val outerR = if (i % 2 == 0) outerBase else outerBase * 0.88f
        val start = Offset(center.x + cos(a) * innerR, center.y + sin(a) * innerR)
        val end = Offset(center.x + cos(a) * outerR, center.y + sin(a) * outerR)
        drawLine(
            color = rayColor,
            start = start,
            end = end,
            strokeWidth = radius * 0.11f,
            cap = StrokeCap.Round,
        )
    }

    // Main vector sun disc
    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(coreTop.copy(alpha = 0.92f * alpha), coreBottom.copy(alpha = 0.86f * alpha)),
            startY = center.y - radius,
            endY = center.y + radius,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawPhasedMoon(
    litPath: Path,
    center: Offset,
    radius: Float,
    phaseInfo: LunarPhaseInfo,
    alpha: Float,
) {
    val illum = phaseInfo.illumination.toFloat().coerceIn(0f, 1f)
    val glowStrength = (0.10f + 0.90f * illum)

    // Cool silver-blue moon aura scaled by real illumination
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF8FB8FF).copy(alpha = 0.26f * glowStrength * alpha),
                Color(0xFF4F7AC9).copy(alpha = 0.09f * glowStrength * alpha),
                Color.Transparent,
            ),
            center = center,
            radius = radius * (3.0f + 1.4f * illum),
        ),
        radius = radius * (3.0f + 1.4f * illum),
        center = center,
    )

    // Subtle dark earthshine disc so New Moon and dark side stay delicately visible
    drawCircle(
        color = Color(0xFF0B1222).copy(alpha = 0.88f * alpha),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = Color(0xFF6B85B5).copy(alpha = (0.20f + 0.14f * (1f - illum)) * alpha),
        radius = radius,
        center = center,
        style = Stroke(width = 1.2f),
    )

    if (illum <= 0.01f) return

    val outerRect = Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
    litPath.reset()

    if (illum >= 0.99f) {
        litPath.addOval(outerRect)
    } else {
        // cos(2πp): +1 at New Moon, 0 at Quarters, -1 at Full Moon
        val k = cos(2.0 * PI * phaseInfo.phase).toFloat()
        val terminatorRx = abs(k) * radius
        // Southern Hemisphere (Brazil): waxing (crescente) is lit on the LEFT; waning (minguante) on the RIGHT
        val litOnLeft = phaseInfo.isWaxing

        if (litOnLeft) {
            // Outer semicircle on LEFT: top (270°) CCW to bottom (90°)
            litPath.arcTo(rect = outerRect, startAngleDegrees = 270f, sweepAngleDegrees = -180f, forceMoveTo = true)
            if (terminatorRx < 0.6f) {
                litPath.lineTo(center.x, center.y - radius)
            } else {
                val termRect = Rect(center.x - terminatorRx, center.y - radius, center.x + terminatorRx, center.y + radius)
                // k > 0 (crescent): bend LEFT into lit half (+180°); k < 0 (gibbous): bulge RIGHT (-180°)
                val sweep = if (k > 0f) 180f else -180f
                litPath.arcTo(rect = termRect, startAngleDegrees = 90f, sweepAngleDegrees = sweep, forceMoveTo = false)
            }
        } else {
            // Outer semicircle on RIGHT: top (270°) CW to bottom (90°)
            litPath.arcTo(rect = outerRect, startAngleDegrees = 270f, sweepAngleDegrees = 180f, forceMoveTo = true)
            if (terminatorRx < 0.6f) {
                litPath.lineTo(center.x, center.y - radius)
            } else {
                val termRect = Rect(center.x - terminatorRx, center.y - radius, center.x + terminatorRx, center.y + radius)
                // k > 0 (crescent): bend RIGHT into lit half (-180°); k < 0 (gibbous): bulge LEFT (+180°)
                val sweep = if (k > 0f) -180f else 180f
                litPath.arcTo(rect = termRect, startAngleDegrees = 90f, sweepAngleDegrees = sweep, forceMoveTo = false)
            }
        }
        litPath.close()
    }

    drawPath(
        path = litPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFF6F9FF).copy(alpha = 0.94f * alpha),
                Color(0xFFBACDF0).copy(alpha = 0.84f * alpha),
            ),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius),
        ),
    )
}

private fun DrawScope.drawSparkleStar(
    path: Path,
    cx: Float,
    cy: Float,
    r: Float,
    color: Color,
) {
    val inner = r * 0.26f
    path.reset()
    path.moveTo(cx, cy - r)
    path.quadraticTo(cx + inner, cy - inner, cx + r, cy)
    path.quadraticTo(cx + inner, cy + inner, cx, cy + r)
    path.quadraticTo(cx - inner, cy + inner, cx - r, cy)
    path.quadraticTo(cx - inner, cy - inner, cx, cy - r)
    path.close()
    drawPath(path = path, color = color)
}

private fun DrawScope.drawVectorCloud(
    path: Path,
    center: Offset,
    width: Float,
    fillColor: Color,
    rimColor: Color,
) {
    val h = width * 0.34f
    val left = center.x - width * 0.5f
    val bottom = center.y + h * 0.5f

    path.reset()
    path.moveTo(left + width * 0.14f, bottom)
    path.cubicTo(
        left - width * 0.04f, bottom,
        left - width * 0.02f, bottom - h * 0.72f,
        left + width * 0.20f, bottom - h * 0.66f,
    )
    path.cubicTo(
        left + width * 0.24f, bottom - h * 1.18f,
        left + width * 0.56f, bottom - h * 1.24f,
        left + width * 0.64f, bottom - h * 0.76f,
    )
    path.cubicTo(
        left + width * 0.80f, bottom - h * 1.02f,
        left + width * 0.98f, bottom - h * 0.64f,
        left + width * 0.90f, bottom - h * 0.24f,
    )
    path.cubicTo(
        left + width * 0.96f, bottom,
        left + width * 0.86f, bottom,
        left + width * 0.78f, bottom,
    )
    path.close()

    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(rimColor.copy(alpha = (fillColor.alpha * 1.05f).coerceAtMost(0.92f)), fillColor),
            startY = bottom - h * 1.18f,
            endY = bottom,
        ),
    )
    drawPath(
        path = path,
        color = rimColor,
        style = Stroke(width = 1.4f, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawLightningBolt(
    path: Path,
    startX: Float,
    startY: Float,
    boltHeight: Float,
    alpha: Float,
) {
    path.reset()
    path.moveTo(startX, startY)
    path.lineTo(startX - boltHeight * 0.14f, startY + boltHeight * 0.36f)
    path.lineTo(startX - boltHeight * 0.02f, startY + boltHeight * 0.36f)
    path.lineTo(startX - boltHeight * 0.20f, startY + boltHeight * 0.78f)
    path.lineTo(startX + boltHeight * 0.03f, startY + boltHeight * 0.46f)
    path.lineTo(startX - boltHeight * 0.08f, startY + boltHeight * 0.46f)
    path.lineTo(startX + boltHeight * 0.06f, startY)
    path.close()

    // Soft outer glow stroke
    drawPath(
        path = path,
        color = Color(0xFFAAD8FF).copy(alpha = alpha * 0.55f),
        style = Stroke(width = 10f, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )
    // Crisp bright bolt core
    drawPath(
        path = path,
        color = Color(0xFFF0F8FF).copy(alpha = alpha),
    )
}
