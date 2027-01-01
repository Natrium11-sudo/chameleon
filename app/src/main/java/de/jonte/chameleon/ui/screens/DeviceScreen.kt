package de.jonte.chameleon.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.device.DeviceState
import de.jonte.chameleon.device.DeviceTarget
import de.jonte.chameleon.device.LinkType
import de.jonte.chameleon.device.ScanError
import de.jonte.chameleon.protocol.DeviceModel
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.LabeledValue
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.ProgressCard
import de.jonte.chameleon.ui.ScreenTitle
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.SectionLabel
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.Warn
import de.jonte.chameleon.viewmodel.DeviceViewModel

import androidx.compose.ui.platform.LocalContext

@Composable
fun DeviceScreen(
    viewModel: DeviceViewModel,
    onRequestBlePermissions: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val info by viewModel.info.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val usb by viewModel.usbResults.collectAsStateWithLifecycle()
    val ble by viewModel.bleResults.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val scanError by viewModel.scanError.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenTitle(stringResource(R.string.device_title), stringResource(R.string.device_subtitle)) }

        if (message != null) {
            item {
                NoticeCard(
                    message = message!!,
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.consumeMessage() }
                )
            }
        }

        val s = state
        if (s is DeviceState.Error) {
            item {
                NoticeCard(
                    message = connectionErrorText(s.reason),
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.dismissConnectionError() }
                )
            }
        }

        if (busy || s is DeviceState.Connecting) {
            val targetName = (s as? DeviceState.Connecting)?.target?.name ?: ""
            item {
                ProgressCard(
                    title = stringResource(R.string.device_connecting, targetName),
                    progress = null,
                    onStop = { viewModel.disconnect() }
                )
            }
        }

        if (info != null && s is DeviceState.Connected) {
            val i = info!!
            item {
                AppCard(highlighted = true) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (i.model == DeviceModel.ULTRA) stringResource(R.string.model_ultra) else stringResource(R.string.model_lite),
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = de.jonte.chameleon.ui.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (i.dfu) Warn.copy(alpha = 0.2f) else Accent.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = if (i.dfu) stringResource(R.string.connection_dfu) else if (i.isBle) stringResource(R.string.connection_ble) else stringResource(R.string.connection_usb),
                                color = if (i.dfu) Warn else Accent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (i.dfu) {
                        Text(stringResource(R.string.device_dfu_card_hint), color = TextSecondary, fontSize = 14.sp)
                    } else {
                        LabeledValue(stringResource(R.string.device_firmware), i.firmware.toString())
                        i.battery?.let { b ->
                            LabeledValue(
                                stringResource(R.string.device_battery),
                                stringResource(R.string.device_battery_value, b.percent, b.voltageMv)
                            )
                        }
                        LabeledValue(
                            stringResource(R.string.device_mode),
                            if (i.readerMode) stringResource(R.string.device_mode_reader) else stringResource(R.string.device_mode_emulator)
                        )
                        if (i.chipId.isNotEmpty()) LabeledValue(stringResource(R.string.device_chip_id), i.chipId, mono = true)
                        if (i.bleAddress.isNotEmpty() && i.bleAddress != "--") {
                            LabeledValue(stringResource(R.string.device_ble_address), i.bleAddress, mono = true)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (!i.dfu) {
                        SecondaryButton(
                            text = stringResource(R.string.device_refresh),
                            onClick = { viewModel.refresh() },
                            icon = Icons.Default.Refresh
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    SecondaryButton(
                        text = stringResource(R.string.device_disconnect),
                        onClick = { viewModel.disconnect() },
                        tint = de.jonte.chameleon.ui.Danger
                    )
                }
            }
            if (!i.dfu) {
                item {
                    AppCard {
                        Text(
                            stringResource(R.string.device_emulation_title),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            color = de.jonte.chameleon.ui.TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (i.readerMode) stringResource(R.string.device_emulation_stopped) else stringResource(R.string.device_emulation_running),
                            color = if (i.readerMode) TextSecondary else Accent,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        if (i.readerMode) {
                            PrimaryButton(
                                text = stringResource(R.string.device_emulation_start),
                                onClick = { viewModel.startEmulation() },
                                icon = Icons.Default.PlayArrow
                            )
                        } else {
                            SecondaryButton(
                                text = stringResource(R.string.device_emulation_stop),
                                onClick = { viewModel.stopEmulation() },
                                tint = Warn
                            )
                        }
                    }
                }
            }
        } else if (s !is DeviceState.Connecting) {
            item {
                AppCard {
                    if (scanning) {
                        ProgressCard(
                            title = stringResource(R.string.device_scanning),
                            progress = null,
                            onStop = { viewModel.stopScan() }
                        )
                    } else {
                        PrimaryButton(
                            text = stringResource(R.string.device_scan_start),
                            onClick = { viewModel.scan() },
                            icon = Icons.Default.Search
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.device_hint), color = TextSecondary, fontSize = 13.sp)
                }
            }
            if (scanError != null) {
                item {
                    val err = scanError!!
                    NoticeCard(
                        message = when (err) {
                            ScanError.BLUETOOTH_OFF -> stringResource(R.string.scan_error_bluetooth_off)
                            ScanError.PERMISSION_MISSING -> stringResource(R.string.scan_error_permission)
                            ScanError.FAILED -> stringResource(R.string.scan_error_failed)
                        },
                        isError = true,
                        actionText = if (err == ScanError.PERMISSION_MISSING) stringResource(R.string.action_grant_permissions) else null,
                        onAction = if (err == ScanError.PERMISSION_MISSING) ({ onRequestBlePermissions() }) else null
                    )
                }
            }
            if (scanning || usb.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.device_usb_section)) }
            }
            if (usb.isEmpty() && !scanning) {
                item { Text(stringResource(R.string.device_no_usb), color = TextSecondary, fontSize = 14.sp) }
            }
            items(usb, key = { context.getString(R.string.dyn_db871b43, it.id) }) { target ->
                TargetCard(target) { viewModel.connect(target) }
            }
            if (scanning || ble.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.device_ble_section)) }
            }
            if (ble.isEmpty() && scanning) {
                item { Text(stringResource(R.string.device_searching_ble), color = TextSecondary, fontSize = 14.sp) }
            }
            items(ble, key = { context.getString(R.string.dyn_cd522861, it.id) }) { target ->
                TargetCard(target) { viewModel.connect(target) }
            }
        }
    }
}

@Composable
private fun TargetCard(target: DeviceTarget, onConnect: () -> Unit) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = target.name.ifBlank { stringResource(R.string.device_unknown_name) },
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = de.jonte.chameleon.ui.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = if (target.dfu) Warn.copy(alpha = 0.2f) else de.jonte.chameleon.ui.Surface2
            ) {
                Text(
                    text = when {
                        target.dfu -> stringResource(R.string.connection_dfu)
                        target.link == LinkType.USB -> stringResource(R.string.connection_usb)
                        else -> stringResource(R.string.connection_ble)
                    },
                    color = if (target.dfu) Warn else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when {
                    target.model == DeviceModel.ULTRA -> stringResource(R.string.model_ultra)
                    target.model == DeviceModel.LITE -> stringResource(R.string.model_lite)
                    else -> stringResource(R.string.device_unknown_name)
                } + (target.rssi?.let { stringResource(R.string.dyn_fc8778e2, it) } ?: ""),
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))
        SecondaryButton(
            text = stringResource(R.string.device_connect),
            onClick = onConnect,
            icon = Icons.Default.PlayArrow
        )
    }
}

@Composable
private fun connectionErrorText(reason: de.jonte.chameleon.device.ConnectionError): String = when (reason) {
    de.jonte.chameleon.device.ConnectionError.USB_PERMISSION_DENIED -> stringResource(R.string.error_usb_permission)
    de.jonte.chameleon.device.ConnectionError.USB_OPEN_FAILED -> stringResource(R.string.error_usb_open)
    de.jonte.chameleon.device.ConnectionError.BLE_CONNECT_FAILED -> stringResource(R.string.error_ble_connect)
    de.jonte.chameleon.device.ConnectionError.NOT_A_CHAMELEON -> stringResource(R.string.error_not_chameleon)
    de.jonte.chameleon.device.ConnectionError.DEVICE_LOST -> stringResource(R.string.error_disconnected)
    else -> stringResource(R.string.error_unknown)
}
