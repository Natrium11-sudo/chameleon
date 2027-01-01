package de.jonte.chameleon.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.jonte.chameleon.R
import de.jonte.chameleon.data.AppThemeMode
import de.jonte.chameleon.ui.Accent
import de.jonte.chameleon.ui.AppCard
import de.jonte.chameleon.ui.TextPrimary
import de.jonte.chameleon.ui.TextSecondary
import de.jonte.chameleon.ui.glassOutlineColor
import de.jonte.chameleon.viewmodel.SlotsViewModel

private val slotPalette = listOf(
    0xFFE57373.toInt(),
    0xFFFFB74D.toInt(),
    0xFFFFF176.toInt(),
    0xFF81C784.toInt(),
    0xFF4DD0E1.toInt(),
    0xFF64B5F6.toInt(),
    0xFFBA68C8.toInt(),
    0xFFF06292.toInt(),
    0xFF9E9E9E.toInt()
)

@Composable
fun SettingsScreen(
    themeMode: AppThemeMode,
    languageMode: de.jonte.chameleon.data.AppLanguage,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onLanguageModeChange: (de.jonte.chameleon.data.AppLanguage) -> Unit,
    slotsViewModel: SlotsViewModel,
    connected: Boolean,
    onOpenDeviceSettings: () -> Unit,
    onBack: () -> Unit
) {
    val colors by slotsViewModel.colors.collectAsStateWithLifecycle()
    var selectedSlot by remember { mutableStateOf<Int?>(null) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { slotsViewModel.loadLocal() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { BackHeader(stringResource(R.string.more_settings), onBack) }

        item {
            SettingsSection(stringResource(R.string.settings_section_appearance)) {
                SettingsRow(
                    icon = Icons.Default.Settings,
                    title = stringResource(R.string.settings_design),
                    value = if (themeMode == AppThemeMode.DARK) stringResource(R.string.theme_dark) else stringResource(R.string.theme_liquid_glass),
                    onClick = { showThemeDialog = true }
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.settings_section_language)) {
                SettingsRow(
                    icon = Icons.Default.Settings,
                    title = stringResource(R.string.settings_language),
                    value = if (languageMode == de.jonte.chameleon.data.AppLanguage.DE) "Deutsch" else "English",
                    onClick = { showLanguageDialog = true }
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.settings_section_slots)) {
                for (slot in 0 until 8) {
                    val color = colors[slot]
                    SettingsRow(
                        icon = Icons.Default.Settings,
                        title = stringResource(R.string.dyn_0c71811b, slot + 1),
                        value = if (color == null) stringResource(R.string.settings_no_color) else "",
                        trailing = {
                            BoxColor(color)
                        },
                        onClick = { selectedSlot = slot }
                    )
                }
            }
        }

        item {
            SettingsSection(stringResource(R.string.settings_section_device)) {
                SettingsRow(
                    icon = Icons.Default.Settings,
                    title = stringResource(R.string.settings_device_settings),
                    value = stringResource(R.string.settings_device_settings_desc),
                    onClick = onOpenDeviceSettings
                )
            }
        }

        item {
            SettingsSection(stringResource(R.string.settings_section_about)) {
                SettingsRow(icon = Icons.Default.Info, title = "App", value = "Chameleon")
                SettingsRow(icon = Icons.Default.Info, title = "Version", value = de.jonte.chameleon.BuildConfig.VERSION_NAME)
            }
        }
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = if (themeMode == AppThemeMode.LIQUID_GLASS) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.55f) else de.jonte.chameleon.ui.Surface2,
            title = { Text(stringResource(R.string.settings_language), color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeOption("Deutsch", languageMode == de.jonte.chameleon.data.AppLanguage.DE) {
                        onLanguageModeChange(de.jonte.chameleon.data.AppLanguage.DE)
                        showLanguageDialog = false
                    }
                    ThemeOption("English", languageMode == de.jonte.chameleon.data.AppLanguage.EN) {
                        onLanguageModeChange(de.jonte.chameleon.data.AppLanguage.EN)
                        showLanguageDialog = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text(stringResource(R.string.settings_close), color = TextSecondary) }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = if (themeMode == AppThemeMode.LIQUID_GLASS) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.55f) else de.jonte.chameleon.ui.Surface2,
            title = { Text(stringResource(R.string.settings_design), color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeOption(stringResource(R.string.theme_dark), themeMode == AppThemeMode.DARK) {
                        onThemeModeChange(AppThemeMode.DARK)
                        showThemeDialog = false
                    }
                    ThemeOption(stringResource(R.string.theme_liquid_glass), themeMode == AppThemeMode.LIQUID_GLASS) {
                        onThemeModeChange(AppThemeMode.LIQUID_GLASS)
                        showThemeDialog = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text(stringResource(R.string.settings_close), color = TextSecondary) }
            }
        )
    }

    selectedSlot?.let { slot ->
        AlertDialog(
            onDismissRequest = { selectedSlot = null },
            containerColor = if (themeMode == AppThemeMode.LIQUID_GLASS) de.jonte.chameleon.ui.Surface1.copy(alpha = 0.55f) else de.jonte.chameleon.ui.Surface2,
            title = { Text(stringResource(R.string.settings_slot_color, slot + 1), color = TextPrimary) },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        slotPalette.forEach { c ->
                            BoxColor(c, size = 36.dp, onClick = {
                                slotsViewModel.setColor(slot, c)
                                selectedSlot = null
                            })
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = {
                        slotsViewModel.setColor(slot, null)
                        selectedSlot = null
                    }) {
                        Text(stringResource(R.string.ui_0c583cc7fc), color = TextSecondary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedSlot = null }) { Text(stringResource(R.string.settings_close), color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column {
        Text(title, color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    value: String = "",
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.size(12.dp))
        Text(title, color = TextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (value.isNotBlank()) {
            Text(value, color = TextSecondary, fontSize = 14.sp)
            Spacer(Modifier.size(6.dp))
        }
        trailing?.invoke()
        if (onClick != null) {
            Spacer(Modifier.size(6.dp))
            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ThemeOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (selected) Text("✓", color = Accent, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BoxColor(color: Int?, size: androidx.compose.ui.unit.Dp = 20.dp, onClick: (() -> Unit)? = null) {
    val c = if (color == null) Color.Transparent else Color(color)
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(c)
            .border(1.dp, if (color == null) glassOutlineColor() else Color.Transparent, CircleShape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    )
}
