@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.protocol.HfConfig
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.DeviceSettingsState
import de.jonte.chameleon.viewmodel.DeviceSettingsViewModel

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DeviceSettingsScreen(viewModel: DeviceSettingsViewModel, connected: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val animationMode by viewModel.animationMode.collectAsStateWithLifecycle()
    val buttonA by viewModel.buttonA.collectAsStateWithLifecycle()
    val buttonB by viewModel.buttonB.collectAsStateWithLifecycle()
    val buttonALong by viewModel.buttonALong.collectAsStateWithLifecycle()
    val buttonBLong by viewModel.buttonBLong.collectAsStateWithLifecycle()
    val bleKey by viewModel.bleKey.collectAsStateWithLifecycle()
    val bleEnabled by viewModel.blePairingEnabled.collectAsStateWithLifecycle()
    val hfConfig by viewModel.hfConfig.collectAsStateWithLifecycle()

    LaunchedEffect(connected) { if (connected) viewModel.load() }

    var bcc by remember(hfConfig) { mutableStateOf(hfConfig?.bcc?.toString() ?: "") }
    var cl2 by remember(hfConfig) { mutableStateOf(hfConfig?.cl2?.toString() ?: "") }
    var cl3 by remember(hfConfig) { mutableStateOf(hfConfig?.cl3?.toString() ?: "") }
    var rats by remember(hfConfig) { mutableStateOf(hfConfig?.rats?.toString() ?: "") }
    var bleKeyInput by remember(bleKey) { mutableStateOf(bleKey) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = TextPrimary)
                }
                Text(stringResource(R.string.ui_64aaade7a5), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        item {
            AppCard {
                Text(stringResource(R.string.device_settings_animation), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                DropdownPicker(
                    label = stringResource(R.string.device_settings_animation),
                    selected = animationMode,
                    options = listOf(0, 1, 3, 2),
                    labels = listOf(
                        stringResource(R.string.device_settings_animation_full),
                        stringResource(R.string.device_settings_animation_minimal),
                        stringResource(R.string.device_settings_animation_symmetric),
                        stringResource(R.string.device_settings_animation_none)
                    ),
                    onSelected = { viewModel.setAnimationMode(it) },
                    enabled = connected
                )
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.device_settings_keymap), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                ButtonFunctionPicker(stringResource(R.string.device_settings_button_a), buttonA, connected) { viewModel.setButton(65, false, it) }
                ButtonFunctionPicker(stringResource(R.string.device_settings_button_b), buttonB, connected) { viewModel.setButton(66, false, it) }
                ButtonFunctionPicker(stringResource(R.string.device_settings_button_a_long), buttonALong, connected) { viewModel.setButton(65, true, it) }
                ButtonFunctionPicker(stringResource(R.string.device_settings_button_b_long), buttonBLong, connected) { viewModel.setButton(66, true, it) }
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.ui_c3b414887e), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = bleKeyInput,
                    onValueChange = { if (it.length <= 6) bleKeyInput = it },
                    label = { Text(stringResource(R.string.device_settings_ble_pairing_key)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                PrimaryButton(text = stringResource(R.string.action_save), onClick = { viewModel.setBleKey(bleKeyInput) }, enabled = connected && bleKeyInput.length == 6)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.device_settings_ble_pairing_enable), color = TextPrimary, modifier = Modifier.weight(1f))
                    SecondaryButton(text = if (bleEnabled) stringResource(R.string.common_on) else stringResource(R.string.common_off), onClick = { viewModel.setBlePairingEnabled(!bleEnabled) }, enabled = connected)
                }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = stringResource(R.string.device_settings_delete_bonds), onClick = { viewModel.deleteBonds() }, enabled = connected)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.device_settings_hf_config), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bcc, onValueChange = { bcc = it }, label = { Text("BCC") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = cl2, onValueChange = { cl2 = it }, label = { Text("CL2") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cl3, onValueChange = { cl3 = it }, label = { Text("CL3") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rats, onValueChange = { rats = it }, label = { Text("RATS") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                PrimaryButton(
                    text = stringResource(R.string.action_save),
                    onClick = {
                        val cfg = HfConfig(
                            bcc = bcc.toIntOrNull() ?: 0,
                            cl2 = cl2.toIntOrNull() ?: 0,
                            cl3 = cl3.toIntOrNull() ?: 0,
                            rats = rats.toIntOrNull() ?: 0
                        )
                        viewModel.setHfConfig(cfg)
                    },
                    enabled = connected
                )
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.device_settings_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                PrimaryButton(text = stringResource(R.string.ui_fbc6916d08), onClick = { viewModel.saveSettings() }, enabled = connected)
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = stringResource(R.string.device_settings_factory_reset), onClick = { viewModel.factoryReset() }, enabled = connected)
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = stringResource(R.string.device_settings_wipe), onClick = { viewModel.wipeAllData() }, enabled = connected)
            }
        }
        item {
            when (val s = state) {
                is DeviceSettingsState.Running -> NoticeCard(message = s.message)
                is DeviceSettingsState.Done -> NoticeCard(message = s.message, actionText = stringResource(R.string.action_ok), onAction = { viewModel.reset() })
                is DeviceSettingsState.Failed -> NoticeCard(message = s.message, isError = true, actionText = stringResource(R.string.action_ok), onAction = { viewModel.reset() })
                else -> {}
            }
        }
    }
}

@Composable
private fun DropdownPicker(
    label: String,
    selected: Int,
    options: List<Int>,
    labels: List<String>,
    onSelected: (Int) -> Unit,
    enabled: Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (enabled) expanded = !expanded }) {
        OutlinedTextField(
            value = labels.getOrElse(options.indexOf(selected)) { selected.toString() },
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, value ->
                DropdownMenuItem(
                    text = { Text(labels.getOrElse(index) { value.toString() }) },
                    onClick = {
                        expanded = false
                        onSelected(value)
                    }
                )
            }
        }
    }
}

@Composable
private fun ButtonFunctionPicker(label: String, selected: Int, enabled: Boolean, onSelected: (Int) -> Unit) {
    val labels = listOf(
        stringResource(R.string.button_func_none),
        stringResource(R.string.button_func_nextslot),
        stringResource(R.string.button_func_prevslot),
        stringResource(R.string.button_func_clone),
        stringResource(R.string.button_func_battery),
        stringResource(R.string.button_func_fieldgen)
    )
    DropdownPicker(label, selected, (0..5).toList(), labels, onSelected, enabled)
}