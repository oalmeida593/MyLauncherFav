package com.example.ui.dialogs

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.WeatherTime
import com.example.data.MacroStore
import com.example.model.AppItem
import com.example.model.AutoLaunchConfig
import com.example.model.MacroItem
import com.example.ui.components.AppIconImage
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
import com.example.ui.theme.StatusDangerRed
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceGraphite
import kotlin.math.roundToInt

@Composable
fun AutoLaunchDialog(
    initialConfig: AutoLaunchConfig,
    allApps: List<AppItem>,
    onSave: (AutoLaunchConfig) -> Unit,
    onTest: (List<String>) -> Unit,
    onResetCycle: () -> Unit,
    onDismiss: () -> Unit,
) {
    var enabled by remember(initialConfig) { mutableStateOf(initialConfig.enabled) }
    var startMin by remember(initialConfig) { mutableIntStateOf(initialConfig.startMinute) }
    var endMin by remember(initialConfig) { mutableIntStateOf(initialConfig.endMinute) }
    var selectedPackages by remember(initialConfig) { mutableStateOf(initialConfig.targetPackages.toSet()) }
    var search by remember { mutableStateOf("") }

    val filteredApps = remember(allApps, search) {
        if (search.isBlank()) allApps
        else allApps.filter {
            it.displayLabel.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
    }

    AmoledDialogCard(
        title = "Inicialização automática",
        subtitle = "Dispara 1× por ciclo ao desbloquear na janela configurada",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ToggleRow(
                title = "Ativar abertura automática",
                subtitle = if (initialConfig.lastConsumedCycleKey != null) "Ciclo atual já consumido" else "Pronta para disparar",
                checked = enabled,
                testTag = "auto_launch_toggle",
                onCheckedChange = { enabled = it },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TimeStepperBox(
                    label = "Início",
                    minutes = startMin,
                    onChange = { startMin = ((it % 1440) + 1440) % 1440 },
                    modifier = Modifier.weight(1f),
                )
                TimeStepperBox(
                    label = "Fim",
                    minutes = endMin,
                    onChange = { endMin = ((it % 1440) + 1440) % 1440 },
                    modifier = Modifier.weight(1f),
                )
            }

            if (startMin > endMin) {
                Text(
                    text = "A janela atravessa a meia-noite (${WeatherTime.formatMinutes(startMin)} → ${WeatherTime.formatMinutes(endMin)}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = LauncherOrange,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onTest(selectedPackages.toList()) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("auto_launch_test"),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_test))
                }
                OutlinedButton(
                    onClick = onResetCycle,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("auto_launch_reset_cycle"),
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_reset_cycle))
                }
            }

            HorizontalDivider(color = HairlineSubtle)

            Text(
                text = "APLICATIVOS (${selectedPackages.size})",
                style = MaterialTheme.typography.labelMedium,
                color = InkTertiary,
            )

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = InkTertiary) },
                placeholder = { Text("Filtrar apps...") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LauncherOrange,
                    unfocusedBorderColor = HairlineSubtle,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                filteredApps.take(40).forEach { app ->
                    val checked = app.packageName in selectedPackages
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) LauncherOrangeContainer else SurfaceCarbon)
                            .clickable {
                                selectedPackages = if (checked) {
                                    selectedPackages - app.packageName
                                } else {
                                    selectedPackages + app.packageName
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedPackages = if (isChecked) {
                                    selectedPackages + app.packageName
                                } else {
                                    selectedPackages - app.packageName
                                }
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = LauncherOrange,
                                checkmarkColor = OnLauncherOrange,
                            ),
                        )
                        AppIconImage(app = app, iconSize = 30.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = app.displayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.End,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = InkSecondary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    onSave(
                        initialConfig.copy(
                            enabled = enabled,
                            startMinute = startMin,
                            endMinute = endMin,
                            targetPackages = selectedPackages.toList(),
                        ),
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LauncherOrange,
                    contentColor = OnLauncherOrange,
                ),
                modifier = Modifier.testTag("auto_launch_save"),
            ) {
                Text(stringResource(R.string.action_save), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun TimeStepperBox(
    label: String,
    minutes: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCarbon)
            .border(1.dp, HairlineSubtle, RoundedCornerShape(14.dp))
            .padding(10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = InkTertiary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = WeatherTime.formatMinutes(minutes),
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.headlineMedium,
            color = InkPrimary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onChange(minutes - 30) }) {
                Text("-30m", color = LauncherOrange, fontFamily = JetBrainsMonoFontFamily)
            }
            TextButton(onClick = { onChange(minutes + 30) }) {
                Text("+30m", color = LauncherOrange, fontFamily = JetBrainsMonoFontFamily)
            }
        }
    }
}

@Composable
fun MacrosDialog(
    macros: List<MacroItem>,
    isAccessibilityEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onStartRecording: (String) -> Unit,
    onPlayMacro: (MacroItem) -> Unit,
    onEditMacro: (MacroItem) -> Unit,
    onDeleteMacro: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AmoledDialogCard(
        title = "Macros",
        subtitle = "Limite de segurança: ${MacroStore.MAX_STEPS_PER_MACRO} toques por gravação",
        onDismiss = onDismiss,
    ) {
        // Accessibility status card
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (isAccessibilityEnabled) SurfaceCarbon else LauncherOrangeContainer)
                .border(
                    1.dp,
                    if (isAccessibilityEnabled) HairlineSubtle else HairlineOrange,
                    RoundedCornerShape(14.dp),
                )
                .clickable(onClick = onOpenAccessibilitySettings)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = if (isAccessibilityEnabled) StatusActiveGreen else LauncherOrange,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isAccessibilityEnabled) "Acessibilidade ativa" else "Acessibilidade desativada",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary,
                )
                Text(
                    text = if (isAccessibilityEnabled) {
                        "Não lê texto ou senhas da tela"
                    } else {
                        "Toque aqui para ativar nas configurações"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (macros.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 26.dp),
            ) {
                Text(
                    text = "Nenhuma macro gravada ainda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkTertiary,
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
            ) {
                items(macros, key = { it.id }) { macro ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceCarbon)
                            .border(1.dp, HairlineSubtle, RoundedCornerShape(14.dp))
                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = macro.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val rep = if (macro.repeatCount == 0) "∞" else "${macro.repeatCount}×"
                            Text(
                                text = "${macro.steps.size} toques · $rep · %.1f×".format(macro.speed),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = InkTertiary,
                            )
                        }
                        IconButton(onClick = { onPlayMacro(macro) }) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = "Tocar macro", tint = LauncherOrange)
                        }
                        IconButton(onClick = { onEditMacro(macro) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Editar macro", tint = InkSecondary)
                        }
                        IconButton(onClick = { onDeleteMacro(macro.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Excluir macro", tint = StatusDangerRed)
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
            Button(
                onClick = { onStartRecording("Macro ${macros.size + 1}") },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LauncherOrange,
                    contentColor = OnLauncherOrange,
                ),
                modifier = Modifier.testTag("macros_record_button"),
            ) {
                Icon(Icons.Outlined.FiberManualRecord, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_record), fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = InkSecondary)
            }
        }
    }
}

@Composable
fun MacroEditorDialog(
    macro: MacroItem,
    onSave: (MacroItem) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(macro) { mutableStateOf(macro.name) }
    var repeat by remember(macro) { mutableIntStateOf(macro.repeatCount) }
    var speed by remember(macro) { mutableFloatStateOf(macro.speed) }

    AmoledDialogCard(
        title = "Editar macro",
        subtitle = "${macro.steps.size} toques gravados (somente coordenadas)",
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Nome") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LauncherOrange,
                    unfocusedBorderColor = HairlineSubtle,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Repetições", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                Text(
                    text = if (repeat == 0) "∞ (contínuo)" else "${repeat}×",
                    fontFamily = JetBrainsMonoFontFamily,
                    color = LauncherOrange,
                )
            }
            Slider(
                value = repeat.toFloat(),
                onValueChange = { repeat = it.roundToInt().coerceIn(0, 10) },
                valueRange = 0f..10f,
                steps = 9,
                colors = SliderDefaults.colors(
                    thumbColor = LauncherOrange,
                    activeTrackColor = LauncherOrange,
                    inactiveTrackColor = SurfaceGraphite,
                ),
            )

            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Velocidade", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                Text(
                    text = "%.1f×".format(speed),
                    fontFamily = JetBrainsMonoFontFamily,
                    color = LauncherOrange,
                )
            }
            Slider(
                value = speed,
                onValueChange = { speed = ((it * 2f).roundToInt() / 2f).coerceIn(0.5f, 2.0f) },
                valueRange = 0.5f..2.0f,
                steps = 2,
                colors = SliderDefaults.colors(
                    thumbColor = LauncherOrange,
                    activeTrackColor = LauncherOrange,
                    inactiveTrackColor = SurfaceGraphite,
                ),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = InkSecondary)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    onSave(macro.copy(name = name.trim().ifBlank { "Macro" }, repeatCount = repeat, speed = speed))
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = LauncherOrange,
                    contentColor = OnLauncherOrange,
                ),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_save), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
