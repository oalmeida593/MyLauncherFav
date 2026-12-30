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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.SleepMediaConfig
import com.example.core.SleepMediaLogic
import com.example.model.AppItem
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
import com.example.ui.theme.SurfaceCarbon
import com.example.ui.theme.SurfaceGraphite

@Composable
fun SleepMediaDialog(
    initialConfig: SleepMediaConfig,
    allApps: List<AppItem>,
    onSave: (SleepMediaConfig) -> Unit,
    onTestNow: (SleepMediaConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(initialConfig) { mutableStateOf(initialConfig) }

    // Put default (YouTube, TikTok) and known media apps first so the list is immediately practical
    val sortedApps = remember(allApps, initialConfig.selectedPackages) {
        allApps
            .distinctBy { it.packageName }
            .sortedWith(
                compareByDescending<AppItem> { it.packageName in SleepMediaLogic.DEFAULT_SELECTED_PACKAGES }
                    .thenByDescending { it.packageName in initialConfig.selectedPackages }
                    .thenByDescending { it.packageName in SleepMediaLogic.KNOWN_MEDIA_PACKAGES }
                    .thenBy { it.displayLabel.lowercase() },
            )
    }
    val installedSelectedCount = sortedApps.count { it.packageName in draft.selectedPackages }
    val isDefaultSelection = draft.selectedPackages.toSet() == SleepMediaLogic.DEFAULT_SELECTED_PACKAGES.toSet()

    AmoledDialogCard(
        title = "Pausa de mídia",
        subtitle = "Pausa áudio e fecha apps de mídia no horário (padrão 00:00)",
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ToggleRow(
                title = "Ativar agendamento diário",
                subtitle = if (draft.enabled) {
                    "Todo dia às ${SleepMediaLogic.formatTime(draft.hour, draft.minute)}"
                } else {
                    "Desativado"
                },
                checked = draft.enabled,
                testTag = "sleep_media_toggle_enabled",
                onCheckedChange = { draft = draft.copy(enabled = it) },
            )

            // Time Selector (default 00:00)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCarbon)
                    .border(1.dp, if (draft.enabled) HairlineOrange else HairlineSubtle, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TimeUnitStepper(
                        label = "Hora",
                        value = "%02d".format(draft.hour),
                        onDecrement = { draft = draft.copy(hour = (draft.hour + 23) % 24) },
                        onIncrement = { draft = draft.copy(hour = (draft.hour + 1) % 24) },
                        testTagPrefix = "sleep_hour",
                    )
                    Text(
                        text = ":",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        color = LauncherOrange,
                    )
                    TimeUnitStepper(
                        label = "Min",
                        value = "%02d".format(draft.minute),
                        onDecrement = { draft = draft.copy(minute = (draft.minute + 55) % 60) },
                        onIncrement = { draft = draft.copy(minute = (draft.minute + 5) % 60) },
                        testTagPrefix = "sleep_min",
                    )
                }

                // Quick time presets
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(23 to 0, 0 to 0, 1 to 0, 2 to 0).forEach { (h, m) ->
                        val selected = draft.hour == h && draft.minute == m
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) LauncherOrangeContainer else SurfaceGraphite)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) LauncherOrange else HairlineSubtle,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { draft = draft.copy(hour = h, minute = m) },
                        ) {
                            Text(
                                text = SleepMediaLogic.formatTime(h, m),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) LauncherOrange else InkSecondary,
                            )
                        }
                    }
                }
            }

            ToggleRow(
                title = "Pausar áudio e vídeo",
                subtitle = "Envia comando de pausa/parada e toma foco de áudio",
                checked = draft.pauseAudio,
                testTag = "sleep_media_toggle_pause",
                onCheckedChange = { draft = draft.copy(pauseAudio = it) },
            )
            ToggleRow(
                title = "Voltar para a tela inicial",
                subtitle = "Tira apps de vídeo da tela para facilitar a pausa",
                checked = draft.returnToHome,
                testTag = "sleep_media_toggle_home",
                onCheckedChange = { draft = draft.copy(returnToHome = it) },
            )
            ToggleRow(
                title = "Zerar volume de mídia",
                subtitle = "Silencia players teimosos (volume de alarme não muda)",
                checked = draft.muteMediaVolume,
                testTag = "sleep_media_toggle_mute",
                onCheckedChange = { draft = draft.copy(muteMediaVolume = it) },
            )

            Text(
                text = "No Android moderno (incluindo Samsung A26), apps sem root pausam o áudio e encerram processos em segundo plano, mas não podem forçar o fechamento total de um app aberto na frente — por isso a opção de voltar para a tela inicial ajuda.",
                style = MaterialTheme.typography.bodySmall,
                color = InkTertiary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCarbon.copy(alpha = 0.7f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            )

            HorizontalDivider(color = HairlineSubtle)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "APPS DE MÍDIA (${if (draft.selectedPackages.isEmpty()) "AUTO" else installedSelectedCount})",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkTertiary,
                )
                if (!isDefaultSelection) {
                    TextButton(
                        onClick = { draft = draft.copy(selectedPackages = SleepMediaLogic.DEFAULT_SELECTED_PACKAGES) },
                    ) {
                        Text("Usar padrão", color = LauncherOrange, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Text(
                text = "YouTube e TikTok já vêm selecionados por padrão. Se desmarcar todos, encerra automaticamente os apps de mídia conhecidos instalados.",
                style = MaterialTheme.typography.bodySmall,
                color = InkTertiary,
            )

            sortedApps.take(18).forEach { app ->
                val checked = app.packageName in draft.selectedPackages
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCarbon)
                        .clickable {
                            val next = if (checked) {
                                draft.selectedPackages - app.packageName
                            } else {
                                draft.selectedPackages + app.packageName
                            }
                            draft = draft.copy(selectedPackages = next)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            val next = if (isChecked) {
                                draft.selectedPackages + app.packageName
                            } else {
                                draft.selectedPackages - app.packageName
                            }
                            draft = draft.copy(selectedPackages = next.distinct())
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = LauncherOrange,
                            checkmarkColor = OnLauncherOrange,
                            uncheckedColor = InkTertiary,
                        ),
                    )
                    AppIconImage(app = app, iconSize = 28.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = app.displayLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (app.packageName in SleepMediaLogic.KNOWN_MEDIA_PACKAGES) {
                        Text(
                            text = "Mídia",
                            style = MaterialTheme.typography.labelSmall,
                            color = LauncherOrange,
                        )
                    }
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
            TextButton(
                onClick = { onTestNow(draft) },
                modifier = Modifier.testTag("sleep_media_test_now"),
            ) {
                Text(stringResource(R.string.action_test), color = LauncherOrange, fontWeight = FontWeight.SemiBold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = InkSecondary)
                }
                Button(
                    onClick = { onSave(draft) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LauncherOrange,
                        contentColor = OnLauncherOrange,
                    ),
                    modifier = Modifier.testTag("sleep_media_save"),
                ) {
                    Text(stringResource(R.string.action_save), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TimeUnitStepper(
    label: String,
    value: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    testTagPrefix: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onDecrement,
                modifier = Modifier.testTag("${testTagPrefix}_dec"),
            ) {
                Icon(Icons.Outlined.Remove, contentDescription = "Diminuir $label", tint = InkSecondary)
            }
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = InkPrimary,
            )
            IconButton(
                onClick = onIncrement,
                modifier = Modifier.testTag("${testTagPrefix}_inc"),
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Aumentar $label", tint = LauncherOrange)
            }
        }
    }
}
