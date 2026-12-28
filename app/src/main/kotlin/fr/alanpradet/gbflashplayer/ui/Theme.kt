package fr.alanpradet.gbflashplayer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Color
import fr.alanpradet.gbflashplayer.data.AppTheme

/** Thème 1 : noir et orange. */
private val OrangeScheme = darkColorScheme(
    primary = Color(0xFFFF9800),
    onPrimary = Color(0xFF1A0F00),
    secondary = Color(0xFFFF8F00),
    onSecondary = Color(0xFF1A0F00),
    secondaryContainer = Color(0xFF3D2810),
    onSecondaryContainer = Color(0xFFFFCC80),
    background = Color(0xFF0B0B0B),
    onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF161616),
    onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF262626),
    onSurfaceVariant = Color(0xFFBDBDBD),
    error = Color(0xFFFF8A80),
)

/** Thème 2 : fond blanc, touches bleues. */
private val BlueScheme = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF1E88E5),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E6FA),
    onSecondaryContainer = Color(0xFF0D3B73),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFF4F7FB),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE3EAF3),
    onSurfaceVariant = Color(0xFF4B5563),
    error = Color(0xFFB3261E),
)

// Palette de www.gbrew.fr et du logo GBrewFR.
private val GBrewScheme = darkColorScheme(
    primary = Color(0xFFCBA6F7),
    onPrimary = Color(0xFF11111B),
    primaryContainer = Color(0xFF4C2777),
    onPrimaryContainer = Color(0xFFEADEFF),
    secondary = Color(0xFF94E2D5),
    onSecondary = Color(0xFF11111B),
    secondaryContainer = Color(0xFF243F50),
    onSecondaryContainer = Color(0xFF94E2D5),
    tertiary = Color(0xFFB4BEFE),
    onTertiary = Color(0xFF11111B),
    background = Color(0xFF1E1E2E),
    onBackground = Color(0xFFCDD6F4),
    surface = Color(0xFF1E1E2E),
    onSurface = Color(0xFFCDD6F4),
    surfaceVariant = Color(0xFF45475A),
    onSurfaceVariant = Color(0xFFBAC2DE),
    outline = Color(0xFFB4BEFE),
    outlineVariant = Color(0xFF61668A),
    error = Color(0xFFF38BA8),
    onError = Color(0xFF11111B),
)

internal val LocalAppTheme = staticCompositionLocalOf { AppTheme.ORANGE }

@Composable
internal fun isGBrewTheme() = LocalAppTheme.current == AppTheme.GBREWFR

@Composable
fun GbFlashPlayerTheme(theme: AppTheme = AppTheme.ORANGE, content: @Composable () -> Unit) =
    MaterialTheme(
        colorScheme = when (theme) {
            AppTheme.ORANGE -> OrangeScheme
            AppTheme.BLUE -> BlueScheme
            AppTheme.GBREWFR -> GBrewScheme
        },
        // [GB Flash Player] Arrondis divisés par 2 (fenêtres, menus, cartes Material), comme le reste de l'appli
        shapes = androidx.compose.material3.Shapes(
            extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(2.dp),
            small = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
            medium = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
            large = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
            extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        )
    ) {
        // Material 3 agrandit chaque bouton à 48 dp de haut avec une zone tactile invisible (le bouton visible
        // fait 40 dp). Le contour de focus TV (tvFocusGlow) était dessiné autour de cette zone invisible :
        // anneau trop grand + bande sombre entre l'anneau et le bouton. Sans cette marge, la taille du
        // composant = la taille du bouton visible, et le contour épouse exactement le bouton.
        CompositionLocalProvider(
            LocalAppTheme provides theme,
            LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
        ) {
            content()
        }
    }
// ------------------------------------------------------------------ Refonte V1 (0.9.4)

/** Thème sombre en cours ? (fond, verre, étoiles) */
@Composable
fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Fond « verre » des cartes et de la barre du bas : semi-transparent, laisse voir le logo flouté. */
@Composable
fun glassColor(): Color = when (LocalAppTheme.current) {
    AppTheme.GBREWFR -> Color(0xE61E1E2E)
    AppTheme.ORANGE -> Color(0xA018161F)
    AppTheme.BLUE -> Color(0xC4FFFFFF)
}

/** Liseré fin autour des panneaux « verre ». */
@Composable
fun glassBorder(): BorderStroke =
    BorderStroke(1.dp, when (LocalAppTheme.current) {
        AppTheme.GBREWFR -> GBrewScheme.primary.copy(alpha = 0.30f)
        AppTheme.ORANGE -> Color(0x17FFFFFF)
        AppTheme.BLUE -> Color(0x1F0D3B73)
    })

/** Police pixel (Silkscreen, licence SIL OFL) : seulement pour les petits titres. */
val PixelFont = FontFamily(Font(fr.alanpradet.gbflashplayer.R.font.silkscreen_regular))
