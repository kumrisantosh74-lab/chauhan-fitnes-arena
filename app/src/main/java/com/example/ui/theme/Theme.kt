package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class ArenaExtendedColors(
    val gymRed: Color = GymRed,
    val gymRedBright: Color = GymRedBright,
    val gymRedDeep: Color = GymRedDeep,
    val gymRedSoft: Color = GymRedContainer,
    val matteBlack: Color = MatteBlackBackground,
    val charcoal: Color = CharcoalSurface,
    val silverMetal: Color = SteelSilver,
    val redBorder: Color = RedGlowBorder,
    // Semantic aliases preserved for existing call sites while rendered in Black & Red palette
    val gold: Color = GymRed,
    val goldBright: Color = GymRedBright,
    val goldSoft: Color = GymRedContainer,
    val emerald: Color = EmeraldActive,
    val emeraldSoft: Color = EmeraldContainer,
    val amber: Color = AmberExpiring,
    val amberSoft: Color = AmberContainer,
    val crimson: Color = CrimsonOverdue,
    val crimsonSoft: Color = CrimsonContainer,
    val cardElevated: Color = ElevatedCardSurface,
    val cardHigh: Color = HighCardSurface,
    val textMuted: Color = LightGreyText,
    val textSubtle: Color = SubtleGreyText,
    val border: Color = HairlineOutline
)

val LocalArenaColors = staticCompositionLocalOf { ArenaExtendedColors() }

private val ArenaDarkColorScheme = darkColorScheme(
    primary = GymRed,
    onPrimary = OnGymRed,
    primaryContainer = GymRedContainer,
    onPrimaryContainer = OnGymRedContainer,
    secondary = SteelSilver,
    onSecondary = OnSteel,
    secondaryContainer = SteelContainer,
    onSecondaryContainer = OnSteelContainer,
    tertiary = EmeraldActive,
    onTertiary = OnEmerald,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = OnEmeraldContainer,
    error = CrimsonOverdue,
    onError = OnCrimson,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimsonContainer,
    background = MatteBlackBackground,
    onBackground = PureWhiteText,
    surface = CharcoalSurface,
    onSurface = PureWhiteText,
    surfaceVariant = ElevatedCardSurface,
    onSurfaceVariant = LightGreyText,
    surfaceContainerLowest = MatteBlackBackground,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = ElevatedCardSurface,
    surfaceContainerHigh = HighCardSurface,
    surfaceContainerHighest = HighestCardSurface,
    outline = HairlineOutline,
    outlineVariant = SubtleOutline
)

private val ArenaShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ChauhanFitnessTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    CompositionLocalProvider(LocalArenaColors provides ArenaExtendedColors()) {
        MaterialTheme(
            colorScheme = ArenaDarkColorScheme,
            typography = ArenaTypography,
            shapes = ArenaShapes,
            content = content
        )
    }
}
