package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val SmallMagicColorScheme = lightColorScheme(
    primary = MeadowEmerald,
    onPrimary = ParchmentLight,
    primaryContainer = ForestDeep,
    onPrimaryContainer = ArcaneGoldBright,
    secondary = ArcaneGold,
    onSecondary = DeepInk,
    secondaryContainer = ParchmentCard,
    onSecondaryContainer = DeepInk,
    tertiary = SpellFrostColor,
    onTertiary = DeepInk,
    background = ParchmentLight,
    onBackground = DeepInk,
    surface = ParchmentLight,
    onSurface = DeepInk,
    surfaceVariant = ParchmentWarm,
    onSurfaceVariant = MutedInk,
    outline = ArcaneGold,
    error = SpellExplosionColor,
    onError = ParchmentLight
)

@Composable
fun SmallMagicTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SmallMagicColorScheme,
        typography = SmallMagicTypography,
        content = content
    )
}
