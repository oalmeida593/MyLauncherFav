package com.example.ui

import android.app.Application
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AddressCandidate
import com.example.core.AutoSyncPolicy
import com.example.core.LauncherSettings
import com.example.core.LauncherSettingsData
import com.example.core.SleepMediaConfig
import com.example.core.SleepMediaLogic
import com.example.core.StatusBarIconStyle
import com.example.core.WifiTransition
import com.example.core.WifiZoneConfig
import com.example.core.WifiZoneLogic
import com.example.core.WifiZonePlace
import com.example.core.WifiZoneTheme
import com.example.data.AppRepository
import com.example.data.AutoLaunchManager
import com.example.data.LayoutRepository
import com.example.data.MacroStore
import com.example.data.SleepMediaManager
import com.example.data.WeatherRepository
import com.example.data.WifiZoneRepository
import com.example.model.ActiveModal
import com.example.model.AppItem
import com.example.model.AutoLaunchConfig
import com.example.model.DropZone
import com.example.model.GridEntry
import com.example.model.MacroItem
import com.example.model.WeatherSnapshot
import com.example.service.MacroAccessibilityService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class LauncherUiState(
    val settings: LauncherSettingsData = LauncherSettingsData(),
    val appsById: Map<String, AppItem> = emptyMap(),
    val allApps: List<AppItem> = emptyList(),
    val gridSlots: Map<Int, GridEntry> = emptyMap(),
    val dockSlots: List<String?> = List(LauncherSettings.DOCK_SLOTS) { null },
    val usageCounts: Map<String, Int> = emptyMap(),
    val hiddenAppIds: Set<String> = emptySet(),
    val weather: WeatherSnapshot? = null,
    val isRefreshingWeather: Boolean = false,
    val autoLaunchConfig: AutoLaunchConfig = AutoLaunchConfig(),
    val macros: List<MacroItem> = emptyList(),
    val isAccessibilityEnabled: Boolean = false,
    val isDefaultLauncher: Boolean = false,
    val wifiZoneConfig: WifiZoneConfig = WifiZoneConfig(),
    val sleepMediaConfig: SleepMediaConfig = SleepMediaConfig(),
    val isWifiEnabled: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val wifiZoneStatusSummary: String = "Desativado",
    val isSearchingAddress: Boolean = false,
    val isCapturingLocation: Boolean = false,
    val addressSearchResults: List<AddressCandidate> = emptyList(),
    val activeModal: ActiveModal = ActiveModal.None,
    val isLoadingApps: Boolean = true,
) {
    val highestOccupiedPageIndex: Int
        get() = LayoutRepository.highestOccupiedPageIndex(gridSlots)

    val effectiveGridPages: Int
        get() = LauncherSettings.computeEffectiveGridPageCount(
            configuredPages = settings.gridPages,
            highestOccupiedPageIndex = highestOccupiedPageIndex,
        )

    val mostUsedApps: List<AppItem>
        get() = allApps
            .filter { it.usageCount > 0 && it.id !in hiddenAppIds }
            .sortedWith(compareByDescending<AppItem> { it.usageCount }.thenBy { it.displayLabel.lowercase() })

    val hiddenApps: List<AppItem>
        get() = allApps
            .filter { it.id in hiddenAppIds }
            .sortedBy { it.displayLabel.lowercase() }

    val showMostUsedPage: Boolean
        get() = LauncherSettings.shouldShowMostUsedPage(
            configuredGridPages = settings.gridPages,
            showMostUsedToggle = settings.showMostUsedPage,
            hasUsedApps = mostUsedApps.isNotEmpty(),
        )

    val totalPages: Int
        get() = effectiveGridPages + if (showMostUsedPage) 1 else 0
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx: Application get() = getApplication()

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toasts: SharedFlow<String> = _toasts.asSharedFlow()

    private val _scrollToPage = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val scrollToPage: SharedFlow<Int> = _scrollToPage.asSharedFlow()

    init {
        val settings = LauncherSettings.load(ctx)
        val layout = LayoutRepository.load(ctx)
        val cachedWeather = WeatherRepository.loadCached(ctx)
        val autoLaunch = AutoLaunchManager.load(ctx)
        val macros = MacroStore.loadAll(ctx)
        val a11yEnabled = MacroAccessibilityService.isEnabledInSettings(ctx)
        val isDefault = isDefaultHomeLauncher(ctx)
        val wifiZone = WifiZoneRepository.load(ctx)
        val sleepMedia = SleepMediaManager.load(ctx)
        val wifiEnabled = WifiZoneRepository.isWifiEnabled(ctx)
        val hasLocPerm = WifiZoneRepository.hasLocationPermission(ctx)

        _uiState.value = LauncherUiState(
            settings = settings,
            gridSlots = layout.gridSlots,
            dockSlots = layout.dockSlots,
            usageCounts = layout.usageCounts,
            hiddenAppIds = layout.hiddenAppIds,
            weather = cachedWeather,
            autoLaunchConfig = autoLaunch,
            macros = macros,
            isAccessibilityEnabled = a11yEnabled,
            isDefaultLauncher = isDefault,
            wifiZoneConfig = wifiZone,
            sleepMediaConfig = sleepMedia,
            isWifiEnabled = wifiEnabled,
            hasLocationPermission = hasLocPerm,
            wifiZoneStatusSummary = buildInitialWifiStatus(wifiZone, hasLocPerm),
        )

        refreshApps(forceReload = false)
        val nowInit = System.currentTimeMillis()
        val lastSync = AutoSyncPolicy.loadLastSyncMillis(ctx)
        if (AutoSyncPolicy.shouldRun(nowInit, lastSync)) {
            AutoSyncPolicy.saveLastSyncMillis(ctx, nowInit)
            refreshWeather(showFeedback = false)
            if (wifiZone.enabled && hasLocPerm) {
                checkWifiZones(manualFeedback = false)
            }
        } else if (cachedWeather == null) {
            refreshWeather(showFeedback = false)
        }
    }

    private var lastAppRefreshMs: Long = 0L

    fun onResume() {
        val a11yEnabled = MacroAccessibilityService.isEnabledInSettings(ctx)
        val isDefault = isDefaultHomeLauncher(ctx)
        val macros = MacroStore.loadAll(ctx)
        val autoLaunch = AutoLaunchManager.load(ctx)
        val sleepMedia = SleepMediaManager.load(ctx)
        val wifiEnabled = WifiZoneRepository.isWifiEnabled(ctx)
        val hasLocPerm = WifiZoneRepository.hasLocationPermission(ctx)
        _uiState.update { state ->
            if (
                state.isAccessibilityEnabled == a11yEnabled &&
                state.isDefaultLauncher == isDefault &&
                state.macros == macros &&
                state.autoLaunchConfig == autoLaunch &&
                state.sleepMediaConfig == sleepMedia &&
                state.isWifiEnabled == wifiEnabled &&
                state.hasLocationPermission == hasLocPerm
            ) {
                state
            } else {
                state.copy(
                    isAccessibilityEnabled = a11yEnabled,
                    isDefaultLauncher = isDefault,
                    macros = macros,
                    autoLaunchConfig = autoLaunch,
                    sleepMediaConfig = sleepMedia,
                    isWifiEnabled = wifiEnabled,
                    hasLocationPermission = hasLocPerm,
                )
            }
        }
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null && !pm.isInteractive) return
        val now = System.currentTimeMillis()
        val lastSync = AutoSyncPolicy.loadLastSyncMillis(ctx)
        val runAutoSync = AutoSyncPolicy.shouldRun(now, lastSync)

        if (_uiState.value.allApps.isEmpty() || runAutoSync) {
            refreshApps(forceReload = false)
        }
        if (runAutoSync) {
            AutoSyncPolicy.saveLastSyncMillis(ctx, now)
            refreshWeather(showFeedback = false)
            if (_uiState.value.wifiZoneConfig.enabled && hasLocPerm) {
                checkWifiZones(manualFeedback = false)
            }
        }
        AutoLaunchManager.checkAndTrigger(ctx, source = "resume")
    }

    private var weatherJob: Job? = null
    private var addressSearchJob: Job? = null
    private var locationCaptureJob: Job? = null

    fun onPause() {
        AutoLaunchManager.onLauncherLeftForeground(ctx)
    }

    fun onStop() {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm == null || !pm.isInteractive) {
            onScreenOff()
        }
    }

    fun onScreenOff() {
        weatherJob?.cancel()
        weatherJob = null
        addressSearchJob?.cancel()
        addressSearchJob = null
        locationCaptureJob?.cancel()
        locationCaptureJob = null
        _uiState.update { state ->
            if (!state.isRefreshingWeather && !state.isSearchingAddress && !state.isCapturingLocation) {
                state
            } else {
                state.copy(
                    isRefreshingWeather = false,
                    isSearchingAddress = false,
                    isCapturingLocation = false,
                )
            }
        }
    }

    fun syncAutoLaunchReceiver() {
        if (_uiState.value.autoLaunchConfig.enabled) {
            AutoLaunchManager.registerUnlockReceiver(ctx) {
                AutoLaunchManager.checkAndTrigger(ctx, source = "unlock")
            }
        } else {
            AutoLaunchManager.unregisterUnlockReceiver(ctx)
        }
    }

    fun refreshApps(forceReload: Boolean) {
        viewModelScope.launch {
            runCatching {
                val currentUsage = _uiState.value.usageCounts
                val apps = AppRepository.loadLaunchableApps(ctx, currentUsage, forceReload = forceReload)
                if (apps.isEmpty() && _uiState.value.allApps.isNotEmpty()) {
                    _uiState.update { it.copy(isLoadingApps = false) }
                    return@runCatching
                }
                val appsById = apps.associateBy { it.id }

                // Prune usage counts for uninstalled apps
                val prunedUsage = currentUsage.filterKeys { it in appsById }
                if (prunedUsage.size != currentUsage.size) {
                    LayoutRepository.saveUsage(ctx, prunedUsage)
                }

            // Reconcile dock & grid: keep valid visible entries, place newly installed non-hidden apps in first free slots
            val currentState = _uiState.value
            val validHidden = currentState.hiddenAppIds.filter { it in appsById }.toSet()
            if (validHidden.size != currentState.hiddenAppIds.size) {
                LayoutRepository.saveHiddenApps(ctx, validHidden)
            }

            val validDock = currentState.dockSlots.map { id ->
                if (id != null && id in appsById && id !in validHidden) id else null
            }
            val dockSet = validDock.filterNotNull().toSet()

            val cleanedGrid = mutableMapOf<Int, GridEntry>()
            val placedAppIds = mutableSetOf<String>()
            placedAppIds.addAll(dockSet)
            placedAppIds.addAll(validHidden)

            currentState.gridSlots.entries.sortedBy { it.key }.forEach { (slot, entry) ->
                when (entry) {
                    is GridEntry.SingleApp -> {
                        if (entry.appId in appsById && entry.appId !in placedAppIds) {
                            cleanedGrid[slot] = entry
                            placedAppIds.add(entry.appId)
                        }
                    }
                    is GridEntry.Folder -> {
                        if (entry.folderId == LayoutRepository.HIDDEN_FOLDER_ID) {
                            return@forEach
                        }
                        val validMembers = entry.appIds.filter { it in appsById && it !in placedAppIds }
                        when {
                            validMembers.size >= 2 -> {
                                cleanedGrid[slot] = entry.copy(appIds = validMembers)
                                placedAppIds.addAll(validMembers)
                            }
                            validMembers.size == 1 -> {
                                cleanedGrid[slot] = GridEntry.SingleApp(validMembers.first())
                                placedAppIds.add(validMembers.first())
                            }
                        }
                    }
                }
            }

            // First-run seeding: place up to 4 initial apps in dock if dock & grid were both empty
            val mutableDock = validDock.toMutableList()
            val isFreshInstall = currentState.gridSlots.isEmpty() && currentState.dockSlots.all { it == null } && validHidden.isEmpty()
            val remainingApps = apps.filter { it.id !in placedAppIds }
            if (isFreshInstall && remainingApps.isNotEmpty()) {
                val nonWeather = remainingApps.filterNot { AppRepository.isWeatherApp(it) }
                nonWeather.take(LauncherSettings.DOCK_SLOTS).forEachIndexed { idx, app ->
                    mutableDock[idx] = app.id
                    placedAppIds.add(app.id)
                }
            }

            // Place any unplaced installed visible apps into free grid slots
            for (app in apps) {
                if (app.id !in placedAppIds) {
                    val freeSlot = LayoutRepository.firstFreeSlot(cleanedGrid) ?: break
                    cleanedGrid[freeSlot] = GridEntry.SingleApp(app.id)
                    placedAppIds.add(app.id)
                }
            }

            lastAppRefreshMs = System.currentTimeMillis()

            val gridChanged = cleanedGrid != currentState.gridSlots
            val dockChanged = mutableDock != currentState.dockSlots
            if (gridChanged) LayoutRepository.saveGrid(ctx, cleanedGrid)
            if (dockChanged) LayoutRepository.saveDock(ctx, mutableDock)

                _uiState.update {
                    it.copy(
                        allApps = apps,
                        appsById = appsById,
                        gridSlots = cleanedGrid,
                        dockSlots = mutableDock,
                        usageCounts = prunedUsage,
                        hiddenAppIds = validHidden,
                        isLoadingApps = false,
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingApps = false) }
            }
        }
    }

    fun refreshWeather(showFeedback: Boolean) {
        if (_uiState.value.isRefreshingWeather) return
        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingWeather = true) }
            val result = WeatherRepository.fetchLatest(ctx)
            result.onSuccess { snap ->
                _uiState.update { it.copy(weather = snap, isRefreshingWeather = false) }
                if (showFeedback) emitToast("Previsão atualizada.")
            }.onFailure {
                _uiState.update { it.copy(isRefreshingWeather = false) }
                if (showFeedback) emitToast("Sem conexão. Mantendo último cache.")
            }
        }
    }

    fun launchApp(appId: String) {
        val app = _uiState.value.appsById[appId] ?: return
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setClassName(app.packageName, app.activityName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        val launched = runCatching {
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)

        if (launched) {
            val updatedUsage = _uiState.value.usageCounts.toMutableMap()
            updatedUsage[app.id] = (updatedUsage[app.id] ?: 0) + 1
            LayoutRepository.saveUsage(ctx, updatedUsage)
            _uiState.update { state ->
                val updatedApps = state.allApps.map {
                    if (it.id == app.id) it.copy(usageCount = updatedUsage[app.id] ?: 0) else it
                }
                state.copy(
                    usageCounts = updatedUsage,
                    allApps = updatedApps,
                    appsById = updatedApps.associateBy { it.id },
                )
            }
        } else {
            emitToast("Não foi possível abrir ${app.displayLabel}.")
        }
    }

    fun openAppInfo(appId: String) {
        val app = _uiState.value.appsById[appId] ?: return
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", app.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }
            .onFailure { emitToast("Não foi possível abrir informações do app.") }
    }

    fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }
    }

    fun refreshDefaultLauncherStatus(showFeedback: Boolean = false) {
        val isDefault = isDefaultHomeLauncher(ctx)
        _uiState.update { state ->
            if (state.isDefaultLauncher == isDefault) state else state.copy(isDefaultLauncher = isDefault)
        }
        if (showFeedback && isDefault) {
            emitToast(ctx.getString(com.example.R.string.toast_default_launcher_set))
        }
    }

    fun openHomeSettings() {
        val primary = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            ctx.startActivity(primary)
            true
        }.getOrDefault(false)
        if (!opened) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val openedFallback = runCatching {
                ctx.startActivity(fallback)
                true
            }.getOrDefault(false)
            if (!openedFallback) {
                emitToast(ctx.getString(com.example.R.string.toast_default_launcher_unavailable))
            }
        }
    }

    companion object {
        fun isDefaultHomeLauncher(context: Context): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    return runCatching { roleManager.isRoleHeld(RoleManager.ROLE_HOME) }.getOrDefault(false)
                }
            }
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
            }
            val resolveInfo = runCatching {
                context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrNull()
            return resolveInfo?.activityInfo?.packageName == context.packageName
        }

        fun createRequestDefaultHomeIntent(context: Context): Intent? {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (
                    roleManager != null &&
                    roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                    !runCatching { roleManager.isRoleHeld(RoleManager.ROLE_HOME) }.getOrDefault(false)
                ) {
                    return runCatching { roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME) }.getOrNull()
                }
            }
            return null
        }
    }

    // ---- Modal navigation ----
    fun openModal(modal: ActiveModal) {
        _uiState.update { it.copy(activeModal = modal) }
    }

    fun dismissModal() {
        _uiState.update { it.copy(activeModal = ActiveModal.None) }
    }

    // ---- Settings & Backdrop ----
    fun applySettings(updated: LauncherSettingsData) {
        val clamped = updated.copy(
            gridPages = LauncherSettings.clampGridPages(updated.gridPages),
            iconSizeDp = LauncherSettings.clampIconSizeDp(updated.iconSizeDp),
            rainThresholdMm = LauncherSettings.clampRainThreshold(updated.rainThresholdMm),
            backdropIntensityPercent = LauncherSettings.clampIntensityPercent(updated.backdropIntensityPercent),
        )
        val recompactedGrid = LayoutRepository.recompactToPages(
            gridSlots = _uiState.value.gridSlots,
            targetPages = clamped.gridPages,
        )
        LauncherSettings.save(ctx, clamped)
        LayoutRepository.saveGrid(ctx, recompactedGrid)
        _uiState.update {
            it.copy(
                settings = clamped,
                gridSlots = recompactedGrid,
                activeModal = ActiveModal.None,
            )
        }
    }

    fun updateBackdropSettings(updated: LauncherSettingsData) {
        val clamped = updated.copy(
            rainThresholdMm = LauncherSettings.clampRainThreshold(updated.rainThresholdMm),
            backdropIntensityPercent = LauncherSettings.clampIntensityPercent(updated.backdropIntensityPercent),
        )
        LauncherSettings.save(ctx, clamped)
        _uiState.update { it.copy(settings = clamped) }
    }

    // ---- Drag & Drop + Folder + Dock operations ----
    fun handleGridToGridDrop(sourceSlot: Int, targetSlot: Int, zone: DropZone) {
        if (sourceSlot == targetSlot) return
        val grid = _uiState.value.gridSlots.toMutableMap()
        val source = grid[sourceSlot] ?: return
        val target = grid[targetSlot]

        when {
            target == null -> {
                grid.remove(sourceSlot)
                grid[targetSlot] = source
            }
            zone == DropZone.LEFT_SWAP || zone == DropZone.RIGHT_SWAP -> {
                grid[sourceSlot] = target
                grid[targetSlot] = source
            }
            zone == DropZone.CENTER -> {
                when {
                    source is GridEntry.SingleApp && target is GridEntry.SingleApp -> {
                        val folder = GridEntry.Folder(
                            folderId = "folder_${UUID.randomUUID()}",
                            name = "Pasta",
                            appIds = listOf(target.appId, source.appId),
                        )
                        grid.remove(sourceSlot)
                        grid[targetSlot] = folder
                        emitToast("Pasta criada.")
                    }
                    source is GridEntry.SingleApp && target is GridEntry.Folder -> {
                        if (target.folderId != LayoutRepository.HIDDEN_FOLDER_ID && source.appId !in target.appIds) {
                            grid.remove(sourceSlot)
                            grid[targetSlot] = target.copy(appIds = target.appIds + source.appId)
                            emitToast("Adicionado à pasta ${target.name}.")
                        }
                    }
                    else -> {
                        // Folder dropped onto app/folder swaps cleanly
                        grid[sourceSlot] = target
                        grid[targetSlot] = source
                    }
                }
            }
        }
        saveGridState(grid)
    }

    fun handleGridToDockDrop(sourceSlot: Int, dockSlot: Int) {
        val grid = _uiState.value.gridSlots.toMutableMap()
        val entry = grid[sourceSlot] as? GridEntry.SingleApp ?: run {
            emitToast("Apenas aplicativos podem ir para o dock.")
            return
        }
        val app = _uiState.value.appsById[entry.appId] ?: return
        if (AppRepository.isWeatherApp(app)) {
            emitToast("O tempo já fica no topo.")
            return
        }
        val dock = _uiState.value.dockSlots.toMutableList()
        val displaced = dock[dockSlot]
        dock[dockSlot] = entry.appId
        if (displaced != null) {
            grid[sourceSlot] = GridEntry.SingleApp(displaced)
        } else {
            grid.remove(sourceSlot)
        }
        saveGridAndDock(grid, dock)
    }

    fun handleDockToGridDrop(dockSlot: Int, targetSlot: Int) {
        val dock = _uiState.value.dockSlots.toMutableList()
        val appId = dock[dockSlot] ?: return
        val grid = _uiState.value.gridSlots.toMutableMap()
        val target = grid[targetSlot]
        when (target) {
            null -> {
                dock[dockSlot] = null
                grid[targetSlot] = GridEntry.SingleApp(appId)
            }
            is GridEntry.SingleApp -> {
                dock[dockSlot] = target.appId
                grid[targetSlot] = GridEntry.SingleApp(appId)
            }
            is GridEntry.Folder -> {
                dock[dockSlot] = null
                grid[targetSlot] = target.copy(appIds = target.appIds + appId)
            }
        }
        saveGridAndDock(grid, dock)
    }

    fun handleDockToDockSwap(sourceDock: Int, targetDock: Int) {
        if (sourceDock == targetDock) return
        val dock = _uiState.value.dockSlots.toMutableList()
        val tmp = dock[sourceDock]
        dock[sourceDock] = dock[targetDock]
        dock[targetDock] = tmp
        LayoutRepository.saveDock(ctx, dock)
        _uiState.update { it.copy(dockSlots = dock) }
    }

    fun addAppToDock(appId: String) {
        val app = _uiState.value.appsById[appId] ?: return
        if (AppRepository.isWeatherApp(app)) {
            emitToast("O tempo já fica no topo.")
            return
        }
        val dock = _uiState.value.dockSlots.toMutableList()
        if (appId in dock) {
            emitToast("App já está no dock.")
            return
        }
        val emptyIdx = dock.indexOfFirst { it == null }
        if (emptyIdx < 0) {
            emitToast("Dock cheio (máx. 4 apps).")
            return
        }
        val grid = _uiState.value.gridSlots.toMutableMap()
        val existingSlot = grid.entries.firstOrNull { (it.value as? GridEntry.SingleApp)?.appId == appId }?.key
        if (existingSlot != null) grid.remove(existingSlot)
        dock[emptyIdx] = appId
        saveGridAndDock(grid, dock)
        dismissModal()
    }

    fun removeAppFromDock(dockSlot: Int) {
        val dock = _uiState.value.dockSlots.toMutableList()
        val appId = dock.getOrNull(dockSlot) ?: return
        val grid = _uiState.value.gridSlots.toMutableMap()
        val freeSlot = LayoutRepository.firstFreeSlot(grid)
        if (freeSlot == null) {
            emitToast("Sem espaço livre na grade.")
            return
        }
        dock[dockSlot] = null
        grid[freeSlot] = GridEntry.SingleApp(appId)
        saveGridAndDock(grid, dock)
        dismissModal()
    }

    fun renameFolder(folderId: String, newName: String) {
        val grid = _uiState.value.gridSlots.toMutableMap()
        val slot = grid.entries.firstOrNull { (it.value as? GridEntry.Folder)?.folderId == folderId }?.key ?: return
        val folder = grid[slot] as GridEntry.Folder
        val trimmed = newName.trim().ifBlank { "Pasta" }
        grid[slot] = folder.copy(name = trimmed)
        saveGridState(grid)
    }

    fun removeAppFromFolder(folderId: String, appId: String) {
        if (folderId == LayoutRepository.HIDDEN_FOLDER_ID) {
            unhideApp(appId)
            return
        }
        val grid = _uiState.value.gridSlots.toMutableMap()
        val slot = grid.entries.firstOrNull { (it.value as? GridEntry.Folder)?.folderId == folderId }?.key ?: return
        val folder = grid[slot] as GridEntry.Folder
        val remaining = folder.appIds.filterNot { it == appId }
        val freeSlot = LayoutRepository.firstFreeSlot(grid)
        if (freeSlot == null) {
            emitToast("Sem espaço livre na grade.")
            return
        }
        grid[freeSlot] = GridEntry.SingleApp(appId)
        if (remaining.size < 2) {
            if (remaining.size == 1) {
                grid[slot] = GridEntry.SingleApp(remaining.first())
            } else {
                grid.remove(slot)
            }
            dismissModal()
            emitToast("Pasta dissolvida.")
        } else {
            grid[slot] = folder.copy(appIds = remaining)
        }
        saveGridState(grid)
    }

    // ---- Hide / Unhide (accessible via swipe-up on grid, long-press on Ajustes, or Ajustes menu) ----
    fun hideApp(appId: String) {
        val state = _uiState.value
        val app = state.appsById[appId] ?: return
        val grid = state.gridSlots.toMutableMap()
        val dock = state.dockSlots.toMutableList()

        // Remove from dock if present
        val dockIdx = dock.indexOf(appId)
        if (dockIdx >= 0) dock[dockIdx] = null

        // Remove from grid and any regular folders (and drop any legacy Ocultos folder icon)
        val keysToCheck = grid.keys.toList()
        for (slot in keysToCheck) {
            when (val entry = grid[slot]) {
                is GridEntry.SingleApp -> if (entry.appId == appId) {
                    grid.remove(slot)
                }
                is GridEntry.Folder -> when {
                    entry.folderId == LayoutRepository.HIDDEN_FOLDER_ID -> grid.remove(slot)
                    appId in entry.appIds -> {
                        val remaining = entry.appIds.filterNot { it == appId }
                        when {
                            remaining.size >= 2 -> grid[slot] = entry.copy(appIds = remaining)
                            remaining.size == 1 -> grid[slot] = GridEntry.SingleApp(remaining.first())
                            else -> grid.remove(slot)
                        }
                    }
                }
                null -> Unit
            }
        }

        val updatedHidden = state.hiddenAppIds + appId
        LayoutRepository.saveGrid(ctx, grid)
        LayoutRepository.saveDock(ctx, dock)
        LayoutRepository.saveHiddenApps(ctx, updatedHidden)
        _uiState.update {
            it.copy(
                gridSlots = grid,
                dockSlots = dock,
                hiddenAppIds = updatedHidden,
                activeModal = ActiveModal.None,
            )
        }
        emitToast("${app.displayLabel} ocultado. Deslize para cima para abrir Ocultos.")
    }

    fun unhideApp(appId: String) {
        val state = _uiState.value
        val app = state.appsById[appId] ?: return
        val grid = state.gridSlots.toMutableMap()
        val freeSlot = LayoutRepository.firstFreeSlot(grid)
        if (freeSlot == null) {
            emitToast("Sem espaço livre na grade.")
            return
        }

        grid[freeSlot] = GridEntry.SingleApp(appId)
        val updatedHidden = state.hiddenAppIds - appId
        LayoutRepository.saveGrid(ctx, grid)
        LayoutRepository.saveHiddenApps(ctx, updatedHidden)
        _uiState.update {
            it.copy(
                gridSlots = grid,
                hiddenAppIds = updatedHidden,
                activeModal = if (updatedHidden.isEmpty() && it.activeModal is ActiveModal.HiddenApps) {
                    if (it.activeModal.fromSettings) ActiveModal.Settings else ActiveModal.None
                } else {
                    it.activeModal
                },
            )
        }
        emitToast("${app.displayLabel} restaurado.")
    }

    fun moveAppToPage(appId: String, targetPageIndex: Int) {
        val state = _uiState.value
        val safePage = targetPageIndex.coerceIn(0, LauncherSettings.MAX_GRID_PAGES - 1)
        val grid = state.gridSlots.toMutableMap()
        val dock = state.dockSlots.toMutableList()

        // Already on this page?
        val existingSlot = grid.entries.firstOrNull { (it.value as? GridEntry.SingleApp)?.appId == appId }?.key
        if (existingSlot != null && (existingSlot / LauncherSettings.CELLS_PER_PAGE) == safePage) {
            emitToast("Já está na Tela ${safePage + 1}.")
            return
        }

        val targetSlot = LayoutRepository.firstFreeSlotOnPage(grid, safePage)
        if (targetSlot == null) {
            emitToast("Tela ${safePage + 1} cheia.")
            return
        }

        if (existingSlot != null) {
            grid.remove(existingSlot)
        } else {
            val dockIdx = dock.indexOf(appId)
            if (dockIdx >= 0) dock[dockIdx] = null
        }

        grid[targetSlot] = GridEntry.SingleApp(appId)
        LayoutRepository.saveGrid(ctx, grid)
        LayoutRepository.saveDock(ctx, dock)

        // Ensure target page is visible in configured settings if user explicitly moved an app there
        val updatedSettings = if (safePage + 1 > state.settings.gridPages) {
            state.settings.copy(gridPages = safePage + 1).also { LauncherSettings.save(ctx, it) }
        } else {
            state.settings
        }

        _uiState.update {
            it.copy(
                settings = updatedSettings,
                gridSlots = grid,
                dockSlots = dock,
                activeModal = ActiveModal.None,
            )
        }
        _scrollToPage.tryEmit(safePage)
        emitToast("Movido para a Tela ${safePage + 1}.")
    }

    // ---- Auto-Launch ----
    fun saveAutoLaunch(config: AutoLaunchConfig) {
        AutoLaunchManager.save(ctx, config)
        _uiState.update { it.copy(autoLaunchConfig = config) }
        syncAutoLaunchReceiver()
        emitToast("Inicialização automática salva.")
    }

    fun resetAutoLaunchCycle() {
        val updated = AutoLaunchManager.resetCycle(ctx)
        _uiState.update { it.copy(autoLaunchConfig = updated) }
        emitToast("Ciclo resetado.")
    }

    fun testAutoLaunch(targetPackages: List<String>) {
        emitToast(AutoLaunchManager.testLaunch(ctx, targetPackages))
    }

    // ---- Macros ----
    fun saveMacro(macro: MacroItem) {
        val updated = MacroStore.upsert(ctx, macro)
        _uiState.update { it.copy(macros = updated) }
        emitToast("Macro salva.")
    }

    fun deleteMacro(macroId: String) {
        val updated = MacroStore.delete(ctx, macroId)
        _uiState.update { it.copy(macros = updated) }
    }

    fun startMacroRecording(name: String) {
        if (!MacroAccessibilityService.requestStartRecording(name)) {
            emitToast("Ative o serviço de Acessibilidade primeiro.")
        } else {
            dismissModal()
        }
    }

    fun playMacro(macro: MacroItem) {
        if (!MacroAccessibilityService.requestStartPlayback(macro)) {
            emitToast("Ative o serviço de Acessibilidade primeiro.")
        } else {
            dismissModal()
        }
    }

    private fun saveGridState(grid: Map<Int, GridEntry>) {
        LayoutRepository.saveGrid(ctx, grid)
        _uiState.update { it.copy(gridSlots = grid) }
    }

    private fun saveGridAndDock(grid: Map<Int, GridEntry>, dock: List<String?>) {
        LayoutRepository.saveGrid(ctx, grid)
        LayoutRepository.saveDock(ctx, dock)
        _uiState.update { it.copy(gridSlots = grid, dockSlots = dock) }
    }

    // ---- Wi-Fi por local ----
    private fun buildInitialWifiStatus(config: WifiZoneConfig, hasLocPerm: Boolean): String = when {
        !config.enabled -> "Desativado"
        config.places.isEmpty() -> "Adicione um endereço salvo"
        !hasLocPerm -> "Permissão de localização necessária"
        config.lastInsideState == true -> "Dentro de ${config.lastMatchedPlaceLabel ?: "área salva"}"
        config.lastInsideState == false -> "Fora das áreas salvas"
        else -> "Aguardando verificação"
    }

    fun refreshWifiZonePermissions() {
        val hasPerm = WifiZoneRepository.hasLocationPermission(ctx)
        val wifiEnabled = WifiZoneRepository.isWifiEnabled(ctx)
        _uiState.update {
            it.copy(
                hasLocationPermission = hasPerm,
                isWifiEnabled = wifiEnabled,
                wifiZoneStatusSummary = buildInitialWifiStatus(it.wifiZoneConfig, hasPerm),
            )
        }
        if (hasPerm && _uiState.value.wifiZoneConfig.enabled) {
            checkWifiZones(manualFeedback = false)
        }
    }

    fun toggleWifiZones(enabled: Boolean) {
        val updated = _uiState.value.wifiZoneConfig.copy(enabled = enabled)
        WifiZoneRepository.save(ctx, updated)
        val hasPerm = WifiZoneRepository.hasLocationPermission(ctx)
        _uiState.update {
            it.copy(
                wifiZoneConfig = updated,
                hasLocationPermission = hasPerm,
                wifiZoneStatusSummary = buildInitialWifiStatus(updated, hasPerm),
            )
        }
        if (enabled && hasPerm && updated.places.isNotEmpty()) {
            checkWifiZones(manualFeedback = true)
        }
    }

    fun toggleWifiZoneNotify(notify: Boolean) {
        val updated = _uiState.value.wifiZoneConfig.copy(notifyOnTransition = notify)
        WifiZoneRepository.save(ctx, updated)
        _uiState.update { it.copy(wifiZoneConfig = updated) }
    }

    fun toggleWifiZoneMobileData(manageMobileData: Boolean) {
        val updated = _uiState.value.wifiZoneConfig.copy(manageMobileData = manageMobileData)
        WifiZoneRepository.save(ctx, updated)
        _uiState.update { it.copy(wifiZoneConfig = updated) }
    }

    fun updateWifiZoneRadius(radiusMeters: Int) {
        val clamped = WifiZoneLogic.clampRadiusMeters(radiusMeters)
        val current = _uiState.value.wifiZoneConfig
        val updatedPlaces = current.places.map { it.copy(radiusMeters = clamped) }
        val updated = current.copy(defaultRadiusMeters = clamped, places = updatedPlaces)
        WifiZoneRepository.save(ctx, updated)
        _uiState.update { it.copy(wifiZoneConfig = updated) }
    }

    fun updateWifiZoneTheme(theme: WifiZoneTheme) {
        val updated = _uiState.value.wifiZoneConfig.copy(theme = theme)
        WifiZoneRepository.save(ctx, updated)
        _uiState.update { it.copy(wifiZoneConfig = updated) }
    }

    fun updateCustomStatusBar(enabled: Boolean) {
        val updated = _uiState.value.settings.copy(customStatusBarEnabled = enabled)
        LauncherSettings.save(ctx, updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun updateStatusBarStyle(style: StatusBarIconStyle) {
        val updated = _uiState.value.settings.copy(statusBarStyle = style)
        LauncherSettings.save(ctx, updated)
        _uiState.update { it.copy(settings = updated) }
    }

    fun captureCurrentLocationForZone(label: String) {
        if (!WifiZoneRepository.hasLocationPermission(ctx)) {
            emitToast("Permita a localização primeiro.")
            return
        }
        locationCaptureJob?.cancel()
        locationCaptureJob = viewModelScope.launch {
            _uiState.update { it.copy(isCapturingLocation = true) }
            val loc = WifiZoneRepository.getBestLastKnownLocation(ctx)
            if (loc == null) {
                _uiState.update { it.copy(isCapturingLocation = false) }
                emitToast("GPS indisponível no momento. Ative a localização ou busque o endereço.")
                return@launch
            }
            val address = WifiZoneRepository.reverseGeocode(ctx, loc.latitude, loc.longitude)
            addWifiZonePlace(
                label = label,
                address = address,
                lat = loc.latitude,
                lon = loc.longitude,
            )
            _uiState.update { it.copy(isCapturingLocation = false) }
        }
    }

    fun searchWifiZoneAddress(query: String) {
        if (query.trim().length < 3) return
        addressSearchJob?.cancel()
        addressSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingAddress = true) }
            val results = WifiZoneRepository.searchAddresses(ctx, query)
            _uiState.update {
                it.copy(
                    isSearchingAddress = false,
                    addressSearchResults = results,
                )
            }
            if (results.isEmpty()) {
                emitToast("Endereço não encontrado. Tente adicionar bairro ou cidade.")
            }
        }
    }

    fun clearAddressSearchResults() {
        _uiState.update { it.copy(addressSearchResults = emptyList()) }
    }

    fun addWifiZonePlace(label: String, address: String, lat: Double, lon: Double) {
        val current = _uiState.value.wifiZoneConfig
        val place = WifiZonePlace(
            id = UUID.randomUUID().toString(),
            label = label.trim().ifBlank { "Casa" },
            address = address.trim(),
            latitude = lat,
            longitude = lon,
            radiusMeters = current.defaultRadiusMeters,
        )
        val updated = current.copy(places = current.places + place)
        WifiZoneRepository.save(ctx, updated)
        _uiState.update {
            it.copy(
                wifiZoneConfig = updated,
                addressSearchResults = emptyList(),
                wifiZoneStatusSummary = buildInitialWifiStatus(updated, it.hasLocationPermission),
            )
        }
        emitToast("${place.label} salvo (${place.radiusMeters} m).")
        if (updated.enabled && WifiZoneRepository.hasLocationPermission(ctx)) {
            checkWifiZones(manualFeedback = false)
        }
    }

    fun removeWifiZonePlace(placeId: String) {
        val current = _uiState.value.wifiZoneConfig
        val updated = current.copy(places = current.places.filterNot { it.id == placeId })
        WifiZoneRepository.save(ctx, updated)
        _uiState.update {
            it.copy(
                wifiZoneConfig = updated,
                wifiZoneStatusSummary = buildInitialWifiStatus(updated, it.hasLocationPermission),
            )
        }
    }

    fun openWifiPanel() {
        val includeData = _uiState.value.wifiZoneConfig.manageMobileData
        if (!WifiZoneRepository.openWifiPanel(ctx, includeMobileData = includeData)) {
            emitToast("Abra as configurações de Internet do sistema.")
        }
    }

    fun checkWifiZones(manualFeedback: Boolean) {
        val current = _uiState.value.wifiZoneConfig
        if (current.places.isEmpty()) {
            if (manualFeedback) emitToast("Adicione pelo menos um endereço.")
            _uiState.update { it.copy(wifiZoneStatusSummary = "Adicione um endereço salvo") }
            return
        }
        if (!WifiZoneRepository.hasLocationPermission(ctx)) {
            if (manualFeedback) emitToast("Permita a localização primeiro.")
            _uiState.update { it.copy(wifiZoneStatusSummary = "Permissão de localização necessária") }
            return
        }
        val loc = WifiZoneRepository.getBestLastKnownLocation(ctx)
        if (loc == null) {
            if (manualFeedback) emitToast("Sem sinal de localização ainda.")
            _uiState.update { it.copy(wifiZoneStatusSummary = "Aguardando sinal de GPS") }
            return
        }
        val eval = WifiZoneLogic.evaluate(
            currentLat = loc.latitude,
            currentLon = loc.longitude,
            places = current.places,
            wasInside = current.lastInsideState,
        )
        val distanceText = eval.distanceMeters?.let { WifiZoneLogic.formatDistance(it) } ?: "--"
        val closestLabel = eval.closestPlace?.label ?: "local salvo"
        val summary = if (eval.isInsideAny) {
            "Dentro de $closestLabel · $distanceText"
        } else {
            "Fora de $closestLabel · $distanceText"
        }

        val transition = WifiZoneLogic.computeTransition(current.lastInsideState, eval.isInsideAny)
        val updatedConfig = current.copy(
            lastInsideState = eval.isInsideAny,
            lastMatchedPlaceLabel = closestLabel,
        )
        WifiZoneRepository.save(ctx, updatedConfig)
        val wifiEnabled = WifiZoneRepository.isWifiEnabled(ctx)
        _uiState.update {
            it.copy(
                wifiZoneConfig = updatedConfig,
                isWifiEnabled = wifiEnabled,
                wifiZoneStatusSummary = summary,
            )
        }

        if (current.enabled) {
            val includeData = current.manageMobileData
            when (transition) {
                WifiTransition.TURN_ON -> if (!wifiEnabled || includeData) {
                    val toggled = WifiZoneRepository.tryToggleWifiDirectly(ctx, true)
                    if (!toggled || includeData) {
                        if (current.notifyOnTransition) {
                            WifiZoneRepository.postWifiAlertNotification(
                                ctx,
                                turnOnWifi = true,
                                includeMobileData = includeData,
                                placeLabel = closestLabel,
                            )
                        }
                        emitToast(
                            if (includeData) "Chegou em $closestLabel — ligue o Wi-Fi e desligue os dados."
                            else "Chegou em $closestLabel — ligue o Wi-Fi.",
                        )
                        WifiZoneRepository.openWifiPanel(ctx, includeMobileData = includeData)
                    } else {
                        emitToast("Wi-Fi ligado ($closestLabel).")
                    }
                }
                WifiTransition.TURN_OFF -> if (wifiEnabled || includeData) {
                    val toggled = WifiZoneRepository.tryToggleWifiDirectly(ctx, false)
                    if (!toggled || includeData) {
                        if (current.notifyOnTransition) {
                            WifiZoneRepository.postWifiAlertNotification(
                                ctx,
                                turnOnWifi = false,
                                includeMobileData = includeData,
                                placeLabel = closestLabel,
                            )
                        }
                        emitToast(
                            if (includeData) "Saiu de $closestLabel — desligue o Wi-Fi e ligue os dados."
                            else "Saiu de $closestLabel — desligue o Wi-Fi.",
                        )
                        WifiZoneRepository.openWifiPanel(ctx, includeMobileData = includeData)
                    } else {
                        emitToast("Wi-Fi desligado (fora de $closestLabel).")
                    }
                }
                WifiTransition.NONE -> if (manualFeedback) {
                    emitToast(summary)
                }
            }
        } else if (manualFeedback) {
            emitToast(summary)
        }
    }

    fun saveSleepMediaConfig(config: SleepMediaConfig) {
        SleepMediaManager.save(ctx, config)
        _uiState.update { it.copy(sleepMediaConfig = config, activeModal = ActiveModal.None) }
        val message = if (config.enabled) {
            "Pausa de mídia agendada para ${SleepMediaLogic.formatTime(config.hour, config.minute)}."
        } else {
            "Pausa de mídia desativada."
        }
        emitToast(message)
    }

    fun testSleepMedia(config: SleepMediaConfig) {
        val summary = SleepMediaManager.executeSleepAction(ctx, config, isTest = true)
        emitToast(summary)
    }

    private fun emitToast(message: String) {
        _toasts.tryEmit(message)
    }
}
