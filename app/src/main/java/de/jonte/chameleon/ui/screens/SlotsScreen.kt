package de.jonte.chameleon.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.device.SlotState
import de.jonte.chameleon.protocol.Frequency
import de.jonte.chameleon.protocol.TagType
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.ProgressCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.ProgressCard
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.Surface1
import de.jonte.chameleon.ui.Surface1
import de.jonte.chameleon.ui.Surface2
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.tagTypeLabel
import de.jonte.chameleon.viewmodel.SlotWriteState
import de.jonte.chameleon.viewmodel.SlotsViewModel

@Composable
fun SlotsScreen(
    viewModel: SlotsViewModel,
    connected: Boolean,
    deviceName: String? = null,
    batteryPercent: Int? = null
) {
    val slots by viewModel.slots.collectAsStateWithLifecycle()
    val colors by viewModel.colors.collectAsStateWithLifecycle()
    val writeState by viewModel.writeState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = deviceName ?: "Chameleon",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                    Text(
                        text = if (batteryPercent != null) stringResource(R.string.dyn_147435d5, batteryPercent) else "",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .background(Accent, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ui_f4e614df8d),
                        color = Color(0xFF00201A),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (message != null) {
            item {
                NoticeCard(
                    message = message!!,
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

        // 2-column grid, 4 rows
        for (row in 0 until 4) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (col in 0 until 2) {
                        val index = row * 2 + col
                        val slot = slots.getOrNull(index) ?: SlotState(index)
                        val color = colors[index]
                        MToolsSlotCard(
                            slot = slot,
                            color = color,
                            enabled = connected,
                            modifier = Modifier.weight(1f),
                            onActivate = { viewModel.activate(index) },
                            onToggleHf = { checked -> viewModel.setEnabled(index, Frequency.HF, checked) },
                            onToggleLf = { checked -> viewModel.setEnabled(index, Frequency.LF, checked) }
                        )
                    }
                }
            }
        }

        item {
            SecondaryButton(
                text = stringResource(R.string.device_refresh),
                onClick = { viewModel.refresh() },
                enabled = connected
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(
                    text = stringResource(R.string.ui_4badb960e2),
                    onClick = { viewModel.enableAll(true) },
                    enabled = connected,
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = stringResource(R.string.ui_dea605f723),
                    onClick = { viewModel.enableAll(false) },
                    enabled = connected,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MToolsSlotCard(
    slot: SlotState,
    color: Int?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onActivate: () -> Unit,
    onToggleHf: (Boolean) -> Unit,
    onToggleLf: (Boolean) -> Unit
) {
    val hfName = slot.hfName.ifBlank { "Empty" }
    val lfName = slot.lfName.ifBlank { "Empty" }
    val glass = de.jonte.chameleon.ui.LocalAppThemeMode.current == de.jonte.chameleon.data.AppThemeMode.LIQUID_GLASS
    val selected = slot.active
    val borderColor = if (selected) Color(0xFFFFC107) else if (glass) Color.White.copy(alpha = 0.22f) else de.jonte.chameleon.ui.glassOutlineColor().copy(alpha = 0.6f)
    val borderWidth = if (selected) 2.dp else 1.dp

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (glass) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.28f) else Surface1)
            .border(borderWidth, borderColor, RoundedCornerShape(20.dp))
            .clickable(enabled = enabled) { onActivate() }
            .padding(12.dp)
    ) {
        // watermark number
        Text(
            text = stringResource(R.string.dyn_42aba25c, slot.index + 1),
            color = TextSecondary.copy(alpha = 0.12f),
            fontSize = 64.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterEnd)
        )
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = hfName,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                Switch(
                    checked = slot.hfEnabled,
                    onCheckedChange = { if (enabled) onToggleHf(it) },
                    enabled = enabled,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00201A), checkedTrackColor = Accent),
                    modifier = Modifier.size(width = 36.dp, height = 20.dp)
                )
            }
            Text(
                text = tagTypeLabel(slot.hfType),
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = lfName,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                Switch(
                    checked = slot.lfEnabled,
                    onCheckedChange = { if (enabled) onToggleLf(it) },
                    enabled = enabled,
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00201A), checkedTrackColor = Accent),
                    modifier = Modifier.size(width = 36.dp, height = 20.dp)
                )
            }
            Text(
                text = tagTypeLabel(slot.lfType),
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}