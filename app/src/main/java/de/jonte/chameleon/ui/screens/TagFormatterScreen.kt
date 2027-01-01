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
import de.jonte.chameleon.viewmodel.TagFormatState
import de.jonte.chameleon.viewmodel.TagFormatterViewModel

@Composable
fun TagFormatterScreen(viewModel: TagFormatterViewModel, connected: Boolean, onBack: () -> Unit) {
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
                Text("Tag-Formatter", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        item {
            AppCard {
                Text(stringResource(R.string.ui_ce43ef3f11), color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                PrimaryButton(text = "Formatieren", onClick = { viewModel.format() }, enabled = connected && state !is TagFormatState.Running)
            }
        }
        item {
            when (val s = state) {
                is TagFormatState.Running -> NoticeCard(message = stringResource(R.string.dyn_a339aad5, "%.0f".format(s.progress * 100)))
                is TagFormatState.Done -> NoticeCard(message = s.message, actionText = stringResource(R.string.action_ok), onAction = { viewModel.reset() })
                is TagFormatState.Failed -> NoticeCard(message = s.message, isError = true, actionText = stringResource(R.string.action_ok), onAction = { viewModel.reset() })
                is TagFormatState.Cancelled -> NoticeCard(message = stringResource(R.string.ui_4a206f7c63), isError = true, actionText = stringResource(R.string.action_ok), onAction = { viewModel.reset() })
                else -> {}
            }
        }
    }
}
