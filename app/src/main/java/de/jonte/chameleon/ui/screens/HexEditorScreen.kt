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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.protocol.Hex
import de.jonte.chameleon.protocol.HexEditor
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.LibraryViewModel
import java.util.Locale

@Composable
fun HexEditorScreen(viewModel: LibraryViewModel, cardId: String, onBack: () -> Unit) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val card = cards.firstOrNull { it.id == cardId }
    if (card == null) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            BackHeader(stringResource(R.string.hex_title), onBack)
            Text(stringResource(R.string.hex_not_found), color = TextSecondary)
        }
        return
    }
    val editor = remember(card) { HexEditor(card.blocks.map { if (it.isEmpty()) ByteArray(card.tagType.blockSize) else Hex.decode(it) }) }
    var dirty by remember { mutableStateOf(false) }
    var values by remember(card) { mutableStateOf(card.blocks.map { it }) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = TextPrimary)
                }
                Text(stringResource(R.string.hex_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        item {
            AppCard {
                Text(card.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text(card.tagType.name, color = Accent, fontSize = 13.sp)
            }
        }
        items(editor.blockCount) { index ->
            val changed = editor.changedBlocks().contains(index)
            AppCard(highlighted = changed) {
                Text(stringResource(R.string.dyn_8d5c58fc, "%02X".format(index)), color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = values.getOrElse(index) { "" },
                    onValueChange = { v ->
                        val cleaned = v.replace(" ", "").uppercase(Locale.ROOT)
                        if (cleaned.length <= card.tagType.blockSize * 2) {
                            val new = values.toMutableList()
                            while (new.size <= index) new.add("")
                            new[index] = cleaned
                            values = new
                            if (cleaned.length == card.tagType.blockSize * 2) {
                                editor.editBlock(index, Hex.decode(cleaned))
                                dirty = editor.isDirty()
                            }
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, color = TextPrimary),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = if (changed) Accent else de.jonte.chameleon.ui.glassOutlineColor(), cursorColor = Accent, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
                if (changed) {
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.hex_changed), color = Accent, fontSize = 12.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(text = stringResource(R.string.hex_undo), onClick = { if (editor.undo()) { values = (0 until editor.blockCount).map { Hex.encode(editor.block(it)) }; dirty = editor.isDirty() } })
                PrimaryButton(text = stringResource(R.string.hex_save), onClick = {
                    val newBlocks = (0 until editor.blockCount).map { Hex.encode(editor.block(it)) }
                    viewModel.save(card.copy(blocks = newBlocks))
                })
            }
        }
    }
}