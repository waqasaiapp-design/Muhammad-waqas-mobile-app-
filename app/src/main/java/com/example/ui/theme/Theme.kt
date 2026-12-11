package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val GuardLightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = PureWhite,
    primaryContainer = NavyContainer,
    onPrimaryContainer = NavyPrimary,
    secondary = SkyAccent,
    onSecondary = PureWhite,
    secondaryContainer = SkyContainer,
    onSecondaryContainer = SkyDeep,
    tertiary = GuardGreen,
    onTertiary = PureWhite,
    tertiaryContainer = GuardGreenContainer,
    onTertiaryContainer = GuardGreenDeep,
    error = AlertRed,
    onError = PureWhite,
    errorContainer = AlertRedContainer,
    onErrorContainer = AlertRedDeep,
    background = SoftCanvas,
    onBackground = TextPrimaryNavy,
    surface = CardSurface,
    onSurface = TextPrimaryNavy,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondarySlate,
    outline = OutlineSubtle,
    outlineVariant = OutlineSubtle
)

val GuardShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WaqasPhoneGuardTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GuardLightColorScheme,
        typography = GuardTypography,
        shapes = GuardShapes,
        content = content
    )
}
