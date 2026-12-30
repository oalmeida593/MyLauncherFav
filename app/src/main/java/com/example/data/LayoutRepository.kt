package com.example.data

import android.content.Context
import com.example.core.LauncherSettings
import com.example.model.GridEntry
import org.json.JSONArray
import org.json.JSONObject

data class PersistedLayout(
    val gridSlots: Map<Int, GridEntry>, // global slot index: 0 until (MAX_GRID_PAGES * CELLS_PER_PAGE)
    val dockSlots: List<String?>,       // size = DOCK_SLOTS (4)
    val usageCounts: Map<String, Int>,  // key = appId ("pkg/activity")
    val hiddenAppIds: Set<String> = emptySet(),
)

object LayoutRepository {
    private const val KEY_GRID_LAYOUT = "layout_grid_v2"
    private const val KEY_DOCK_LAYOUT = "layout_dock_v2"
    private const val KEY_USAGE_COUNTS = "usage_counts_v2"
    private const val KEY_HIDDEN_APPS = "hidden_apps_v1"

    const val HIDDEN_FOLDER_ID = "folder_hidden_apps"
    const val HIDDEN_FOLDER_NAME = "Ocultos"

    fun load(context: Context): PersistedLayout {
        val prefs = context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
        var migratedHiddenFolder = false
        val gridSlots = mutableMapOf<Int, GridEntry>()
        val rawGrid = prefs.getString(KEY_GRID_LAYOUT, null)
        val hidden = mutableSetOf<String>()
        val rawHidden = prefs.getString(KEY_HIDDEN_APPS, null)
        if (!rawHidden.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(rawHidden)
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id.isNotBlank()) hidden.add(id)
                }
            }
        }

        if (!rawGrid.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(rawGrid)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val index = key.toIntOrNull() ?: continue
                    if (index !in 0 until (LauncherSettings.MAX_GRID_PAGES * LauncherSettings.CELLS_PER_PAGE)) continue
                    val entryObj = obj.optJSONObject(key) ?: continue
                    when (entryObj.optString("type")) {
                        "app" -> {
                            val appId = entryObj.optString("appId")
                            if (appId.isNotBlank()) gridSlots[index] = GridEntry.SingleApp(appId)
                        }
                        "folder" -> {
                            val folderId = entryObj.optString("folderId")
                            val name = entryObj.optString("name", "Pasta")
                            val arr = entryObj.optJSONArray("apps") ?: JSONArray()
                            val apps = (0 until arr.length()).mapNotNull { i ->
                                arr.optString(i).takeIf { it.isNotBlank() }
                            }
                            if (folderId == HIDDEN_FOLDER_ID) {
                                hidden.addAll(apps)
                                migratedHiddenFolder = true
                            } else if (folderId.isNotBlank() && apps.isNotEmpty()) {
                                gridSlots[index] = GridEntry.Folder(folderId, name, apps)
                            }
                        }
                    }
                }
            }
        }

        val dockList = MutableList<String?>(LauncherSettings.DOCK_SLOTS) { null }
        val rawDock = prefs.getString(KEY_DOCK_LAYOUT, null)
        if (!rawDock.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(rawDock)
                for (i in 0 until minOf(arr.length(), LauncherSettings.DOCK_SLOTS)) {
                    val id = arr.optString(i, "")
                    dockList[i] = id.takeIf { it.isNotBlank() && it != "null" }
                }
            }
        }

        val usage = mutableMapOf<String, Int>()
        val rawUsage = prefs.getString(KEY_USAGE_COUNTS, null)
        if (!rawUsage.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(rawUsage)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val count = obj.optInt(k, 0)
                    if (count > 0) usage[k] = count
                }
            }
        }

        if (migratedHiddenFolder) {
            saveGrid(context, gridSlots)
            saveHiddenApps(context, hidden)
        }

        return PersistedLayout(
            gridSlots = gridSlots,
            dockSlots = dockList,
            usageCounts = usage,
            hiddenAppIds = hidden,
        )
    }

    fun saveGrid(context: Context, gridSlots: Map<Int, GridEntry>) {
        val obj = JSONObject()
        gridSlots.forEach { (idx, entry) ->
            val entryObj = when (entry) {
                is GridEntry.SingleApp -> JSONObject()
                    .put("type", "app")
                    .put("appId", entry.appId)
                is GridEntry.Folder -> JSONObject()
                    .put("type", "folder")
                    .put("folderId", entry.folderId)
                    .put("name", entry.name)
                    .put("apps", JSONArray(entry.appIds))
            }
            obj.put(idx.toString(), entryObj)
        }
        context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GRID_LAYOUT, obj.toString())
            .apply()
    }

    fun saveDock(context: Context, dockSlots: List<String?>) {
        val arr = JSONArray()
        for (i in 0 until LauncherSettings.DOCK_SLOTS) {
            arr.put(dockSlots.getOrNull(i) ?: "")
        }
        context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DOCK_LAYOUT, arr.toString())
            .apply()
    }

    fun saveUsage(context: Context, usageCounts: Map<String, Int>) {
        val obj = JSONObject()
        usageCounts.forEach { (appId, count) ->
            if (count > 0) obj.put(appId, count)
        }
        context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USAGE_COUNTS, obj.toString())
            .apply()
    }

    fun saveHiddenApps(context: Context, hiddenAppIds: Set<String>) {
        context.getSharedPreferences(LauncherSettings.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HIDDEN_APPS, JSONArray(hiddenAppIds.toList()).toString())
            .apply()
    }

    /**
     * Recompacts any entries located beyond [targetPages] into the first available slots so
     * reducing grid pages never loses an app or folder.
     */
    fun recompactToPages(
        gridSlots: Map<Int, GridEntry>,
        targetPages: Int,
    ): Map<Int, GridEntry> {
        val maxAllowedExclusive = LauncherSettings.clampGridPages(targetPages) * LauncherSettings.CELLS_PER_PAGE
        val result = gridSlots.filterKeys { it < maxAllowedExclusive }.toMutableMap()
        val overflow = gridSlots.entries
            .filter { it.key >= maxAllowedExclusive }
            .sortedBy { it.key }
            .map { it.value }

        for (entry in overflow) {
            val freeSlot = (0 until LauncherSettings.MAX_GRID_PAGES * LauncherSettings.CELLS_PER_PAGE)
                .firstOrNull { !result.containsKey(it) }
            if (freeSlot != null) {
                result[freeSlot] = entry
            }
        }
        return result
    }

    fun highestOccupiedPageIndex(gridSlots: Map<Int, GridEntry>): Int {
        val maxSlot = gridSlots.keys.maxOrNull() ?: return 0
        return (maxSlot / LauncherSettings.CELLS_PER_PAGE).coerceIn(0, LauncherSettings.MAX_GRID_PAGES - 1)
    }

    fun firstFreeSlot(gridSlots: Map<Int, GridEntry>): Int? =
        (0 until LauncherSettings.MAX_GRID_PAGES * LauncherSettings.CELLS_PER_PAGE)
            .firstOrNull { !gridSlots.containsKey(it) }

    fun firstFreeSlotOnPage(gridSlots: Map<Int, GridEntry>, pageIndex: Int): Int? {
        val safePage = pageIndex.coerceIn(0, LauncherSettings.MAX_GRID_PAGES - 1)
        val start = safePage * LauncherSettings.CELLS_PER_PAGE
        val end = start + LauncherSettings.CELLS_PER_PAGE
        return (start until end).firstOrNull { !gridSlots.containsKey(it) }
    }
}
