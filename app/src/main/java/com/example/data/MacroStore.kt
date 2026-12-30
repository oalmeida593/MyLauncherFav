package com.example.data

import android.content.Context
import com.example.core.LauncherSettings
import com.example.model.MacroItem
import com.example.model.MacroStep
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object MacroStore {
    private const val KEY_MACROS = "saved_macros_v1"
    const val MAX_STEPS_PER_MACRO = 1_000
    const val MIN_REPEAT_COUNT = 0 // 0 = infinite
    const val MAX_REPEAT_COUNT = 10
    const val MIN_SPEED = 0.5f
    const val MAX_SPEED = 2.0f

    fun loadAll(context: Context): List<MacroItem> {
        val prefs = context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_MACROS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                    val name = obj.optString("name", "Macro ${i + 1}")
                    val repeat = obj.optInt("repeatCount", 1).coerceIn(MIN_REPEAT_COUNT, MAX_REPEAT_COUNT)
                    val speed = obj.optDouble("speed", 1.0).toFloat().coerceIn(MIN_SPEED, MAX_SPEED)
                    val stepsArr = obj.optJSONArray("steps") ?: JSONArray()
                    val steps = buildList {
                        val limit = minOf(stepsArr.length(), MAX_STEPS_PER_MACRO)
                        for (j in 0 until limit) {
                            val s = stepsArr.optJSONObject(j) ?: continue
                            add(
                                MacroStep(
                                    x = s.optDouble("x", 0.0).toFloat(),
                                    y = s.optDouble("y", 0.0).toFloat(),
                                    delayMs = s.optLong("delayMs", 120L).coerceAtLeast(16L),
                                    durationMs = s.optLong("durationMs", 60L).coerceIn(10L, 5_000L),
                                ),
                            )
                        }
                    }
                    add(MacroItem(id = id, name = name, repeatCount = repeat, speed = speed, steps = steps))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveAll(context: Context, macros: List<MacroItem>) {
        val arr = JSONArray()
        for (macro in macros) {
            val stepsArr = JSONArray()
            for (step in macro.steps.take(MAX_STEPS_PER_MACRO)) {
                stepsArr.put(
                    JSONObject()
                        .put("x", step.x.toDouble())
                        .put("y", step.y.toDouble())
                        .put("delayMs", step.delayMs)
                        .put("durationMs", step.durationMs),
                )
            }
            arr.put(
                JSONObject()
                    .put("id", macro.id)
                    .put("name", macro.name)
                    .put("repeatCount", macro.repeatCount.coerceIn(MIN_REPEAT_COUNT, MAX_REPEAT_COUNT))
                    .put("speed", macro.speed.coerceIn(MIN_SPEED, MAX_SPEED).toDouble())
                    .put("steps", stepsArr),
            )
        }
        context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MACROS, arr.toString())
            .apply()
    }

    fun upsert(context: Context, macro: MacroItem): List<MacroItem> {
        val current = loadAll(context).toMutableList()
        val idx = current.indexOfFirst { it.id == macro.id }
        if (idx >= 0) current[idx] = macro else current.add(macro)
        saveAll(context, current)
        return current
    }

    fun delete(context: Context, macroId: String): List<MacroItem> {
        val updated = loadAll(context).filterNot { it.id == macroId }
        saveAll(context, updated)
        return updated
    }
}
