package de.jonte.chameleon.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.BatchReadState
import de.jonte.chameleon.viewmodel.BatchReadViewModel

@Composable
fun BatchReadScreen(viewModel: BatchReadViewModel, connected: Boolean, onBack: () -> Unit) {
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
                Text(stringResource(R.string.batch_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        item {
            AppCard {
                Text(stringResource(R.string.batch_hint), color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                when (val s = state) {
                    is BatchReadState.Running -> Text(stringResource(R.string.batch_progress, s.count), color = TextPrimary, fontSize = 14.sp)
                    is BatchReadState.Done -> Text(stringResource(R.string.dyn_f6f63601, s.count), color = TextPrimary, fontSize = 14.sp)
                    is BatchReadState.Failed -> Text(s.message, color = TextPrimary, fontSize = 14.sp)
                    BatchReadState.Cancelled -> Text(stringResource(R.string.ui_4a206f7c63), color = TextPrimary, fontSize = 14.sp)
                    else -> {}
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(text = stringResource(R.string.batch_start), onClick = { viewModel.start() }, enabled = connected && state !is BatchReadState.Running)
                    SecondaryButton(text = stringResource(R.string.action_stop), onClick = { viewModel.stop() }, enabled = state is BatchReadState.Running)
                }
            }
        }
    }
}