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
import de.jonte.chameleon.viewmodel.ReadState
import de.jonte.chameleon.viewmodel.ReadViewModel

@Composable
fun QuickReadScreen(viewModel: ReadViewModel, connected: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val slotWrite by viewModel.slotWrite.collectAsStateWithLifecycle()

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
                Text(stringResource(R.string.quick_read_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        item {
            AppCard {
                Text(stringResource(R.string.ui_9fefd1d628), color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                PrimaryButton(text = stringResource(R.string.quick_read_start), onClick = { viewModel.quickRead() }, enabled = connected && state !is ReadState.Running)
            }
        }
        item {
            when (val s = state) {
                is ReadState.Running -> NoticeCard(message = stringResource(R.string.dyn_72fa474e, "%.0f".format(s.progress * 100)))
                is ReadState.HfDone -> NoticeCard(message = stringResource(R.string.dyn_c75ad166, s.result.scan.tagType.name))
                is ReadState.Failed -> NoticeCard(message = s.message, isError = true)
                is ReadState.Cancelled -> NoticeCard(message = stringResource(R.string.ui_4a206f7c63), isError = true)
                else -> {}
            }
            when (val s = slotWrite) {
                is de.jonte.chameleon.viewmodel.SlotWriteResult.Running -> NoticeCard(message = stringResource(R.string.dyn_f38c21d9, "%.0f".format(s.progress * 100)))
                is de.jonte.chameleon.viewmodel.SlotWriteResult.Done -> NoticeCard(message = stringResource(R.string.ui_3458ba8959))
                is de.jonte.chameleon.viewmodel.SlotWriteResult.Failed -> NoticeCard(message = s.message, isError = true)
                else -> {}
            }
        }
    }
}
