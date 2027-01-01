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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.protocol.Hex
import de.jonte.chameleon.protocol.MifareUtil
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.LibraryViewModel

@Composable
fun DumpKeysScreen(viewModel: LibraryViewModel, onBack: () -> Unit) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<String?>(null) }
    val card = cards.firstOrNull { it.id == selected }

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
                Text(stringResource(R.string.ui_3813ddacec), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.ui_3d0f62259e), color = TextSecondary, fontSize = 13.sp)
                cards.forEach { c ->
                    SecondaryButton(text = c.name.ifBlank { c.id }, onClick = { selected = c.id }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                }
            }
        }
        if (card != null) {
            val keys = extractKeys(card)
            item {
                AppCard {
                    Text(card.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    if (keys.isEmpty()) {
                        Text(stringResource(R.string.ui_338892ed1b), color = TextSecondary, fontSize = 13.sp)
                    } else {
                        keys.forEach { (sector, a, b) ->
                            Text(stringResource(R.string.dyn_f8b79b56, sector, a, b), color = Accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun extractKeys(card: de.jonte.chameleon.protocol.SavedCard): List<Triple<Int, String, String>> {
    val out = mutableListOf<Triple<Int, String, String>>()
    if (!card.tagType.isMifareClassic) return out
    val blocks = card.blocks
    var sector = 0
    var blockIndex = 0
    while (blockIndex < blocks.size) {
        val count = MifareUtil.blockCountOfSector(sector)
        val trailerIndex = blockIndex + count - 1
        val entry = blocks.getOrNull(trailerIndex) ?: ""
        if (entry.length == 32) {
            val bytes = Hex.decode(entry)
            val keyA = Hex.encode(bytes.copyOfRange(0, 6))
            val keyB = Hex.encode(bytes.copyOfRange(10, 16))
            out.add(Triple(sector, keyA, keyB))
        }
        blockIndex += count
        sector++
        if (sector >= MifareUtil.sectorCount(card.tagType)) break
    }
    return out
}
