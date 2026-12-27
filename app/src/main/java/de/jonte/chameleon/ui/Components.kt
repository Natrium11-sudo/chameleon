package de.jonte.chameleon.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.shadow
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

val CardShape = RoundedCornerShape(24.dp)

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
        color = if (highlighted) Accent else if (glass) Color.White.copy(alpha = 0.16f) else OutlineColor.copy(alpha = 0.7f)
    )
    val color = if (highlighted) Color(0xFF182A25) else if (glass) Surface1.copy(alpha = 0.58f) else Surface1
    val elevation = if (glass) 10.dp else 0.dp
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
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Accent,
            contentColor = Color(0xFF00201A),
            disabledContainerColor = Surface3,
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
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (enabled) tint.copy(alpha = 0.6f) else OutlineColor),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = tint, disabledContentColor = TextSecondary)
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
    val bg = if (isError) Color(0xFF3A1A1A) else Color(0xFF1A2A27)
    val fg = if (isError) Color(0xFFFFB4B4) else Color(0xFFB8F5E2)
    Surface(shape = RoundedCornerShape(18.d