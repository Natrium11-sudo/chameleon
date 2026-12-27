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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.jonte.chameleon.R
import de.jonte.chameleon.protocol.recovery32
import de.jonte.chameleon.protocol.recovery64
import de.jonte.chameleon.protocol.recoveryNested
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.NoticeCard
import de.jonte.chameleon.ui.PrimaryButton
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary

@Composable
fun AdvancedRecoveryScreen(onBack: () -> Unit) {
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
                Text("Erweiterte Key Recovery", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
        item { Mfkey32Card() }
        item { NestedCard() }
    }
}

@Composable
private fun Mfkey32Card() {
    var uid by remember { mutableStateOf("") }
    var nt0 by remember { mutableStateOf("") }
    var nr0 by remember { mutableStateOf("") }
    var ar0 by remember { mutableStateOf("") }
    var nt1 by remember { mutableStateOf("") }
    var nr1 by remember { mutableStateOf("") }
    var ar1 by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    AppCard {
        Text("Mfkey32", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        listOf(uid to { v: String -> uid = v }, nt0 to { v -> nt0 = v }).forEach { }
        @Composable
        fun field(label: String, value: String, onChange: (String) -> Unit) {
            OutlinedTextField(
                value = value,
                onValueChange = onChange,
                label = { Text(label) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, color = TextPrimary),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = de.jonte.chameleon.ui.OutlineColor, cursorColor = Accent, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                modifier = Modifier.fillMaxWidth()
            )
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
                recovery32(
                    uid.trim().toUInt(16), nt0.trim().toUInt(16), nr0.trim().toUInt(16), ar0.trim().toUInt(16),
                    nt1.trim().toUInt(16), nr1.trim().toUInt(16), ar1.trim().toUInt(16)
                )
            }.getOrNull()
            result = if (key == null || key == 0uL) "Kein Schlüssel gefunden." else key.toString(16).padStart(12, '0')
        })
        result?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = Accent, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
        }
    }
}

@Composable
private fun NestedCard() {
    var uid by remember { mutableStateOf("") }
    var chal by remember { mutableStateOf("") }
    var encChal by remember { mutableStateOf("") }
    var rchal by remember { mutableStateOf("") }
    var rresp by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    AppCard {
        Text("Nested", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        @Composable
        fun field(label: String, value: String, onChange: (String) -> Unit) {
            OutlinedTextField(
                value = value,
                onValueChange = onChange,
                label = { Text(label) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, color = TextPrimary),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = de.jonte.chameleon.ui.OutlineColor, cursorColor = Accent, focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
        }
        field("UID", uid) { uid = it }
        field("chal", chal) { chal = it }
        field("encChal", encChal) { encChal = it }
        field("rchal", rchal) { rchal = it }
        field("rresp", rresp) { rresp = it }
        PrimaryButton(text = "Berechnen", onClick = {
            val key = runCatching {
                recoveryNested(uid.trim().toUInt(16), chal.trim().toUInt(16), encChal.trim().toUInt(16), rchal.trim().toUInt(16), rresp.trim().toUInt(16))
            }.getOrNull()
            result = if (key == null || key == 0uL) "Kein Schlüssel gefunden." else key.toString(16).padStart(12, '0')
        })
        result?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = Accent, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
        }
    }
}
