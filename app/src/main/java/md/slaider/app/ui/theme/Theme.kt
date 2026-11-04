package md.slaider.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SlaiderColorScheme = lightColorScheme(
    primary = SlaiderBlue,
    onPrimary = Color.White,
    secondary = SlaiderBlueDark,
    background = SlaiderBackground,
    surface = SlaiderBackground,
    surfaceVariant = SlaiderSurfaceMuted,
    onBackground = SlaiderTextPrimary,
    onSurface = SlaiderTextPrimary,
    outline = SlaiderBorder,
)

@Composable
fun SlaiderTheme(
    content: @Composable () -> Unit,
) {
    // Phase 1 ships a single light theme matching the Figma prototype;
    // dark theme was not designed for this product yet.
    MaterialTheme(
        colorScheme = SlaiderColorScheme,
        typography = SlaiderTypography,
        content = content,
    )
}
