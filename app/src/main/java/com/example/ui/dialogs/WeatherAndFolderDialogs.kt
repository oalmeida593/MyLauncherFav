package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.WeatherTime
import com.example.data.WeatherRepository
import com.example.model.AppItem
import com.example.model.GridEntry
import com.example.model.WeatherSnapshot
import com.example.ui.components.AppIconImage
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LauncherOrange
import com.example.ui.theme.OnLauncherOrange
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.WeatherRainCyan
import kotlin.math.roundToInt

@Composable
fun WeatherDialog(
    weather: WeatherSnapshot?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenBackdrop: () -> Unit,
    onDismiss: () -> Unit,
) {
    AmoledDialogCard(
        title = "Tempo e clima",
        subtitle = stringResource(R.string.weather_city_label) + " · Open-Meteo",
        onDismiss = onDismiss,
    ) {
        if (weather == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isRefreshing) {
                        CircularProgressIndicator(color = LauncherOrange)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Buscando previsão...", color = InkSecondary)
                    } else {
                        Text(
                            text = stringResource(R.string.weather_offline_notice),
                            color = InkSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Hero current temperature
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceCarbon)
                        .border(1.dp, HairlineSubtle, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                ) {
                    Icon(
                        imageVector = WeatherRepository.iconForWmoCode(weather.weatherCode, weather.isDay),
                        contentDescription = null,
                        tint = LauncherOrange,
                        modifier = Modifier.size(44.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${weather.temperatureC.roundToInt()}°C",
                            style = MaterialTheme.typography.displaySmall,
                            color = InkPrimary,
                        )
                        Text(
                            text = WeatherRepository.describeWmoCode(weather.weatherCode),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "↑ ${WeatherTime.formatShortHour(weather.sunriseIso)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "↓ ${WeatherTime.formatShortHour(weather.sunsetIso)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = InkTertiary,
                        )
                    }
                }

                // Current metrics grid
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    WeatherMetricPill("Sensação", "${weather.apparentTemperatureC.roundToInt()}°", Modifier.weight(1f))
                    WeatherMetricPill("Chuva agora", "%.1f mm".format(weather.precipitationMm), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    WeatherMetricPill("Umidade", "${weather.humidityPercent}%", Modifier.weight(1f))
                    WeatherMetricPill("Vento", "${weather.windSpeedKmh.roundToInt()} km/h", Modifier.weight(1f))
                }

                if (weather.daily.isNotEmpty()) {
                    HorizontalDivider(color = HairlineSubtle)
                    Text(
                        text = "PRÓXIMOS ${weather.daily.size} DIAS",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkTertiary,
                    )
                    weather.daily.forEach { day ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceCarbon)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = day.dateIso.takeLast(5).split('-').reversed().joinToString("/"),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary,
                                modifier = Modifier.width(48.dp),
                            )
                            Icon(
                                imageVector = WeatherRepository.iconForWmoCode(day.weatherCode, true),
                                contentDescription = null,
                                tint = if (day.precipitationProbMax >= 50) WeatherRainCyan else LauncherOrange,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${day.precipitationProbMax}%",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = WeatherRainCyan,
                                modifier = Modifier.width(40.dp),
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "${day.tempMinC.roundToInt()}° / ${day.tempMaxC.roundToInt()}°",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(onClick = onOpenBackdrop, modifier = Modifier.testTag("weather_open_backdrop")) {
                Icon(Icons.Outlined.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp), tint = LauncherOrange)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Fundo", color = LauncherOrange)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    modifier = Modifier.testTag("weather_refresh"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = InkSecondary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isRefreshing) "..." else "Atualizar", color = InkSecondary)
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LauncherOrange,
                        contentColor = OnLauncherOrange,
                    ),
                ) {
                    Text(stringResource(R.string.action_close), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun WeatherMetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCarbon)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = InkTertiary)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleMedium,
            color = InkPrimary,
        )
    }
}

@Composable
fun FolderDialog(
    folder: GridEntry.Folder,
    appsById: Map<String, AppItem>,
    onRename: (String) -> Unit,
    onLaunchApp: (String) -> Unit,
    onRemoveApp: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var nameDraft by remember(folder.folderId, folder.name) { mutableStateOf(folder.name) }
    var isEditing by remember(folder.folderId) { mutableStateOf(false) }
    val memberApps = folder.appIds.mapNotNull { appsById[it] }

    AmoledDialogCard(
        title = if (isEditing) "Organizar pasta" else nameDraft.ifBlank { "Pasta" },
        subtitle = if (isEditing) {
            "Toque no X para remover · menos de 2 dissolve a pasta"
        } else {
            "${memberApps.size} aplicativos · segure ou toque em Organizar para editar"
        },
        onDismiss = {
            if (nameDraft != folder.name) onRename(nameDraft)
            onDismiss()
        },
    ) {
        if (isEditing) {
            OutlinedTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it },
                singleLine = true,
                label = { Text("Nome da pasta") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LauncherOrange,
                    unfocusedBorderColor = HairlineSubtle,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                    focusedLabelColor = LauncherOrange,
                    unfocusedLabelColor = InkTertiary,
                    cursorColor = LauncherOrange,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("folder_name_input"),
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
        ) {
            items(memberApps, key = { it.id }) { app ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceCarbon)
                        .border(
                            width = 1.dp,
                            color = if (isEditing) LauncherOrange.copy(alpha = 0.45f) else HairlineSubtle,
                            shape = RoundedCornerShape(16.dp),
                        )
                        .combinedClickable(
                            onClick = {
                                if (!isEditing) {
                                    if (nameDraft != folder.name) onRename(nameDraft)
                                    onDismiss()
                                    onLaunchApp(app.id)
                                }
                            },
                            onLongClick = {
                                if (!isEditing) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    isEditing = true
                                }
                            },
                        )
                        .padding(top = 14.dp, bottom = 10.dp, start = 6.dp, end = 6.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        AppIconImage(app = app, iconSize = 48.dp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = app.displayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkPrimary,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (isEditing) {
                        IconButton(
                            onClick = { onRemoveApp(app.id) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .testTag("folder_remove_${app.packageName}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(LauncherOrange),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Remover da pasta",
                                    tint = OnLauncherOrange,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(
                onClick = {
                    if (isEditing && nameDraft != folder.name) {
                        onRename(nameDraft)
                    }
                    isEditing = !isEditing
                },
                modifier = Modifier.testTag("folder_toggle_edit"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = LauncherOrange,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isEditing) "Concluir" else "Organizar",
                    color = LauncherOrange,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Button(
                onClick = {
                    if (nameDraft != folder.name) onRename(nameDraft)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LauncherOrange,
                    contentColor = OnLauncherOrange,
                ),
            ) {
                Text(stringResource(R.string.action_close), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun AppMenuDialog(
    app: AppItem,
    isInDock: Boolean,
    currentPageIndex: Int?,
    onLaunch: () -> Unit,
    onToggleDock: () -> Unit,
    onHide: () -> Unit,
    onMoveToPage: (Int) -> Unit,
    onOpenInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    AmoledDialogCard(
        title = app.displayLabel,
        subtitle = if (app.isDisguisedAlias) "Alias de exibição ativo" else app.packageName,
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MenuActionRow(
                icon = Icons.AutoMirrored.Outlined.OpenInNew,
                label = "Abrir aplicativo",
                testTag = "app_menu_open",
                onClick = {
                    onDismiss()
                    onLaunch()
                },
            )
            // Move to screen pills
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCarbon)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Mover para tela",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    for (page in 0 until 3) {
                        val isCurrent = currentPageIndex == page
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("app_menu_move_page_${page + 1}")
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) SurfaceGraphite else androidx.compose.ui.graphics.Color(0xFF2B1706))
                                .border(
                                    width = 1.dp,
                                    color = if (isCurrent) HairlineSubtle else LauncherOrange.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable(enabled = !isCurrent) { onMoveToPage(page) },
                        ) {
                            Text(
                                text = if (isCurrent) "T${page + 1} (atual)" else "Tela ${page + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isCurrent) InkTertiary else LauncherOrange,
                            )
                        }
                    }
                }
            }
            MenuActionRow(
                icon = Icons.Outlined.VisibilityOff,
                label = "Ocultar aplicativo",
                testTag = "app_menu_hide",
                onClick = onHide,
            )
            MenuActionRow(
                icon = if (isInDock) Icons.Outlined.RemoveCircleOutline else Icons.Outlined.AddCircleOutline,
                label = if (isInDock) "Remover do dock" else "Adicionar ao dock",
                testTag = "app_menu_toggle_dock",
                onClick = onToggleDock,
            )
            MenuActionRow(
                icon = Icons.Outlined.Info,
                label = "Informações do app",
                testTag = "app_menu_info",
                onClick = {
                    onDismiss()
                    onOpenInfo()
                },
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = InkSecondary)
            }
        }
    }
}

@Composable
fun HiddenAppsDialog(
    hiddenApps: List<AppItem>,
    onLaunchApp: (String) -> Unit,
    onUnhide: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AmoledDialogCard(
        title = "Pasta Ocultos",
        subtitle = if (hiddenApps.isEmpty()) {
            "Deslize para cima na tela ou segure em Ajustes"
        } else {
            "${hiddenApps.size} app(s) · toque para abrir ou no ícone do olho para mostrar"
        },
        onDismiss = onDismiss,
    ) {
        if (hiddenApps.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp, horizontal = 12.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = LauncherOrange.copy(alpha = 0.7f),
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Nenhum aplicativo ocultado.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Arraste um ícone até \"Ocultar\" no topo.\nPara abrir esta pasta: deslize para cima na tela inicial ou segure no botão Ajustes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkTertiary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                items(hiddenApps, key = { it.id }) { app ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceCarbon)
                            .border(1.dp, HairlineSubtle, RoundedCornerShape(16.dp))
                            .clickable {
                                onDismiss()
                                onLaunchApp(app.id)
                            }
                            .padding(top = 14.dp, bottom = 10.dp, start = 6.dp, end = 6.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AppIconImage(app = app, iconSize = 48.dp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = app.displayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = InkPrimary,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                            )
                        }
                        IconButton(
                            onClick = { onUnhide(app.id) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .testTag("unhide_${app.packageName}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(SurfaceGraphite),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Visibility,
                                    contentDescription = "Mostrar na tela inicial",
                                    tint = LauncherOrange,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LauncherOrange,
                    contentColor = OnLauncherOrange,
                ),
            ) {
                Text(stringResource(R.string.action_close), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCarbon)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = LauncherOrange, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = InkPrimary)
    }
}
