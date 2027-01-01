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
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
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
                    stringResource(R.string.ui_a0ea6ad756),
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
                        Text(stringResource(R.string.dyn_c90473e7, s.index, s.total), color = TextSecondary, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { s.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = Accent,
                        trackColor = de.jonte.chameleon.ui.Surface3
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.ui_403adb846b), color = TextSecondary, fontSize = 12.sp)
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
                Text(stringResource(R.string.ui_e9a75d9e71), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.ui_24ad7bf04d),
                    color = TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(14.dp))
                PrimaryButton(
                    text = stringResource(R.string.ui_c2b094046f),
                    onClick = { viewModel.downloadAll() },
                    enabled = !busy
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        SecondaryButton(
                            text = stringResource(R.string.ui_9fbbea7214),
                            onClick = { showLinkDialog = true },
                            enabled = !busy
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        SecondaryButton(
                            text = stringResource(R.string.ui_a2367221f1),
                            onClick = { picker.launch(arrayOf("*/*")) },
                            enabled = !busy
                        )
                    }
                }
            }
        }

        item { SectionLabel(stringResource(R.string.dyn_8e6174f0, items.size)) }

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
                        Text(stringResource(R.string.ui_17fac8eaf5), color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    DictionaryItemStatus.DONE -> {
                        Text(
                            if (savedCount != null) stringResource(R.string.dyn_dbe704dd, savedCount) else stringResource(R.string.common_saved),
                            color = Accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    DictionaryItemStatus.FAILED -> {
                        Text(
                            stringResource(R.string.dyn_c9d0577a, itemErrors[item.id] ?: stringResource(R.string.ui_37a90021)),
                            color = Danger,
                            fontSize = 12.sp
                        )
                    }
                    null -> {
                        Text(
                            if (savedCount != null) stringResource(R.string.dyn_4c2ee0c0, savedCount) else stringResource(R.string.ui_d20035a424),
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SecondaryButton(
                    text = if (savedCount != null) stringResource(R.string.ui_9c56689e77) else stringResource(R.string.ui_c153d50600),
                    onClick = { viewModel.downloadOne(item) },
                    enabled = !busy
                )
            }
        }

        item { SectionLabel(stringResource(R.string.dyn_23f84cd7, downloaded.size)) }

        if (downloaded.isEmpty()) {
            item {
                AppCard {
                    Text(stringResource(R.string.ui_0e8c5b8b80), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.ui_7234cd998f),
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
                    Text(stringResource(R.string.dyn_845f75d1, dict.keys.size), color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) {
                            SecondaryButton(
                                text = stringResource(R.string.ui_f3e4fadb9e),
                                onClick = { message = viewModel.exportDictionary(dict) }
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            SecondaryButton(
                                text = stringResource(R.string.ui_ffa5a8a7e2),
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
                    SectionLabel(stringResource(R.string.dyn_dac210a8, dicts.count { !it.builtIn }))
                    dicts.filter { !it.builtIn }.forEach { d ->
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(d.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    Text(stringResource(R.string.dyn_b552c92f, d.keys.size), color = TextSecondary, fontSize = 12.sp)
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
                        Text(stringResource(R.string.ui_c323635c66), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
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
            title = { Text(stringResource(R.string.ui_9fbbea7214), color = TextPrimary) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.ui_53df2dd2e0),
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = linkName,
                        onValueChange = { linkName = it },
                        label = { Text(stringResource(R.string.label_name)) },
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
                        label = { Text(stringResource(R.string.label_url)) },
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
                        viewModel.downloadUrl(linkUrl, linkName.ifBlank { context.getString(R.string.ui_594a2ed5fa) })
                        showLinkDialog = false
                        linkUrl = ""
                        linkName = ""
                    }
                ) { Text(stringResource(R.string.ui_7d4a3f2aaa), color = if (linkUrl.isNotBlank() && !busy) Accent else TextSecondary) }
            },
            dismissButton = { TextButton(onClick = { showLinkDialog = false }) { Text(stringResource(R.string.action_cancel), color = TextSecondary) } }
        )
    }
}
