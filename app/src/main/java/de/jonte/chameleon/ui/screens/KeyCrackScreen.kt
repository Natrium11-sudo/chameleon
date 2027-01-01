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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.screens.BackHeader
import de.jonte.chameleon.viewmodel.KeyCrackState
import de.jonte.chameleon.viewmodel.KeyCrackViewModel

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun KeyCrackScreen(viewModel: KeyCrackViewModel, connected: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val dicts by viewModel.dictionaries.collectAsStateWithLifecycle()
    var selectedId by remember { mutableStateOf(dicts.firstOrNull()?.id ?: "") }
    var expanded by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf("sectors") }
    var block by remember { mutableStateOf("4") }
    var keyType by remember { mutableStateOf('A') }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader(stringResource(R.string.ui_6dc754b555), onBack)
                Text(stringResource(R.string.ui_194558b146), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        (state as? KeyCrackState.Failed)?.let { item { NoticeCard(it.message, isError = true) } }
        (state as? KeyCrackState.Done)?.let { item { NoticeCard(it.message) } }
        item {
            AppCard {
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = dicts.firstOrNull { it.id == selectedId }?.name ?: selectedId,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.ui_d9f5b980e1)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        colors = tfColors(),
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        dicts.forEach { d ->
                            DropdownMenuItem(text = { Text(stringResource(R.string.dyn_687fb9f3, d.name, d.keys.size)) }, onClick = { selectedId = d.id; expanded = false })
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(text = if (mode == "sectors") stringResource(R.string.ui_b5818065a6) else stringResource(R.string.ui_b5818065a6), onClick = { mode = "sectors" })
                    SecondaryButton(text = if (mode == "block") stringResource(R.string.ui_82dd2cdf36) else stringResource(R.string.ui_82dd2cdf36), onClick = { mode = "block" })
                }
                if (mode == "block") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = block, onValueChange = { block = it }, label = { Text(stringResource(R.string.ui_82dd2cdf36)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(text = stringResource(R.string.ui_7d9ceece), onClick = { keyType = 'A' })
                        SecondaryButton(text = stringResource(R.string.ui_5b786e89), onClick = { keyType = 'B' })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(text = stringResource(R.string.ui_5af98a0f46), onClick = {
                        if (mode == "sectors") viewModel.crackSectors(selectedId) else viewModel.crackBlock(selectedId, block.toIntOrNull() ?: 4, keyType)
                    }, enabled = connected && selectedId.isNotBlank())
                    SecondaryButton(text = "Stop", onClick = { viewModel.stop() })
                }
            }
        }
        if (results.isNotEmpty()) {
            item { Text(stringResource(R.string.ui_a97b8c9da6), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp) }
            items(results) { r ->
                AppCard {
                    Text(stringResource(R.string.dyn_3e754a61, r.sectorOrBlock, r.keyType ?: ""), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(r.key, color = Accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun tfColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent, unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(), cursorColor = Accent,
    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
)