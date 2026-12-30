package com.example.ui.dialogs

import android.os.Build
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AddressCandidate
import com.example.core.WifiZoneConfig
import com.example.core.WifiZoneLogic
import com.example.core.WifiZonePlace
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
    var placeLabel by remember { mutableStateOf("Casa") }
    var addressQuery by remember { mutableStateOf("") }

    AmoledDialogCard(
        title = "Wi-Fi e dados por local",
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
            // Current Status Banner
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCarbon)
                    .border(
                        width = 1.dp,
                        color = if (config.enabled) HairlineOrange else HairlineSubtle,
                        shape = RoundedCornerShape(16.dp),
                    )
                    .padding(12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isWifiEnabled) LauncherOrangeContainer else SurfaceGraphite),
                ) {
                    Icon(
                        imageVector = if (isWifiEnabled) Icons.Outlined.Wifi else Icons.Outlined.WifiOff,
                        contentDescription = null,
                        tint = if (isWifiEnabled) LauncherOrange else InkTertiary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isWifiEnabled) "Wi-Fi ligado agora" else "Wi-Fi desligado agora",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = InkPrimary,
                    )
                    Text(
                        text = statusSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (config.lastInsideState == true) StatusActiveGreen else InkSecondary,
                    )
                }
            }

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
                subtitle = "Verifica os endereços salvos ao abrir ou voltar ao launcher",
                checked = config.enabled,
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
                testTag = "wifi_zone_toggle_mobile_data",
                onCheckedChange = onToggleMobileData,
            )

            ToggleRow(
                title = "Notificar ao entrar/sair",
                subtitle = "Envia alerta rápido para abrir o painel Wi-Fi / Dados",
                checked = config.notifyOnTransition,
                enabled = config.enabled,
                testTag = "wifi_zone_toggle_notify",
                onCheckedChange = onToggleNotify,
            )

            if (!hasLocationPermission) {
                Button(
                    onClick = onRequestLocationPermission,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LauncherOrangeContainer,
                        contentColor = LauncherOrange,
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
                        color = LauncherOrange,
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
                        thumbColor = LauncherOrange,
                        activeTrackColor = LauncherOrange,
                        inactiveTrackColor = SurfaceGraphite,
                    ),
                    modifier = Modifier.testTag("wifi_zone_radius_slider"),
                )
            }

            HorizontalDivider(color = HairlineSubtle)

            // Add Address Section
            Text(
                text = "ADICIONAR ENDEREÇO",
                style = MaterialTheme.typography.labelMedium,
                color = InkTertiary,
            )

            OutlinedTextField(
                value = placeLabel,
                onValueChange = { placeLabel = it },
                singleLine = true,
                label = { Text("Nome do local (ex: Casa, Trabalho)") },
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
                    .testTag("wifi_zone_label_input"),
            )

            Button(
                onClick = { onCaptureCurrentLocation(placeLabel.trim().ifBlank { "Casa" }) },
                enabled = !isCapturingLocation,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LauncherOrangeContainer,
                    contentColor = LauncherOrange,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wifi_zone_use_current"),
            ) {
                if (isCapturingLocation) {
                    CircularProgressIndicator(
                        color = LauncherOrange,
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
                        focusedBorderColor = LauncherOrange,
                        unfocusedBorderColor = HairlineSubtle,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        focusedLabelColor = LauncherOrange,
                        unfocusedLabelColor = InkTertiary,
                        cursorColor = LauncherOrange,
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
                        .background(LauncherOrangeContainer)
                        .testTag("wifi_zone_search_button"),
                ) {
                    if (isSearchingAddress) {
                        CircularProgressIndicator(
                            color = LauncherOrange,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Buscar endereço",
                            tint = LauncherOrange,
                        )
                    }
                }
            }

            // Address search candidates
            if (searchResults.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Toque para salvar:",
                        style = MaterialTheme.typography.bodySmall,
                        color = LauncherOrange,
                    )
                    searchResults.forEach { candidate ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceCarbon)
                                .border(1.dp, HairlineOrange, RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectAddressCandidate(placeLabel.trim().ifBlank { "Casa" }, candidate)
                                    addressQuery = ""
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddLocationAlt,
                                contentDescription = null,
                                tint = LauncherOrange,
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

            // Saved Places List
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
                        color = LauncherOrange,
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
private fun SavedPlaceRow(
    place: WifiZonePlace,
    onDelete: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCarbon)
            .border(1.dp, HairlineSubtle, RoundedCornerShape(14.dp))
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.LocationOn,
            contentDescription = null,
            tint = LauncherOrange,
            modifier = Modifier.size(20.dp),
        )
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
                Text(
                    text = "${place.radiusMeters} m",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = LauncherOrange,
                )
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
