package com.downly.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

data class DownlyColors(
    val bg: Color,
    val surface: Color,
    val field: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val dotSuccess: Color,
    val dotError: Color,
    val dotCanceled: Color
)

val DarkDownlyColors = DownlyColors(
    bg = Color(0xFF0A0A0A),
    surface = Color(0xFF111111),
    field = Color(0xFF161616),
    border = Color(0xFF242424),
    textPrimary = Color(0xFFEDEDED),
    textSecondary = Color(0xFF888888),
    accent = Color(0xFFF4F4F5),
    onAccent = Color(0xFF0A0A0A),
    dotSuccess = Color(0xFF4ADE80),
    dotError = Color(0xFFF87171),
    dotCanceled = Color(0xFF71717A)
)

val LightDownlyColors = DownlyColors(
    bg = Color(0xFFFAFAFA),
    surface = Color(0xFFF4F4F5),
    field = Color(0xFFFFFFFF),
    border = Color(0xFFE4E4E7),
    textPrimary = Color(0xFF18181B),
    textSecondary = Color(0xFF71717A),
    accent = Color(0xFF18181B),
    onAccent = Color(0xFFFFFFFF),
    dotSuccess = Color(0xFF16A34A),
    dotError = Color(0xFFDC2626),
    dotCanceled = Color(0xFFA1A1AA)
)

val LocalDownlyColors = staticCompositionLocalOf { DarkDownlyColors }

private val DownlyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(8.dp)
)

@Composable
fun DownlyTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkDownlyColors else LightDownlyColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.field,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.field,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDownlyColors provides palette
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            shapes = DownlyShapes,
            content = content
        )
    }
}
