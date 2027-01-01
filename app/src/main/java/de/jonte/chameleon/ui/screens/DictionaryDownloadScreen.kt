package de.jonte.chameleon.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.data.AppThemeMode
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.Danger
import de.jonte.chameleon.ui.LocalAppThemeMode
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.SectionLabel
import de.jonte.chameleon.ui.Surface1
import de.jonte.chameleon.ui.Surface2
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.glassOutlineColor
import de.jonte.chameleon.viewmodel.DictionaryDownloadState
import de.jonte.chameleon.viewmodel.DictionaryDownloadViewModel
import de.jonte.chameleon.viewmodel.DictionaryViewModel
import de.jonte.chameleon.viewmodel.DictionaryMessage
import de.jonte.chameleon.viewmodel.DictionaryItemStatus

@Composable
fun DictionaryDownloadScreen(viewModel: DictionaryDownloadViewModel, onBack: () -> Unit, dictionaryViewModel: DictionaryViewModel? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsStateWithLifecycle().value
    val downloaded = viewModel.downloaded.collectAsStateWithLifecycle().value
    val itemStatus by viewModel.itemStatus.collectAsStateWithLifecycle()
    val itemErrors by viewModel.itemErrors.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader(stringResource(R.string.dictionaries_title), onBack)
                Text(
                    "Schlüssellisten für die MIFARE-Classic-Wiederherstellung laden und verwalten.",
                    color = TextSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }

        when (val s = state) {
            is DictionaryDownloadState.Running -> item {
                AppCard(highlighted = true) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(
                            s.name,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("${s.index} / ${s.total}", color = TextSecondary, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { s.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = Accent,
                        trackColor = de.jonte.chameleon.ui.Surface3
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Wird heruntergeladen…", color = TextSecondary, fontSize = 12.sp)
                }
            }
            is DictionaryDownloadState.Done -> item {
                NoticeCard(
                    message = s.message,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.reset() }
                )
            }
            is DictionaryDownloadState.Failed -> item {
                NoticeCard(
                    message = s.message,
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.reset() }
                )
            }
            DictionaryDownloadState.Idle -> {}
        }
        message?.let { msg ->
            item {
                NoticeCard(
                    message = msg,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { message = null }
                )
            }
        }

        item {
            AppCard {
                Text("Wörterbücher laden", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Lädt alle verfügbaren Schlüssellisten von Proxmark3 und Flipper Zero. Du kannst auch eine eigene Datei oder einen Link importieren.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(14.dp))
                PrimaryButton(
                    text = "Alle herunterladen",
                    onClick = { viewModel.downloadAll() },
                    enabled = !busy
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        SecondaryButton(
                            text = "Link importieren",
                            onClick = { showLinkDialog = true },
                            enabled = !busy
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        SecondaryButton(
                            text = "Datei importieren",
                            onClick = { picker.launch(arrayOf("*/*")) },
                            enabled = !busy
                        )
                    }
                }
            }
        }

        item { SectionLabel("Verfügbare Wörterbücher (${items.size})") }

        items(items, key = { it.id }) { item ->
            val status = itemStatus[item.id]
            val savedCount = downloaded.firstOrNull { it.id == item.id }?.keys?.size
            AppCard {
                Text(item.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    item.url,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                when (status) {
                    DictionaryItemStatus.LOADING -> {
                        Text("Wird geladen…", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    DictionaryItemStatus.DONE -> {
                        Text(
                            if (savedCount != null) "Gespeichert · $savedCount Schlüssel" else "Gespeichert",
                            color = Accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    DictionaryItemStatus.FAILED -> {
                        Text(
                            "Fehlgeschlagen: ${itemErrors[item.id] ?: "Download fehlgeschlagen."}",
                            color = Danger,
                            fontSize = 12.sp
                        )
                    }
                    null -> {
                        Text(
                            if (savedCount != null) "Geladen · $savedCount Schlüssel" else "Noch nicht geladen",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SecondaryButton(
                    text = if (savedCount != null) "Erneut laden" else "Herunterladen",
                    onClick = { viewModel.downloadOne(item) },
                    enabled = !busy
                )
            }
        }

        item { SectionLabel("Heruntergeladen (${downloaded.size})") }

        if (downloaded.isEmpty()) {
            item {
                AppCard {
                    Text("Noch keine Wörterbücher heruntergeladen.", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tippe oben auf „Alle herunterladen“ oder importiere eine Datei bzw. einen Link.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(downloaded, key = { it.id }) { dict ->
                AppCard {
                    Text(dict.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(Modifier.height(2.dp))
                    Text("${dict.keys.size} Schlüssel", color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) {
                            SecondaryButton(
                                text = "Export",
                                onClick = { message = viewModel.exportDictionary(dict) }
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            SecondaryButton(
                                text = "Löschen",
                                onClick = { viewModel.deleteDictionary(dict) },
                                tint = Danger
                            )
                        }
                    }
                }
            }
        }

        if (dictionaryViewModel != null) {
            val dv = dictionaryViewModel
            item {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val dicts by dv.dictionaries.collectAsStateWithLifecycle()
                    val msg by dv.message.collectAsStateWithLifecycle()
                    var uname by remember { mutableStateOf("") }
                    var ukeys by remember { mutableStateOf("") }
                    SectionLabel("Eigene Wörterbücher (${dicts.count { !it.builtIn }})")
                    dicts.filter { !it.builtIn }.forEach { d ->
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(d.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    Text("${d.keys.size} Schlüssel", color = TextSecondary, fontSize = 12.sp)
                                }
                                SecondaryButton(
                                    text = stringResource(R.string.action_delete),
                                    onClick = { dv.delete(d.id) },
                                    tint = Danger,
                                    modifier = Modifier.size(width = 110.dp, height = 44.dp)
                                )
                            }
                        }
                    }
                    msg?.let { m ->
                        val txt = when (m) {
                            DictionaryMessage.NAME_MISSING -> stringResource(R.string.dictionaries_name_missing)
                            DictionaryMessage.NO_KEYS -> stringResource(R.string.dictionaries_no_keys)
                            DictionaryMessage.ADDED -> stringResource(R.string.dictionaries_added)
                        }
                        NoticeCard(
                            message = txt,
                            isError = m != DictionaryMessage.ADDED,
                            actionText = stringResource(R.string.action_ok),
                            onAction = { dv.clearMessage() }
                        )
                    }
                    AppCard {
                        Text("Eigenes Wörterbuch anlegen", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = uname,
                            onValueChange = { uname = it },
                            placeholder = { Text(stringResource(R.string.dictionaries_name_hint)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Accent,
                                unfocusedBorderColor = glassOutlineColor(),
                                cursorColor = Accent,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = ukeys,
                            onValueChange = { ukeys = it },
                            placeholder = { Text(stringResource(R.string.dictionaries_keys_hint)) },
                            minLines = 4,
                            maxLines = 8,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, color = TextPrimary),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Accent,
                                unfocusedBorderColor = glassOutlineColor(),
                                cursorColor = Accent,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(
                            text = stringResource(R.string.dictionaries_add_button),
                            onClick = {
                                if (dv.add(uname, ukeys)) {
                                    uname = ""
                                    ukeys = ""
                                }
                            },
                            enabled = uname.isNotBlank() && ukeys.isNotBlank()
                        )
                    }
                }
            }
        }

    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            containerColor = if (LocalAppThemeMode.current == AppThemeMode.LIQUID_GLASS) Surface1.copy(alpha = 0.55f) else Surface2,
            title = { Text("Link importieren", color = TextPrimary) },
            text = {
                Column {
                    Text(
                        "Lade eine Wörterbuch-Datei direkt von einer HTTPS-Adresse.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = linkName,
                        onValueChange = { linkName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = glassOutlineColor(),
                            cursorColor = Accent,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = linkUrl,
                        onValueChange = { linkUrl = it },
                        label = { Text("URL") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = glassOutlineColor(),
                            cursorColor = Accent,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = linkUrl.isNotBlank() && !busy,
                    onClick = {
                        viewModel.downloadUrl(linkUrl, linkName.ifBlank { "Importiert" })
                        showLinkDialog = false
                        linkUrl = ""
                        linkName = ""
                    }
                ) { Text("Importieren", color = if (linkUrl.isNotBlank() && !busy) Accent else TextSecondary) }
            },
            dismissButton = { TextButton(onClick = { showLinkDialog = false }) { Text(stringResource(R.string.action_cancel), color = TextSecondary) } }
        )
    }
}
