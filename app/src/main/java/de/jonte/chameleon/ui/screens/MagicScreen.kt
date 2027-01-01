package de.jonte.chameleon.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.LibraryViewModel

@Composable
fun MagicScreen(viewModel: LibraryViewModel, connected: Boolean, onBack: () -> Unit) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val op by viewModel.op.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(0) }
    var magicType by remember { mutableStateOf("Gen1a") }
    val card = cards.getOrNull(selected)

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
                Text(stringResource(R.string.magic_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.magic_subtitle), color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.magic_warning), color = de.jonte.chameleon.ui.Warn, fontSize = 13.sp)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.magic_type), color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Gen1a", "Gen2/CUID", "Gen3", "Gen4/UMC", "USCUID", "T5577").forEach { t ->
                        SecondaryButton(
                            text = t,
                            onClick = { magicType = t },
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.dyn_75e78199, magicType), color = Accent, fontSize = 13.sp)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.ui_3d0f62259e), color = TextSecondary, fontSize = 13.sp)
                cards.forEachIndexed { i, c ->
                    SecondaryButton(text = c.name.ifBlank { stringResource(R.string.library_no_name) }, onClick = { selected = i }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                }
            }
        }
        if (card != null) {
            item {
                AppCard {
                    Text(card.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton(
                        text = stringResource(R.string.magic_write_dump),
                        onClick = { viewModel.writeToCard(card) },
                        enabled = connected && op !is de.jonte.chameleon.viewmodel.LibraryOpState.Running
                    )
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(
                        text = stringResource(R.string.magic_uid_only),
                        onClick = { card?.let { viewModel.writeUidOnly(it, magicType) } },
                        enabled = connected && card != null && op !is de.jonte.chameleon.viewmodel.LibraryOpState.Running
                    )
                }
            }
        }
        item {
            when (val o = op) {
                is de.jonte.chameleon.viewmodel.LibraryOpState.Running -> NoticeCard(message = stringResource(R.string.ui_a35c8073), actionText = null, onAction = {})
                is de.jonte.chameleon.viewmodel.LibraryOpState.Done -> NoticeCard(message = "Fertig.", actionText = stringResource(R.string.action_ok), onAction = { viewModel.dismissOp() })
                is de.jonte.chameleon.viewmodel.LibraryOpState.Failed -> NoticeCard(message = o.message, isError = true, actionText = stringResource(R.string.action_ok), onAction = { viewModel.dismissOp() })
                else -> {}
            }
        }
    }
}
