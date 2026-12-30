package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object AppRepository {
    private val loadMutex = Mutex()
    @Volatile private var lastSignature: String? = null
    @Volatile private var cachedRawApps: List<AppItem> = emptyList()

    private val weatherKeywords = listOf("tempo", "clima", "weather", "previs", "meteo")

    fun isWeatherApp(app: AppItem): Boolean {
        val label = app.originalLabel.lowercase()
        val pkg = app.packageName.lowercase()
        return weatherKeywords.any { label.contains(it) || pkg.contains(it) }
    }

    suspend fun loadLaunchableApps(
        context: Context,
        usageCounts: Map<String, Int>,
        forceReload: Boolean = false,
    ): List<AppItem> = withContext(Dispatchers.IO) {
        loadMutex.withLock {
            runCatching {
                val pm = context.packageManager
                val intent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                }
                val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, 0)
                }.filter {
                    val info = it.activityInfo
                    info != null && info.packageName != context.packageName
                }

        // Compute lightweight signature: package|activity|lastUpdateTime
        val signatureBuilder = StringBuilder()
        val sortedInfos = resolveInfos.sortedWith(
            compareBy({ it.activityInfo.packageName }, { it.activityInfo.name }),
        )
        for (info in sortedInfos) {
            val pkg = info.activityInfo.packageName
            val act = info.activityInfo.name
            val lastUpdate = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L)).lastUpdateTime
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0).lastUpdateTime
                }
            }.getOrDefault(0L)
            signatureBuilder.append(pkg).append('|').append(act).append('|').append(lastUpdate).append(';')
        }
        val signature = signatureBuilder.toString()

        if (!forceReload && signature == lastSignature && cachedRawApps.isNotEmpty()) {
            return@runCatching cachedRawApps.map { app ->
                app.copy(usageCount = usageCounts[app.id] ?: 0)
            }.sortedBy { it.displayLabel.lowercase() }
        }

        // Look up an installed calculator icon first (used only if an app labeled "Nubank" exists)
        var calculatorIcon: Drawable? = null
        val loadedLabels = sortedInfos.map { info ->
            info to (runCatching { info.loadLabel(pm).toString() }.getOrDefault(info.activityInfo.packageName))
        }
        for ((info, label) in loadedLabels) {
            val lower = label.lowercase()
            if (lower == "calculadora" || lower == "calculator" || info.activityInfo.packageName.contains("calculator")) {
                calculatorIcon = runCatching { info.loadIcon(pm) }.getOrNull()
                if (calculatorIcon != null) break
            }
        }
        val fallbackCalcIcon = ContextCompat.getDrawable(context, R.drawable.ic_calculator)

        val apps = loadedLabels.map { (info, rawLabel) ->
            val pkg = info.activityInfo.packageName
            val act = info.activityInfo.name
            val id = "$pkg/$act"
            val isNubankAlias = rawLabel.trim().equals("Nubank", ignoreCase = true)
            val displayLabel = if (isNubankAlias) {
                context.getString(R.string.calculator_alias_label)
            } else {
                rawLabel
            }
            val icon = if (isNubankAlias) {
                calculatorIcon ?: fallbackCalcIcon
            } else {
                runCatching { info.loadIcon(pm) }.getOrNull()
            }
            AppItem(
                packageName = pkg,
                activityName = act,
                originalLabel = rawLabel,
                displayLabel = displayLabel,
                icon = icon,
                usageCount = usageCounts[id] ?: 0,
                isDisguisedAlias = isNubankAlias,
            )
        }.sortedBy { it.displayLabel.lowercase() }

        lastSignature = signature
        cachedRawApps = apps
        apps
            }.getOrDefault(cachedRawApps)
        }
    }
}
