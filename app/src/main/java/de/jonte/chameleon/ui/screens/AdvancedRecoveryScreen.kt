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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.crypto.recovery32
import de.jonte.chameleon.crypto.recovery64
import de.jonte.chameleon.crypto.recoveryNested
import de.jonte.chameleon.protocol.hexToBytes
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.SecondaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.viewmodel.AdvancedRecoveryState
import de.jonte.chameleon.viewmodel.AdvancedRecoveryViewModel

@Composable
fun AdvancedRecoveryScreen(viewModel: AdvancedRecoveryViewModel, connected: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val mfkeyResult by viewModel.mfkeyResult.collectAsStateWithLifecycle()
    val mfkeyCount by viewModel.mfkeyCount.collectAsStateWithLifecycle()
    val darksideResult by viewModel.darksideResult.collectAsStateWithLifecycle()
    val nestedResult by viewModel.nestedResult.collectAsStateWithLifecycle()
    val staticNestedResult by viewModel.staticNestedResult.collectAsStateWithLifecycle()
    val hardnestedResult by viewModel.hardnestedResult.collectAsStateWithLifecycle()
    val encNestedResult by viewModel.encNestedResult.collectAsStateWithLifecycle()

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
                Text(stringResource(R.string.ui_86fd2c03), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        if (!connected) item { NoticeCard(stringResource(R.string.not_connected_hint)) }

        item {
            AppCard {
                Text(stringResource(R.string.ui_e22147be), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(text = stringResource(R.string.ui_b841485c), onClick = { viewModel.enableMfkeyDetection(true) }, enabled = connected)
                    SecondaryButton(text = stringResource(R.string.ui_808a7f20), onClick = { viewModel.enableMfkeyDetection(false) }, enabled = connected)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(text = stringResource(R.string.ui_1f81905395), onClick = { viewModel.refreshMfkeyCount() }, enabled = connected)
                    PrimaryButton(text = stringResource(R.string.ui_c0672c75e1), onClick = { viewModel.computeMfkey() }, enabled = connected)
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.dyn_7f6ff747, mfkeyCount), color = TextSecondary, fontSize = 13.sp)
                mfkeyResult?.let { Text(it, color = Accent, fontFamily = FontFamily.Monospace, fontSize = 14.sp) }
            }
        }

        item { Mfkey32ManualCard() }
        item { NestedManualCard() }

        item { AttackCard("Darkside", darksideResult, connected) { inputs ->
            val parts = inputs.split(",")
            viewModel.runDarkside(parts.getOrNull(0)?.toIntOrNull() ?: 0, parts.getOrNull(1)?.toIntOrNull() ?: 0, parts.getOrNull(2)?.toIntOrNull() ?: 0, parts.getOrNull(3)?.toIntOrNull() ?: 5)
        } }
        item { AttackCard(stringResource(R.string.ui_052d33d9), nestedResult, connected) { inputs ->
            val parts = inputs.split(",")
            val key = parts.getOrNull(2)?.trim()?.hexToBytesOrNull() ?: ByteArray(6)
            viewModel.runNested(parts.getOrNull(0)?.toIntOrNull() ?: 0, parts.getOrNull(1)?.toIntOrNull() ?: 0, key, parts.getOrNull(3)?.toIntOrNull() ?: 0, parts.getOrNull(4)?.toIntOrNull() ?: 0)
        } }
        item { AttackCard("Static Nested", staticNestedResult, connected) { inputs ->
            val parts = inputs.split(",")
            val key = parts.getOrNull(2)?.trim()?.hexToBytesOrNull() ?: ByteArray(6)
            viewModel.runStaticNested(parts.getOrNull(0)?.toIntOrNull() ?: 0, parts.getOrNull(1)?.toIntOrNull() ?: 0, key, parts.getOrNull(3)?.toIntOrNull() ?: 0, parts.getOrNull(4)?.toIntOrNull() ?: 0)
        } }
        item { AttackCard("Hardnested", hardnestedResult, connected) { inputs ->
            val parts = inputs.split(",")
            val key = parts.getOrNull(3)?.trim()?.hexToBytesOrNull() ?: ByteArray(6)
            viewModel.runHardnested(parts.getOrNull(0)?.equals("slow", true) ?: false, parts.getOrNull(1)?.toIntOrNull() ?: 0, parts.getOrNull(2)?.toIntOrNull() ?: 0, key, parts.getOrNull(4)?.toIntOrNull() ?: 0, parts.getOrNull(5)?.toIntOrNull() ?: 0)
        } }
        item { AttackCard("Encrypted Nested", encNestedResult, connected) { inputs ->
            val key = inputs.trim().hexToBytesOrNull() ?: ByteArray(6)
            viewModel.runEncNested(key, 1, 0)
        } }

        item {
            when (val s = state) {
                is AdvancedRecoveryState.Running -> NoticeCard(message = s.message)
                is AdvancedRecoveryState.Done -> NoticeCard(message = s.message, actionText = stringResource(R.string.action_ok), onAction = { viewModel.reset() })
                is AdvancedRecoveryState.Failed -> NoticeCard(message = s.message, isError = true, actionText = stringResource(R.string.action_ok), onAction = { viewModel.reset() })
                else -> {}
            }
        }
    }
}

@Composable
private fun AttackCard(title: String, result: String?, connected: Boolean, onRun: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    AppCard {
        Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text(stringResource(R.string.ui_177d28b5)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        PrimaryButton(text = "Erfassen", onClick = { onRun(input) }, enabled = connected)
        result?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = Accent, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Mfkey32ManualCard() {
    var uid by remember { mutableStateOf("") }
    var nt0 by remember { mutableStateOf("") }
    var nr0 by remember { mutableStateOf("") }
    var ar0 by remember { mutableStateOf("") }
    var nt1 by remember { mutableStateOf("") }
    var nr1 by remember { mutableStateOf("") }
    var ar1 by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    val noKeyText = stringResource(R.string.ui_e129a730fa)
    AppCard {
        Text(stringResource(R.string.ui_2809c808), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        @Composable
        fun field(label: String, value: String, onChange: (String) -> Unit) {
            OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
        }
        field("UID", uid) { uid = it }
        field("nt0", nt0) { nt0 = it }
        field("nr0", nr0) { nr0 = it }
        field("ar0", ar0) { ar0 = it }
        field("nt1", nt1) { nt1 = it }
        field("nr1", nr1) { nr1 = it }
        field("ar1", ar1) { ar1 = it }
        PrimaryButton(text = "Berechnen", onClick = {
            val key = runCatching {
                recovery32(uid.trim().toUInt(16), nt0.trim().toUInt(16), nr0.trim().toUInt(16), ar0.trim().toUInt(16), nt1.trim().toUInt(16), nr1.trim().toUInt(16), ar1.trim().toUInt(16))
            }.getOrNull()
            result = if (key == null || key == 0uL) noKeyText else key.toString(16).padStart(12, '0')
        })
        result?.let { Text(it, color = Accent, fontFamily = FontFamily.Monospace, fontSize = 14.sp) }
    }
}

@Composable
private fun NestedManualCard() {
    var uid by remember { mutableStateOf("") }
    var chal by remember { mutableStateOf("") }
    var encChal by remember { mutableStateOf("") }
    var rchal by remember { mutableStateOf("") }
    var rresp by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    val noKeyText = stringResource(R.string.ui_e129a730fa)
    AppCard {
        Text(stringResource(R.string.ui_0a5d9789), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        @Composable
        fun field(label: String, value: String, onChange: (String) -> Unit) {
            OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
        }
        field("UID", uid) { uid = it }
        field("chal", chal) { chal = it }
        field("encChal", encChal) { encChal = it }
        field("rchal", rchal) { rchal = it }
        field("rresp", rresp) { rresp = it }
        PrimaryButton(text = "Berechnen", onClick = {
            val key = runCatching { recoveryNested(uid.trim().toUInt(16), chal.trim().toUInt(16), encChal.trim().toUInt(16), rchal.trim().toUInt(16), rresp.trim().toUInt(16)) }.getOrNull()
            result = if (key == null || key == 0uL) noKeyText else key.toString(16).padStart(12, '0')
        })
        result?.let { Text(it, color = Accent, fontFamily = FontFamily.Monospace, fontSize = 14.sp) }
    }
}

private fun String.hexToBytesOrNull(): ByteArray? {
    return try { hexToBytes() } catch (_: Exception) { null }
}

private fun ByteArray.toUIntBE(): UInt {
    var r = 0u
    for (b in this) r = (r shl 8) or (b.toUInt() and 0xFFu)
    return r
}