package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BlueLightColorScheme =
  lightColorScheme(
    primary = CobaltBlue,
    onPrimary = WhitePure,
    primaryContainer = IceContainer,
    onPrimaryContainer = DeepNavy,
    secondary = OceanBlue,
    onSecondary = WhitePure,
    secondaryContainer = IceSurfaceVariant,
    onSecondaryContainer = MidnightBlue,
    tertiary = SkyBlue,
    onTertiary = DeepNavy,
    background = IceBackground,
    onBackground = InkDark,
    surface = IceSurface,
    onSurface = InkDark,
    surfaceVariant = IceSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = SoftBlueOutline,
    error = CoralAlert,
    onError = WhitePure,
  )

private val BlueDarkColorScheme =
  darkColorScheme(
    primary = SkyBlue,
    onPrimary = DeepNavy,
    primaryContainer = DarkContainer,
    onPrimaryContainer = SoftWhite,
    secondary = OceanBlue,
    onSecondary = WhitePure,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = LuminousCyan,
    tertiary = LuminousCyan,
    onTertiary = DeepNavy,
    background = DarkBackground,
    onBackground = SoftWhite,
    surface = DarkSurface,
    onSurface = SoftWhite,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = LuminousCyan,
    outline = DarkOutline,
    error = CoralAlert,
    onError = WhitePure,
  )

private val AppShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
  )

@Composable
fun CallRecorderTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) BlueDarkColorScheme else BlueLightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = AppShapes,
    content = content,
  )
}
