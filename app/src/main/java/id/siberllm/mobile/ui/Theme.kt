package id.siberllm.mobile.ui

import androidx.compose.material3.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp
import id.siberllm.mobile.R

internal val controlShape = RoundedCornerShape(7.dp)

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
        labelLarge = labelLarge.copy(fontFamily = plex),
        labelMedium = labelMedium.copy(fontFamily = plex, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
        labelSmall = labelSmall.copy(fontFamily = plex)
    )
}

private val light = lightColorScheme(
    background = Color(0xFFF6F8F8), surface = Color.White, surfaceContainer = Color(0xFFEAF2F2),
    onBackground = Color(0xFF15212B), onSurface = Color(0xFF15212B), onSurfaceVariant = Color(0xFF465B61),
    primary = Color(0xFF0B6E75), onPrimary = Color.White, primaryContainer = Color(0xFFD4EDEC),
    onPrimaryContainer = Color(0xFF0B494E), secondaryContainer = Color(0xFFD4EDEC),
    onSecondaryContainer = Color(0xFF0B494E), outlineVariant = Color(0xFFD4E1E1),
    error = Color(0xFFB3261E)
)

private val dark = darkColorScheme(
    background = Color(0xFF17212A), surface = Color(0xFF202C36), surfaceContainer = Color(0xFF26363F),
    onBackground = Color(0xFFE6ECEF), onSurface = Color(0xFFE6ECEF), onSurfaceVariant = Color(0xFFB9C9CB),
    primary = Color(0xFF6FC5CC), onPrimary = Color(0xFF0B3338), primaryContainer = Color(0xFF234B52),
    onPrimaryContainer = Color(0xFFE6ECEF), secondaryContainer = Color(0xFF234B52),
    onSecondaryContainer = Color(0xFFBDEFF0), outlineVariant = Color(0xFF3D5158),
    error = Color(0xFFF2A7A0)
)

@Composable
fun SiberTheme(isDark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isDark) dark else light, typography = typography, content = content)
}
