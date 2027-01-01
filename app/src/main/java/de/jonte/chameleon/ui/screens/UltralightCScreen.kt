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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.screens.BackHeader
import de.jonte.chameleon.viewmodel.UltralightCState
import de.jonte.chameleon.viewmodel.UltralightCViewModel

@Composable
fun UltralightCScreen(viewModel: UltralightCViewModel, connected: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    var key by remember { mutableStateOf("") }
    var page by remember { mutableStateOf("4") }
    var count by remember { mutableStateOf("4") }
    var data by remember { mutableStateOf("") }
    var newKey by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader("Ultralight C", onBack)
                Text(stringResource(R.string.ui_d821763724), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        (state as? UltralightCState.Failed)?.let { item { NoticeCard(it.message, isError = true) } }
        (state as? UltralightCState.Done)?.let { item { NoticeCard(it.message) } }
        item {
            AppCard {
                OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text(stringResource(R.string.ui_3def97c275)) }, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, color = TextPrimary), colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row {
                    PrimaryButton(text = "Auth", onClick = { viewModel.auth(key) }, enabled = connected && key.length >= 32)
                    Spacer(Modifier.height(0.dp))
                }
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.ui_f2ab41ad9d), color = TextPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = page, onValueChange = { page = it }, label = { Text("Startseite") }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = count, onValueChange = { count = it }, label = { Text("Anzahl") }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = stringResource(R.string.ui_f2ab41ad9d), onClick = { viewModel.read(key, page.toIntOrNull() ?: 4, count.toIntOrNull() ?: 4) }, enabled = connected)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.ui_f4f5c5f415), color = TextPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = data, onValueChange = { data = it }, label = { Text(stringResource(R.string.ui_8172dc08)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = stringResource(R.string.ui_f4f5c5f415), onClick = { viewModel.write(key, page.toIntOrNull() ?: 4, data) }, enabled = connected)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.ui_8f1a1fbd4d), color = TextPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = newKey, onValueChange = { newKey = it }, label = { Text(stringResource(R.string.ui_67ff4aa740)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = stringResource(R.string.ui_e2398a51af), onClick = { viewModel.setKey(key, newKey) }, enabled = connected && newKey.length >= 32)
            }
        }
        result?.let { item { AppCard { Text(it, color = Accent, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 12.sp) } } }
    }
}

@Composable
private fun tfColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent, unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(), cursorColor = Accent,
    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
)