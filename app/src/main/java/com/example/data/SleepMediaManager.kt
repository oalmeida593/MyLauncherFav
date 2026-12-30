package com.example.data

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import com.example.core.LauncherSettings
import com.example.core.SleepMediaConfig
import com.example.core.SleepMediaLogic
import com.example.service.SleepMediaReceiver
import org.json.JSONArray
import org.json.JSONObject

object SleepMediaManager {
    private const val KEY_CONFIG = "sleep_media_config_v1"
    private const val ALARM_REQUEST_CODE = 5101
    const val ACTION_SLEEP_MEDIA_TRIGGER = "com.example.action.SLEEP_MEDIA_TRIGGER"

    fun load(context: Context): SleepMediaConfig {
        val prefs = context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CONFIG, null) ?: return SleepMediaConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("selectedPackages") ?: JSONArray()
            val pkgs = buildList {
                for (i in 0 until arr.length()) {
                    val p = arr.optString(i)
                    if (p.isNotBlank()) add(p)
                }
            }
            val hasUserSelection = obj.optBoolean("hasUserSelection", false)
            val resolvedPackages = if (!hasUserSelection && pkgs.isEmpty()) {
                SleepMediaLogic.DEFAULT_SELECTED_PACKAGES
            } else {
                pkgs
            }
            SleepMediaConfig(
                enabled = obj.optBoolean("enabled", false),
                hour = SleepMediaLogic.clampHour(obj.optInt("hour", SleepMediaLogic.DEFAULT_HOUR)),
                minute = SleepMediaLogic.clampMinute(obj.optInt("minute", SleepMediaLogic.DEFAULT_MINUTE)),
                pauseAudio = obj.optBoolean("pauseAudio", true),
                returnToHome = obj.optBoolean("returnToHome", true),
                muteMediaVolume = obj.optBoolean("muteMediaVolume", false),
                selectedPackages = resolvedPackages,
                lastTriggeredDateKey = obj.optString("lastTriggeredDateKey").takeIf { it.isNotBlank() },
            )
        }.getOrDefault(SleepMediaConfig())
    }

    fun save(context: Context, config: SleepMediaConfig) {
        val obj = JSONObject()
            .put("enabled", config.enabled)
            .put("hour", SleepMediaLogic.clampHour(config.hour))
            .put("minute", SleepMediaLogic.clampMinute(config.minute))
            .put("pauseAudio", config.pauseAudio)
            .put("returnToHome", config.returnToHome)
            .put("muteMediaVolume", config.muteMediaVolume)
            .put("selectedPackages", JSONArray(config.selectedPackages))
            .put("hasUserSelection", true)
            .put("lastTriggeredDateKey", config.lastTriggeredDateKey ?: "")

        context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CONFIG, obj.toString())
            .apply()

        if (config.enabled) {
            scheduleNext(context, config)
        } else {
            cancelSchedule(context)
        }
    }

    fun scheduleNext(context: Context, config: SleepMediaConfig = load(context)): Long? {
        if (!config.enabled) {
            cancelSchedule(context)
            return null
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
        val triggerAtMillis = SleepMediaLogic.computeNextTriggerMillis(
            nowMillis = System.currentTimeMillis(),
            hour = config.hour,
            minute = config.minute,
        )
        val pendingIntent = buildPendingIntent(context)
        runCatching {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent,
            )
        }
        return triggerAtMillis
    }

    fun cancelSchedule(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching {
            alarmManager.cancel(buildPendingIntent(context))
        }
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, SleepMediaReceiver::class.java).apply {
            action = ACTION_SLEEP_MEDIA_TRIGGER
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Executes all enabled sleep actions:
     * 1. Pause/stop media playback via media key events + exclusive audio focus pulse.
     * 2. Optional mute of STREAM_MUSIC.
     * 3. Optional return to Home screen so foreground video apps drop to background.
     * 4. Best-effort killBackgroundProcesses on selected or known installed media packages.
     */
    fun executeSleepAction(context: Context, config: SleepMediaConfig, isTest: Boolean = false): String {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val actionsDone = mutableListOf<String>()

        if (config.pauseAudio && audioManager != null) {
            dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PAUSE)
            dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_STOP)
            holdAudioFocusBriefly(audioManager)
            actionsDone.add("áudio pausado")
        }

        if (config.muteMediaVolume && audioManager != null) {
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                actionsDone.add("volume zerado")
            }
        }

        if (config.returnToHome && !isTest) {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            runCatching {
                context.startActivity(homeIntent)
                actionsDone.add("tela inicial")
            }
        }

        // Best-effort cleanup of cached background media processes
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val installedPkgs = runCatching {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            context.packageManager.queryIntentActivities(launcherIntent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .filterNot { it == context.packageName }
        }.getOrDefault(emptyList())

        val targetPkgs = SleepMediaLogic.resolveTargetPackages(
            selectedPackages = config.selectedPackages,
            installedPackages = installedPkgs,
        )
        if (am != null && targetPkgs.isNotEmpty()) {
            var killedCount = 0
            targetPkgs.forEach { pkg ->
                runCatching {
                    am.killBackgroundProcesses(pkg)
                    killedCount++
                }
            }
            if (killedCount > 0) {
                actionsDone.add("$killedCount ${if (killedCount == 1) "app limpo" else "apps limpos"} em 2º plano")
            }
        }

        if (!isTest) {
            val todayKey = SleepMediaLogic.buildDateKey(System.currentTimeMillis())
            val updated = config.copy(lastTriggeredDateKey = todayKey)
            val prefs = context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_CONFIG, null)
            if (raw != null) {
                runCatching {
                    val obj = JSONObject(raw).put("lastTriggeredDateKey", updated.lastTriggeredDateKey ?: "")
                    prefs.edit().putString(KEY_CONFIG, obj.toString()).apply()
                }
            }
        }

        return if (actionsDone.isEmpty()) {
            "Nenhuma ação ativada."
        } else {
            actionsDone.joinToString(" · ").replaceFirstChar { it.uppercase() } + "."
        }
    }

    private fun dispatchMediaKey(audioManager: AudioManager, keyCode: Int) {
        val eventTime = SystemClock.uptimeMillis()
        runCatching {
            audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime + 20L, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    @Suppress("DEPRECATION")
    private fun holdAudioFocusBriefly(audioManager: AudioManager) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener { }
                    .build()
                audioManager.requestAudioFocus(focusRequest)
                audioManager.abandonAudioFocusRequest(focusRequest)
            } else {
                val listener = AudioManager.OnAudioFocusChangeListener { }
                audioManager.requestAudioFocus(listener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
                audioManager.abandonAudioFocus(listener)
            }
        }
    }
}
