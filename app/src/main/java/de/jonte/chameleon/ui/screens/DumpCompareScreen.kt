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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.protocol.DumpDiff
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.LibraryViewModel

@Composable
fun DumpCompareScreen(viewModel: LibraryViewModel, onBack: () -> Unit) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    var left by remember { mutableStateOf(0) }
    var right by remember { mutableStateOf(if (cards.size > 1) 1 else 0) }
    val a = cards.getOrNull(left)
    val b = cards.getOrNull(right)
    val diff = if (a != null && b != null) DumpDiff.compareBlocks(a.blocks, b.blocks) else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = TextPrimary)
                }
                Text(stringResource(R.string.compare_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.compare_left), color = TextSecondary, fontSize = 13.sp)
                cards.forEachIndexed { i, c ->
                    SecondaryButton(text = c.name.ifBlank { stringResource(R.string.compare_no_name) }, onClick = { left = i }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                }
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.compare_right), color = TextSecondary, fontSize = 13.sp)
                cards.forEachIndexed { i, c ->
                    SecondaryButton(text = c.name.ifBlank { stringResource(R.string.compare_no_name) }, onClick = { right = i }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                }
            }
        }
        if (diff != null) {
            item {
                AppCard(highlighted = true) {
                    Text(diff.summary, color = Accent, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.compare_blocks, diff.blocksCompared), color = TextSecondary, fontSize = 13.sp)
                    Text(stringResource(R.string.compare_changed_blocks, diff.changedBlocks.size), color = TextSecondary, fontSize = 13.sp)
                }
            }
            items(diff.changedBlocks) { d ->
                AppCard {
                    Text(stringResource(R.string.dyn_506cf6f3, "%02X".format(d.blockIndex), d.changedBytes), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(stringResource(R.string.dyn_8ff84861, d.byteOffsets.joinToString(", ")), color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}
