package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RegierenMonochromeScheme =
  darkColorScheme(
    primary = PureWhite,
    onPrimary = VoidBlack,
    primaryContainer = CarbonCard,
    onPrimaryContainer = PureWhite,
    secondary = SilverText,
    onSecondary = VoidBlack,
    secondaryContainer = CarbonCard,
    onSecondaryContainer = SilverText,
    tertiary = AshMuted,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = PureWhite,
    surface = CarbonBase,
    onSurface = PureWhite,
    surfaceVariant = CarbonCard,
    onSurfaceVariant = AshMuted,
    outline = HairlineStrong,
    outlineVariant = HairlineSubtle,
    error = AlertMuted,
    onError = VoidBlack,
  )

private val RegierenShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
  )

@Composable
fun RegierenTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = RegierenMonochromeScheme,
    typography = RegierenTypography,
    shapes = RegierenShapes,
    content = content,
  )
}
