package de.jonte.chameleon.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.ChipButton
import de.jonte.chameleon.ui.LabeledValue
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.ProgressCard
import de.jonte.chameleon.ui.ScreenTitle
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.tagTypeLabel
import de.jonte.chameleon.viewmodel.RecoveryState
import de.jonte.chameleon.viewmodel.RecoveryViewModel

@Composable
fun BackHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = TextPrimary)
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            fontSize = 24.sp
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecoveryScreen(viewModel: RecoveryViewModel, connected: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val dictionaries by viewModel.dictionaries.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    val running = state is RecoveryState.Running || state is RecoveryState.Scanning
    val keyCount = dictionaries.filter { it.id in selected }.sumOf { it.keys.size }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader(stringResource(R.string.recovery_title), onBack)
                Text(stringResource(R.string.recovery_subtitle), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }

        if (!connected) {
            item { NoticeCard(stringResource(R.string.recovery_connect_hint)) }
        }

        if (!running) {
            item {
                AppCard {
                    Text(stringResource(R.string.recovery_dict_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        dictionaries.forEach { d ->
                            ChipButton(d.name, selected.contains(d.id)) { viewModel.toggleDictionary(d.id) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.recovery_keys_selected, keyCount), color = TextSecondary, fontSize = 13.sp)
                }
            }
        }

        item {
            when (val s = state) {
                RecoveryState.Idle -> AppCard {
                    PrimaryButton(
                        text = stringResource(R.string.recovery_start),
                        onClick = { viewModel.start() },
                        enabled = connected && selected.isNotEmpty()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.recovery_hint), color = TextSecondary, fontSize = 13.sp)
                }
                RecoveryState.Scanning -> ProgressCard(
                    title = stringResource(R.string.recovery_scanning),
                    progress = null,
                    detail = stringResource(R.string.recovery_scanning_detail),
                    onStop = { viewModel.stop() }
                )
                is RecoveryState.Running -> ProgressCard(
                    title = stringResource(R.string.recovery_running),
                    progress = if (s.totalKeys == 0) 0f else s.keysChecked.toFloat() / s.totalKeys,
                    detail = stringResource(R.string.recovery_progress_detail, s.keysFound, s.totalSlots, s.keysChecked, s.totalKeys),
                    onStop = { viewModel.stop() }
                )
                is RecoveryState.Done -> {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        AppCard(highlighted = true) {
                            Text(stringResource(R.string.recovery_done), color = Accent, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                            Spacer(Modifier.height(8.dp))
                            LabeledValue(stringResource(R.string.recovery_result_type), tagTypeLabel(s.card.tagType) + if (s.card.ultralightVersionHex.isNotEmpty()) " EV1" else "")
                            LabeledValue(stringResource(R.string.recovery_result_uid), s.card.uidHex.chunked(2).joinToString(" "), mono = true)
                            LabeledValue(stringResource(R.string.recovery_result_keys), stringResource(R.string.recovery_result_keys_value, s.keysFound, s.totalSlots))
                            LabeledValue(stringResource(R.string.recovery_result_checked), "${s.keysChecked} / ${s.totalKeys}")
                        }
                        AppCard {
                            if (s.saved) {
                                NoticeCard(stringResource(R.string.read_saved))
                            } else {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    placeholder = { Text(stringResource(R.string.read_name_hint)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Accent,
                                        unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(),
                                        cursorColor = Accent,
                                        focusedTextColor = TextPrimary,
                                        unfocusedTextColor = TextPrimary
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                PrimaryButton(
                                    text = stringResource(R.string.read_save_button),
                                    onClick = { viewModel.saveResult(name) },
                                    enabled = name.isNotBlank()
                                )
                            }
                        }
                        SecondaryButton(
                            text = stringResource(R.string.action_new_start),
                            onClick = {
                                name = ""
                                viewModel.reset()
                            }
                        )
                    }
                }
                is RecoveryState.Failed -> NoticeCard(
                    message = s.message,
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.reset() }
                )
                RecoveryState.Cancelled -> NoticeCard(
                    message = stringResource(R.string.recovery_cancelled),
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.reset() }
                )
            }
        }

        val done = state as? RecoveryState.Done
        if (done != null) {
            item { KeysPreview(done.card) }
            item { DumpPreview(done.card) }
        }
    }
}

@Composable
fun DictionaryScreen(viewModel: de.jonte.chameleon.viewmodel.DictionaryViewModel, onBack: () -> Unit) {
    val dictionaries by viewModel.dictionaries.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var keys by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader(stringResource(R.string.dictionaries_title), onBack)
                Text(stringResource(R.string.dictionaries_subtitle), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
                Spacer(Modifier.height(8.dp))
                if (message != null) {
                    val text = when (message) {
                        de.jonte.chameleon.viewmodel.DictionaryMessage.NAME_MISSING -> stringResource(R.string.dictionaries_name_missing)
                        de.jonte.chameleon.viewmodel.DictionaryMessage.NO_KEYS -> stringResource(R.string.dictionaries_no_keys)
                        de.jonte.chameleon.viewmodel.DictionaryMessage.ADDED -> stringResource(R.string.dictionaries_added)
                        null -> ""
                    }
                    NoticeCard(
                        message = text,
                        isError = message != de.jonte.chameleon.viewmodel.DictionaryMessage.ADDED,
                        actionText = stringResource(R.string.action_ok),
                        onAction = { viewModel.clearMessage() }
                    )
                }
            }
        }

        items(dictionaries.size) { i ->
            val d = dictionaries[i]
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (d.builtIn) stringResource(R.string.dictionaries_builtin_count, d.keys.size)
                            else stringResource(R.string.dictionaries_user_count, d.keys.size),
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                    if (!d.builtIn) {
                        SecondaryButton(
                            text = stringResource(R.string.action_delete),
                            onClick = { viewModel.delete(d.id) },
                            tint = de.jonte.chameleon.ui.Danger,
                            modifier = Modifier.size(width = 110.dp, height = 44.dp)
                        )
                    }
                }
            }
        }

        item {
            AppCard {
                Text(stringResource(R.string.dictionaries_add_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(stringResource(R.string.dictionaries_name_hint)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(),
                        cursorColor = Accent,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = keys,
                    onValueChange = { keys = it },
                    placeholder = { Text(stringResource(R.string.dictionaries_keys_hint)) },
                    minLines = 5,
                    maxLines = 10,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, color = TextPrimary),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(),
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
                        if (viewModel.add(name, keys)) {
                            name = ""
                            keys = ""
                        }
                    },
                    enabled = name.isNotBlank() && keys.isNotBlank()
                )
            }
        }
    }
}

@Composable
fun SniffScreen(viewModel: SniffViewModel, connected: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val data by viewModel.data.collectAsStateWithLifecycle()
    val exportPath by viewModel.exportPath.collectAsStateWithLifecycle()
    var duration by remember { mutableStateOf("1000") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader("HF/LF-Sniffing", onBack)
                Text("Mitschnitte lesbar anzeigen, exportieren.", color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        (state as? SniffState.Failed)?.let { item { NoticeCard(it.message, isError = true) } }
        (state as? SniffState.Done)?.let { item { NoticeCard(it.message) } }
        exportPath?.let { item { NoticeCard(it) } }
        item {
            AppCard {
                OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Dauer (ms)") }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(text = "HF sniffen", onClick = { viewModel.sniffHf(duration.toIntOrNull() ?: 1000) }, enabled = connected)
                    SecondaryButton(text = "LF sniffen", onClick = { viewModel.sniffLf(duration.toIntOrNull() ?: 1000) }, enabled = connected)
                }
            }
        }
        data?.let { bytes ->
            item {
                AppCard {
                    Text("Rohdaten (${bytes.size} Bytes)", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(bytes.toHex(spaced = true), color = Accent, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(text = "Export", onClick = { viewModel.export() })
                }
            }
        }
    }
}

@Composable
private fun tfColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent, unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(), cursorColor = Accent,
    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
)