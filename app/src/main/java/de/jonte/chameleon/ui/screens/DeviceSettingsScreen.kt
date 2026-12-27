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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.DeviceSettingsState
import de.jonte.chameleon.viewmodel.DeviceSettingsViewModel

@Composable
fun DeviceSettingsScreen(viewModel: DeviceSettingsViewModel, connected: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
                Text("Geräte-Einstellungen", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        item {
            AppCard {
                Text("Tastenbelegung A/B, Bluetooth-PIN und LED-Animationen werden von der offiziellen Firmware nicht über Befehle bereitgestellt.", color = TextSecondary, fontSize = 13.sp)
            }
        }
        item {
            AppCard {
                Text("Einstellungen", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                PrimaryButton(text = "Einstellungen speichern", onClick = { viewModel.saveSettings() }, enabled = connected)
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = "Werksreset", onClick = { viewModel.factoryReset() }, enabled = connected)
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
