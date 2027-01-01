package de.jonte.chameleon.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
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
import de.jonte.chameleon.ui.glassOutlineColor
import androidx.compose.foundation.shape.RoundedCornerShape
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
import de.jonte.chameleon.viewmodel.SlotsViewModel
import de.jonte.chameleon.ui.Warn
import de.jonte.chameleon.viewmodel.DeviceViewModel
import de.jonte.chameleon.viewmodel.DfuPhase
import de.jonte.chameleon.viewmodel.DfuState
import de.jonte.chameleon.viewmodel.DfuViewModel

@Composable
fun MoreScreen(
    themeMode: AppThemeMode = AppThemeMode.LIQUID_GLASS,
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    slotsViewModel: SlotsViewModel? = null,
    connected: Boolean = false,
    deviceName: String? = null,
    onOpenSlots: () -> Unit = {},
    onOpenRecovery: () -> Unit,
    onOpenSettings: () -> Unit,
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
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(setOf<String>()) }

    val colors: Map<Int, Int> = slotsViewModel?.colors?.collectAsStateWithLifecycle()?.value ?: emptyMap()

    data class Tool(val title: String, val desc: String, val state: String = "", val onClick: () -> Unit)
    data class Group(val key: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val color: Color, val tools: List<Tool>)

    val groups = listOf(
        Group("settings", stringResource(R.string.more_settings), Icons.Default.Settings, Accent, listOf(
            Tool(stringResource(R.string.more_settings), stringResource(R.string.more_settings_desc), if (themeMode == AppThemeMode.DARK) stringResource(R.string.theme_dark) else stringResource(R.string.theme_liquid_glass), onOpenSettings),
            Tool(stringResource(R.string.tab_slots), stringResource(R.string.more_settings_desc), stringResource(R.string.more_slot_state, 1, if (0 !in colors) stringResource(R.string.settings_no_color) else stringResource(R.string.more_slot_color)), onOpenSlots),
            Tool(stringResource(R.string.more_device_settings), stringResource(R.string.more_device_settings_desc), if (connected) (deviceName ?: "Chameleon") else stringResource(R.string.device_not_connected), onOpenDeviceSettings),
            Tool(stringResource(R.string.more_dfu), stringResource(R.string.more_dfu_desc), "", onOpenDfu)
        )),
        Group("cards", stringResource(R.string.more_group_cards), Icons.Default.List, Color(0xFF5BA8FF), listOf(
            Tool(stringResource(R.string.more_hex), stringResource(R.string.more_hex_desc), "", onOpenHex),
            Tool(stringResource(R.string.more_compare), stringResource(R.string.more_compare_desc), "", onOpenCompare),
            Tool(stringResource(R.string.more_io), stringResource(R.string.more_io_desc), "", onOpenIo),
            Tool(stringResource(R.string.more_dump_to_keys), stringResource(R.string.more_dump_to_keys_desc), "", onOpenDumpKeys),
            Tool(stringResource(R.string.more_backup), stringResource(R.string.more_backup_desc), "", onOpenBackup),
            Tool(stringResource(R.string.more_idlog), stringResource(R.string.more_idlog_desc), "", onOpenIdLog)
        )),
        Group("keys", stringResource(R.string.more_group_keys), Icons.Default.Info, Color(0xFFB18CFF), listOf(
            Tool(stringResource(R.string.more_recovery), stringResource(R.string.more_recovery_desc), "", onOpenRecovery),
            Tool(stringResource(R.string.more_advanced_recovery), stringResource(R.string.more_advanced_recovery_desc), "", onOpenAdvancedRecovery),
            Tool(stringResource(R.string.more_dictionary_check), stringResource(R.string.more_dictionary_check_desc), "", onOpenKeyCrack),
            Tool(stringResource(R.string.more_key_management), stringResource(R.string.more_key_management_desc), "", onOpenKeyBank),
            Tool(stringResource(R.string.more_dictionaries_full), stringResource(R.string.more_dictionaries_full_desc), "", onOpenDictionaries)
        )),
        Group("cardtools", stringResource(R.string.more_group_card_tools), Icons.Default.Edit, Color(0xFFFFC36B), listOf(
            Tool(stringResource(R.string.magic_title), stringResource(R.string.magic_subtitle), "", onOpenMagic),
            Tool(stringResource(R.string.more_tag_formatter), stringResource(R.string.more_tag_formatter_desc), "", onOpenTagFormatter),
            Tool(stringResource(R.string.t55xx_title), stringResource(R.string.t55xx_subtitle), "", onOpenT55xx),
            Tool(stringResource(R.string.more_ultralight_c), stringResource(R.string.more_ultralight_c_desc), "", onOpenUltralightC),
            Tool(stringResource(R.string.more_desfire), stringResource(R.string.more_desfire_desc), "", onOpenDesfire),
            Tool(stringResource(R.string.more_gen4), stringResource(R.string.more_gen4_desc), "", onOpenGen4),
            Tool(stringResource(R.string.batch_title), stringResource(R.string.batch_hint), "", onOpenBatchRead),
            Tool(stringResource(R.string.more_quick_read), stringResource(R.string.more_quick_read_desc), "", onOpenQuickRead)
        )),
        Group("analysis", stringResource(R.string.more_group_analysis), Icons.Default.Search, Color(0xFF6FE3FF), listOf(
            Tool(stringResource(R.string.more_hf_lf_sniffing), stringResource(R.string.more_hf_lf_sniffing_desc), "", onOpenSniff),
            Tool(stringResource(R.string.lf_analysis_title), stringResource(R.string.more_lf_signal_analysis_desc), "", onOpenLfAnalysis),
            Tool(stringResource(R.string.raw_hf_title), stringResource(R.string.more_raw_hf_commands_desc), "", onOpenRawHf),
            Tool(stringResource(R.string.device_command_title), stringResource(R.string.more_device_commands_desc), "", onOpenDeviceCommand)
        )),
        Group("device", stringResource(R.string.more_group_device), Icons.Default.Settings, Color(0xFF93A0AD), listOf(
            Tool(stringResource(R.string.util_title), stringResource(R.string.more_subtitle), "", onOpenUtils)
        ))
    )

    // Remove accidental duplicate ultralight entry above by filtering duplicates by title.
    val dedupedGroups = groups.map { g -> g.copy(tools = g.tools.distinctBy { it.title }) }

    val needle = query.trim().lowercase()
    val filteredGroups = dedupedGroups.map { g ->
        val tools = if (needle.isEmpty()) g.tools else g.tools.filter {
            it.title.lowercase().contains(needle) || it.desc.lowercase().contains(needle)
        }
        g.copy(tools = tools)
    }.filter { it.tools.isNotEmpty() }

    val effectiveExpanded = if (needle.isNotEmpty()) filteredGroups.map { it.key }.toSet() else expanded

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenTitle(stringResource(R.string.more_title), stringResource(R.string.more_subtitle)) }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MoreTile(
                    title = stringResource(R.string.read_title),
                    icon = Icons.Default.Search,
                    color = Accent,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenQuickRead
                )
                MoreTile(
                    title = stringResource(R.string.tab_library),
                    icon = Icons.Default.Star,
                    color = Color(0xFF5BA8FF),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenHex
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MoreTile(
                    title = stringResource(R.string.more_dictionaries_full),
                    icon = Icons.Default.List,
                    color = Color(0xFFB18CFF),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDictionaries
                )
                Spacer(Modifier.weight(1f))
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.more_search_hint)) },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.more_clear_search), tint = TextSecondary)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent,
                    unfocusedBorderColor = glassOutlineColor(),
                    cursorColor = Accent,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filteredGroups.isEmpty()) {
            item {
                AppCard {
                    Text(stringResource(R.string.more_no_tool_found), color = TextSecondary, fontSize = 15.sp)
                }
            }
        }

        filteredGroups.forEach { group ->
            val isOpen = effectiveExpanded.contains(group.key)
            item {
                SectionLabel(group.title)
            }
            group.tools.forEach { tool ->
                item {
                    AppCard(onClick = tool.onClick) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(group.color.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(group.icon, contentDescription = null, tint = group.color, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tool.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                if (tool.desc.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(tool.desc, color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (tool.state.isNotBlank()) {
                                Spacer(Modifier.size(8.dp))
                                Text(tool.state, color = TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.size(6.dp))
                            }
                            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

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
private fun MoreTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    AppCard(onClick = onClick, modifier = modifier.height(108.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(color.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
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
                                    target.name + (if (target.link == LinkType.BLE) " · BLE" else stringResource(R.string.ui_788827ab8a)),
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
