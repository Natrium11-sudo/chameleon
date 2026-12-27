package de.jonte.chameleon.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import de.jonte.chameleon.protocol.KeyDictionary
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.DictionaryDownloadState
import de.jonte.chameleon.viewmodel.DictionaryDownloadViewModel

@Composable
fun DictionaryDownloadScreen(viewModel: DictionaryDownloadViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsStateWithLifecycle().value
    val downloaded = viewModel.downloaded.collectAsStateWithLifecycle().value
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkUrl by remember { mutableStateOf("") }
    var linkName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            viewModel.importUri(uri) { msg -> message = msg }
        }
    }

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
                Text("Wörterbücher", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        if (state is DictionaryDownloadState.Running) {
            val r = state as DictionaryDownloadState.Running
            item {
                AppCard {
                    Text(r.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { r.progress }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text("${r.index}/${r.total}", color = TextSecondary, fontSize = 12.sp)
                }
            }
        }
        (state as? DictionaryDownloadState.Done)?.let { d ->
            item { NoticeCard(d.message) }
        }
        (state as? DictionaryDownloadState.Failed)?.let { f ->
            item { NoticeCard(f.message, isError = true) }
        }
        message?.let { item { NoticeCard(it) } }

        item {
            AppCard {
                Text("Herunterladen", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(text = "Alle herunterladen", onClick = { viewModel.downloadAll() })
                    SecondaryButton(text = "Link importieren", onClick = { showLinkDialog = true })
                    SecondaryButton(text = "Datei importieren", onClick = { picker.launch(arrayOf("*/*")) })
                }
            }
        }

        items(items) { item ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(item.url, color = TextSecondary, fontSize = 11.sp)
                    }
                    SecondaryButton(text = "Download", onClick = { viewModel.downloadOne(item) })
                }
            }
        }

        item {
            Text("Heruntergeladen", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        }
        items(downloaded) { dict ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(dict.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("${dict.keys.size} Schlüssel", color = TextSecondary, fontSize = 12.sp)
                    }
                    SecondaryButton(text = "Export", onClick = { message = viewModel.exportDictionary(dict) })
                    Spacer(Modifier.height(0.dp))
                    SecondaryButton(text = "Löschen", onClick = { viewModel.deleteDictionary(dict) })
                }
            }
        }
    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            containerColor = if (de.jonte.chameleon.ui.LocalAppThemeMode.current == de.jonte.chameleon.data.AppThemeMode.LIQUID_GLASS) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.55f) else de.jonte.chameleon.ui.Surface2,
            title = { Text("Link importieren") },
            text = {
                Column {
                    OutlinedTextField(value = linkName, onValueChange = { linkName = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = linkUrl, onValueChange = { linkUrl = it }, label = { Text("URL") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.downloadUrl(linkUrl, linkName.ifBlank { "Importiert" })
                    showLinkDialog = false
                }) { Text("Importieren") }
            },
            dismissButton = { TextButton(onClick = { showLinkDialog = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}