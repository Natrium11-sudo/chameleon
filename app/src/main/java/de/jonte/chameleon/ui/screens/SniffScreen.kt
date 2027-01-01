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
import de.jonte.chameleon.protocol.toHex
import de.jonte.chameleon.viewmodel.SniffState
import de.jonte.chameleon.viewmodel.SniffViewModel

@Composable
fun SniffScreen(viewModel: SniffViewModel, connected: Boolean, onBack: () -> Unit, onOpenHfSniff: () -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val data by viewModel.data.collectAsStateWithLifecycle()
    val exportPath by viewModel.exportPath.collectAsStateWithLifecycle()
    var duration by remember { mutableStateOf("1000") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader(stringResource(R.string.sniff_screen_title), onBack)
                Text(stringResource(R.string.ui_dc5316a859), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        (state as? SniffState.Failed)?.let { item { NoticeCard(it.message, isError = true) } }
        (state as? SniffState.Done)?.let { item { NoticeCard(it.message) } }
        exportPath?.let { item { NoticeCard(it) } }
        item {
            AppCard {
                OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text(stringResource(R.string.ui_e6e01f6a)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(text = stringResource(R.string.ui_a23ae91a), onClick = { viewModel.sniffHf(duration.toIntOrNull() ?: 1000) }, enabled = connected)
                    SecondaryButton(text = stringResource(R.string.ui_22951284), onClick = { viewModel.sniffLf(duration.toIntOrNull() ?: 1000) }, enabled = connected)
                }
            }
        }
        data?.let { bytes ->
            item {
                AppCard {
                    Text(stringResource(R.string.dyn_fcb0b4e0, bytes.size), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(bytes.toHex(spaced = true), color = Accent, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(text = stringResource(R.string.ui_f3e4fadb9e), onClick = { viewModel.export() })
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(text = stringResource(R.string.more_detailed_hf_sniffing), onClick = onOpenHfSniff)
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