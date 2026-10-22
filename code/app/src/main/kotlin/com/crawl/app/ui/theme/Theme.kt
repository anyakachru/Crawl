package com.crawl.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// Might need editing based on final adjusted color palette
private val CustomDarkColorScheme = darkColorScheme(
    background = DarkEspresso,
    surface = WarmWalnut,
    surfaceVariant = WarmWalnut,
    primary = MutedBrick,
    onPrimary = OnBrickRed,
    secondary = AntiqueBrass,
    onSecondary = OnBrass,
    onBackground = WarmCream,
    onSurface = WarmCream,
    onSurfaceVariant = MutedTaupe
)

@Composable
fun CrawlTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CustomDarkColorScheme,
        typography = AppTypography,
        content = content
    )
}