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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.protocol.toHex
import de.jonte.chameleon.viewmodel.RawHfViewModel

@Composable
fun RawHfScreen(viewModel: RawHfViewModel, connected: Boolean, onBack: () -> Unit) {
    val response by viewModel.response.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    var data by remember { mutableStateOf("") }
    var timeout by remember { mutableStateOf("100") }
    var appendCrc by remember { mutableStateOf(true) }
    var autoSelect by remember { mutableStateOf(true) }
    var keepField by remember { mutableStateOf(false) }
    var activateField by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader(stringResource(R.string.raw_hf_title), onBack)
                Text(stringResource(R.string.ui_e4249e73), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        if (message != null) item { NoticeCard(message = message!!, isError = true, actionText = stringResource(R.string.action_ok), onAction = { viewModel.consumeMessage() }) }
        item {
            AppCard {
                OutlinedTextField(value = data, onValueChange = { data = it }, label = { Text(stringResource(R.string.ui_1b24c600)) }, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, color = TextPrimary), colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = timeout, onValueChange = { timeout = it }, label = { Text(stringResource(R.string.ui_db1fd96d)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                RowToggle(stringResource(R.string.ui_3abc9f8de1), appendCrc) { appendCrc = it }
                RowToggle("Auto-Select", autoSelect) { autoSelect = it }
                RowToggle(stringResource(R.string.ui_8c4279ee), keepField) { keepField = it }
                RowToggle(stringResource(R.string.ui_9d0dbc6b), activateField) { activateField = it }
                Spacer(Modifier.height(10.dp))
                PrimaryButton(text = stringResource(R.string.action_send), onClick = { viewModel.send(data, timeout.toIntOrNull() ?: 100, appendCrc, autoSelect, keepField, activateField) }, enabled = connected && !busy && data.isNotBlank())
            }
        }
        response?.let { bytes ->
            item {
                AppCard {
                    Text(stringResource(R.string.dyn_f2debb76, bytes.size), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(bytes.toHex(spaced = true), color = Accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun RowToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextSecondary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00201A), checkedTrackColor = Accent))
    }
}

@Composable
private fun tfColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent, unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(), cursorColor = Accent,
    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
)