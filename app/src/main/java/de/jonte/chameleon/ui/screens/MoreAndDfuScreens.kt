package de.jonte.chameleon.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.BuildConfig
import de.jonte.chameleon.R
import de.jonte.chameleon.device.LinkType
import de.jonte.chameleon.data.AppThemeMode
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.ChipButton
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.ProgressCard
import de.jonte.chameleon.ui.ScreenTitle
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.SectionLabel
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.Warn
import de.jonte.chameleon.viewmodel.DeviceViewModel
import de.jonte.chameleon.viewmodel.DfuPhase
import de.jonte.chameleon.viewmodel.DfuState
import de.jonte.chameleon.viewmodel.DfuViewModel

@Composable
fun MoreScreen(
    themeMode: AppThemeMode = AppThemeMode.LIQUID_GLASS,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    onOpenRecovery: () -> Unit,
    onOpenDfu: () -> Unit,
    onOpenDictionaries: () -> Unit,
    onOpenHex: () -> Unit,
    onOpenCompare: () -> Unit,
    onOpenIo: () -> Unit,
    onOpenIdLog: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenMagic: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenAdvancedRecovery: () -> Unit,
    onOpenT55xx: () -> Unit,
    onOpenLfAnalysis: () -> Unit,
    onOpenHfSniff: () -> Unit,
    onOpenRawHf: () -> Unit,
    onOpenDeviceCommand: () -> Unit,
    onOpenQuickRead: () -> Unit,
    onOpenTagFormatter: () -> Unit,
    onOpenKeyBank: () -> Unit,
    onOpenDeviceSettings: () -> Unit,
    onOpenUtils: () -> Unit,
    onOpenDumpKeys: () -> Unit,
    onOpenBatchRead: () -> Unit,
    onOpenDictionaryDownload: () -> Unit,
    onOpenUltralightC: () -> Unit,
    onOpenSniff: () -> Unit,
    onOpenKeyCrack: () -> Unit,
    onOpenDesfire: () -> Unit,
    onOpenGen4: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenTitle(stringResource(R.string.more_title), stringResource(R.string.more_subtitle)) }
        item {
            AppCard {
                Text(stringResource(R.string.more_design), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChipButton(
                        text = stringResource(R.string.theme_dark),
                        selected = themeMode == AppThemeMode.DARK,
                        onClick = { onThemeModeChange(AppThemeMode.DARK) }
                    )
                    ChipButton(
                        text = stringResource(R.string.theme_liquid_glass),
                        selected = themeMode == AppThemeMode.LIQUID_GLASS,
                        onClick = { onThemeModeChange(AppThemeMode.LIQUID_GLASS) }
                    )
                }
            }
        }
        item {
            AppCard(onClick = onOpenRecovery) {
                Text(stringResource(R.string.more_recovery), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.more_recovery_desc), color = TextSecondary, fontSize = 13.sp)
            }
        }
        item {
            AppCard(onClick = onOpenDfu) {
                Text(stringResource(R.string.more_dfu), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.more_dfu_desc), color = TextSecondary, fontSize = 13.sp)
            }
        }
        item {
            AppCard(onClick = onOpenDictionaries) {
                Text(stringResource(R.string.more_dictionaries), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.more_dictionaries_desc), color = TextSecondary, fontSize = 13.sp)
            }
        }
        item { AppCard(onClick = onOpenHex) { Text(stringResource(R.string.more_hex), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(stringResource(R.string.more_hex_desc), color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenCompare) { Text(stringResource(R.string.more_compare), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(stringResource(R.string.more_compare_desc), color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenIo) { Text(stringResource(R.string.more_io), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(stringResource(R.string.more_io_desc), color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenIdLog) { Text(stringResource(R.string.more_idlog), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(stringResource(R.string.more_idlog_desc), color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenBackup) { Text(stringResource(R.string.more_backup), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(stringResource(R.string.more_backup_desc), color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenMagic) { Text(stringResource(R.string.magic_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(stringResource(R.string.magic_subtitle), color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenQr) { Text(stringResource(R.string.qr_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(stringResource(R.string.qr_subtitle), color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenAdvancedRecovery) { Text("Erweiterte Key Recovery", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Mfkey32, Nested, Static Nested, Fudan", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenT55xx) { Text(stringResource(R.string.t55xx_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(stringResource(R.string.t55xx_subtitle), color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenLfAnalysis) { Text(stringResource(R.string.lf_analysis_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("LF-Feld bzw. ADC-Samples", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenHfSniff) { Text(stringResource(R.string.hf_sniff_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("ISO 14443-A-Verkehr mitschneiden", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenRawHf) { Text(stringResource(R.string.raw_hf_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Rohe ISO 14443-A-Frames", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenDeviceCommand) { Text(stringResource(R.string.device_command_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Numerische Firmware-Kommandos", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenQuickRead) { Text("Quick-Read", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Karte lesen, in Slot laden, Emulation starten", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenTagFormatter) { Text("Tag-Formatter", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Karte löschen und auf Werkzustand setzen", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenKeyBank) { Text("Schlüssel-Verwaltung", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Public, Private, History", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenDeviceSettings) { Text("Geräte-Einstellungen", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Speichern, Werksreset", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenUtils) { Text("Werkzeuge", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("BCC, Prüfsummen, Daten", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenDumpKeys) { Text("Dump zu Schlüsseln", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Schlüssel aus Dump ziehen", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenBatchRead) { Text(stringResource(R.string.batch_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text(stringResource(R.string.batch_hint), color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenDictionaryDownload) { Text("Wörterbuch-Download", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Dictionaries herunterladen und verwalten", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenUltralightC) { Text("Ultralight C", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Auth, Lesen, Schreiben, Schlüssel ändern", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenSniff) { Text("HF/LF-Sniffing", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Mitschnitte aufzeichnen und exportieren", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenKeyCrack) { Text("Wörterbuch-Prüfung", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Schlüssel aus Wörterbuch prüfen", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenDesfire) { Text("DESFire", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Anwendungen, Dateien, APDU", color = TextSecondary, fontSize = 13.sp) } }
        item { AppCard(onClick = onOpenGen4) { Text("Gen4", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp); Spacer(Modifier.height(4.dp)); Text("Konfiguration über rohe Kommandos", color = TextSecondary, fontSize = 13.sp) } }
        item {
            AppCard {
                Text(stringResource(R.string.more_about), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.app_name) + " · " + stringResource(R.string.more_version, BuildConfig.VERSION_NAME), color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.more_about_text), color = TextSecondary, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun DfuScreen(
    viewModel: DfuViewModel,
    deviceViewModel: DeviceViewModel,
    onBack: () -> Unit,
    onPickFile: (onPicked: (String, ByteArray) -> Unit) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val fileName by viewModel.fileName.collectAsStateWithLifecycle()
    val deviceState by deviceViewModel.state.collectAsStateWithLifecycle()
    val info by deviceViewModel.info.collectAsStateWithLifecycle()
    val usb by deviceViewModel.usbResults.collectAsStateWithLifecycle()
    val ble by deviceViewModel.bleResults.collectAsStateWithLifecycle()
    val scanning by deviceViewModel.scanning.collectAsStateWithLifecycle()
    val busy by deviceViewModel.busy.collectAsStateWithLifecycle()
    val devices = (usb + ble).filter { it.dfu }
    val connectedDfu = info?.dfu == true && deviceState is de.jonte.chameleon.device.DeviceState.Connected
    val connectedNormal = deviceState is de.jonte.chameleon.device.DeviceState.Connected && info?.dfu == false
    val flashing = state is DfuState.Flashing

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader(stringResource(R.string.dfu_title), onBack)
                Text(stringResource(R.string.dfu_subtitle), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }

        if (busy) {
            item {
                ProgressCard(
                    title = stringResource(R.string.dfu_connecting),
                    progress = null,
                    onStop = { deviceViewModel.disconnect() }
                )
            }
        }

        when (val s = state) {
            is DfuState.Flashing -> item {
                val phase = when (s.phase) {
                    DfuPhase.PREPARING -> stringResource(R.string.dfu_phase_preparing)
                    DfuPhase.INIT_PACKET -> stringResource(R.string.dfu_phase_init)
                    DfuPhase.APPLICATION -> stringResource(R.string.dfu_phase_app)
                    DfuPhase.FINISHING -> stringResource(R.string.dfu_phase_finishing)
                }
                ProgressCard(
                    title = stringResource(R.string.dfu_flashing),
                    progress = s.progress,
                    detail = phase + " · " + stringResource(R.string.dfu_do_not_disconnect),
                    onStop = { viewModel.stop() }
                )
            }
            DfuState.Done -> item {
                NoticeCard(
                    message = stringResource(R.string.dfu_done),
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.reset() }
                )
            }
            is DfuState.Failed -> item {
                NoticeCard(
                    message = s.message,
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.reset() }
                )
            }
            DfuState.Cancelled -> item {
                NoticeCard(
                    message = stringResource(R.string.dfu_cancelled),
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.reset() }
                )
            }
            DfuState.EnteringDfu -> item {
                ProgressCard(title = stringResource(R.string.dfu_entering), progress = null)
            }
            else -> {}
        }

        if (!flashing) {
            item {
                AppCard {
                    Text(stringResource(R.string.dfu_step1_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.dfu_step1_text), color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    if (connectedNormal) {
                        PrimaryButton(
                            text = stringResource(R.string.dfu_enter),
                            onClick = { viewModel.enterDfu() },
                            enabled = state !is DfuState.EnteringDfu
                        )
                    } else {
                        Text(
                            if (connectedDfu) stringResource(R.string.dfu_already_in_dfu) else stringResource(R.string.dfu_need_connection),
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            item {
                AppCard {
                    Text(stringResource(R.string.dfu_step2_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.dfu_step2_text), color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    if (connectedDfu) {
                        NoticeCard(stringResource(R.string.dfu_connected, info?.targetName ?: ""))
                    } else {
                        SecondaryButton(
                            text = stringResource(R.string.dfu_scan),
                            onClick = { deviceViewModel.scan() },
                            icon = Icons.Default.Refresh,
                            enabled = !scanning && state !is DfuState.EnteringDfu
                        )
                        if (scanning) {
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.dfu_scanning), color = Accent, fontSize = 13.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        if (devices.isEmpty() && !scanning) {
                            Text(stringResource(R.string.dfu_no_devices), color = TextSecondary, fontSize = 13.sp)
                        }
                        devices.forEach { target ->
                            Spacer(Modifier.height(6.dp))
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    target.name + (if (target.link == LinkType.BLE) " · BLE" else " · USB"),
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                SecondaryButton(
                                    text = stringResource(R.string.device_connect),
                                    onClick = { deviceViewModel.connect(target) },
                                    icon = Icons.Default.PlayArrow,
                                    modifier = Modifier.size(width = 140.dp, height = 44.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                AppCard {
                    Text(stringResource(R.string.dfu_step3_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.dfu_step3_text), color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    if (fileName != null) {
                        NoticeCard(stringResource(R.string.dfu_file_selected, fileName!!))
                        Spacer(Modifier.height(8.dp))
                    }
                    SecondaryButton(
                        text = stringResource(R.string.dfu_pick_file),
                        onClick = { onPickFile { name, bytes -> viewModel.selectFirmware(name, bytes) } }
                    )
                }
            }

            item {
                AppCard {
                    Text(stringResource(R.string.dfu_step4_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.dfu_step4_text), color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    if (!fileName.isNullOrEmpty()) {
                        NoticeCard(stringResource(R.string.dfu_file_selected, fileName ?: ""))
                        Spacer(Modifier.height(8.dp))
                    }
                    PrimaryButton(
                        text = stringResource(R.string.dfu_start),
                        onClick = { viewModel.flash() },
                        enabled = connectedDfu && !fileName.isNullOrEmpty() && state !is DfuState.Flashing
                    )
                    if (!connectedDfu) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.error_no_dfu_connection), color = TextSecondary, fontSize = 13.sp)
                    }
                }
            }

            item {
                NoticeCard(
                    message = stringResource(R.string.dfu_warning),
                    isError = false
                )
            }
        }
    }
}
