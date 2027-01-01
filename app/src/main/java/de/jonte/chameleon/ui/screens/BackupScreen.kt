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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.jonte.chameleon.R
import de.jonte.chameleon.data.Backup
import de.jonte.chameleon.data.CardStore
import de.jonte.chameleon.data.DictionaryStore
import de.jonte.chameleon.data.IdLogStore
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary

@Composable
fun BackupScreen(cardStore: CardStore, dictionaryStore: DictionaryStore, idLogStore: IdLogStore, onBack: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        if (text != null) {
            Backup.import(text, cardStore, dictionaryStore, idLogStore)
            message = context.getString(R.string.backup_restored)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = TextPrimary)
            }
            Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
        }
        if (message != null) AppCard { Text(message!!, color = Accent) }
        AppCard {
            Text(stringResource(R.string.backup_text), color = TextSecondary, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            PrimaryButton(text = stringResource(R.string.backup_export), onClick = {
                val content = Backup.export(cardStore, dictionaryStore, idLogStore)
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_SUBJECT, context.getString(R.string.ui_90e6956f88))
                    putExtra(android.content.Intent.EXTRA_TEXT, content)
                }
                context.startActivity(android.content.Intent.createChooser(intent, context.getString(R.string.io_share)))
            })
            Spacer(Modifier.height(8.dp))
            SecondaryButton(text = stringResource(R.string.backup_import), onClick = { importer.launch(arrayOf("*/*")) })
        }
    }
}
