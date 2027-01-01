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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import de.jonte.chameleon.protocol.toHex
import de.jonte.chameleon.viewmodel.T55xxViewModel

@Composable
fun T55xxScreen(viewModel: T55xxViewModel, connected: Boolean, onBack: () -> Unit) {
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    var block by remember { mutableStateOf("0") }
    var word by remember { mutableStateOf("00000000") }
    var password by remember { mutableStateOf("") }
    var page1 by remember { mutableStateOf(false) }
    var currentPassword by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                BackHeader(stringResource(R.string.t55xx_title), onBack)
                Text(stringResource(R.string.ui_201235e4ca), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(start = 4.dp))
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }
        if (message != null) item {
            NoticeCard(message = message!!, isError = true, actionText = stringResource(R.string.action_ok), onAction = { viewModel.consumeMessage() })
        }
        item {
            AppCard {
                Text(stringResource(R.string.ui_05da49c065), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.ui_9660c7cb59), color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = block, onValueChange = { block = it }, label = { Text(stringResource(R.string.ui_b92fa2ea3b)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = word, onValueChange = { word = it }, label = { Text(stringResource(R.string.ui_c603a0b3)) }, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, color = TextPrimary), colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text(stringResource(R.string.ui_2a601870f0)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Page 1", color = TextSecondary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = page1, onCheckedChange = { page1 = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF00201A), checkedTrackColor = Accent))
                }
                Spacer(Modifier.height(10.dp))
                PrimaryButton(text = stringResource(R.string.ui_790f1f71cd), onClick = { viewModel.writeBlock(block, word, password, page1) }, enabled = connected && !busy)
            }
        }
        item {
            AppCard {
                Text(stringResource(R.string.password_cleaner_title), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.ui_58857ff293), color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = currentPassword, onValueChange = { currentPassword = it }, label = { Text(stringResource(R.string.ui_4cb4654f)) }, singleLine = true, colors = tfColors(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                SecondaryButton(text = stringResource(R.string.ui_901f3295), onClick = { viewModel.cleanPassword(currentPassword) }, enabled = connected && !busy)
            }
        }
    }
}

@Composable
private fun tfColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent,
    unfocusedBorderColor = de.jonte.chameleon.ui.glassOutlineColor(),
    cursorColor = Accent,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)
