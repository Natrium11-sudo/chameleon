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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.KeyBankViewModel

@Composable
fun KeyBankScreen(viewModel: KeyBankViewModel, onBack: () -> Unit) {
    val pub by viewModel.publicKeys.collectAsStateWithLifecycle()
    val priv by viewModel.privateKeys.collectAsStateWithLifecycle()
    val hist by viewModel.historyKeys.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = TextPrimary)
                }
                Text(stringResource(R.string.ui_50fea8234e), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        item {
            AppCard {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Public", "Private", "History").forEachIndexed { i, label ->
                        SecondaryButton(text = label, onClick = { tab = i })
                    }
                }
            }
        }
        item {
            AppCard {
                OutlinedTextField(
                    value = input, onValueChange = { input = it },
                    label = { Text(stringResource(R.string.ui_5b11c2931f)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, color = TextPrimary),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(), cursorColor = Accent, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                PrimaryButton(text = stringResource(R.string.ui_f0d37b9d26), onClick = {
                    when (tab) {
                        0 -> viewModel.addPublic(input)
                        1 -> viewModel.addPrivate(input)
                        else -> viewModel.addHistory(input)
                    }
                    input = ""
                })
            }
        }
        val list = when (tab) { 0 -> pub; 1 -> priv; else -> hist }
        items(list) { key ->
            AppCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(key, color = Accent, fontFamily = FontFamily.Monospace, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    SecondaryButton(text = "Entfernen", onClick = {
                        when (tab) {
                            0 -> viewModel.removePublic(key)
                            1 -> viewModel.removePrivate(key)
                            else -> viewModel.removeHistory(key)
                        }
                    })
                }
            }
        }
        item {
            SecondaryButton(text = stringResource(R.string.ui_a85903c24d), onClick = {
                when (tab) {
                    0 -> viewModel.clearPublic()
                    1 -> viewModel.clearPrivate()
                    else -> viewModel.clearHistory()
                }
            })
        }
    }
}