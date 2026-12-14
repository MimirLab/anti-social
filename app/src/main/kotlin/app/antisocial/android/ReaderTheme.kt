/* anti social, GPL-3.0-or-later. */
package app.antisocial.android

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The launcher, masthead and illustrations share the same ink and mint in both modes.
internal val BrandInk = Color(0xFF111315)
internal val BrandMint = Color(0xFF8DE5BA)
private val DeepGreen = Color(0xFF006344)
private val PaleMint = Color(0xFFD5F6E6)
private val Forest = Color(0xFF143B30)

private val Day = lightColorScheme(
    primary = DeepGreen, onPrimary = Color.White,
    primaryContainer = PaleMint, onPrimaryContainer = Forest, inversePrimary = BrandMint,
    secondary = DeepGreen, onSecondary = Color.White,
    secondaryContainer = PaleMint, onSecondaryContainer = Forest,
    tertiary = Color(0xFF325D70), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5EDF7), onTertiaryContainer = Color(0xFF123B4C),
    background = Color(0xFFF4F6F6), onBackground = BrandInk,
    surface = Color.White, onSurface = BrandInk, surfaceTint = DeepGreen,
    surfaceVariant = Color(0xFFE9EFED), onSurfaceVariant = Color(0xFF52615E),
    surfaceBright = Color.White, surfaceDim = Color(0xFFDAE2DF),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7FAF9),
    surfaceContainer = Color(0xFFF2F6F4), surfaceContainerHigh = Color(0xFFEDF3F0),
    surfaceContainerHighest = Color(0xFFE5ECE9),
    outline = Color(0xFF71817B), outlineVariant = Color(0xFFD5DFDB),
    inverseSurface = BrandInk, inverseOnSurface = Color.White
)

private val Night = darkColorScheme(
    primary = BrandMint, onPrimary = BrandInk,
    primaryContainer = Forest, onPrimaryContainer = PaleMint, inversePrimary = DeepGreen,
    secondary = BrandMint, onSecondary = BrandInk,
    secondaryContainer = Forest, onSecondaryContainer = BrandMint,
    tertiary = Color(0xFFABDEED), onTertiary = BrandInk,
    tertiaryContainer = Color(0xFF173F4B), onTertiaryContainer = Color(0xFFD5EDF7),
    background = Color(0xFF0D1011), onBackground = Color(0xFFF4F8F6),
    surface = Color(0xFF191E20), onSurface = Color(0xFFF4F8F6), surfaceTint = BrandMint,
    surfaceVariant = Color(0xFF242C2C), onSurfaceVariant = Color(0xFFAEBDB8),
    surfaceBright = Color(0xFF323B39), surfaceDim = BrandInk,
    surfaceContainerLowest = Color(0xFF0C0E10), surfaceContainerLow = Color(0xFF171B1C),
    surfaceContainer = Color(0xFF1D2324), surfaceContainerHigh = Color(0xFF232B2A),
    surfaceContainerHighest = Color(0xFF2D3735),
    outline = Color(0xFF8B9B96), outlineVariant = Color(0xFF343E3D),
    inverseSurface = Color(0xFFE7F1EC), inverseOnSurface = BrandInk
)

private val ReaderType = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.9).sp),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.65).sp),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.55).sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        bodyLarge = bodyLarge.copy(letterSpacing = 0.sp),
        bodyMedium = bodyMedium.copy(letterSpacing = 0.05.sp),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
    )
}

private val ReaderShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp), small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable internal fun ReaderTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Night else Day, typography = ReaderType, shapes = ReaderShapes, content = content)
}
