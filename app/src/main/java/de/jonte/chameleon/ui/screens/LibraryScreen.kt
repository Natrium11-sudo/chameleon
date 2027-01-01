package de.jonte.chameleon.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.device.SlotState
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.protocol.TagType
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.ChipButton
import de.jonte.chameleon.ui.Danger
import de.jonte.chameleon.ui.LabeledValue
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.ProgressCard
import de.jonte.chameleon.ui.ScreenTitle
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.tagTypeLabel
import de.jonte.chameleon.viewmodel.LibraryOpState
import de.jonte.chameleon.viewmodel.LibraryViewModel
import de.jonte.chameleon.viewmodel.WriteTarget
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenCard: (String) -> Unit,
    onOpenDictionaries: () -> Unit,
    onOpenIo: () -> Unit = {}
) {
    val context = LocalContext.current
    val cards by viewModel.filtered.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val tagFilter by viewModel.tagFilter.collectAsStateWithLifecycle()
    val sortMode by viewModel.sortMode.collectAsStateWithLifecycle()
    val op by viewModel.op.collectAsStateWithLifecycle()
    var importMessage by remember { mutableStateOf<String?>(null) }
    var importError by remember { mutableStateOf(false) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val imported = importCardFromUri(context, uri)
            if (imported != null) {
                viewModel.save(imported)
                importError = false
                importMessage = context.getString(R.string.library_imported, imported.name)
            } else {
                importError = true
                importMessage = context.getString(R.string.library_import_failed)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenTitle(stringResource(R.string.library_title), stringResource(R.string.library_subtitle)) }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.query.value = it },
                placeholder = { Text(stringResource(R.string.library_search_hint)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = libraryFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (importMessage != null) {
            item {
                NoticeCard(
                    message = importMessage!!,
                    isError = importError,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { importMessage = null }
                )
            }
        }

        item {
            SecondaryButton(
                text = stringResource(R.string.library_import),
                onClick = { importer.launch(arrayOf("*/*")) }
            )
        }

        if (allTags.isNotEmpty()) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipButton(stringResource(R.string.library_all_tags), tagFilter == null) { viewModel.tagFilter.value = null }
                    allTags.forEach { tag ->
                        ChipButton(tag, tagFilter == tag) {
                            viewModel.tagFilter.value = if (tagFilter == tag) null else tag
                        }
                    }
                }
            }
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChipButton(stringResource(R.string.library_sort_name), sortMode == "name") { viewModel.sortMode.value = "name" }
                ChipButton(stringResource(R.string.library_sort_date), sortMode == "date") { viewModel.sortMode.value = "date" }
                ChipButton(stringResource(R.string.library_sort_favorites), sortMode == "favorite") { viewModel.sortMode.value = "favorite" }
            }
        }

        item {
            when (val o = op) {
                is LibraryOpState.Running -> ProgressCard(
                    title = stringResource(
                        if (o.target == WriteTarget.SLOT) R.string.library_writing_slot else R.string.library_writing_card,
                        o.cardName
                    ),
                    progress = o.progress,
                    onStop = { viewModel.stopOp() }
                )
                is LibraryOpState.Done -> NoticeCard(
                    message = if (o.target == WriteTarget.SLOT) {
                        stringResource(R.string.library_written_slot, o.cardName)
                    } else {
                        stringResource(R.string.library_written_card, o.cardName, o.written, o.failed)
                    },
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.dismissOp() }
                )
                is LibraryOpState.Failed -> NoticeCard(
                    message = o.message,
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.dismissOp() }
                )
                is LibraryOpState.Cancelled -> NoticeCard(
                    message = stringResource(R.string.operation_cancelled),
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.dismissOp() }
                )
                LibraryOpState.Idle -> {}
            }
        }

        if (cards.isEmpty()) {
            item {
                AppCard {
                    Text(
                        if (query.isBlank() && tagFilter == null) stringResource(R.string.library_empty) else stringResource(R.string.library_no_results),
                        color = TextSecondary,
                        fontSize = 15.sp
                    )
                }
            }
        }

        items(cards, key = { it.id }) { card ->
            CardListRow(card) { onOpenCard(card.id) }
        }

        item {
            SecondaryButton(
                text = stringResource(R.string.library_dictionaries),
                onClick = onOpenDictionaries
            )
        }
        item {
            SecondaryButton(
                text = stringResource(R.string.ui_c366dd1a81),
                onClick = onOpenIo
            )
        }
    }
}

@Composable
private fun libraryFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent,
    unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(),
    cursorColor = Accent,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)

@Composable
private fun CardListRow(card: SavedCard, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    card.name.ifBlank { stringResource(R.string.library_no_name) },
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    tagTypeLabel(card.tagType),
                    color = Accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    card.uidHex.chunked(2).joinToString(" "),
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
                if (card.createdAt > 0) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(card.createdAt)),
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            if (card.tags.isNotEmpty()) {
                Column(horizontalAlignment = Alignment.End) {
                    card.tags.take(2).forEach { tag ->
                        Surface(shape = RoundedCornerShape(50), color = de.jonte.chameleon.ui.Surface2) {
                            Text(
                                tag,
                                color = TextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    if (card.tags.size > 2) {
                        Text(stringResource(R.string.dyn_7382fb27, card.tags.size - 2), color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardDetailScreen(
    viewModel: LibraryViewModel,
    cardId: String,
    connected: Boolean,
    onBack: () -> Unit,
    onOpenHex: (String) -> Unit = {},
    onOpenCompare: () -> Unit = {},
    onOpenExport: () -> Unit = {}
) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val op by viewModel.op.collectAsStateWithLifecycle()
    val slots by viewModel.slots.collectAsStateWithLifecycle()
    val card = cards.firstOrNull { it.id == cardId }
    var showDelete by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var renameText by remember(cardId) { mutableStateOf(card?.name ?: "") }
    var showSlotPicker by remember { mutableStateOf(false) }
    var showTypePicker by remember { mutableStateOf(false) }
    var newTag by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = TextPrimary)
                }
                Text(
                    stringResource(R.string.library_detail_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
        }

        if (card == null) {
            item { NoticeCard(stringResource(R.string.library_not_found)) }
            return@LazyColumn
        }

        item {
            AppCard(highlighted = true) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            card.name.ifBlank { stringResource(R.string.library_no_name) },
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(tagTypeLabel(card.tagType), color = Accent, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    }
                    IconButton(onClick = {
                        renameText = card.name
                        showRename = true
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.detail_rename), tint = Accent)
                    }
                }
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = if (card.favorite) stringResource(R.string.library_favorite_remove) else stringResource(R.string.library_favorite_add),
                    onClick = { viewModel.toggleFavorite(card.id) }
                )
                LabeledValue(stringResource(R.string.detail_uid), card.uidHex.chunked(2).joinToString(" "), mono = true)
                if (card.isHf) {
                    LabeledValue(stringResource(R.string.detail_sak), "%02X".format(card.sak), mono = true)
                    if (card.atqaHex.isNotEmpty()) LabeledValue(stringResource(R.string.detail_atqa), card.atqaHex.chunked(2).joinToString(" "), mono = true)
                    if (card.atsHex.isNotEmpty()) LabeledValue(stringResource(R.string.detail_ats), card.atsHex.chunked(2).joinToString(" "), mono = true)
                }
                if (card.createdAt > 0) {
                    LabeledValue(
                        stringResource(R.string.detail_created),
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(card.createdAt))
                    )
                }
            }
        }

        item {
            when (val o = op) {
                is LibraryOpState.Running -> ProgressCard(
                    title = stringResource(
                        if (o.target == WriteTarget.SLOT) R.string.library_writing_slot else R.string.library_writing_card,
                        o.cardName
                    ),
                    progress = o.progress,
                    onStop = { viewModel.stopOp() }
                )
                is LibraryOpState.Done -> NoticeCard(
                    message = if (o.target == WriteTarget.SLOT) {
                        stringResource(R.string.library_written_slot, o.cardName)
                    } else {
                        stringResource(R.string.library_written_card, o.cardName, o.written, o.failed)
                    },
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.dismissOp() }
                )
                is LibraryOpState.Failed -> NoticeCard(
                    message = o.message,
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.dismissOp() }
                )
                is LibraryOpState.Cancelled -> NoticeCard(
                    message = stringResource(R.string.operation_cancelled),
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.dismissOp() }
                )
                LibraryOpState.Idle -> {}
            }
        }

        item {
            AppCard {
                Text(stringResource(R.string.detail_actions_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    text = stringResource(R.string.detail_write_slot),
                    onClick = { showSlotPicker = true },
                    enabled = connected && op !is LibraryOpState.Running
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = stringResource(R.string.card_detail_hex),
                    onClick = { onOpenHex(card.id) }
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = stringResource(R.string.detail_compare),
                    onClick = onOpenCompare
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = stringResource(R.string.detail_export),
                    onClick = onOpenExport
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = stringResource(R.string.detail_redetect_type),
                    onClick = { viewModel.redetectType(card.id) }
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = stringResource(R.string.detail_change_type),
                    onClick = { showTypePicker = true }
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = stringResource(R.string.detail_write_card),
                    onClick = { viewModel.writeToCard(card) },
                    enabled = connected && op !is LibraryOpState.Running && card.isHf &&
                        (card.tagType.isMifareClassic || card.tagType.isUltralight)
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = stringResource(R.string.action_delete),
                    onClick = { showDelete = true },
                    tint = Danger,
                    icon = Icons.Default.Delete
                )
                if (!connected) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.not_connected_hint), color = TextSecondary, fontSize = 13.sp)
                }
            }
        }

        item {
            AppCard {
                Text(stringResource(R.string.detail_tags_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(10.dp))
                if (card.tags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        card.tags.forEach { tag ->
                            ChipButton(tag, selected = false) { viewModel.toggleTag(card.id, tag) }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.detail_tags_hint), color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newTag,
                        onValueChange = { newTag = it },
                        placeholder = { Text(stringResource(R.string.detail_tag_new)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        colors = libraryFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.size(10.dp))
                    TextButton(onClick = {
                        val t = newTag.trim()
                        if (t.isNotEmpty()) {
                            viewModel.setTags(card.id, card.tags + t)
                            newTag = ""
                        }
                    }) {
                        Text(stringResource(R.string.action_add), color = Accent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item {
            AppCard {
                Text(
                    stringResource(R.string.detail_keys_title, card.keys.size),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp
                )
                Spacer(Modifier.height(10.dp))
                if (card.keys.isEmpty()) {
                    Text(stringResource(R.string.detail_keys_empty), color = TextSecondary, fontSize = 14.sp)
                } else {
                    card.keys.forEach { k ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text(
                                stringResource(R.string.detail_key_row, k.sector, k.keyType.toString()),
                                color = TextSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(k.keyHex, color = TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        item {
            AppCard {
                val filled = card.blocks.count { it.isNotEmpty() }
                Text(
                    stringResource(R.string.detail_dump_title, filled, card.blocks.size),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp
                )
                Spacer(Modifier.height(10.dp))
                if (filled == 0) {
                    Text(stringResource(R.string.detail_dump_empty), color = TextSecondary, fontSize = 14.sp)
                } else {
                    Column(Modifier.fillMaxWidth().height(420.dp).verticalScroll(rememberScrollState())) {
                        card.blocks.forEachIndexed { index, block ->
                            if (block.isNotEmpty()) {
                                Row(Modifier.padding(vertical = 2.dp)) {
                                    Text(
                                        "%02X".format(index),
                                        color = TextSecondary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        modifier = Modifier.size(width = 34.dp, height = 18.dp)
                                    )
                                    Text(
                                        block.chunked(2).joinToString(" "),
                                        color = TextPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRename && card != null) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            containerColor = if (de.jonte.chameleon.ui.LocalAppThemeMode.current == de.jonte.chameleon.data.AppThemeMode.LIQUID_GLASS) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.55f) else de.jonte.chameleon.ui.Surface2,
            title = { Text(stringResource(R.string.detail_rename_title), color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    placeholder = { Text(stringResource(R.string.detail_rename_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    colors = libraryFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = renameText.trim()
                        if (clean.isNotEmpty()) {
                            viewModel.rename(card.id, clean)
                            showRename = false
                        }
                    },
                    enabled = renameText.isNotBlank()
                ) { Text(stringResource(R.string.action_save), color = Accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text(stringResource(R.string.action_cancel), color = TextSecondary) }
            }
        )
    }

    if (showDelete && card != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = if (de.jonte.chameleon.ui.LocalAppThemeMode.current == de.jonte.chameleon.data.AppThemeMode.LIQUID_GLASS) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.55f) else de.jonte.chameleon.ui.Surface2,
            title = { Text(stringResource(R.string.detail_delete_title), color = TextPrimary) },
            text = { Text(stringResource(R.string.detail_delete_text, card.name), color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    viewModel.delete(card.id)
                    onBack()
                }) { Text(stringResource(R.string.action_delete), color = Danger, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text(stringResource(R.string.action_cancel), color = TextSecondary) }
            }
        )
    }

    if (showSlotPicker && card != null) {
        LibrarySlotDialog(
            card = card,
            connected = connected,
            slots = slots,
            onRefresh = { viewModel.refreshSlots() },
            onDismiss = { showSlotPicker = false },
            onWrite = { slot ->
                showSlotPicker = false
                viewModel.writeToSlot(card, slot)
            }
        )
    }

    if (showTypePicker && card != null) {
        AlertDialog(
            onDismissRequest = { showTypePicker = false },
            containerColor = if (de.jonte.chameleon.ui.LocalAppThemeMode.current == de.jonte.chameleon.data.AppThemeMode.LIQUID_GLASS) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.55f) else de.jonte.chameleon.ui.Surface2,
            title = { Text(stringResource(R.string.detail_pick_type), color = TextPrimary) },
            text = {
                LazyColumn(Modifier.height(360.dp)) {
                    items(TagType.entries.filter { it != TagType.UNKNOWN }) { type ->
                        TextButton(
                            onClick = {
                                viewModel.setType(card.id, type)
                                showTypePicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(tagTypeLabel(type), color = TextPrimary)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showTypePicker = false }) { Text(stringResource(R.string.action_cancel), color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun LibrarySlotDialog(
    card: SavedCard,
    connected: Boolean,
    slots: List<SlotState>,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onWrite: (Int) -> Unit
) {
    val cardIsHf = card.isHf
    var hf by remember { mutableStateOf(cardIsHf) }
    var selectedSlot by remember { mutableStateOf<Int?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val freqOk = hf == cardIsHf
    val freqLabel = if (hf) "HF" else "LF"
    val occupancyKnown = connected && slots.size >= 8

    LaunchedEffect(connected, hf) {
        if (connected) onRefresh()
    }

    fun isOccupied(slot: SlotState): Boolean =
        if (hf) (slot.hfEnabled || slot.hfType != TagType.UNKNOWN) else (slot.lfEnabled || slot.lfType != TagType.UNKNOWN)

    @Composable
    fun occupiedName(slot: SlotState): String {
        val name = if (hf) slot.hfName else slot.lfName
        val type = if (hf) slot.hfType else slot.lfType
        return if (name.isNotBlank()) name else if (type != TagType.UNKNOWN) tagTypeLabel(type) else stringResource(R.string.lib_slot_occupied)
    }

    val selectedSlotState = selectedSlot?.let { slots.getOrNull(it) }
    val selectedOccupied = selectedSlotState != null && occupancyKnown && isOccupied(selectedSlotState)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (de.jonte.chameleon.ui.LocalAppThemeMode.current == de.jonte.chameleon.data.AppThemeMode.LIQUID_GLASS) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.55f) else de.jonte.chameleon.ui.Surface2,
        title = {
            Text(
                stringResource(if (confirm) R.string.detail_slot_confirm_title else R.string.detail_pick_slot),
                color = TextPrimary
            )
        },
        text = {
            if (confirm && selectedSlot != null) {
                Column {
                    Text(
                        stringResource(R.string.detail_slot_confirm_text, card.name.ifBlank { stringResource(R.string.library_no_name) }, selectedSlot!! + 1, freqLabel),
                        color = TextSecondary
                    )
                    if (selectedOccupied) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.dyn_583f1a6b, selectedSlot!! + 1, freqLabel, occupiedName(selectedSlotState!!)),
                            color = Danger,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Column {
                    Text(stringResource(R.string.detail_pick_slot_hint), color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChipButton("HF", selected = hf) { hf = true; selectedSlot = null }
                        ChipButton("LF", selected = !hf) { hf = false; selectedSlot = null }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(if (freqOk) R.string.detail_slot_freq_ok else R.string.detail_slot_wrong_freq, if (cardIsHf) "HF" else "LF"),
                        color = if (freqOk) TextSecondary else Danger,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    if (!occupancyKnown) {
                        Text(
                            stringResource(R.string.ui_78f83341df),
                            color = Danger,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    for (row in 0 until 2) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (col in 0 until 4) {
                                val slot = row * 4 + col
                                val selected = selectedSlot == slot
                                val slotState = slots.getOrNull(slot)
                                val occupied = occupancyKnown && slotState != null && isOccupied(slotState)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) Accent else if (occupied) Danger.copy(alpha = 0.25f) else de.jonte.chameleon.ui.Surface3,
                                    onClick = { if (freqOk) selectedSlot = slot },
                                    enabled = freqOk,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                                    ) {
                                        Text(
                                            stringResource(R.string.slots_number, slot + 1),
                                            color = if (selected) androidx.compose.ui.graphics.Color(0xFF00201A) else if (freqOk) TextPrimary else TextSecondary,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            if (!occupancyKnown) stringResource(R.string.lib_slot_unknown) else if (occupied) stringResource(R.string.lib_slot_occupied) else stringResource(R.string.lib_slot_free),
                                            color = if (occupied) Danger else TextSecondary,
                                            fontSize = 10.sp,
                                            textAlign = TextAlign.Center
                                        )
                                        if (occupied && slotState != null) {
                                            Text(
                                                occupiedName(slotState),
                                                color = TextSecondary,
                                                fontSize = 9.sp,
                                                textAlign = TextAlign.Center,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        },
        confirmButton = {
            if (confirm) {
                TextButton(onClick = { selectedSlot?.let(onWrite) }) {
                    Text(stringResource(R.string.detail_slot_confirm_ok), color = Danger, fontWeight = FontWeight.SemiBold)
                }
            } else {
                TextButton(onClick = { confirm = true }, enabled = freqOk && selectedSlot != null) {
                    Text(stringResource(R.string.detail_slot_write), color = Accent, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            if (confirm) {
                TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.action_back), color = TextSecondary) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = TextSecondary) }
            }
        }
    )
}
