package de.jonte.chameleon.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.jonte.chameleon.R
import de.jonte.chameleon.data.AppThemeMode
import de.jonte.chameleon.protocol.TagType

val CardShape = RoundedCornerShape(28.dp)
val PillShape = RoundedCornerShape(50)

private val LiquidGlassBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
    colors = listOf(
        Color(0xFF1E2F4A).copy(alpha = 0.55f),
        Color(0xFF121826).copy(alpha = 0.35f),
        Color(0xFF0B0D10).copy(alpha = 0.25f),
        Color(0xFF161D2E).copy(alpha = 0.45f)
    )
)

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalAppThemeMode.current == AppThemeMode.LIQUID_GLASS
    val border = BorderStroke(
        width = if (highlighted) 1.5.dp else 1.dp,
        color = if (highlighted) Accent.copy(alpha = 0.85f) else if (glass) Color.White.copy(alpha = 0.26f) else OutlineColor.copy(alpha = 0.7f)
    )
    val color = if (highlighted) Color(0xFF182A25).copy(alpha = if (glass) 0.55f else 1f) else if (glass) Surface1.copy(alpha = 0.26f) else Surface1
    val elevation = if (glass) 22.dp else 0.dp
    if (glass) {
        Box(modifier = modifier.fillMaxWidth().shadow(elevation, CardShape, ambientColor = Color.Black.copy(alpha = 0.45f))) {
            Box(
                Modifier.matchParentSize()
                    .clip(CardShape)
                    .blur(26.dp)
                    .background(LiquidGlassBrush)
            )
            if (onClick != null) {
                Surface(
                    onClick = onClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    color = color,
                    border = border
                ) {
                    Column(Modifier.padding(20.dp), content = content)
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    color = color,
                    border = border
                ) {
                    Column(Modifier.padding(20.dp), content = content)
                }
            }
            // glossy top light edge
            Box(
                Modifier.matchParentSize()
                    .clip(CardShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = 120f
                        )
                    )
            )
        }
    } else {
        if (onClick != null) {
            Surface(
                onClick = onClick,
                modifier = modifier.fillMaxWidth().shadow(elevation, CardShape, ambientColor = Color.Black.copy(alpha = 0.35f)),
                shape = CardShape,
                color = color,
                border = border
            ) {
                Column(Modifier.padding(20.dp), content = content)
            }
        } else {
            Surface(modifier = modifier.fillMaxWidth().shadow(elevation, CardShape, ambientColor = Color.Black.copy(alpha = 0.35f)), shape = CardShape, color = color, border = border) {
                Column(Modifier.padding(20.dp), content = content)
            }
        }
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            fontSize = 28.sp
        )
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val glass = LocalAppThemeMode.current == AppThemeMode.LIQUID_GLASS
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(54.dp).shadow(if (glass) 10.dp else 0.dp, RoundedCornerShape(18.dp), ambientColor = Color.Black.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(18.dp),
        border = if (glass) BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)) else null,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (glass) Accent.copy(alpha = 0.88f) else Accent,
            contentColor = Color(0xFF00201A),
            disabledContainerColor = if (glass) Surface3.copy(alpha = 0.5f) else Surface3,
            disabledContentColor = TextSecondary
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tint: Color = Accent
) {
    val glass = LocalAppThemeMode.current == AppThemeMode.LIQUID_GLASS
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (enabled) (if (glass) Color.White.copy(alpha = 0.30f) else tint.copy(alpha = 0.6f)) else OutlineColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (glass) Surface1.copy(alpha = 0.22f) else Color.Transparent,
            contentColor = if (glass) tint else tint,
            disabledContentColor = TextSecondary
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.Medium, fontSize = 15.sp)
    }
}

@Composable
fun ProgressCard(
    title: String,
    progress: Float?,
    detail: String? = null,
    stopText: String = stringResource(R.string.action_stop),
    onStop: (() -> Unit)? = null
) {
    AppCard(highlighted = true) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = TextPrimary)
        Spacer(Modifier.height(14.dp))
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = Accent,
                trackColor = Surface3
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                if (detail != null) Text(detail, color = TextSecondary, fontSize = 13.sp)
                Text("${(progress.coerceIn(0f, 1f) * 100).toInt()} %", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        } else {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = Accent,
                trackColor = Surface3
            )
            if (detail != null) {
                Spacer(Modifier.height(8.dp))
                Text(detail, color = TextSecondary, fontSize = 13.sp)
            }
        }
        if (onStop != null) {
            Spacer(Modifier.height(16.dp))
            SecondaryButton(text = stopText, onClick = onStop, icon = Icons.Default.Close)
        }
    }
}

@Composable
fun NoticeCard(
    message: String,
    isError: Boolean = false,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    val glass = LocalAppThemeMode.current == AppThemeMode.LIQUID_GLASS
    val bg = if (isError) Color(0xFF3A1A1A).copy(alpha = if (glass) 0.55f else 1f) else Color(0xFF1A2A27).copy(alpha = if (glass) 0.55f else 1f)
    val fg = if (isError) Color(0xFFFFB4B4) else Color(0xFFB8F5E2)
    Surface(shape = RoundedCornerShape(20.dp), color = bg, modifier = Modifier.fillMaxWidth(), border = if (glass) BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)) else null, tonalElevation = if (glass) 6.dp else 0.dp) {
        Column(Modifier.padding(16.dp)) {
            Text(message, color = fg, fontSize = 14.sp)
            if (actionText != null && onAction != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    actionText,
                    color = if (isError) Danger else Accent,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { onAction() }
                )
            }
        }
    }
}

@Composable
fun LabeledValue(label: String, value: String, mono: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextSecondary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            value,
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1.4f)
        )
    }
}

@Composable
fun ChipButton(text: String, selected: Boolean, onClick: () -> Unit) {
    val glass = LocalAppThemeMode.current == AppThemeMode.LIQUID_GLASS
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) (if (glass) Accent.copy(alpha = 0.9f) else Accent) else (if (glass) Surface1.copy(alpha = 0.30f) else Surface2),
        border = if (glass) BorderStroke(1.dp, if (selected) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.18f)) else null,
        onClick = onClick
    ) {
        Text(
            text,
            color = if (selected) Color(0xFF00201A) else TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun <T> SelectorRow(
    label: String,
    selected: T,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextSecondary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Box {
            val glass = LocalAppThemeMode.current == AppThemeMode.LIQUID_GLASS
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (glass) Surface1.copy(alpha = 0.30f) else Surface2,
                border = if (glass) BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)) else null,
                onClick = { expanded = true }
            ) {
                Text(
                    optionLabel(selected),
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = if (LocalAppThemeMode.current == AppThemeMode.LIQUID_GLASS) Surface1.copy(alpha = 0.45f) else Surface2
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(option), color = TextPrimary, fontSize = 14.sp) },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = TextSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
    )
}

@Composable
fun tagTypeLabel(type: TagType): String = when (type) {
    TagType.UNKNOWN -> stringResource(R.string.tag_unknown)
    TagType.EM410X -> "EM410X"
    TagType.EM410X_16 -> "EM410X (16)"
    TagType.EM410X_32 -> "EM410X (32)"
    TagType.EM410X_64 -> "EM410X (64)"
    TagType.EM410X_ELECTRA -> stringResource(R.string.tag_em410x_electra)
    TagType.PAC -> "PAC/Stanley"
    TagType.VIKING -> "Viking"
    TagType.JABLOTRON -> "Jablotron"
    TagType.HID_PROX -> "HID Prox"
    TagType.IO_PROX -> "ioProx"
    TagType.IDTECK -> "IDTECK"
    TagType.MIFARE_MINI -> stringResource(R.string.tag_mifare_mini)
    TagType.MIFARE_1K -> stringResource(R.string.tag_mifare_1k)
    TagType.MIFARE_2K -> stringResource(R.string.tag_mifare_2k)
    TagType.MIFARE_4K -> stringResource(R.string.tag_mifare_4k)
    TagType.NTAG_210 -> "NTAG210"
    TagType.NTAG_212 -> "NTAG212"
    TagType.NTAG_213 -> "NTAG213"
    TagType.NTAG_215 -> "NTAG215"
    TagType.NTAG_216 -> "NTAG216"
    TagType.ULTRALIGHT -> stringResource(R.string.tag_ultralight)
    TagType.ULTRALIGHT_C -> stringResource(R.string.tag_ultralight_c)
    TagType.ULTRALIGHT_EV1_20 -> stringResource(R.string.tag_ultralight_ev1_20)
    TagType.ULTRALIGHT_EV1_41 -> stringResource(R.string.tag_ultralight_ev1_41)
    TagType.HF14A4 -> stringResource(R.string.tag_hf14a4)
}

@Composable
fun verdictColor(ok: Boolean): Color = if (ok) Accent else Danger