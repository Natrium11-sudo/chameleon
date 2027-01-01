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
import de.jonte.chameleon.viewmodel.DesfireState
import de.jonte.chameleon.viewmodel.DesfireViewModel

@Composable
fun DesfireScreen(viewModel: DesfireViewModel, connected: Boolean, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    var apdu by remember { mutableStateOf("") }
    var aid by remember { mutableStateOf("") }
    var fileNo by remember { mutableStateOf("0") }
    var offset by remember { mutableStateOf("0") }
    var length by remember { mutableStateOf("16") }
    var data by remember { mutableStateOf("") }
    var keyNo by remember { mutableStateOf("0") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader("DESFire", onBack)
                Text(stringResource(R.string.ui_c9188261), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        (state as? DesfireState.Failed)?.let { item { NoticeCard(it.message, isError = true) } }
        (state as? DesfireState.Done)?.let { item { NoticeCard(it.message) } }
        item {
            AppCard {
                Text(stringResource(R.string.ui_d31b622a), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = apdu, onValueChange = { apdu = it }, label = { Text(stringResource(R.string.ui_67d8fbe8)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                PrimaryButton(text = stringResource(R.string.action_send), onClick = { viewModel.sendApdu(apdu) }, enabled = connected && apdu.isNotBlank())
            }
        }
        item {
            AppCard {
                Text("Anwendungen", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = "GetApplications", onClick = { viewModel.getApplications() }, enabled = connected)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = aid, onValueChange = { aid = it }, label = { Text(stringResource(R.string.ui_04897025)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = "GetFileIDs", onClick = { viewModel.getFileIds(aid) }, enabled = connected)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.ui_d30b9ec5f6), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = fileNo, onValueChange = { fileNo = it }, label = { Text(stringResource(R.string.label_file_no)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = offset, onValueChange = { offset = it }, label = { Text("Offset") }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = length, onValueChange = { length = it }, label = { Text(stringResource(R.string.ui_c6bd118bff)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = stringResource(R.string.ui_f2ab41ad9d), onClick = { viewModel.readFile(fileNo.toIntOrNull() ?: 0, offset.toIntOrNull() ?: 0, length.toIntOrNull() ?: 16) }, enabled = connected)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = data, onValueChange = { data = it }, label = { Text(stringResource(R.string.ui_1b24c600)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = stringResource(R.string.ui_f4f5c5f415), onClick = { viewModel.writeFile(fileNo.toIntOrNull() ?: 0, offset.toIntOrNull() ?: 0, data) }, enabled = connected)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.auth_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = keyNo, onValueChange = { keyNo = it }, label = { Text(stringResource(R.string.ui_53aa090fba)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = "Auth", onClick = { viewModel.authenticate(keyNo.toIntOrNull() ?: 0) }, enabled = connected)
            }
        }
        result?.let { item { AppCard { Text(it, color = Accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp) } } }
    }
}

@Composable
private fun tfColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent, unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(), cursorColor = Accent,
    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
)