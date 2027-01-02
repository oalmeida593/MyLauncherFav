package com.example.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.BackdropTimeMode
import com.example.core.BackdropWeatherMode
import com.example.core.LauncherSettings
import com.example.core.LauncherSettingsData
import com.example.core.SleepMediaConfig
import com.example.core.SleepMediaLogic
import com.example.core.WeatherTime
import com.example.core.WifiZoneConfig
import com.example.model.AutoLaunchConfig
import com.example.model.WeatherSnapshot
import com.example.ui.theme.DialogSurfaceTranslucent
import com.example.ui.theme.HairlineOrange
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LauncherOrange
import com.example.ui.theme.LauncherOrangeContainer
import com.example.ui.theme.OnLauncherOrange
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceGraphite
import kotlin.math.roundToInt

@Composable
fun AmoledDialogCard(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(DialogSurfaceTranslucent)
                .border(1.dp, HairlineSubtle, RoundedCornerShape(26.dp))
                .padding(20.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
fun SettingsDialog(
    initialSettings: LauncherSettingsData,
    highestOccupiedPageIndex: Int,
    hasUsedApps: Boolean,
    autoLaunchConfig: AutoLaunchConfig,
    isAccessibilityEnabled: Boolean,
    isDefaultLauncher: Boolean,
    wifiZoneConfig: WifiZoneConfig,
    sleepMediaConfig: SleepMediaConfig,
    macroCount: Int,
    hiddenAppCount: Int,
    weather: WeatherSnapshot?,
    onApply: (LauncherSettingsData) -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onOpenAutoLaunch: () -> Unit,
    onOpenMacros: () -> Unit,
    onOpenWifiZones: () -> Unit,
    onOpenSleepMedia: () -> Unit,
    onOpenWeather: () -> Unit,
    onOpenBackdrop: () -> Unit,
    onOpenHiddenApps: () -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(initialSettings) { mutableStateOf(initialSettings) }

    val totalPagesNow = LauncherSettings.computeTotalPages(
        configuredGridPages = draft.gridPages,
        highestOccupiedPageIndex = highestOccupiedPageIndex,
        showMostUsedToggle = draft.showMostUsedPage,
        hasUsedApps = hasUsedApps,
    )
    val mostUsedToggleAvailable = draft.gridPages >= 2

    AmoledDialogCard(
        title = "Ajustes",
        subtitle = "Telas, tamanho dos ícones e ferramentas",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToolNavigationRow(
                icon = Icons.Outlined.Home,
                title = stringResource(R.string.default_launcher_title),
                status = stringResource(
                    if (isDefaultLauncher) R.string.default_launcher_active else R.string.default_launcher_inactive,
                ),
                accentActive = isDefaultLauncher,
                testTag = "tool_default_launcher",
                onClick = onSetDefaultLauncher,
            )

            // Section: Telas
            SectionHeader("Telas")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                for (count in 1..3) {
                    val selected = draft.gridPages == count
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("grid_pages_option_$count")
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) LauncherOrangeContainer else SurfaceCarbon)
                            .border(
                                width = 1.dp,
                                color = if (selected) LauncherOrange else HairlineSubtle,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable { draft = draft.copy(gridPages = count) },
                    ) {
                        Text(
                            text = if (count == 1) "1 tela" else "$count telas",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) LauncherOrange else InkSecondary,
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (mostUsedToggleAvailable) 1f else 0.45f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCarbon)
                    .clickable(enabled = mostUsedToggleAvailable) {
                        draft = draft.copy(showMostUsedPage = !draft.showMostUsedPage)
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Checkbox(
                    checked = draft.showMostUsedPage && mostUsedToggleAvailable,
                    enabled = mostUsedToggleAvailable,
                    onCheckedChange = { checked ->
                        draft = draft.copy(showMostUsedPage = checked)
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = LauncherOrange,
                        checkmarkColor = OnLauncherOrange,
                        uncheckedColor = InkTertiary,
                    ),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aplicativos mais usados (lista)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = InkPrimary,
                    )
                    Text(
                        text = when {
                            !mostUsedToggleAvailable -> "Disponível em 2 ou 3 telas"
                            !hasUsedApps -> "Aparece ao abrir ao menos um app"
                            else -> "Página extra após a grade"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkTertiary,
                    )
                }
            }

            Text(
                text = "Total agora: $totalPagesNow ${if (totalPagesNow == 1) "página" else "páginas"}",
                style = MaterialTheme.typography.labelMedium,
                color = LauncherOrange,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            HorizontalDivider(color = HairlineSubtle)

            // Section: Tamanho dos ícones
            SectionHeader("Tamanho dos ícones")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Grade e dock (36–72 dp)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
                Text(
                    text = "${draft.iconSizeDp} dp",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = LauncherOrange,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Slider(
                value = draft.iconSizeDp.toFloat(),
                onValueChange = { raw ->
                    draft = draft.copy(iconSizeDp = LauncherSettings.clampIconSizeDp(raw.roundToInt()))
                },
                valueRange = LauncherSettings.MIN_ICON_SIZE_DP.toFloat()..LauncherSettings.MAX_ICON_SIZE_DP.toFloat(),
                steps = ((LauncherSettings.MAX_ICON_SIZE_DP - LauncherSettings.MIN_ICON_SIZE_DP) / LauncherSettings.ICON_SIZE_STEP_DP) - 1,
                colors = SliderDefaults.colors(
                    thumbColor = LauncherOrange,
                    activeTrackColor = LauncherOrange,
                    inactiveTrackColor = SurfaceGraphite,
                ),
                modifier = Modifier.testTag("icon_size_slider"),
            )

            HorizontalDivider(color = HairlineSubtle)

            // Section: Ferramentas
            SectionHeader("Ferramentas")
            ToolNavigationRow(
                icon = Icons.Outlined.AccessTime,
                title = "Inicialização automática",
                status = if (autoLaunchConfig.enabled) {
                    "Ativa · ${WeatherTime.formatMinutes(autoLaunchConfig.startMinute)}–${WeatherTime.formatMinutes(autoLaunchConfig.endMinute)}"
                } else {
                    "Desativada"
                },
                accentActive = autoLaunchConfig.enabled,
                testTag = "tool_auto_launch",
                onClick = onOpenAutoLaunch,
            )
            ToolNavigationRow(
                icon = Icons.Outlined.TouchApp,
                title = "Macros",
                status = (if (isAccessibilityEnabled) "Serviço ativo" else "Serviço inativo") +
                    " · $macroCount ${if (macroCount == 1) "macro" else "macros"}",
                accentActive = isAccessibilityEnabled,
                testTag = "tool_macros",
                onClick = onOpenMacros,
            )
            ToolNavigationRow(
                icon = Icons.Outlined.Wifi,
                title = "Wi-Fi, dados e bateria",
                status = if (wifiZoneConfig.enabled) {
                    "Ativo · ${wifiZoneConfig.places.size} ${if (wifiZoneConfig.places.size == 1) "local" else "locais"} · ${wifiZoneConfig.theme.label}"
                } else {
                    "Área ${wifiZoneConfig.defaultRadiusMeters} m · Tema ${wifiZoneConfig.theme.label}"
                },
                accentActive = wifiZoneConfig.enabled,
                testTag = "tool_wifi_zones",
                onClick = onOpenWifiZones,
            )
            ToolNavigationRow(
                icon = Icons.Outlined.Bedtime,
                title = "Pausa de mídia",
                status = if (sleepMediaConfig.enabled) {
                    "Todo dia às ${SleepMediaLogic.formatTime(sleepMediaConfig.hour, sleepMediaConfig.minute)}"
                } else {
                    "Desativada · padrão 00:00"
                },
                accentActive = sleepMediaConfig.enabled,
                testTag = "tool_sleep_media",
                onClick = onOpenSleepMedia,
            )
            ToolNavigationRow(
                icon = Icons.Outlined.Cloud,
                title = "Tempo e clima",
                status = weather?.let {
                    "${it.temperatureC.roundToInt()}°C · Araraquara, SP"
                } ?: "Sem cache · toque para atualizar",
                accentActive = false,
                testTag = "tool_weather",
                onClick = onOpenWeather,
            )
            ToolNavigationRow(
                icon = Icons.Outlined.Wallpaper,
                title = "Fundo dinâmico",
                status = if (draft.backdropEnabled) {
                    val parts = mutableListOf<String>()
                    if (draft.backdropTimeMode != BackdropTimeMode.AUTO) parts.add(draft.backdropTimeMode.label)
                    if (draft.backdropWeatherMode != BackdropWeatherMode.AUTO) parts.add(draft.backdropWeatherMode.label)
                    if (parts.isEmpty()) "Ativo · ${draft.backdropIntensityPercent}%"
                    else "${parts.joinToString(" · ")} · ${draft.backdropIntensityPercent}%"
                } else {
                    "Preto AMOLED opaco"
                },
                accentActive = draft.backdropEnabled,
                testTag = "tool_backdrop",
                onClick = onOpenBackdrop,
            )
            ToolNavigationRow(
                icon = Icons.Outlined.VisibilityOff,
                title = "Apps ocultos",
                status = if (hiddenAppCount == 0) {
                    "Deslize p/ cima na tela para abrir"
                } else {
                    "$hiddenAppCount ${if (hiddenAppCount == 1) "app oculto" else "apps ocultos"} · deslize p/ cima"
                },
                accentActive = hiddenAppCount > 0,
                testTag = "tool_hidden_apps",
                onClick = onOpenHiddenApps,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = HairlineSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(
                onClick = {
                    draft = draft.copy(
                        gridPages = LauncherSettings.DEFAULT_GRID_PAGES,
                        showMostUsedPage = LauncherSettings.DEFAULT_SHOW_MOST_USED,
                        iconSizeDp = LauncherSettings.DEFAULT_ICON_SIZE_DP,
                    )
                },
                modifier = Modifier.testTag("settings_restore_default"),
            ) {
                Text(stringResource(R.string.action_restore_default), color = InkSecondary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("settings_cancel"),
                ) {
                    Text(stringResource(R.string.action_cancel), color = InkSecondary)
                }
                Button(
                    onClick = { onApply(draft) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LauncherOrange,
                        contentColor = OnLauncherOrange,
                    ),
                    modifier = Modifier.testTag("settings_apply"),
                ) {
                    Text(stringResource(R.string.action_apply), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun BackdropSettingsDialog(
    settings: LauncherSettingsData,
    onChange: (LauncherSettingsData) -> Unit,
    onDismiss: () -> Unit,
) {
    AmoledDialogCard(
        title = "Fundo dinâmico",
        subtitle = "Céu, clima, temperatura e chuva por cima do papel de parede",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ToggleRow(
                title = "Ativar fundo dinâmico",
                subtitle = "Desligado restaura o preto AMOLED opaco",
                checked = settings.backdropEnabled,
                testTag = "backdrop_toggle_enabled",
                onCheckedChange = { onChange(settings.copy(backdropEnabled = it)) },
            )
            ToggleRow(
                title = "Animar fundo (baixa energia)",
                subtitle = "Pausa sozinho com tela apagada ou economia de bateria; desligado = estático (0% CPU)",
                checked = settings.backdropAnimate,
                enabled = settings.backdropEnabled,
                testTag = "backdrop_toggle_animate",
                onCheckedChange = { onChange(settings.copy(backdropAnimate = it)) },
            )

            // Periodo do ceu selector (Auto / Dia / Tarde / Noite)
            Text(
                text = "Período do céu",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                BackdropTimeMode.entries.forEach { mode ->
                    val selected = settings.backdropTimeMode == mode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .alpha(if (settings.backdropEnabled) 1f else 0.45f)
                            .testTag("backdrop_time_${mode.key}")
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) LauncherOrangeContainer else SurfaceCarbon)
                            .border(
                                width = 1.dp,
                                color = if (selected) LauncherOrange else HairlineSubtle,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable(enabled = settings.backdropEnabled) {
                                onChange(settings.copy(backdropTimeMode = mode))
                            },
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) LauncherOrange else InkSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Clima animado selector (Auto / Sol / Nuvem / Chuva / Forte)
            Text(
                text = "Clima animado",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                BackdropWeatherMode.entries.forEach { mode ->
                    val selected = settings.backdropWeatherMode == mode
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .alpha(if (settings.backdropEnabled) 1f else 0.45f)
                            .testTag("backdrop_weather_${mode.key}")
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) LauncherOrangeContainer else SurfaceCarbon)
                            .border(
                                width = 1.dp,
                                color = if (selected) LauncherOrange else HairlineSubtle,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable(enabled = settings.backdropEnabled) {
                                onChange(settings.copy(backdropWeatherMode = mode))
                            },
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) LauncherOrange else InkSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
            ToggleRow(
                title = "Tingir pelo tempo",
                subtitle = "Nublado, neblina, chuva, neve e trovoada",
                checked = settings.tintByWeather,
                enabled = settings.backdropEnabled,
                testTag = "backdrop_toggle_weather",
                onCheckedChange = { onChange(settings.copy(tintByWeather = it)) },
            )
            ToggleRow(
                title = "Tingir pela temperatura",
                subtitle = "Calor puxa para o laranja; frio, para o azul",
                checked = settings.tintByTemperature,
                enabled = settings.backdropEnabled,
                testTag = "backdrop_toggle_temp",
                onCheckedChange = { onChange(settings.copy(tintByTemperature = it)) },
            )
            ToggleRow(
                title = "Chuva animada",
                subtitle = "Desenha traços quando a precipitação atinge o limiar",
                checked = settings.rainEnabled,
                enabled = settings.backdropEnabled,
                testTag = "backdrop_toggle_rain",
                onCheckedChange = { onChange(settings.copy(rainEnabled = it)) },
            )

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Chuva começa em", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                Text(
                    text = "%.1f mm".format(settings.rainThresholdMm),
                    fontFamily = JetBrainsMonoFontFamily,
                    color = LauncherOrange,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Slider(
                value = settings.rainThresholdMm,
                enabled = settings.backdropEnabled && settings.rainEnabled,
                onValueChange = {
                    onChange(settings.copy(rainThresholdMm = LauncherSettings.clampRainThreshold(it)))
                },
                valueRange = LauncherSettings.MIN_RAIN_THRESHOLD_MM..LauncherSettings.MAX_RAIN_THRESHOLD_MM,
                colors = SliderDefaults.colors(
                    thumbColor = LauncherOrange,
                    activeTrackColor = LauncherOrange,
                    inactiveTrackColor = SurfaceGraphite,
                ),
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Intensidade", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                Text(
                    text = "${settings.backdropIntensityPercent}%",
                    fontFamily = JetBrainsMonoFontFamily,
                    color = LauncherOrange,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Slider(
                value = settings.backdropIntensityPercent.toFloat(),
                enabled = settings.backdropEnabled,
                onValueChange = {
                    onChange(settings.copy(backdropIntensityPercent = LauncherSettings.clampIntensityPercent(it.roundToInt())))
                },
                valueRange = LauncherSettings.MIN_BACKDROP_INTENSITY_PERCENT.toFloat()..LauncherSettings.MAX_BACKDROP_INTENSITY_PERCENT.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = LauncherOrange,
                    activeTrackColor = LauncherOrange,
                    inactiveTrackColor = SurfaceGraphite,
                ),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(
                onClick = {
                    onChange(
                        settings.copy(
                            backdropEnabled = true,
                            tintByWeather = true,
                            tintByTemperature = true,
                            rainEnabled = true,
                            rainThresholdMm = LauncherSettings.DEFAULT_RAIN_THRESHOLD_MM,
                            backdropIntensityPercent = LauncherSettings.DEFAULT_BACKDROP_INTENSITY_PERCENT,
                            backdropTimeMode = BackdropTimeMode.AUTO,
                            backdropWeatherMode = BackdropWeatherMode.AUTO,
                            backdropAnimate = true,
                        ),
                    )
                },
            ) {
                Text("Padrão", color = InkSecondary)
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

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = InkTertiary,
        modifier = Modifier.padding(horizontal = 2.dp),
    )
}

@Composable
private fun ToolNavigationRow(
    icon: ImageVector,
    title: String,
    status: String,
    accentActive: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCarbon)
            .border(1.dp, if (accentActive) HairlineOrange else HairlineSubtle, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (accentActive) LauncherOrangeContainer else SurfaceGraphite),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accentActive) LauncherOrange else InkSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = InkPrimary)
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = if (accentActive) StatusActiveGreen else InkTertiary,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = InkTertiary,
        )
    }
}

@Composable
internal fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    testTag: String = "",
    accentColor: Color = LauncherOrange,
    onAccentColor: Color = OnLauncherOrange,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCarbon)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = InkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = InkTertiary)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = onAccentColor,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = InkSecondary,
                uncheckedTrackColor = SurfaceGraphite,
            ),
        )
    }
}
