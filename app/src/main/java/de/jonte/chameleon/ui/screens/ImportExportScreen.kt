package de.jonte.chameleon.ui.screens

import android.content.Intent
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.data.DumpJson
import de.jonte.chameleon.protocol.DumpFormats
import de.jonte.chameleon.protocol.Hex
import de.jonte.chameleon.protocol.SavedCard
import de.jonte.chameleon.protocol.CardTypeDetector
import de.jonte.chameleon.protocol.TagType
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.LibraryViewModel
import java.io.File
import java.util.UUID

@Composable
fun ImportExportScreen(viewModel: LibraryViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val card = cards.getOrNull(selected)

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val imported = importCardFromUri(context, uri)
        if (imported != null) {
            viewModel.save(imported)
            message = context.getString(R.string.io_imported, imported.name)
        } else {
            message = context.getString(R.string.io_import_failed)
        }
    }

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
                Text(stringResource(R.string.io_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        if (message != null) {
            item { AppCard { Text(message!!, color = Accent) } }
        }
        item {
            PrimaryButton(text = stringResource(R.string.io_import), onClick = { importer.launch(arrayOf("*/*")) })
        }
        item {
            AppCard {
                Text(stringResource(R.string.io_pick_card), color = TextSecondary, fontSize = 13.sp)
                cards.forEachIndexed { i, c ->
                    SecondaryButton(text = c.name.ifBlank { stringResource(R.string.compare_no_name) }, onClick = { selected = i }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                }
            }
        }
        if (card != null) {
            item {
                AppCard {
                    Text(card.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton(text = stringResource(R.string.io_export_bin), onClick = { shareText(context, card.name + ".bin", Hex.encode(DumpFormats.toBin(card))) })
                    }
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(text = stringResource(R.string.io_export_mct), onClick = { shareText(context, card.name + ".mct", DumpFormats.toMct(card)) })
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(text = stringResource(R.string.io_export_json), onClick = { shareText(context, card.name + ".json", DumpJson.toJson(card)) })
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(text = stringResource(R.string.io_export_nfc), onClick = { shareText(context, card.name + ".nfc", DumpFormats.toNfc(card)) })
                }
            }
        }
    }
}

/** Imports a supported dump file (.json, .nfc, .mct, .bin) into a new [SavedCard]. */
internal fun importCardFromUri(context: android.content.Context, uri: Uri): SavedCard? {
    val name = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: context.getString(R.string.ui_62fdfbd55d)
    val text = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    }.getOrNull()
    val bytes = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
    }.getOrNull() ?: ByteArray(0)
    val cardName = name.substringBeforeLast('.')
    return when {
        name.endsWith(".json", true) -> text?.let { t -> DumpJson.fromJson(t)?.let { c -> c.copy(name = c.name.ifBlank { cardName }) } }
        name.endsWith(".nfc", true) -> text?.let { DumpFormats.fromNfc(it)?.copy(name = cardName) }
        name.endsWith(".mct", true) -> text?.let { t ->
            val classic = DumpFormats.fromMct(t, 16)
            val bs = if (classic.isNotEmpty()) classic else DumpFormats.fromMct(t, 4)
            val blockSize = if (classic.isNotEmpty()) 16 else 4
            if (bs.isEmpty()) null else {
                var type = CardTypeDetector.detect(blocks = bs, blockSize = blockSize)
                if (type == TagType.UNKNOWN) type = if (blockSize == 4) TagType.ULTRALIGHT else TagType.MIFARE_1K
                SavedCard(UUID.randomUUID().toString(), cardName, type, "", blocks = bs, createdAt = System.currentTimeMillis())
            }
        }
        else -> {
            val type = when (bytes.size) {
                320 -> TagType.MIFARE_MINI
                1024 -> TagType.MIFARE_1K
                2048 -> TagType.MIFARE_2K
                4096 -> TagType.MIFARE_4K
                64 -> TagType.ULTRALIGHT
                else -> {
                    if (bytes.size > 0 && bytes.size % 4 == 0 && bytes.size <= 1024) TagType.ULTRALIGHT else TagType.MIFARE_1K
                }
            }
            val bs = DumpFormats.fromBin(bytes, type.blockSize)
            if (bs.isEmpty()) null else SavedCard(UUID.randomUUID().toString(), cardName, type, "", blocks = bs, createdAt = System.currentTimeMillis())
        }
    }
}

private fun shareText(context: android.content.Context, fileName: String, content: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, fileName)
        putExtra(Intent.EXTRA_TEXT, content)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.common_share)))
}
