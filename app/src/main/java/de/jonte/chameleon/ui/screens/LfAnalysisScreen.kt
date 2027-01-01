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
import de.jonte.chameleon.protocol.toHex
import de.jonte.chameleon.viewmodel.LfAnalysisViewModel

@Composable
fun LfAnalysisScreen(viewModel: LfAnalysisViewModel, connected: Boolean, onBack: () -> Unit) {
    val samples by viewModel.samples.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    var timeout by remember { mutableStateOf("2000") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader(stringResource(R.string.lf_analysis_title), onBack)
                Text(stringResource(R.string.ui_5562ee7f35), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        if (message != null) item { NoticeCard(message = message!!, isError = true, actionText = stringResource(R.string.action_ok), onAction = { viewModel.consumeMessage() }) }
        item {
            AppCard {
                OutlinedTextField(value = timeout, onValueChange = { timeout = it }, label = { Text(stringResource(R.string.ui_be249a39)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(text = stringResource(R.string.ui_33ccf870), onClick = { viewModel.capture(timeout.toIntOrNull() ?: 2000) }, enabled = connected && !busy, modifier = Modifier.weight(1f))
                    SecondaryButton(text = stringResource(R.string.ui_57fecec925), onClick = { viewModel.readAdc() }, enabled = connected && !busy, modifier = Modifier.weight(1f))
                }
            }
        }
        samples?.let { data ->
            item {
                AppCard {
                    Text(stringResource(R.string.dyn_6c17dc9a, data.size), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.dyn_18fb3efc, data.minOrNull()?.toInt()?.and(0xFF) ?: 0, data.maxOrNull()?.toInt()?.and(0xFF) ?: 0, if (data.isEmpty()) 0 else data.map { it.toInt() and 0xFF }.average().toInt()), color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(data.toHex(spaced = true), color = Accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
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