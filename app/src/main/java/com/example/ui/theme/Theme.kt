package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val HaresLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = MintSecondary,
    onSecondary = Color.White,
    secondaryContainer = MintSecondaryContainer,
    onSecondaryContainer = OnMintSecondaryContainer,
    tertiary = WhatsAppGreen,
    onTertiary = Color.White,
    tertiaryContainer = WhatsAppGreenContainer,
    onTertiaryContainer = OnWhatsAppGreenContainer,
    error = BlockedCrimson,
    onError = Color.White,
    errorContainer = BlockedCrimsonContainer,
    onErrorContainer = OnBlockedCrimsonContainer,
    background = SurfaceCanvas,
    onBackground = InkPrimary,
    surface = SurfaceCard,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = InkSecondary,
    outline = OutlineStrong,
    outlineVariant = OutlineSubtle
)

@Composable
fun HaresAlNetTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalNetGuardColors provides LightNetGuardExtraColors
    ) {
        MaterialTheme(
            colorScheme = HaresLightColorScheme,
            typography = Typography,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    HaresAlNetTheme(content = content)
}
