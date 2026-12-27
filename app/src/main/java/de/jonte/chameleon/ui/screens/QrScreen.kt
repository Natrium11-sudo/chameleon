package de.jonte.chameleon.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import de.jonte.chameleon.viewmodel.LibraryViewModel

@Composable
fun QrScreen(viewModel: LibraryViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(0) }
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
                Text(stringResource(R.string.qr_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        item {
            NoticeCard(message = stringResource(R.string.qr_large_hint))
        }
        item {
            AppCard {
                Text("Karte wählen", color = TextSecondary, fontSize = 13.sp)
                cards.forEachIndexed { i, c ->
                    SecondaryButton(text = c.name.ifBlank { stringResource(R.string.library_no_name) }, onClick = { selected = i }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                }
            }
        }
        if (card != null) {
            item {
                AppCard {
                    PrimaryButton(text = stringResource(R.string.qr_generate), onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, card.uidHex + " " + card.name)
                        }
                        context.startActivity(Intent.createChooser(intent, context.getString(R.string.io_share)))
                    })
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.qr_scan_unavailable), color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}
