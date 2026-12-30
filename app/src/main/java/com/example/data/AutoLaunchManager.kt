package com.example.data

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.example.core.AutoLaunchLogic
import com.example.core.ForegroundAppTracker
import com.example.core.LauncherSettings
import com.example.model.AutoLaunchConfig
import org.json.JSONArray
import java.util.Calendar

object AutoLaunchManager {
    private const val KEY_ENABLED = "auto_launch_enabled"
    private const val KEY_TARGETS = "auto_launch_targets"
    private const val KEY_START_MIN = "auto_launch_start_min"
    private const val KEY_END_MIN = "auto_launch_end_min"
    private const val KEY_LAST_CYCLE = "auto_launch_last_cycle"

    private var tracker: ForegroundAppTracker? = null
    private var pendingCycleKey: String? = null
    private var unlockReceiver: BroadcastReceiver? = null

    private fun getTracker(context: Context): ForegroundAppTracker {
        return tracker ?: ForegroundAppTracker(context.packageName).also { tracker = it }
    }

    fun load(context: Context): AutoLaunchConfig {
        val prefs = context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
        val rawTargets = prefs.getString(KEY_TARGETS, null)
        val targets = if (!rawTargets.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(rawTargets)
                (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return AutoLaunchConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            targetPackages = targets,
            startMinute = prefs.getInt(KEY_START_MIN, 22 * 60).coerceIn(0, 1439),
            endMinute = prefs.getInt(KEY_END_MIN, 6 * 60).coerceIn(0, 1439),
            lastConsumedCycleKey = prefs.getString(KEY_LAST_CYCLE, null),
        )
    }

    fun save(context: Context, config: AutoLaunchConfig) {
        context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putString(KEY_TARGETS, JSONArray(config.targetPackages).toString())
            .putInt(KEY_START_MIN, config.startMinute.coerceIn(0, 1439))
            .putInt(KEY_END_MIN, config.endMinute.coerceIn(0, 1439))
            .putString(KEY_LAST_CYCLE, config.lastConsumedCycleKey)
            .apply()
    }

    fun resetCycle(context: Context): AutoLaunchConfig {
        val updated = load(context).copy(lastConsumedCycleKey = null)
        pendingCycleKey = null
        tracker?.clear()
        save(context, updated)
        return updated
    }

    fun registerUnlockReceiver(context: Context, onUnlock: () -> Unit) {
        if (unlockReceiver != null) return
        val appCtx = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent?) {
                if (intent?.action == Intent.ACTION_USER_PRESENT) {
                    runCatching { onUnlock() }
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                appCtx.registerReceiver(receiver, filter)
            }
            unlockReceiver = receiver
        }
    }

    fun unregisterUnlockReceiver(context: Context) {
        val appCtx = context.applicationContext
        unlockReceiver?.let {
            runCatching { appCtx.unregisterReceiver(it) }
        }
        unlockReceiver = null
    }

    private fun isDeviceUnlocked(context: Context): Boolean = runCatching {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return@runCatching true
        !km.isKeyguardLocked
    }.getOrDefault(true)

    /**
     * Checks window + cycle rules and launches the configured target apps if eligible.
     * Cycle is NOT marked consumed until confirmed by [onForegroundPackageChanged] or [onLauncherLeftForeground].
     */
    fun checkAndTrigger(context: Context, source: String = "resume"): Boolean = runCatching {
        val config = load(context)
        val cal = Calendar.getInstance()
        val epochDay = cal.timeInMillis / 86_400_000L
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val unlocked = isDeviceUnlocked(context)

        val shouldRun = AutoLaunchLogic.shouldTrigger(
            enabled = config.enabled,
            hasTargetApps = config.targetPackages.isNotEmpty(),
            isUnlocked = unlocked,
            epochDay = epochDay,
            minuteOfDay = minuteOfDay,
            startMinute = config.startMinute,
            endMinute = config.endMinute,
            lastConsumedCycleKey = config.lastConsumedCycleKey,
        )
        if (!shouldRun) return@runCatching false

        val cycleKey = AutoLaunchLogic.computeCycleKey(
            epochDay = epochDay,
            minuteOfDay = minuteOfDay,
            startMinute = config.startMinute,
            endMinute = config.endMinute,
        ) ?: return@runCatching false

        val launched = launchTargets(context, config.targetPackages)
        if (launched) {
            pendingCycleKey = cycleKey
            getTracker(context).beginAttempt(config.targetPackages, System.currentTimeMillis())
        }
        launched
    }.getOrDefault(false)

    /**
     * Immediately attempts launching the selected packages for user verification ("Testar").
     */
    fun testLaunch(context: Context, targetPackages: List<String>): String {
        if (targetPackages.isEmpty()) return "Selecione ao menos um aplicativo."
        if (!isDeviceUnlocked(context)) return "Desbloqueie o aparelho para testar."
        var opened = 0
        for (pkg in targetPackages) {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val ok = runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (ok) opened++
            }
        }
        return when {
            opened == 0 -> "Falha ao abrir (sistema bloqueou ou app indisponível)."
            opened == 1 -> "Disparado 1 aplicativo. Verifique se abriu."
            else -> "Disparados $opened aplicativos."
        }
    }

    private fun launchTargets(context: Context, targetPackages: List<String>): Boolean {
        var anyLaunched = false
        for (pkg in targetPackages) {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: continue
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) anyLaunched = true
        }
        return anyLaunched
    }

    fun onForegroundPackageChanged(context: Context, packageName: String?) {
        val confirmed = getTracker(context).onForegroundPackageChanged(packageName, System.currentTimeMillis())
        val keyToConsume = AutoLaunchLogic.cycleKeyToConsumeOnConfirmation(confirmed, pendingCycleKey)
        if (keyToConsume != null) {
            val current = load(context)
            save(context, current.copy(lastConsumedCycleKey = keyToConsume))
            pendingCycleKey = null
        }
    }

    fun onLauncherLeftForeground(context: Context) {
        val confirmed = getTracker(context).onLauncherLeftForeground(System.currentTimeMillis())
        val keyToConsume = AutoLaunchLogic.cycleKeyToConsumeOnConfirmation(confirmed, pendingCycleKey)
        if (keyToConsume != null) {
            val current = load(context)
            save(context, current.copy(lastConsumedCycleKey = keyToConsume))
            pendingCycleKey = null
        }
    }
}
