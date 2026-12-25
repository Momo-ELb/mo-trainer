package be.motrainer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import be.motrainer.app.R

// Palette des maquettes du lot 1 (thème clair et thème sombre).

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E6655),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3ECE4),
    onPrimaryContainer = Color(0xFF06382F),
    secondary = Color(0xFF44524F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE7ECE9),
    onSecondaryContainer = Color(0xFF13211E),
    tertiary = Color(0xFF7A5900),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFF6E0),
    onTertiaryContainer = Color(0xFF2B1D00),
    background = Color(0xFFF4F6F3),
    onBackground = Color(0xFF13211E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF13211E),
    surfaceVariant = Color(0xFFE7ECE9),
    onSurfaceVariant = Color(0xFF44524F),
    outline = Color(0xFF6F7C78),
    outlineVariant = Color(0xFFDCE3DF),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBE3E0),
    onErrorContainer = Color(0xFF5C100B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD4BF),
    onPrimary = Color(0xFF00382E),
    primaryContainer = Color(0xFF0B4F42),
    onPrimaryContainer = Color(0xFFBDEEDD),
    secondary = Color(0xFFA9B8B3),
    onSecondary = Color(0xFF0F1716),
    secondaryContainer = Color(0xFF24302D),
    onSecondaryContainer = Color(0xFFE6EDEA),
    tertiary = Color(0xFFF2B53A),
    onTertiary = Color(0xFF2B1D00),
    tertiaryContainer = Color(0xFF3D3111),
    onTertiaryContainer = Color(0xFFFFE9B0),
    background = Color(0xFF0F1716),
    onBackground = Color(0xFFE6EDEA),
    surface = Color(0xFF18221F),
    onSurface = Color(0xFFE6EDEA),
    surfaceVariant = Color(0xFF24302D),
    onSurfaceVariant = Color(0xFFA9B8B3),
    outline = Color(0xFF8A9994),
    outlineVariant = Color(0xFF2A3633),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF5C100B),
    onErrorContainer = Color(0xFFFBE3E0),
)

/** Les couleurs des maquettes qui n'ont pas de rôle dans Material 3. */
@Immutable
data class ExtraColors(
    /** Rail des barres et des anneaux de progression. */
    val track: Color,
    /** Bord des cartes à choisir (langue, réponse) quand elles ne sont pas choisies. */
    val choiceBorder: Color,
    /** L'ambre de l'icône : anneau de l'accueil. */
    val accent: Color,
    val heroCard: Color,
    val onHeroCard: Color,
    val onHeroCardMuted: Color,
    val heroTrack: Color,
    val amberBorder: Color,
)

private val LightExtra = ExtraColors(
    track = Color(0xFFDDE4E0),
    choiceBorder = Color(0xFFC3CCC8),
    accent = Color(0xFFF2B53A),
    heroCard = Color(0xFF0E6655),
    onHeroCard = Color(0xFFFFFFFF),
    onHeroCardMuted = Color(0xFFCFE9E1),
    heroTrack = Color(0xFF2F8573),
    amberBorder = Color(0xFFEBD79C),
)

private val DarkExtra = ExtraColors(
    track = Color(0xFF2A3633),
    choiceBorder = Color(0xFF4A5753),
    accent = Color(0xFFF2B53A),
    heroCard = Color(0xFF0B4F42),
    onHeroCard = Color(0xFFD5F5EA),
    onHeroCardMuted = Color(0xFFA9D9CB),
    heroTrack = Color(0xFF1F6B5B),
    amberBorder = Color(0xFF6B5A2A),
)

val LocalExtraColors = staticCompositionLocalOf { LightExtra }

val PlexSans = FontFamily(
    Font(R.font.ibm_plex_sans_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_bold, FontWeight.Bold),
)

private fun plex(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, tight: Boolean = false) = TextStyle(
    fontFamily = PlexSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = if (tight) (-0.02).em else 0.em,
)

private val AppTypography = Typography(
    displaySmall = plex(32, 40, FontWeight.SemiBold, tight = true),
    headlineLarge = plex(30, 36, FontWeight.SemiBold, tight = true),
    headlineMedium = plex(28, 36, FontWeight.SemiBold, tight = true),
    headlineSmall = plex(24, 32, FontWeight.SemiBold, tight = true),
    titleLarge = plex(20, 26, FontWeight.SemiBold),
    titleMedium = plex(18, 24, FontWeight.SemiBold),
    titleSmall = plex(16, 22, FontWeight.SemiBold),
    bodyLarge = plex(17, 24),
    bodyMedium = plex(16, 24),
    bodySmall = plex(14, 20),
    labelLarge = plex(17, 24, FontWeight.SemiBold),
    labelMedium = plex(14, 20, FontWeight.SemiBold),
    labelSmall = plex(13, 18, FontWeight.Medium),
)

@Composable
fun MoTrainerTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalExtraColors provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            content = content,
        )
    }
}
