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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.ProgressCard
import de.jonte.chameleon.ui.ScreenTitle
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.tagTypeLabel
import de.jonte.chameleon.viewmodel.CardWriteState
import de.jonte.chameleon.viewmodel.ReadMode
import de.jonte.chameleon.viewmodel.ReadPhase
import de.jonte.chameleon.viewmodel.ReadState
import de.jonte.chameleon.viewmodel.ReadViewModel
import de.jonte.chameleon.viewmodel.SlotWriteResult

@Composable
fun ReadScreen(viewModel: ReadViewModel, connected: Boolean, onOpenQuickRead: () -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cardWrite by viewModel.cardWrite.collectAsStateWithLifecycle()
    val slotWrite by viewModel.slotWrite.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var showSlotPicker by remember { mutableStateOf(false) }
    val running = state is ReadState.Running

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { ScreenTitle(stringResource(R.string.read_title), stringResource(R.string.read_subtitle)) }

        if (!connected) {
            item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        }

        if (state is ReadState.Idle || state is ReadState.Failed || state is ReadState.Cancelled || state is ReadState.HfDone || state is ReadState.LfDone) {
            item {
                AppCard {
                    if (state is ReadState.HfDone || state is ReadState.LfDone) {
                        SecondaryButton(
                            text = stringResource(R.string.read_new),
                            onClick = {
                                name = ""
                                viewModel.dismissWrites()
                                viewModel.reset()
                            }
                        )
                    } else {
                        PrimaryButton(
                            text = stringResource(R.string.read_hf),
                            onClick = {
                                name = ""
                                viewModel.readHf()
                            },
                            enabled = connected && !running
                        )
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton(
                            text = stringResource(R.string.read_lf),
                            onClick = {
                                name = ""
                                viewModel.readLf()
                            },
                            enabled = connected && !running
                        )
                        Spacer(Modifier.height(10.dp))
                        SecondaryButton(
                            text = stringResource(R.string.quick_read_title),
                            onClick = onOpenQuickRead,
                            enabled = true
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.read_hint), color = TextSecondary, fontSize = 13.sp)
                    }
                }
            }
        }

        when (val s = state) {
            is ReadState.Running -> item {
                val phase = when (s.phase) {
                    ReadPhase.SCANNING -> stringResource(if (s.mode == ReadMode.HF) R.string.read_phase_scan_hf else R.string.read_phase_scan_lf)
                    ReadPhase.KEYS -> stringResource(R.string.read_phase_keys)
                    ReadPhase.DUMP -> stringResource(R.string.read_phase_dump)
                }
                val detail = when (s.phase) {
                    ReadPhase.KEYS -> stringResource(R.string.read_phase_keys_detail)
                    ReadPhase.DUMP -> stringResource(R.string.read_phase_dump_detail)
                    ReadPhase.SCANNING -> stringResource(R.string.read_phase_scan_detail)
                }
                ProgressCard(
                    title = phase,
                    progress = if (s.phase == ReadPhase.SCANNING) null else s.progress,
                    detail = detail,
                    onStop = { viewModel.stopRead() }
                )
            }
            is ReadState.Failed -> item {
                NoticeCard(
                    message = s.message,
                    isError = true,
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.reset() }
                )
            }
            ReadState.Cancelled -> item {
                NoticeCard(
                    message = stringResource(R.string.read_cancelled),
                    actionText = stringResource(R.string.action_ok),
                    onAction = { viewModel.reset() }
                )
            }
            is ReadState.HfDone -> {
                val r = s.result
                item {
                    AppCard(highlighted = true) {
                        Text(tagTypeLabel(r.scan.tagType) + if (r.scan.isEv1) " EV1" else "", color = Accent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            de.jonte.chameleon.protocol.Hex.encode(r.scan.card.uid, spaced = true),
                            color = TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(10.dp))
                        de.jonte.chameleon.ui.LabeledValue(stringResource(R.string.detail_sak), "%02X".format(r.scan.card.sak), mono = true)
                        de.jonte.chameleon.ui.LabeledValue(stringResource(R.string.detail_atqa), de.jonte.chameleon.protocol.Hex.encode(r.scan.card.atqa, spaced = true), mono = true)
                        if (r.scan.card.ats.isNotEmpty()) {
                            de.jonte.chameleon.ui.LabeledValue(stringResource(R.string.detail_ats), de.jonte.chameleon.protocol.Hex.encode(r.scan.card.ats, spaced = true), mono = true)
                        }
                        if (r.scan.tagType.isMifareClassic) {
                            de.jonte.chameleon.ui.LabeledValue(
                                stringResource(R.string.read_keys_found),
                                stringResource(R.string.read_keys_found_value, r.keys.size, r.scan.sectorCount * 2)
                            )
                        }
                    }
                }
                if (r.missingKeySlots > 0) {
                    item { NoticeCard(stringResource(R.string.read_missing_keys, r.missingKeySlots), isError = true) }
                }
                item { SaveCardSection(name, s.saved, onNameChange = { name = it }) { viewModel.saveCurrent(name) } }
                item {
                    AppCard {
                        Text(stringResource(R.string.read_actions_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(
                            text = stringResource(R.string.detail_write_slot),
                            onClick = { showSlotPicker = true },
                            enabled = connected && slotWrite !is SlotWriteResult.Running && cardWrite !is CardWriteState.Running
                        )
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton(
                            text = stringResource(R.string.detail_write_card),
                            onClick = { viewModel.writeCurrentToCard() },
                            enabled = connected && r.scan.tagType.isHf &&
                                (r.scan.tagType.isMifareClassic || r.scan.tagType.isUltralight) &&
                                cardWrite !is CardWriteState.Running
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.read_card_write_hint), color = TextSecondary, fontSize = 12.sp)
                    }
                }
                item { CardWriteStatus(cardWrite, slotWrite, onStop = { viewModel.stopWrite() }, onDismiss = { viewModel.dismissWrites() }) }
                item { DumpPreview(r.card) }
                item { KeysPreview(r.card) }
            }
            is ReadState.LfDone -> {
                item {
                    AppCard(highlighted = true) {
                        Text(tagTypeLabel(s.card.tagType), color = Accent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            s.card.uidHex.chunked(2).joinToString(" "),
                            color = TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        de.jonte.chameleon.ui.LabeledValue(stringResource(R.string.detail_uid), s.card.uidHex, mono = true)
                    }
                }
                item { SaveCardSection(name, s.saved, onNameChange = { name = it }) { viewModel.saveCurrent(name) } }
                item {
                    AppCard {
                        PrimaryButton(
                            text = stringResource(R.string.detail_write_slot),
                            onClick = { showSlotPicker = true },
                            enabled = connected && slotWrite !is SlotWriteResult.Running
                        )
                    }
                }
                item { CardWriteStatus(cardWrite, slotWrite, onStop = { viewModel.stopWrite() }, onDismiss = { viewModel.dismissWrites() }) }
            }
            ReadState.Idle -> {}
        }
    }

    if (showSlotPicker) {
        SlotPickerDialog(
            onDismiss = { showSlotPicker = false },
            onPick = { slot ->
                showSlotPicker = false
                viewModel.writeCurrentToSlot(slot)
            }
        )
    }
}

@Composable
fun SaveCardSection(
    name: String,
    saved: Boolean,
    onNameChange: (String) -> Unit,
    onSave: () -> Unit
) {
    AppCard {
        Text(stringResource(R.string.read_save_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(10.dp))
        if (saved) {
            NoticeCard(stringResource(R.string.read_saved))
        } else {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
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
                onClick = onSave,
                enabled = name.isNotBlank()
            )
        }
    }
}

@Composable
fun CardWriteStatus(
    cardWrite: CardWriteState,
    slotWrite: SlotWriteResult,
    onStop: () -> Unit,
    onDismiss: () -> Unit
) {
    when {
        slotWrite is SlotWriteResult.Running -> ProgressCard(
            title = stringResource(R.string.read_writing_slot),
            progress = slotWrite.progress,
            onStop = onStop
        )
        slotWrite is SlotWriteResult.Done -> NoticeCard(
            message = stringResource(R.string.slot_write_done),
            actionText = stringResource(R.string.action_ok),
            onAction = onDismiss
        )
        slotWrite is SlotWriteResult.Failed -> NoticeCard(
            message = slotWrite.message,
            isError = true,
            actionText = stringResource(R.string.action_ok),
            onAction = onDismiss
        )
        slotWrite is SlotWriteResult.Cancelled -> NoticeCard(
            message = stringResource(R.string.operation_cancelled),
            actionText = stringResource(R.string.action_ok),
            onAction = onDismiss
        )
        cardWrite is CardWriteState.Running -> ProgressCard(
            title = stringResource(R.string.read_writing_card),
            progress = cardWrite.progress,
            onStop = onStop
        )
        cardWrite is CardWriteState.Done -> NoticeCard(
            message = stringResource(R.string.read_written_card_result, cardWrite.written, cardWrite.failed),
            actionText = stringResource(R.string.action_ok),
            onAction = onDismiss
        )
        cardWrite is CardWriteState.Failed -> NoticeCard(
            message = cardWrite.message,
            isError = true,
            actionText = stringResource(R.string.action_ok),
            onAction = onDismiss
        )
        cardWrite is CardWriteState.Cancelled -> NoticeCard(
            message = stringResource(R.string.operation_cancelled),
            actionText = stringResource(R.string.action_ok),
            onAction = onDismiss
        )
    }
}

@Composable
fun DumpPreview(card: SavedCard) {
    val filled = card.blocks.count { it.isNotEmpty() }
    AppCard {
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
            Column(Modifier.fillMaxWidth().height(300.dp).verticalScroll(rememberScrollState())) {
                card.blocks.forEachIndexed { index, block ->
                    if (block.isNotEmpty()) {
                        Row(Modifier.padding(vertical = 2.dp)) {
                            Text(
                                "%02X".format(index),
                                color = TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(end = 10.dp)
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

@Composable
fun KeysPreview(card: SavedCard) {
    if (card.keys.isEmpty()) return
    AppCard {
        Text(
            stringResource(R.string.detail_keys_title, card.keys.size),
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp
        )
        Spacer(Modifier.height(10.dp))
        card.keys.forEach { k ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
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

@Composable
fun SlotPickerDialog(onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (de.jonte.chameleon.ui.LocalAppThemeMode.current == de.jonte.chameleon.data.AppThemeMode.LIQUID_GLASS) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.55f) else de.jonte.chameleon.ui.Surface2,
        title = { Text(stringResource(R.string.detail_pick_slot), color = TextPrimary) },
        text = {
            Column {
                Text(stringResource(R.string.detail_pick_slot_hint), color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                for (row in 0 until 2) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (col in 0 until 4) {
                            val slot = row * 4 + col
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = de.jonte.chameleon.ui.Surface3,
                                onClick = { onPick(slot) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    stringResource(R.string.slots_number, slot + 1),
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = TextSecondary) }
        }
    )
}