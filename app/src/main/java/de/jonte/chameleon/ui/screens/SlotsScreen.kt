package de.jonte.chameleon.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.device.SlotState
import de.jonte.chameleon.protocol.Frequency
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.protocol.TagType
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.ProgressCard
import de.jonte.chameleon.ui.ScreenTitle
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.SectionLabel
import de.jonte.chameleon.ui.SelectorRow
import de.jonte.chameleon.ui.SlotPalette
import de.jonte.chameleon.ui.Surface2
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.tagTypeLabel
import de.jonte.chameleon.viewmodel.SlotWriteState
import de.jonte.chameleon.viewmodel.SlotsViewModel

private val hfTypes = listOf(
    TagType.UNKNOWN, TagType.MIFARE_MINI, TagType.MIFARE_1K, TagType.MIFARE_2K, TagType.MIFARE_4K,
    TagType.ULTRALIGHT, TagType.ULTRALIGHT_C, TagType.ULTRALIGHT_EV1_20, TagType.ULTRALIGHT_EV1_41,
    TagType.NTAG_210, TagType.NTAG_212, TagType.NTAG_213, TagType.NTAG_215, TagType.NTAG_216, TagType.HF14A4
)

private val lfTypes = listOf(
    TagType.UNKNOWN, TagType.EM410X, TagType.EM410X_16, TagType.EM410X_32, TagType.EM410X_64,
    TagType.EM410X_ELECTRA, TagType.HID_PROX, TagType.VIKING, TagType.JABLOTRON, TagType.PAC,
    TagType.IO_PROX, TagType.IDTECK
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlotsScreen(viewModel: SlotsViewModel, connected: Boolean) {
    val slots by viewModel.slots.collectAsStateWithLifecycle()
    val colors by viewModel.colors.collectAsStateWithLifecycle()
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val writeState by viewModel.writeState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var editTarget by remember { mutableStateOf<Pair<Int, Frequency>?>(null) }
    var pickTarget by remember { mutableStateOf<Pair<Int, Frequency>?>(null) }
    var copySource by remember { mutableStateOf(0) }
    var copyTarget by remember { mutableStateOf(1) }
    var copyFreq by remember { mutableStateOf(Frequency.HF) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenTitle(stringResource(R.string.slots_title), stringResource(R.string.slots_subtitle)) }

        if (message != null) {
            item {
                NoticeCard(
                    message = message!!,
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.consumeMessage() }
                )
            }
        }

        when (val ws = writeState) {
            is SlotWriteState.Running -> item {
                ProgressCard(
                    title = stringResource(R.string.slots_writing, ws.cardName),
                    progress = ws.progress,
                    onStop = { viewModel.stopWrite() }
                )
            }
            is SlotWriteState.Done -> item {
                NoticeCard(
                    message = stringResource(R.string.slots_written, ws.cardName),
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.dismissWriteState() }
                )
            }
            is SlotWriteState.Failed -> item {
                NoticeCard(
                    message = ws.message,
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.dismissWriteState() }
                )
            }
            SlotWriteState.Cancelled -> item {
                NoticeCard(
                    message = stringResource(R.string.operation_cancelled),
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.dismissWriteState() }
                )
            }
            SlotWriteState.Idle -> {}
        }

        if (!connected) {
            item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        }

        item {
            AppCard {
                Text("Slot-Verwaltung", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(10.dp))
                SelectorRow(
                    label = "Quellslot",
                    selected = copySource,
                    options = (0 until 8).toList(),
                    optionLabel = { "Slot ${it + 1}" },
                    onSelect = { copySource = it }
                )
                SelectorRow(
                    label = "Zielslot",
                    selected = copyTarget,
                    options = (0 until 8).toList(),
                    optionLabel = { "Slot ${it + 1}" },
                    onSelect = { copyTarget = it }
                )
                SelectorRow(
                    label = "Frequenz",
                    selected = copyFreq,
                    options = listOf(Frequency.HF, Frequency.LF),
                    optionLabel = { if (it == Frequency.HF) "HF" else "LF" },
                    onSelect = { copyFreq = it }
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = stringResource(R.string.slots_copy),
                        onClick = { viewModel.copySlot(copySource, copyTarget, copyFreq) },
                        enabled = connected
                    )
                    SecondaryButton(
                        text = stringResource(R.string.slots_swap),
                        onClick = { viewModel.swapSlots(copySource, copyTarget, copyFreq) },
                        enabled = connected
                    )
                }
            }
        }

        item {
            SectionLabel(stringResource(R.string.slots_hf_section))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (chunk in (0 until 4).toList()) {
                    SlotCard(
                        slot = slots.getOrNull(chunk) ?: SlotState(chunk),
                        frequency = Frequency.HF,
                        color = colors[chunk],
                        enabled = connected,
                        modifier = Modifier.weight(1f),
                        onActivate = { viewModel.activate(chunk) },
                        onEdit = { editTarget = chunk to Frequency.HF },
                        onPick = { pickTarget = chunk to Frequency.HF }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (chunk in (4 until 8).toList()) {
                    SlotCard(
                        slot = slots.getOrNull(chunk) ?: SlotState(chunk),
                        frequency = Frequency.HF,
                        color = colors[chunk],
                        enabled = connected,
                        modifier = Modifier.weight(1f),
                        onActivate = { viewModel.activate(chunk) },
                        onEdit = { editTarget = chunk to Frequency.HF },
                        onPick = { pickTarget = chunk to Frequency.HF }
                    )
                }
            }
        }

        item {
            SectionLabel(stringResource(R.string.slots_lf_section))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (chunk in (0 until 4).toList()) {
                    SlotCard(
                        slot = slots.getOrNull(chunk) ?: SlotState(chunk),
                        frequency = Frequency.LF,
                        color = colors[chunk],
                        enabled = connected,
                        modifier = Modifier.weight(1f),
                        onActivate = { viewModel.activate(chunk) },
                        onEdit = { editTarget = chunk to Frequency.LF },
                        onPick = { pickTarget = chunk to Frequency.LF }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (chunk in (4 until 8).toList()) {
                    SlotCard(
                        slot = slots.getOrNull(chunk) ?: SlotState(chunk),
                        frequency = Frequency.LF,
                        color = colors[chunk],
                        enabled = connected,
                        modifier = Modifier.weight(1f),
                        onActivate = { viewModel.activate(chunk) },
                        onEdit = { editTarget = chunk to Frequency.LF },
                        onPick = { pickTarget = chunk to Frequency.LF }
                    )
                }
            }
        }

        item { Text(stringResource(R.string.slots_hint), color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 4.dp)) }
    }

    editTarget?.let { (slot, freq) ->
        val state = slots.getOrNull(slot) ?: SlotState(slot)
        SlotEditSheet(
            slot = slot,
            frequency = freq,
            state = state,
            color = colors[slot],
            onDismiss = { editTarget = null },
            onSave = { name, type, enabled, color ->
                viewModel.setName(slot, freq, name)
                if (type != (if (freq == Frequency.HF) state.hfType else state.lfType)) viewModel.setType(slot, freq, type)
                if (enabled != (if (freq == Frequency.HF) state.hfEnabled else state.lfEnabled)) viewModel.setEnabled(slot, freq, enabled)
                viewModel.setColor(slot, color)
                editTarget = null
            },
            onClear = {
                viewModel.clearSlot(slot, freq)
                editTarget = null
            }
        )
    }

    pickTarget?.let { (slot, _) ->
        LibraryPickSheet(
            slot = slot,
            cards = cards,
            onDismiss = { pickTarget = null },
            onPick = { card ->
                pickTarget = null
                viewModel.writeCardToSlot(slot, card)
            }
        )
    }
}

@Composable
private fun SlotCard(
    slot: SlotState,
    frequency: Frequency,
    color: Int?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onPick: () -> Unit
) {
    val isHf = frequency == Frequency.HF
    val type = if (isHf) slot.hfType else slot.lfType
    val name = if (isHf) slot.hfName else slot.lfName
    val slotEnabled = if (isHf) slot.hfEnabled else slot.lfEnabled
    val dotColor = color?.let { Color(it) } ?: if (slot.active) Accent else Surface2
    AppCard(onClick = { if (enabled) onActivate() }, highlighted = slot.active, modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .background(dotColor, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.slots_number, slot.index + 1),
                color = TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (slot.active) {
                Text(stringResource(R.string.slots_active), color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (name.isNotBlank()) name else stringResource(R.string.slots_empty),
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tagTypeLabel(type),
            color = if (slotEnabled) TextSecondary else TextSecondary.copy(alpha = 0.5f),
            fontSize = 12.sp,
            maxLines = 1
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(R.string.slots_edit),
                color = if (enabled) Accent else TextSecondary.copy(alpha = 0.5f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(enabled = enabled) { onEdit() }
            )
            Text(
                stringResource(R.string.slots_rewrite),
                color = if (enabled) Accent else TextSecondary.copy(alpha = 0.5f),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(enabled = enabled) { onPick() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SlotEditSheet(
    slot: Int,
    frequency: Frequency,
    state: SlotState,
    color: Int?,
    onDismiss: () -> Unit,
    onSave: (String, TagType, Boolean, Int?) -> Unit,
    onClear: () -> Unit
) {
    val isHf = frequency == Frequency.HF
    var name by remember { mutableStateOf(if (isHf) state.hfName else state.lfName) }
    var type by remember { mutableStateOf(if (isHf) state.hfType else state.lfType) }
    var enabled by remember { mutableStateOf(if (isHf) state.hfEnabled else state.lfEnabled) }
    var selectedColor by remember { mutableStateOf(color) }
    val types = if (isHf) hfTypes else lfTypes

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = de.jonte.chameleon.ui.Surface1
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
        ) {
            Text(
                stringResource(
                    if (isHf) R.string.slots_edit_title_hf else R.string.slots_edit_title_lf,
                    slot + 1
                ),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = TextPrimary
            )
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 32) name = it },
                label = { Text(stringResource(R.string.slots_name_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Accent,
                    focusedLabelColor = Accent,
                    cursorColor = Accent,
                    unfocusedBorderColor = de.jonte.chameleon.ui.OutlineColor
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            SelectorRow(
                label = stringResource(if (isHf) R.string.slots_type_hf else R.string.slots_type_lf),
                selected = type,
                options = types,
                optionLabel = { tagTypeLabel(it) },
                onSelect = { type = it }
            )
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.slots_enabled_label), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00201A), checkedTrackColor = Accent)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.slots_color_label), color = TextSecondary, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SlotPalette.forEach { c ->
                    val selected = selectedColor == c.value.toInt()
                    Box(
                        Modifier
                            .size(34.dp)
                            .background(c, CircleShape)
                            .clickable { selectedColor = if (selected) null else c.value.toInt() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Text("✓", color = Color(0xFF00201A), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = stringResource(R.string.action_save),
                onClick = { onSave(name, type, enabled, selectedColor) }
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = stringResource(R.string.slots_clear),
                onClick = onClear,
                tint = de.jonte.chameleon.ui.Danger
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryPickSheet(
    slot: Int,
    cards: List<SavedCard>,
    onDismiss: () -> Unit,
    onPick: (SavedCard) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = de.jonte.chameleon.ui.Surface1
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            Text(
                stringResource(R.string.slots_pick_title, slot + 1),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = TextPrimary
            )
            Spacer(Modifier.height(12.dp))
            if (cards.isEmpty()) {
                Text(stringResource(R.string.library_empty), color = TextSecondary, fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(cards, key = { it.id }) { card ->
                        AppCard(onClick = { onPick(card) }) {
                            Text(
                                card.name.ifBlank { stringResource(R.string.library_no_name) },
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                tagTypeLabel(card.tagType) + " · " + card.uidHex.chunked(2).joinToString(" "),
                                color = TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
