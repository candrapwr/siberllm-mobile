package id.siberllm.mobile.ui

import androidx.compose.material3.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.siberllm.mobile.R

internal val controlShape = RoundedCornerShape(6.dp)
private val actionShape = RoundedCornerShape(7.dp)
private val LocalActionFill = staticCompositionLocalOf { Color(0xFF255BD6) }

@Composable
internal fun FlatButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    secondary: Boolean = false,
    icon: ImageVector? = null,
    content: @Composable RowScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val actionFill = LocalActionFill.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val fill = when {
        !enabled -> colors.surfaceContainer
        destructive -> Color(0xFFB93246)
        secondary -> colors.secondaryContainer
        else -> actionFill
    }
    val foreground = when {
        !enabled -> colors.onSurfaceVariant.copy(alpha = 0.72f)
        secondary -> colors.onSecondaryContainer
        else -> Color.White
    }
    val background = if (pressed && enabled) lerp(fill, Color.Black, 0.13f) else fill
    val border = if (secondary && enabled) Modifier.border(1.dp, colors.outlineVariant, actionShape) else Modifier
    Row(
        modifier.clip(actionShape).background(background).then(border)
            .clickable(interactionSource = interaction, indication = ripple(), enabled = enabled,
                role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
    ) {
        CompositionLocalProvider(LocalContentColor provides foreground) {
            if (icon != null) Icon(icon, null, Modifier.size(17.dp))
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

private val plex = FontFamily(
    Font(R.font.plex_regular),
    Font(R.font.plex_medium, FontWeight.Medium),
    Font(R.font.plex_semibold, FontWeight.SemiBold)
)

private val typography = Typography().run {
    copy(
        headlineSmall = headlineSmall.copy(fontFamily = plex, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = plex, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = plex, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.copy(fontFamily = plex, fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
        bodyMedium = bodyMedium.copy(fontFamily = plex, letterSpacing = 0.sp),
        bodySmall = bodySmall.copy(fontFamily = plex, letterSpacing = 0.sp),
        labelLarge = labelLarge.copy(fontFamily = plex, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        labelMedium = labelMedium.copy(fontFamily = plex, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
        labelSmall = labelSmall.copy(fontFamily = plex)
    )
}

private val light = lightColorScheme(
    background = Color(0xFFF4F6FA), surface = Color.White, surfaceContainer = Color(0xFFE9EEF7),
    surfaceContainerLowest = Color.White,
    onBackground = Color(0xFF111C2B), onSurface = Color(0xFF111C2B), onSurfaceVariant = Color(0xFF49576B),
    primary = Color(0xFF204DC1), onPrimary = Color.White, primaryContainer = Color(0xFFE2EBFF),
    onPrimaryContainer = Color(0xFF173777), secondaryContainer = Color(0xFFF0F2F6),
    onSecondaryContainer = Color(0xFF233044), outline = Color(0xFF6F7E95), outlineVariant = Color(0xFFD4DCE9),
    tertiaryContainer = Color(0xFFDEF3E9), onTertiaryContainer = Color(0xFF13513D),
    error = Color(0xFF9F302D), onError = Color.White, errorContainer = Color(0xFFF8E0DE), onErrorContainer = Color(0xFF832826)
)

private val dark = darkColorScheme(
    background = Color(0xFF0E131D), surface = Color(0xFF171F2D), surfaceContainer = Color(0xFF202B3D),
    surfaceContainerLowest = Color(0xFF0E131D),
    onBackground = Color(0xFFE9EDF7), onSurface = Color(0xFFE9EDF7), onSurfaceVariant = Color(0xFFB3BFD3),
    primary = Color(0xFFA8BBFF), onPrimary = Color(0xFF132554), primaryContainer = Color(0xFF263663),
    onPrimaryContainer = Color(0xFFDCE4FF), secondaryContainer = Color(0xFF212B3C),
    onSecondaryContainer = Color(0xFFDFE7F4), outline = Color(0xFF94A2BB), outlineVariant = Color(0xFF344259),
    tertiaryContainer = Color(0xFF173C32), onTertiaryContainer = Color(0xFFB3E7D1),
    error = Color(0xFFF5AAA4), onError = Color(0xFF4D1919), errorContainer = Color(0xFF4B2D31), onErrorContainer = Color(0xFFFFD3CE)
)

@Composable
fun SiberTheme(isDark: Boolean, content: @Composable () -> Unit) {
    val actionFill = if (isDark) Color(0xFF4754DB) else Color(0xFF255BD6)
    CompositionLocalProvider(LocalActionFill provides actionFill) {
        MaterialTheme(colorScheme = if (isDark) dark else light, typography = typography, content = content)
    }
}
