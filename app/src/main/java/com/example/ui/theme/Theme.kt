package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DuskbladeColorScheme = darkColorScheme(
  primary = EmberGold,
  onPrimary = ObsidianVoid,
  primaryContainer = Color(0xFF472C08),
  onPrimaryContainer = SunburstAmber,
  secondary = CrimsonBlade,
  onSecondary = IvoryInk,
  secondaryContainer = Color(0xFF4A131A),
  onSecondaryContainer = VermilionGlow,
  tertiary = JadeMist,
  onTertiary = ObsidianVoid,
  background = ObsidianVoid,
  onBackground = IvoryInk,
  surface = CharcoalSurface,
  onSurface = IvoryInk,
  surfaceVariant = ElevatedAsh,
  onSurfaceVariant = MutedAsh,
  outline = CardBorder,
  outlineVariant = Color(0xFF2B2233),
)

private val DuskbladeShapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(14.dp),
  large = RoundedCornerShape(20.dp),
)

@Composable
fun DuskbladeTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = DuskbladeColorScheme,
    typography = Typography,
    shapes = DuskbladeShapes,
    content = content,
  )
}
