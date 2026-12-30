package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.core.LauncherSettings
import com.example.data.WeatherRepository
import com.example.model.ActiveModal
import com.example.model.DropZone
import com.example.model.GridEntry
import com.example.model.WeatherSnapshot
import com.example.service.MacroRuntimeState
import com.example.ui.components.AppIconImage
import com.example.ui.components.AppTileContent
import com.example.ui.components.FolderTileContent
import com.example.ui.components.MostUsedPage
import com.example.ui.components.WeatherBackdrop
import com.example.ui.dialogs.AppMenuDialog
import com.example.ui.dialogs.AutoLaunchDialog
import com.example.ui.dialogs.BackdropSettingsDialog
import com.example.ui.dialogs.FolderDialog
import com.example.ui.dialogs.HiddenAppsDialog
import com.example.ui.dialogs.MacroEditorDialog
import com.example.ui.dialogs.MacrosDialog
import com.example.ui.dialogs.SettingsDialog
import com.example.ui.dialogs.SleepMediaDialog
import com.example.ui.dialogs.WeatherDialog
import com.example.ui.dialogs.WifiZoneDialog
import com.example.ui.theme.DockSurfaceTranslucent
import com.example.ui.theme.HairlineOrange
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LauncherOrange
import com.example.ui.theme.LauncherOrangeContainer
import com.example.ui.theme.PillSurfaceTranslucent
import com.example.ui.theme.WeatherRainCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

private sealed class DragSource {
    data class Grid(val slotIndex: Int) : DragSource()
    data class Dock(val dockIndex: Int) : DragSource()
}

private data class ActiveDrag(
    val source: DragSource,
    val startPositionInRoot: Offset,
    val currentPositionInRoot: Offset,
    val movedBeyondSlop: Boolean = false,
)

private sealed class DragActionTarget {
    data object Hide : DragActionTarget()
    data class MoveToPage(val pageIndex: Int) : DragActionTarget()
}

private sealed class DropTargetHighlight {
    data class Grid(val slotIndex: Int, val zone: DropZone) : DropTargetHighlight()
    data class Dock(val dockIndex: Int) : DropTargetHighlight()
    data class Action(val target: DragActionTarget) : DropTargetHighlight()
}

@Composable
fun LauncherHomeScreen(
    state: LauncherUiState,
    macroRuntimeState: MacroRuntimeState,
    viewModel: LauncherViewModel,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val defaultHomeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshDefaultLauncherStatus(showFeedback = true)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshWifiZonePermissions()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val requestDefaultLauncher: () -> Unit = {
        if (LauncherViewModel.isDefaultHomeLauncher(context)) {
            viewModel.openHomeSettings()
        } else {
            val roleIntent = LauncherViewModel.createRequestDefaultHomeIntent(context)
            val launched = if (roleIntent != null) {
                runCatching {
                    defaultHomeLauncher.launch(roleIntent)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
            if (!launched) {
                viewModel.openHomeSettings()
            }
        }
    }

    val pageCount = state.totalPages.coerceAtLeast(1)
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })

    LaunchedEffect(pageCount) {
        if (pagerState.currentPage >= pageCount) {
            pagerState.scrollToPage((pageCount - 1).coerceAtLeast(0))
        }
    }

    // Home launcher predictive back: close modal first, otherwise snap back to page 0 without exiting
    BackHandler {
        if (state.activeModal != ActiveModal.None) {
            viewModel.dismissModal()
        } else if (pagerState.currentPage != 0) {
            scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    // Track root bounds of every visible grid cell, dock slot & drag action bar pill
    val gridBounds = remember { mutableStateMapOf<Int, Rect>() }
    val dockBounds = remember { mutableStateMapOf<Int, Rect>() }
    val actionBounds = remember { mutableStateMapOf<DragActionTarget, Rect>() }
    var rootWidthPx by remember { mutableStateOf(1080f) }
    var activeDrag by remember { mutableStateOf<ActiveDrag?>(null) }

    LaunchedEffect(Unit) {
        viewModel.scrollToPage.collect { targetPage ->
            pagerState.animateScrollToPage(targetPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)))
        }
    }

    val edgeThresholdPx = with(density) { 24.dp.toPx() }
    val dragSlopPx = with(density) { 10.dp.toPx() }

    val draggedSingleAppId: String? = remember(activeDrag, state.gridSlots, state.dockSlots) {
        when (val src = activeDrag?.source) {
            is DragSource.Grid -> (state.gridSlots[src.slotIndex] as? GridEntry.SingleApp)?.appId
            is DragSource.Dock -> state.dockSlots.getOrNull(src.dockIndex)
            null -> null
        }
    }
    val draggedAppCurrentPage: Int? = remember(activeDrag) {
        when (val src = activeDrag?.source) {
            is DragSource.Grid -> src.slotIndex / LauncherSettings.CELLS_PER_PAGE
            else -> null
        }
    }

    // Edge-hold 450ms page switching during drag
    val dragX = activeDrag?.currentPositionInRoot?.x
    val isDragging = activeDrag != null
    LaunchedEffect(isDragging, dragX != null && dragX < edgeThresholdPx, dragX != null && dragX > rootWidthPx - edgeThresholdPx, pagerState.currentPage) {
        val drag = activeDrag ?: return@LaunchedEffect
        val x = drag.currentPositionInRoot.x
        when {
            x < edgeThresholdPx && pagerState.currentPage > 0 -> {
                delay(450L)
                pagerState.animateScrollToPage(pagerState.currentPage - 1)
            }
            x > rootWidthPx - edgeThresholdPx && pagerState.currentPage < state.effectiveGridPages - 1 -> {
                delay(450L)
                pagerState.animateScrollToPage(pagerState.currentPage + 1)
            }
        }
    }

    val currentHighlight: DropTargetHighlight? = run {
        val drag = activeDrag
        if (drag == null || !drag.movedBeyondSlop) {
            null
        } else {
            val pt = drag.currentPositionInRoot

            // Top floating drag-to-choose action pills take priority
            val actionHit = if (draggedSingleAppId != null) {
                actionBounds.entries.firstOrNull { (target, rect) ->
                    val isSamePage = target is DragActionTarget.MoveToPage && target.pageIndex == draggedAppCurrentPage
                    !isSamePage && rect.contains(pt)
                }
            } else null

            if (actionHit != null) {
                DropTargetHighlight.Action(actionHit.key)
            } else {
                // Dock hit test
                val dockHit = dockBounds.entries.firstOrNull { it.value.contains(pt) }
                if (dockHit != null) {
                    DropTargetHighlight.Dock(dockHit.key)
                } else {
                    // Current grid page hit test
                    val pageStart = pagerState.currentPage * LauncherSettings.CELLS_PER_PAGE
                    val pageEnd = pageStart + LauncherSettings.CELLS_PER_PAGE
                    val gridHit = gridBounds.entries.firstOrNull { (slot, rect) ->
                        slot in pageStart until pageEnd && rect.contains(pt)
                    }
                    if (gridHit != null) {
                        val rect = gridHit.value
                        val relX = ((pt.x - rect.left) / rect.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val targetEntry = state.gridSlots[gridHit.key]
                        val isDifferentSlot = when (val src = drag.source) {
                            is DragSource.Grid -> src.slotIndex != gridHit.key
                            is DragSource.Dock -> true
                        }
                        val zone = when {
                            targetEntry == null || !isDifferentSlot -> DropZone.CENTER
                            draggedSingleAppId != null && targetEntry is GridEntry.Folder -> DropZone.CENTER
                            draggedSingleAppId != null -> when {
                                relX < 0.12f -> DropZone.LEFT_SWAP
                                relX > 0.88f -> DropZone.RIGHT_SWAP
                                else -> DropZone.CENTER
                            }
                            relX < 0.25f -> DropZone.LEFT_SWAP
                            relX > 0.75f -> DropZone.RIGHT_SWAP
                            else -> DropZone.CENTER
                        }
                        DropTargetHighlight.Grid(gridHit.key, zone)
                    } else {
                        null
                    }
                }
            }
        }
    }

    val hoveredActionTarget = (currentHighlight as? DropTargetHighlight.Action)?.target
    LaunchedEffect(hoveredActionTarget) {
        if (hoveredActionTarget != null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val hoveredFolderMergeSlot: Int? = run {
        val hl = currentHighlight as? DropTargetHighlight.Grid ?: return@run null
        val drag = activeDrag ?: return@run null
        if (hl.zone != DropZone.CENTER) return@run null
        if (draggedSingleAppId == null) return@run null
        val isDifferent = when (val src = drag.source) {
            is DragSource.Grid -> src.slotIndex != hl.slotIndex
            is DragSource.Dock -> false
        }
        if (isDifferent && state.gridSlots.containsKey(hl.slotIndex)) hl.slotIndex else null
    }
    LaunchedEffect(hoveredFolderMergeSlot) {
        if (hoveredFolderMergeSlot != null) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val settingsAccentActive = state.autoLaunchConfig.enabled ||
        state.sleepMediaConfig.enabled ||
        macroRuntimeState !is MacroRuntimeState.Idle
    val labelSizeSp = LauncherSettings.computeLabelSizeSp(state.settings.iconSizeDp)
    val dockHeightDp = LauncherSettings.computeDockHeightDp(state.settings.iconSizeDp).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords -> rootWidthPx = coords.size.width.toFloat() },
    ) {
        // Dynamic AMOLED + Sky + Weather + Rain backdrop layer
        WeatherBackdrop(
            settings = state.settings,
            weather = state.weather,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // Centered container for foldables / tablets while staying edge-to-edge on phones
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
            ) {
                // ---- Header OR Floating Drag-to-Choose Bar (Pasta Ocultos / Tela 1 / Tela 2 / Tela 3) ----
                Box(modifier = Modifier.fillMaxWidth()) {
                    val showDragBar = draggedSingleAppId != null
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !showDragBar,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(100)),
                    ) {
                        LauncherHeader(
                            weather = state.weather,
                            settingsActive = settingsAccentActive,
                            isDefaultLauncher = state.isDefaultLauncher,
                            onSetDefaultClick = requestDefaultLauncher,
                            onDateLongPress = { viewModel.openModal(ActiveModal.Backdrop) },
                            onWeatherClick = { viewModel.openModal(ActiveModal.Weather) },
                            onSettingsClick = { viewModel.openModal(ActiveModal.Settings) },
                            onOpenHiddenClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.openModal(ActiveModal.HiddenApps(fromSettings = false))
                            },
                        )
                    }
                    // Fade only (no vertical slide) so boundsInRoot() is pixel-accurate from the very first frame
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showDragBar,
                        enter = fadeIn(tween(100)),
                        exit = fadeOut(tween(120)),
                    ) {
                        DragActionBar(
                            currentPageIndex = draggedAppCurrentPage,
                            hoveredTarget = hoveredActionTarget,
                            onTargetBoundsChanged = { target, rect -> actionBounds[target] = rect },
                        )
                    }
                    LaunchedEffect(showDragBar) {
                        if (!showDragBar) actionBounds.clear()
                    }
                }

                // ---- Main Pager (1–3 Grid Pages + Optional Most Used Page) ----
                val swipeUpThresholdPx = with(density) { 72.dp.toPx() }
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(state.effectiveGridPages, activeDrag != null, pagerState.currentPage) {
                            if (activeDrag != null || pagerState.currentPage >= state.effectiveGridPages) {
                                return@pointerInput
                            }
                            var totalDy = 0f
                            var triggered = false
                            detectVerticalDragGestures(
                                onDragStart = {
                                    totalDy = 0f
                                    triggered = false
                                },
                                onDragEnd = {
                                    totalDy = 0f
                                    triggered = false
                                },
                                onDragCancel = {
                                    totalDy = 0f
                                    triggered = false
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    totalDy += dragAmount
                                    if (!triggered && totalDy < -swipeUpThresholdPx) {
                                        triggered = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.openModal(ActiveModal.HiddenApps(fromSettings = false))
                                    }
                                },
                            )
                        },
                ) {
                    val effectiveGridIconDp = LauncherSettings.computeEffectiveGridIconDp(
                        requestedIconSizeDp = state.settings.iconSizeDp,
                        availableGridHeightDp = maxHeight.value - 12f,
                        rows = LauncherSettings.GRID_ROWS,
                    ).dp

                    if (state.isLoadingApps) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            CircularProgressIndicator(color = LauncherOrange, strokeWidth = 2.5.dp)
                        }
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            userScrollEnabled = activeDrag == null,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("launcher_pager"),
                        ) { pageIndex ->
                            if (pageIndex < state.effectiveGridPages) {
                                GridPage(
                                    pageIndex = pageIndex,
                                    gridSlots = state.gridSlots,
                                    appsById = state.appsById,
                                    iconSize = effectiveGridIconDp,
                                    labelSizeSp = labelSizeSp,
                                    activeDrag = activeDrag,
                                    highlight = currentHighlight as? DropTargetHighlight.Grid,
                                    onCellBoundsChanged = { slot, rect -> gridBounds[slot] = rect },
                                    onAppClick = { viewModel.launchApp(it) },
                                    onFolderClick = { viewModel.openModal(ActiveModal.FolderDetail(it)) },
                                    onDragStart = { slot, startPos ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        activeDrag = ActiveDrag(DragSource.Grid(slot), startPos, startPos)
                                    },
                                    onDragMove = { delta ->
                                        activeDrag?.let { cur ->
                                            val next = cur.currentPositionInRoot + delta
                                            val moved = cur.movedBeyondSlop ||
                                                hypot((next.x - cur.startPositionInRoot.x).toDouble(), (next.y - cur.startPositionInRoot.y).toDouble()) > dragSlopPx
                                            activeDrag = cur.copy(currentPositionInRoot = next, movedBeyondSlop = moved)
                                        }
                                    },
                                    onDragEnd = {
                                        val finished = activeDrag
                                        val hl = currentHighlight
                                        activeDrag = null
                                        if (finished != null && finished.source is DragSource.Grid) {
                                            if (!finished.movedBeyondSlop) {
                                                // Long-press and release on same icon opens app menu
                                                val entry = state.gridSlots[finished.source.slotIndex]
                                                if (entry is GridEntry.SingleApp) {
                                                    viewModel.openModal(
                                                        ActiveModal.AppMenu(
                                                            appId = entry.appId,
                                                            fromGridIndex = finished.source.slotIndex,
                                                        ),
                                                    )
                                                }
                                            } else {
                                                when (hl) {
                                                    is DropTargetHighlight.Action -> {
                                                        val appId = (state.gridSlots[finished.source.slotIndex] as? GridEntry.SingleApp)?.appId
                                                        if (appId != null) {
                                                            when (val target = hl.target) {
                                                                DragActionTarget.Hide -> viewModel.hideApp(appId)
                                                                is DragActionTarget.MoveToPage -> viewModel.moveAppToPage(appId, target.pageIndex)
                                                            }
                                                        }
                                                    }
                                                    is DropTargetHighlight.Grid ->
                                                        viewModel.handleGridToGridDrop(finished.source.slotIndex, hl.slotIndex, hl.zone)
                                                    is DropTargetHighlight.Dock ->
                                                        viewModel.handleGridToDockDrop(finished.source.slotIndex, hl.dockIndex)
                                                    null -> Unit
                                                }
                                            }
                                        }
                                    },
                                    onDragCancel = { activeDrag = null },
                                )
                            } else {
                                MostUsedPage(
                                    mostUsedApps = state.mostUsedApps,
                                    onLaunchApp = { viewModel.launchApp(it) },
                                )
                            }
                        }
                    }
                    // Floating page indicator overlay — appears only while switching pages, zero reserved height
                    var showDots by remember { mutableStateOf(false) }
                    var hasObservedFirstPage by remember { mutableStateOf(false) }
                    LaunchedEffect(pagerState.isScrollInProgress, pagerState.currentPage) {
                        if (!hasObservedFirstPage) {
                            hasObservedFirstPage = true
                            if (!pagerState.isScrollInProgress) return@LaunchedEffect
                        }
                        if (pagerState.isScrollInProgress) {
                            showDots = true
                        } else if (showDots) {
                            delay(900L)
                            showDots = false
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = pageCount > 1 && showDots,
                        enter = fadeIn(animationSpec = tween(120)),
                        exit = fadeOut(animationSpec = tween(320)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                            .zIndex(10f),
                    ) {
                        PageDotsIndicator(
                            totalPages = pageCount,
                            currentPage = pagerState.currentPage,
                            hasMostUsedPage = state.showMostUsedPage,
                        )
                    }
                }

                // ---- Translucent 4-slot Dock ----
                LauncherDock(
                    dockSlots = state.dockSlots,
                    appsById = state.appsById,
                    iconSize = state.settings.iconSizeDp.dp,
                    labelSizeSp = labelSizeSp,
                    dockHeight = dockHeightDp,
                    activeDrag = activeDrag,
                    highlight = currentHighlight as? DropTargetHighlight.Dock,
                    onSlotBoundsChanged = { idx, rect -> dockBounds[idx] = rect },
                    onAppClick = { viewModel.launchApp(it) },
                    onDragStart = { idx, startPos ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        activeDrag = ActiveDrag(DragSource.Dock(idx), startPos, startPos)
                    },
                    onDragMove = { delta ->
                        activeDrag?.let { cur ->
                            val next = cur.currentPositionInRoot + delta
                            val moved = cur.movedBeyondSlop ||
                                hypot((next.x - cur.startPositionInRoot.x).toDouble(), (next.y - cur.startPositionInRoot.y).toDouble()) > dragSlopPx
                            activeDrag = cur.copy(currentPositionInRoot = next, movedBeyondSlop = moved)
                        }
                    },
                    onDragEnd = {
                        val finished = activeDrag
                        val hl = currentHighlight
                        activeDrag = null
                        if (finished != null && finished.source is DragSource.Dock) {
                            if (!finished.movedBeyondSlop) {
                                val appId = state.dockSlots.getOrNull(finished.source.dockIndex)
                                if (appId != null) {
                                    viewModel.openModal(
                                        ActiveModal.AppMenu(appId = appId, fromDockSlot = finished.source.dockIndex),
                                    )
                                }
                            } else {
                                when (hl) {
                                    is DropTargetHighlight.Action -> {
                                        val appId = state.dockSlots.getOrNull(finished.source.dockIndex)
                                        if (appId != null) {
                                            when (val target = hl.target) {
                                                DragActionTarget.Hide -> viewModel.hideApp(appId)
                                                is DragActionTarget.MoveToPage -> viewModel.moveAppToPage(appId, target.pageIndex)
                                            }
                                        }
                                    }
                                    is DropTargetHighlight.Dock ->
                                        viewModel.handleDockToDockSwap(finished.source.dockIndex, hl.dockIndex)
                                    is DropTargetHighlight.Grid ->
                                        viewModel.handleDockToGridDrop(finished.source.dockIndex, hl.slotIndex)
                                    null -> {
                                        // Dragged outside dock removes item back to grid
                                        viewModel.removeAppFromDock(finished.source.dockIndex)
                                    }
                                }
                            }
                        }
                    },
                    onDragCancel = { activeDrag = null },
                )
            }
        }

        // ---- Floating Drag Ghost Overlay ----
        activeDrag?.takeIf { it.movedBeyondSlop }?.let { drag ->
            val dragIcon = when (val src = drag.source) {
                is DragSource.Grid -> when (val e = state.gridSlots[src.slotIndex]) {
                    is GridEntry.SingleApp -> state.appsById[e.appId]
                    else -> null
                }
                is DragSource.Dock -> state.dockSlots.getOrNull(src.dockIndex)?.let { state.appsById[it] }
            }
            if (dragIcon != null) {
                Box(
                    modifier = Modifier
                        .zIndex(99f)
                        .offset {
                            IntOffset(
                                x = (drag.currentPositionInRoot.x - 36.dp.toPx()).roundToInt(),
                                y = (drag.currentPositionInRoot.y - 44.dp.toPx()).roundToInt(),
                            )
                        }
                        .alpha(0.92f),
                ) {
                    AppIconImage(app = dragIcon, iconSize = (state.settings.iconSizeDp + 10).dp)
                }
            }
        }
    }

    // ---- Modal Host ----
    when (val modal = state.activeModal) {
        ActiveModal.None -> Unit
        ActiveModal.Settings -> SettingsDialog(
            initialSettings = state.settings,
            highestOccupiedPageIndex = state.highestOccupiedPageIndex,
            hasUsedApps = state.mostUsedApps.isNotEmpty(),
            autoLaunchConfig = state.autoLaunchConfig,
            isAccessibilityEnabled = state.isAccessibilityEnabled,
            isDefaultLauncher = state.isDefaultLauncher,
            wifiZoneConfig = state.wifiZoneConfig,
            sleepMediaConfig = state.sleepMediaConfig,
            macroCount = state.macros.size,
            hiddenAppCount = state.hiddenAppIds.size,
            weather = state.weather,
            onApply = { viewModel.applySettings(it) },
            onSetDefaultLauncher = requestDefaultLauncher,
            onOpenAutoLaunch = { viewModel.openModal(ActiveModal.AutoLaunch) },
            onOpenMacros = { viewModel.openModal(ActiveModal.Macros) },
            onOpenWifiZones = { viewModel.openModal(ActiveModal.WifiZones) },
            onOpenSleepMedia = { viewModel.openModal(ActiveModal.SleepMedia) },
            onOpenWeather = { viewModel.openModal(ActiveModal.Weather) },
            onOpenBackdrop = { viewModel.openModal(ActiveModal.Backdrop) },
            onOpenHiddenApps = { viewModel.openModal(ActiveModal.HiddenApps(fromSettings = true)) },
            onDismiss = { viewModel.dismissModal() },
        )
        ActiveModal.Backdrop -> BackdropSettingsDialog(
            settings = state.settings,
            onChange = { viewModel.updateBackdropSettings(it) },
            onDismiss = { viewModel.dismissModal() },
        )
        ActiveModal.Weather -> WeatherDialog(
            weather = state.weather,
            isRefreshing = state.isRefreshingWeather,
            onRefresh = { viewModel.refreshWeather(showFeedback = true) },
            onOpenBackdrop = { viewModel.openModal(ActiveModal.Backdrop) },
            onDismiss = { viewModel.dismissModal() },
        )
        ActiveModal.AutoLaunch -> AutoLaunchDialog(
            initialConfig = state.autoLaunchConfig,
            allApps = state.allApps,
            onSave = { viewModel.saveAutoLaunch(it) },
            onTest = { viewModel.testAutoLaunch(it) },
            onResetCycle = { viewModel.resetAutoLaunchCycle() },
            onDismiss = { viewModel.dismissModal() },
        )
        ActiveModal.Macros -> MacrosDialog(
            macros = state.macros,
            isAccessibilityEnabled = state.isAccessibilityEnabled,
            onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
            onStartRecording = { viewModel.startMacroRecording(it) },
            onPlayMacro = { viewModel.playMacro(it) },
            onEditMacro = { viewModel.openModal(ActiveModal.MacroEditor(it)) },
            onDeleteMacro = { viewModel.deleteMacro(it) },
            onDismiss = { viewModel.dismissModal() },
        )
        ActiveModal.WifiZones -> WifiZoneDialog(
            config = state.wifiZoneConfig,
            isWifiEnabled = state.isWifiEnabled,
            hasLocationPermission = state.hasLocationPermission,
            statusSummary = state.wifiZoneStatusSummary,
            isSearchingAddress = state.isSearchingAddress,
            isCapturingLocation = state.isCapturingLocation,
            searchResults = state.addressSearchResults,
            onToggleEnabled = { viewModel.toggleWifiZones(it) },
            onToggleMobileData = { viewModel.toggleWifiZoneMobileData(it) },
            onToggleNotify = { viewModel.toggleWifiZoneNotify(it) },
            onRadiusChange = { viewModel.updateWifiZoneRadius(it) },
            onRequestLocationPermission = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            onCaptureCurrentLocation = { label -> viewModel.captureCurrentLocationForZone(label) },
            onSearchAddress = { query -> viewModel.searchWifiZoneAddress(query) },
            onSelectAddressCandidate = { label, candidate ->
                viewModel.addWifiZonePlace(
                    label = label,
                    address = candidate.displayAddress,
                    lat = candidate.latitude,
                    lon = candidate.longitude,
                )
            },
            onClearSearchResults = { viewModel.clearAddressSearchResults() },
            onDeletePlace = { id -> viewModel.removeWifiZonePlace(id) },
            onCheckNow = { viewModel.checkWifiZones(manualFeedback = true) },
            onOpenWifiPanel = { viewModel.openWifiPanel() },
            onDismiss = { viewModel.dismissModal() },
        )
        ActiveModal.SleepMedia -> SleepMediaDialog(
            initialConfig = state.sleepMediaConfig,
            allApps = state.allApps,
            onSave = { viewModel.saveSleepMediaConfig(it) },
            onTestNow = { viewModel.testSleepMedia(it) },
            onDismiss = { viewModel.dismissModal() },
        )
        is ActiveModal.MacroEditor -> MacroEditorDialog(
            macro = modal.macro,
            onSave = {
                viewModel.saveMacro(it)
                viewModel.openModal(ActiveModal.Macros)
            },
            onDismiss = { viewModel.openModal(ActiveModal.Macros) },
        )
        is ActiveModal.FolderDetail -> {
            val folder = state.gridSlots.values
                .filterIsInstance<GridEntry.Folder>()
                .firstOrNull { it.folderId == modal.folderId }
            if (folder != null) {
                FolderDialog(
                    folder = folder,
                    appsById = state.appsById,
                    onRename = { newName -> viewModel.renameFolder(folder.folderId, newName) },
                    onLaunchApp = { appId -> viewModel.launchApp(appId) },
                    onRemoveApp = { appId -> viewModel.removeAppFromFolder(folder.folderId, appId) },
                    onDismiss = { viewModel.dismissModal() },
                )
            } else {
                LaunchedEffect(Unit) { viewModel.dismissModal() }
            }
        }
        is ActiveModal.HiddenApps -> HiddenAppsDialog(
            hiddenApps = state.hiddenApps,
            onLaunchApp = { viewModel.launchApp(it) },
            onUnhide = { viewModel.unhideApp(it) },
            onDismiss = {
                if (modal.fromSettings) {
                    viewModel.openModal(ActiveModal.Settings)
                } else {
                    viewModel.dismissModal()
                }
            },
        )
        is ActiveModal.AppMenu -> {
            val app = state.appsById[modal.appId]
            if (app != null) {
                val dockIndex = state.dockSlots.indexOf(app.id)
                val currentPage = modal.fromGridIndex?.let { it / LauncherSettings.CELLS_PER_PAGE }
                AppMenuDialog(
                    app = app,
                    isInDock = dockIndex >= 0,
                    currentPageIndex = currentPage,
                    onLaunch = { viewModel.launchApp(app.id) },
                    onToggleDock = {
                        if (dockIndex >= 0) viewModel.removeAppFromDock(dockIndex)
                        else viewModel.addAppToDock(app.id)
                    },
                    onHide = { viewModel.hideApp(app.id) },
                    onMoveToPage = { page -> viewModel.moveAppToPage(app.id, page) },
                    onOpenInfo = { viewModel.openAppInfo(app.id) },
                    onDismiss = { viewModel.dismissModal() },
                )
            } else {
                LaunchedEffect(Unit) { viewModel.dismissModal() }
            }
        }
    }
}

@Composable
private fun DragActionBar(
    currentPageIndex: Int?,
    hoveredTarget: DragActionTarget?,
    onTargetBoundsChanged: (DragActionTarget, Rect) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag("drag_action_bar"),
    ) {
        DragActionPill(
            icon = Icons.Outlined.VisibilityOff,
            label = "Ocultar",
            isHovered = hoveredTarget == DragActionTarget.Hide,
            isDisabled = false,
            testTag = "drag_action_hide",
            onBoundsChanged = { onTargetBoundsChanged(DragActionTarget.Hide, it) },
            modifier = Modifier.weight(1.15f),
        )
        for (page in 0 until LauncherSettings.MAX_GRID_PAGES) {
            val target = DragActionTarget.MoveToPage(page)
            val isSame = currentPageIndex == page
            DragActionPill(
                icon = Icons.Outlined.DriveFileMove,
                label = if (isSame) "T${page + 1} atual" else "Tela ${page + 1}",
                isHovered = hoveredTarget == target,
                isDisabled = isSame,
                testTag = "drag_action_page_${page + 1}",
                onBoundsChanged = { onTargetBoundsChanged(target, it) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DragActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isHovered: Boolean,
    isDisabled: Boolean,
    testTag: String,
    onBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            isHovered -> LauncherOrange
            isDisabled -> Color(0x88141418)
            else -> Color(0xE01A1A20)
        },
        label = "action_pill_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isHovered -> Color(0xFF120700)
            isDisabled -> InkTertiary.copy(alpha = 0.55f)
            else -> InkPrimary
        },
        label = "action_pill_fg",
    )
    val borderColor = when {
        isHovered -> LauncherOrange
        isDisabled -> HairlineSubtle
        else -> HairlineOrange
    }

    var lastBounds by remember { mutableStateOf(Rect.Zero) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(62.dp)
            .testTag(testTag)
            .onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                if (b != lastBounds) {
                    lastBounds = b
                    onBoundsChanged(b)
                }
            }
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(if (isHovered) 2.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isHovered) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LauncherHeader(
    weather: WeatherSnapshot?,
    settingsActive: Boolean,
    isDefaultLauncher: Boolean,
    onSetDefaultClick: () -> Unit,
    onDateLongPress: () -> Unit,
    onWeatherClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onOpenHiddenClick: () -> Unit,
) {
    val formattedDate = remember {
        val locale = Locale("pt", "BR")
        val raw = SimpleDateFormat("EEEE, d 'de' MMMM", locale).format(Date())
        raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .testTag("header_date")
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onDateLongPress,
                    ),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .testTag("header_weather_chip")
                    .clip(RoundedCornerShape(50))
                    .background(PillSurfaceTranslucent)
                    .border(1.dp, HairlineSubtle, RoundedCornerShape(50))
                    .clickable(onClick = onWeatherClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                if (weather != null) {
                    Icon(
                        imageVector = WeatherRepository.iconForWmoCode(weather.weatherCode, weather.isDay),
                        contentDescription = stringResource(R.string.weather_content_description),
                        tint = LauncherOrange,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${weather.temperatureC.roundToInt()}°",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = InkPrimary,
                    )
                    Text(
                        text = WeatherRepository.describeWmoCode(weather.weatherCode),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (weather.precipitationMm > 0.0) {
                        Text(
                            text = "· %.1fmm".format(weather.precipitationMm),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = WeatherRainCyan,
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = stringResource(R.string.weather_content_description),
                        tint = InkTertiary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = stringResource(R.string.weather_city_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
            }
        }

        if (!isDefaultLauncher) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("set_default_launcher_button")
                    .clickable(onClick = onSetDefaultClick)
                    .padding(horizontal = 4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(LauncherOrangeContainer)
                        .border(1.dp, HairlineOrange, CircleShape)
                        .padding(horizontal = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Home,
                        contentDescription = stringResource(R.string.default_launcher_content_description),
                        tint = LauncherOrange,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.default_launcher_chip),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LauncherOrange,
                        maxLines = 1,
                    )
                }
            }
        }

        // Settings button (48dp touch target, tap = Ajustes, long-press = Pasta Ocultos)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .testTag("settings_button")
                .clip(CircleShape)
                .combinedClickable(
                    onClick = onSettingsClick,
                    onLongClick = onOpenHiddenClick,
                ),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (settingsActive) LauncherOrangeContainer else PillSurfaceTranslucent)
                    .border(
                        width = 1.dp,
                        color = if (settingsActive) HairlineOrange else HairlineSubtle,
                        shape = CircleShape,
                    ),
            ) {
                Icon(
                    imageVector = if (settingsActive) Icons.Filled.Tune else Icons.Outlined.Tune,
                    contentDescription = stringResource(R.string.settings_content_description),
                    tint = if (settingsActive) LauncherOrange else InkPrimary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun GridPage(
    pageIndex: Int,
    gridSlots: Map<Int, GridEntry>,
    appsById: Map<String, com.example.model.AppItem>,
    iconSize: androidx.compose.ui.unit.Dp,
    labelSizeSp: Float,
    activeDrag: ActiveDrag?,
    highlight: DropTargetHighlight.Grid?,
    onCellBoundsChanged: (Int, Rect) -> Unit,
    onAppClick: (String) -> Unit,
    onFolderClick: (String) -> Unit,
    onDragStart: (Int, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val pageOffset = pageIndex * LauncherSettings.CELLS_PER_PAGE

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        for (row in 0 until LauncherSettings.GRID_ROWS) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                for (col in 0 until LauncherSettings.GRID_COLUMNS) {
                    val slotIndex = pageOffset + row * LauncherSettings.GRID_COLUMNS + col
                    val entry = gridSlots[slotIndex]
                    val isBeingDragged = activeDrag?.source is DragSource.Grid &&
                        activeDrag.source.slotIndex == slotIndex && activeDrag.movedBeyondSlop
                    val isHighlighted = highlight?.slotIndex == slotIndex
                    var cellBounds by remember { mutableStateOf(Rect.Zero) }
                    val latestOnDragStart by rememberUpdatedState(onDragStart)
                    val latestOnDragMove by rememberUpdatedState(onDragMove)
                    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
                    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

                    val isSingleAppSource = (activeDrag?.source as? DragSource.Grid)?.let {
                        gridSlots[it.slotIndex] is GridEntry.SingleApp
                    } == true
                    val isFolderMergeTarget = isHighlighted &&
                        highlight?.zone == DropZone.CENTER &&
                        entry != null &&
                        !isBeingDragged &&
                        isSingleAppSource
                    val targetScale by animateFloatAsState(
                        targetValue = if (isFolderMergeTarget) 1.08f else 1f,
                        animationSpec = spring(stiffness = 500f),
                        label = "folder_target_scale",
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(2.dp)
                            .onGloballyPositioned { coords ->
                                val b = coords.boundsInRoot()
                                if (b != cellBounds) {
                                    cellBounds = b
                                    onCellBoundsChanged(slotIndex, b)
                                }
                            }
                            .graphicsLayer {
                                scaleX = targetScale
                                scaleY = targetScale
                            }
                            .clip(RoundedCornerShape(if (isFolderMergeTarget) 22.dp else 16.dp))
                            .then(
                                if (isHighlighted && highlight != null && !isBeingDragged) {
                                    Modifier
                                        .background(
                                            LauncherOrange.copy(
                                                alpha = when {
                                                    isFolderMergeTarget -> 0.24f
                                                    highlight.zone == DropZone.CENTER -> 0.14f
                                                    else -> 0.08f
                                                },
                                            ),
                                        )
                                        .border(
                                            width = if (isFolderMergeTarget) 2.dp else 1.5.dp,
                                            color = if (highlight.zone == DropZone.CENTER) LauncherOrange else HairlineOrange,
                                            shape = RoundedCornerShape(if (isFolderMergeTarget) 22.dp else 16.dp),
                                        )
                                } else {
                                    Modifier
                                },
                            )
                            .then(
                                if (entry != null) {
                                    Modifier
                                        .clickable {
                                            when (entry) {
                                                is GridEntry.SingleApp -> onAppClick(entry.appId)
                                                is GridEntry.Folder -> onFolderClick(entry.folderId)
                                            }
                                        }
                                        .pointerInput(slotIndex, entry.id) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { localOffset ->
                                                    latestOnDragStart(slotIndex, cellBounds.topLeft + localOffset)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    latestOnDragMove(dragAmount)
                                                },
                                                onDragEnd = { latestOnDragEnd() },
                                                onDragCancel = { latestOnDragCancel() },
                                            )
                                        }
                                } else {
                                    Modifier
                                },
                            )
                            .alpha(if (isBeingDragged) 0.25f else 1f),
                    ) {
                        when (entry) {
                            is GridEntry.SingleApp -> {
                                val app = appsById[entry.appId]
                                if (app != null) {
                                    AppTileContent(app = app, iconSize = iconSize, labelSizeSp = labelSizeSp)
                                }
                            }
                            is GridEntry.Folder -> {
                                FolderTileContent(
                                    folder = entry,
                                    appsById = appsById,
                                    iconSize = iconSize,
                                    labelSizeSp = labelSizeSp,
                                )
                            }
                            null -> Unit
                        }
                        if (isFolderMergeTarget) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 4.dp)
                                    .clip(CircleShape)
                                    .background(LauncherOrange)
                                    .padding(horizontal = 7.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = if (entry is GridEntry.Folder) "+ Pasta" else "Pasta",
                                    color = Color(0xFF120700),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageDotsIndicator(
    totalPages: Int,
    currentPage: Int,
    hasMostUsedPage: Boolean,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xCC111114))
            .border(1.dp, HairlineSubtle, CircleShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        for (i in 0 until totalPages) {
            val active = i == currentPage
            val width by animateDpAsState(
                targetValue = if (active) 18.dp else 6.dp,
                animationSpec = spring(),
                label = "dot_width",
            )
            val color by animateColorAsState(
                targetValue = when {
                    active -> LauncherOrange
                    hasMostUsedPage && i == totalPages - 1 -> InkSecondary.copy(alpha = 0.75f)
                    else -> Color.White.copy(alpha = 0.35f)
                },
                label = "dot_color",
            )
            Box(
                modifier = Modifier
                    .width(width)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun LauncherDock(
    dockSlots: List<String?>,
    appsById: Map<String, com.example.model.AppItem>,
    iconSize: androidx.compose.ui.unit.Dp,
    labelSizeSp: Float,
    dockHeight: androidx.compose.ui.unit.Dp,
    activeDrag: ActiveDrag?,
    highlight: DropTargetHighlight.Dock?,
    onSlotBoundsChanged: (Int, Rect) -> Unit,
    onAppClick: (String) -> Unit,
    onDragStart: (Int, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp)
            .height(dockHeight)
            .clip(RoundedCornerShape(24.dp))
            .background(DockSurfaceTranslucent)
            .border(1.dp, HairlineSubtle, RoundedCornerShape(24.dp))
            .padding(horizontal = 8.dp),
    ) {
        for (idx in 0 until LauncherSettings.DOCK_SLOTS) {
            val appId = dockSlots.getOrNull(idx)
            val app = appId?.let { appsById[it] }
            val isHighlighted = highlight?.dockIndex == idx
            val isBeingDragged = activeDrag?.source is DragSource.Dock &&
                activeDrag.source.dockIndex == idx && activeDrag.movedBeyondSlop
            var slotBounds by remember { mutableStateOf(Rect.Zero) }
            val latestOnDragStart by rememberUpdatedState(onDragStart)
            val latestOnDragMove by rememberUpdatedState(onDragMove)
            val latestOnDragEnd by rememberUpdatedState(onDragEnd)
            val latestOnDragCancel by rememberUpdatedState(onDragCancel)

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 3.dp, vertical = 6.dp)
                    .onGloballyPositioned { coords ->
                        val b = coords.boundsInRoot()
                        if (b != slotBounds) {
                            slotBounds = b
                            onSlotBoundsChanged(idx, b)
                        }
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .then(
                        if (isHighlighted) {
                            Modifier
                                .background(LauncherOrange.copy(alpha = 0.16f))
                                .border(1.5.dp, LauncherOrange, RoundedCornerShape(16.dp))
                        } else {
                            Modifier
                        },
                    )
                    .then(
                        if (app != null) {
                            Modifier
                                .clickable { onAppClick(app.id) }
                                .pointerInput(idx, app.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { localOffset ->
                                            latestOnDragStart(idx, slotBounds.topLeft + localOffset)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            latestOnDragMove(dragAmount)
                                        },
                                        onDragEnd = { latestOnDragEnd() },
                                        onDragCancel = { latestOnDragCancel() },
                                    )
                                }
                        } else {
                            Modifier
                        },
                    )
                    .alpha(if (isBeingDragged) 0.25f else 1f),
            ) {
                if (app != null) {
                    AppTileContent(app = app, iconSize = iconSize, labelSizeSp = labelSizeSp)
                }
            }
        }
    }
}
