package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DiasporaDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = OnGold,
    primaryContainer = ChampagneGoldContainer,
    onPrimaryContainer = ChampagneGoldBright,
    secondary = EmeraldRoyal,
    onSecondary = OnGold,
    secondaryContainer = EmeraldContainer,
    onSecondaryContainer = EmeraldMint,
    tertiary = IvoryWhite,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = IvoryWhite,
    surface = ObsidianSurface,
    onSurface = IvoryWhite,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = SoftSilver,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianElevated,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline,
    error = CrimsonAlert,
    onError = PureWhite,
    errorContainer = CrimsonContainer,
    onErrorContainer = PureWhite
)

private val DiasporaLightColorScheme = lightColorScheme(
    primary = LightGoldPrimary,
    onPrimary = PureWhite,
    primaryContainer = ChampagneGoldBright,
    onPrimaryContainer = ObsidianBlack,
    secondary = EmeraldDeep,
    onSecondary = PureWhite,
    secondaryContainer = EmeraldMint,
    onSecondaryContainer = EmeraldContainer,
    tertiary = ObsidianBlack,
    onTertiary = PureWhite,
    background = LightIvoryBackground,
    onBackground = LightTextObsidian,
    surface = LightCardSurface,
    onSurface = LightTextObsidian,
    surfaceVariant = IvoryWhite,
    onSurfaceVariant = MutedSlate,
    outline = SoftSilver,
    error = CrimsonAlert,
    onError = PureWhite
)

val DiasporaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DiasporaLuxTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DiasporaDarkColorScheme else DiasporaLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DiasporaLuxTypography,
        shapes = DiasporaShapes,
        content = content
    )
}
