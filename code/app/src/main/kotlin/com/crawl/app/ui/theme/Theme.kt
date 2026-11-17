package com.crawl.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalIsDarkTheme = staticCompositionLocalOf { true }

private val CustomDarkColorScheme = darkColorScheme(
    background = DarkEspresso,

    surface = WarmWalnut,
    surfaceVariant = WarmWalnut,

    primary = MutedBrick,
    onPrimary = OnBrickRed,
    primaryContainer = MutedBrick,
    onPrimaryContainer = WarmCream,

    secondary = AntiqueBrass,
    onSecondary = OnBrass,
    secondaryContainer = WarmWalnut,
    onSecondaryContainer = WarmCream,

    tertiary = AntiqueBrass,
    onTertiary = OnBrass,

    onBackground = WarmCream,
    onSurface = WarmCream,
    onSurfaceVariant = MutedTaupe,

    outline = MutedTaupe
)

private val CustomLightColorScheme = lightColorScheme(
    background = LightBackground,

    surface = LightSurface,
    surfaceVariant = LightSurfaceVariant,
    surfaceContainer = LightBackground,
    surfaceContainerLow = LightSurface,
    surfaceContainerHigh = LightSurfaceVariant,

    primary = MutedBrick,
    onPrimary = OnBrickRed,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,

    secondary = AntiqueBrass,
    onSecondary = OnBrass,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,

    tertiary = AntiqueBrass,
    onTertiary = OnBrass,

    onBackground = LightOnBackground,
    onSurface = LightOnSurface,
    onSurfaceVariant = LightOnSurfaceVariant,

    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

@Composable
fun cardBorder(): BorderStroke? {
    val isDark = LocalIsDarkTheme.current
    return if (isDark) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
}

@Composable
fun CrawlTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) CustomDarkColorScheme else CustomLightColorScheme
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
