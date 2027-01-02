package com.example.ui.dialogs

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.AddressCandidate
import com.example.core.StatusBarIconStyle
import com.example.core.WifiZoneConfig
import com.example.core.WifiZoneLogic
import com.example.core.WifiZonePlace
import com.example.core.WifiZoneTheme
import com.example.data.BatterySnapshot
import com.example.data.BatteryStatusReader
import com.example.ui.theme.BatteryGoodContainer
import com.example.ui.theme.BatteryLowContainer
import com.example.ui.theme.BatteryLowRed
import com.example.ui.theme.BatteryMidAmber
import com.example.ui.theme.BatteryMidContainer
import com.example.ui.theme.HairlineOrange
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LauncherOrange
import com.example.ui.theme.LauncherOrangeContainer
import com.example.ui.theme.MobileDataCyanAccent
import com.example.ui.theme.MobileDataCyanContainer
import com.example.ui.theme.MobileDataWarmAccent
import com.example.ui.theme.MobileDataWarmContainer
import com.example.ui.theme.OnLauncherOrange
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.WifiAmberGlow
import com.example.ui.theme.WifiCyanAccent
import com.example.ui.theme.WifiCyanBorder
import com.example.ui.theme.WifiCyanContainer
import com.example.ui.theme.WifiCyanGlow
import com.example.ui.theme.WifiCyanOnAccent
import com.example.ui.theme.WifiEmeraldAccent
import com.example.ui.theme.WifiEmeraldBorder
import com.example.ui.theme.WifiEmeraldContainer
import com.example.ui.theme.WifiEmeraldGlow
import com.example.ui.theme.WifiEmeraldOnAccent
import com.example.ui.theme.WifiVioletAccent
import com.example.ui.theme.WifiVioletBorder
import com.example.ui.theme.WifiVioletContainer
import com.example.ui.theme.WifiVioletGlow
import com.example.ui.theme.WifiVioletOnAccent
import kotlin.math.roundToInt

private data class ConnectivityPalette(
    val accent: Color,
    val container: Color,
    val border: Color,
    val glow: Color,
    val onAccent: Color,
    val mobileAccent: Color,
    val mobileContainer: Color,
)

private fun paletteFor(theme: WifiZoneTheme): ConnectivityPalette = when (theme) {
    WifiZoneTheme.CYAN -> ConnectivityPalette(
        accent = WifiCyanAccent,
        container = WifiCyanContainer,
        border = WifiCyanBorder,
        glow = WifiCyanGlow,
        onAccent = WifiCyanOnAccent,
        mobileAccent = MobileDataWarmAccent,
        mobileContainer = MobileDataWarmContainer,
    )
    WifiZoneTheme.EMERALD -> ConnectivityPalette(
        accent = WifiEmeraldAccent,
        container = WifiEmeraldContainer,
        border = WifiEmeraldBorder,
        glow = WifiEmeraldGlow,
        onAccent = WifiEmeraldOnAccent,
        mobileAccent = MobileDataCyanAccent,
        mobileContainer = MobileDataCyanContainer,
    )
    WifiZoneTheme.VIOLET -> ConnectivityPalette(
        accent = WifiVioletAccent,
        container = WifiVioletContainer,
        border = WifiVioletBorder,
        glow = WifiVioletGlow,
        onAccent = WifiVioletOnAccent,
        mobileAccent = MobileDataCyanAccent,
        mobileContainer = MobileDataCyanContainer,
    )
    WifiZoneTheme.AMBER -> ConnectivityPalette(
        accent = LauncherOrange,
        container = LauncherOrangeContainer,
        border = HairlineOrange,
        glow = WifiAmberGlow,
        onAccent = OnLauncherOrange,
        mobileAccent = WifiCyanAccent,
        mobileContainer = WifiCyanContainer,
    )
}

@Composable
fun WifiZoneDialog(
    config: WifiZoneConfig,
    isWifiEnabled: Boolean,
    hasLocationPermission: Boolean,
    statusSummary: String,
    isSearchingAddress: Boolean,
    isCapturingLocation: Boolean,
    searchResults: List<AddressCandidate>,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleMobileData: (Boolean) -> Unit,
    onToggleNotify: (Boolean) -> Unit,
    onRadiusChange: (Int) -> Unit,
    onThemeChange: (WifiZoneTheme) -> Unit,
    customStatusBarEnabled: Boolean,
    statusBarStyle: StatusBarIconStyle,
    onToggleCustomStatusBar: (Boolean) -> Unit,
    onStatusBarStyleChange: (StatusBarIconStyle) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onCaptureCurrentLocation: (String) -> Unit,
    onSearchAddress: (String) -> Unit,
    onSelectAddressCandidate: (label: String, candidate: AddressCandidate) -> Unit,
    onClearSearchResults: () -> Unit,
    onDeletePlace: (String) -> Unit,
    onCheckNow: () -> Unit,
    onOpenWifiPanel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    // One-shot sticky broadcast read when dialog opens (zero polling, zero battery impact)
    val battery = remember { BatteryStatusReader.readSnapshot(context) }
    val palette = remember(config.theme) { paletteFor(config.theme) }

    var placeLabel by remember { mutableStateOf("Casa") }
    var addressQuery by remember { mutableStateOf("") }

    AmoledDialogCard(
        title = "Wi-Fi, dados e bateria",
        subtitle = "Em casa: Wi-Fi ON / dados OFF · fora: inverso (${config.defaultRadiusMeters} m)",
        onDismiss = {
            onClearSearchResults()
            onDismiss()
        },
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Theme Selector Bar
            ThemeSelectorRow(
                selectedTheme = config.theme,
                onSelect = onThemeChange,
            )

            // 3-Column Live Bento Cards: Wi-Fi | Dados | Bateria
            StatusBentoRow(
                isWifiEnabled = isWifiEnabled,
                manageMobileData = config.manageMobileData,
                isInsideHome = config.lastInsideState == true,
                battery = battery,
                palette = palette,
                onOpenInternetPanel = onOpenWifiPanel,
            )

            // Custom Themed Status Bar Section (Wi-Fi / Cellular / Battery icons on home screen)
            StatusBarCustomizationSection(
                enabled = customStatusBarEnabled,
                selectedStyle = statusBarStyle,
                palette = palette,
                onToggleEnabled = onToggleCustomStatusBar,
                onSelectStyle = onStatusBarStyleChange,
            )

            // Hero Geofence Card with static radar rings (zero animation, zero CPU)
            GeofenceHeroBanner(
                config = config,
                statusSummary = statusSummary,
                palette = palette,
            )

            // Honest Android 10+ behavior notice
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Text(
                    text = "No Android 10+ (incluindo Samsung A26), apps não podem ligar/desligar Wi-Fi ou dados móveis sozinhos. Ao entrar ou sair da área de ${config.defaultRadiusMeters} m, o launcher abre o painel único de Internet (Wi-Fi + Dados móveis) para alternar com 1 toque.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkTertiary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCarbon.copy(alpha = 0.7f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }

            ToggleRow(
                title = "Ativar controle por local",
                subtitle = "Verifica entre 07:00 e 17:00 (a cada 2 h ao abrir a tela)",
                checked = config.enabled,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                testTag = "wifi_zone_toggle_enabled",
                onCheckedChange = { enable ->
                    if (enable && !hasLocationPermission) {
                        onRequestLocationPermission()
                    }
                    onToggleEnabled(enable)
                },
            )

            ToggleRow(
                title = "Incluir dados móveis",
                subtitle = "Em casa: desativar dados · fora: ativar dados",
                checked = config.manageMobileData,
                enabled = config.enabled,
                accentColor = palette.mobileAccent,
                onAccentColor = palette.onAccent,
                testTag = "wifi_zone_toggle_mobile_data",
                onCheckedChange = onToggleMobileData,
            )

            ToggleRow(
                title = "Notificar ao entrar/sair",
                subtitle = "Envia alerta rápido para abrir o painel Wi-Fi / Dados",
                checked = config.notifyOnTransition,
                enabled = config.enabled,
                accentColor = palette.accent,
                onAccentColor = palette.onAccent,
                testTag = "wifi_zone_toggle_notify",
                onCheckedChange = onToggleNotify,
            )

            if (!hasLocationPermission) {
                Button(
                    onClick = onRequestLocationPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.container,
                        contentColor = palette.accent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wifi_zone_grant_location"),
                ) {
                    Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Permitir localização", fontWeight = FontWeight.SemiBold)
                }
            }

            // Radius Slider (default 500 m)
            Column(modifier = Modifier.alpha(if (config.enabled) 1f else 0.7f)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Raio da área", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                    Text(
                        text = if (config.defaultRadiusMeters < 1000) {
                            "${config.defaultRadiusMeters} m"
                        } else {
                            "%.1f km".format(config.defaultRadiusMeters / 1000.0).replace('.', ',')
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Slider(
                    value = config.defaultRadiusMeters.toFloat(),
                    onValueChange = { raw ->
                        onRadiusChange(WifiZoneLogic.clampRadiusMeters(raw.roundToInt()))
                    },
                    valueRange = WifiZoneLogic.MIN_RADIUS_METERS.toFloat()..WifiZoneLogic.MAX_RADIUS_METERS.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = SurfaceGraphite,
                    ),
                    modifier = Modifier.testTag("wifi_zone_radius_slider"),
                )
            }

            HorizontalDivider(color = HairlineSubtle)

            // Add Address Section + Quick Preset Chips
            Text(
                text = "ADICIONAR ENDEREÇO",
                style = MaterialTheme.typography.labelMedium,
                color = InkTertiary,
            )

            QuickPlaceChips(
                selectedLabel = placeLabel,
                palette = palette,
                onSelect = { placeLabel = it },
            )

            OutlinedTextField(
                value = placeLabel,
                onValueChange = { placeLabel = it },
                singleLine = true,
                label = { Text("Nome do local") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = HairlineSubtle,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                    focusedLabelColor = palette.accent,
                    unfocusedLabelColor = InkTertiary,
                    cursorColor = palette.accent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wifi_zone_label_input"),
            )

            Button(
                onClick = { onCaptureCurrentLocation(placeLabel.trim().ifBlank { "Casa" }) },
                enabled = !isCapturingLocation,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.container,
                    contentColor = palette.accent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.border, RoundedCornerShape(50))
                    .testTag("wifi_zone_use_current"),
            ) {
                if (isCapturingLocation) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isCapturingLocation) "Obtendo localização..." else "Usar localização atual",
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = addressQuery,
                    onValueChange = { addressQuery = it },
                    singleLine = true,
                    label = { Text("Buscar endereço ou rua") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = HairlineSubtle,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        focusedLabelColor = palette.accent,
                        unfocusedLabelColor = InkTertiary,
                        cursorColor = palette.accent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wifi_zone_address_input"),
                )
                IconButton(
                    onClick = { onSearchAddress(addressQuery) },
                    enabled = addressQuery.trim().length >= 3 && !isSearchingAddress,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.container)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .testTag("wifi_zone_search_button"),
                ) {
                    if (isSearchingAddress) {
                        CircularProgressIndicator(
                            color = palette.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Buscar endereço",
                            tint = palette.accent,
                        )
                    }
                }
            }

            if (searchResults.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Toque para salvar:",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accent,
                    )
                    searchResults.forEach { candidate ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.glow)
                                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectAddressCandidate(placeLabel.trim().ifBlank { "Casa" }, candidate)
                                    addressQuery = ""
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddLocationAlt,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = candidate.displayAddress,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = HairlineSubtle)

            Text(
                text = "ENDEREÇOS SALVOS (${config.places.size})",
                style = MaterialTheme.typography.labelMedium,
                color = InkTertiary,
            )

            if (config.places.isEmpty()) {
                Text(
                    text = "Nenhum endereço salvo ainda. Use a localização atual ou busque uma rua acima.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkTertiary,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            } else {
                config.places.forEach { place ->
                    SavedPlaceRow(
                        place = place,
                        palette = palette,
                        onDelete = { onDeletePlace(place.id) },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = HairlineSubtle)
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onCheckNow,
                    modifier = Modifier.testTag("wifi_zone_check_now"),
                ) {
                    Text("Verificar", color = InkSecondary)
                }
                TextButton(
                    onClick = onOpenWifiPanel,
                    modifier = Modifier.testTag("wifi_zone_open_panel"),
                ) {
                    Text(
                        text = if (config.manageMobileData) "Wi-Fi / Dados" else "Painel Wi-Fi",
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Button(
                onClick = {
                    onClearSearchResults()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
            ) {
                Text(stringResource(R.string.action_close), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ThemeSelectorRow(
    selectedTheme: WifiZoneTheme,
    onSelect: (WifiZoneTheme) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        WifiZoneTheme.entries.forEach { theme ->
            val p = paletteFor(theme)
            val selected = selectedTheme == theme
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("wifi_theme_${theme.key}")
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) p.container else SurfaceCarbon)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) p.accent else HairlineSubtle,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .clickable { onSelect(theme) }
                    .padding(horizontal = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(p.accent),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = theme.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) p.accent else InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StatusBarCustomizationSection(
    enabled: Boolean,
    selectedStyle: StatusBarIconStyle,
    palette: ConnectivityPalette,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectStyle: (StatusBarIconStyle) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCarbon)
            .border(1.dp, if (enabled) palette.border else HairlineSubtle, RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        ToggleRow(
            title = "Barra de status personalizada",
            subtitle = "Estiliza Wi-Fi, dados e bateria na tela inicial",
            checked = enabled,
            accentColor = palette.accent,
            onAccentColor = palette.onAccent,
            testTag = "status_bar_toggle_custom",
            onCheckedChange = onToggleEnabled,
        )

        if (enabled) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                StatusBarIconStyle.entries.forEach { style ->
                    val selected = selectedStyle == style
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("status_bar_style_${style.key}")
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) palette.container else SurfaceGraphite.copy(alpha = 0.45f))
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.accent else HairlineSubtle,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onSelectStyle(style) }
                            .padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) palette.accent else InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Text(
            text = "O Android/Samsung não permite que launchers alterem os ícones reais do sistema (isso só funciona com Good Lock/Theme Park ou root). Por isso, esta barra substitui os ícones brancos na tela inicial — deslize do topo para baixo para ver a barra e notificações reais.",
            style = MaterialTheme.typography.bodySmall,
            color = InkTertiary,
        )
    }
}

@Composable
private fun StatusBentoRow(
    isWifiEnabled: Boolean,
    manageMobileData: Boolean,
    isInsideHome: Boolean,
    battery: BatterySnapshot,
    palette: ConnectivityPalette,
    onOpenInternetPanel: () -> Unit,
) {
    val batteryColor = when {
        battery.isCharging -> StatusActiveGreen
        battery.levelPercent <= 20 -> BatteryLowRed
        battery.levelPercent <= 45 -> BatteryMidAmber
        else -> StatusActiveGreen
    }
    val batteryContainer = when {
        battery.isCharging -> BatteryGoodContainer
        battery.levelPercent <= 20 -> BatteryLowContainer
        battery.levelPercent <= 45 -> BatteryMidContainer
        else -> BatteryGoodContainer
    }
    val batteryIcon = when {
        battery.isCharging -> Icons.Outlined.BatteryChargingFull
        battery.levelPercent <= 20 -> Icons.Outlined.BatteryAlert
        battery.levelPercent >= 80 -> Icons.Outlined.BatteryFull
        else -> Icons.Outlined.BatteryStd
    }
    val batterySubtitle = when {
        battery.isCharging -> "Carregando"
        battery.isPowerSave -> "Economia"
        battery.temperatureC != null -> "${battery.temperatureC.roundToInt()}°C"
        else -> "Normal"
    }

    val mobileStatus = when {
        !manageMobileData -> "Manual"
        isInsideHome -> "Em pausa"
        else -> "Pronto"
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Wi-Fi Card
        BentoStatusCard(
            icon = if (isWifiEnabled) Icons.Outlined.Wifi else Icons.Outlined.WifiOff,
            title = "Wi-Fi",
            value = if (isWifiEnabled) "ON" else "OFF",
            subtitle = if (isWifiEnabled) "Ativo" else "Inativo",
            accent = if (isWifiEnabled) palette.accent else InkTertiary,
            containerBg = if (isWifiEnabled) palette.container else SurfaceCarbon,
            borderColor = if (isWifiEnabled) palette.border else HairlineSubtle,
            onClick = onOpenInternetPanel,
            modifier = Modifier.weight(1f),
        )

        // Dados Móveis Card
        BentoStatusCard(
            icon = Icons.Outlined.SignalCellularAlt,
            title = "Dados",
            value = if (manageMobileData) "AUTO" else "OFF",
            subtitle = mobileStatus,
            accent = if (manageMobileData) palette.mobileAccent else InkTertiary,
            containerBg = if (manageMobileData) palette.mobileContainer else SurfaceCarbon,
            borderColor = if (manageMobileData) palette.mobileAccent.copy(alpha = 0.4f) else HairlineSubtle,
            onClick = onOpenInternetPanel,
            modifier = Modifier.weight(1f),
        )

        // Bateria Card (with mini level bar)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(batteryContainer, SurfaceCarbon),
                    ),
                )
                .border(1.dp, batteryColor.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
                .padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(batteryColor.copy(alpha = 0.16f)),
            ) {
                Icon(
                    imageVector = batteryIcon,
                    contentDescription = "Bateria",
                    tint = batteryColor,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${battery.levelPercent}%",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = InkPrimary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SurfaceGraphite),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((battery.levelPercent / 100f).coerceIn(0.04f, 1f))
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(batteryColor),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = batterySubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = batteryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BentoStatusCard(
    icon: ImageVector,
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    containerBg: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(containerBg, SurfaceCarbon),
                ),
            )
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = InkPrimary,
            maxLines = 1,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = InkTertiary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GeofenceHeroBanner(
    config: WifiZoneConfig,
    statusSummary: String,
    palette: ConnectivityPalette,
) {
    val inside = config.lastInsideState == true
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(palette.glow, SurfaceCarbon),
                ),
            )
            .border(
                width = 1.dp,
                color = if (config.enabled) palette.border else HairlineSubtle,
                shape = RoundedCornerShape(18.dp),
            ),
    ) {
        // Static concentric radar rings (zero animation, zero CPU)
        Canvas(
            modifier = Modifier
                .matchParentSize(),
        ) {
            val center = Offset(size.width * 0.88f, size.height * 0.50f)
            val ringColor = palette.accent.copy(alpha = if (config.enabled) 0.18f else 0.08f)
            drawCircle(color = ringColor, radius = size.height * 0.32f, center = center, style = Stroke(width = 1.4f))
            drawCircle(color = ringColor, radius = size.height * 0.60f, center = center, style = Stroke(width = 1.2f))
            drawCircle(color = ringColor, radius = size.height * 0.88f, center = center, style = Stroke(width = 1.0f))
            drawCircle(color = palette.accent.copy(alpha = 0.55f), radius = 4.dp.toPx(), center = center)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(palette.container),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (config.enabled) "Monitoramento inteligente" else "Monitoramento pausado",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary,
                )
                Text(
                    text = statusSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (inside) StatusActiveGreen else palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QuickPlaceChips(
    selectedLabel: String,
    palette: ConnectivityPalette,
    onSelect: (String) -> Unit,
) {
    val presets = listOf(
        "Casa" to Icons.Outlined.Home,
        "Trabalho" to Icons.Outlined.WorkOutline,
        "Academia" to Icons.Outlined.FitnessCenter,
        "Faculdade" to Icons.Outlined.School,
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        presets.forEach { (label, icon) ->
            val selected = selectedLabel.equals(label, ignoreCase = true)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) palette.container else SurfaceCarbon)
                    .border(
                        width = 1.dp,
                        color = if (selected) palette.accent else HairlineSubtle,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .clickable { onSelect(label) }
                    .padding(horizontal = 2.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) palette.accent else InkSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) palette.accent else InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SavedPlaceRow(
    place: WifiZonePlace,
    palette: ConnectivityPalette,
    onDelete: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(palette.glow.copy(alpha = 0.72f), SurfaceCarbon),
                ),
            )
            .border(1.dp, palette.border.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(palette.container),
        ) {
            Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = place.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.container)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${place.radiusMeters} m",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                    )
                }
            }
            Text(
                text = place.address,
                style = MaterialTheme.typography.bodySmall,
                color = InkTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("wifi_zone_delete_${place.id}"),
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Remover endereço",
                tint = InkSecondary,
            )
        }
    }
}
