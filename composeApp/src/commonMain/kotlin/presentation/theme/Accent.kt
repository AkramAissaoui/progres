package presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * The app colour the user picks. [seed] is dark enough for white text, [bright] is the
 * version used on dark backgrounds.
 */
enum class Accent(val seed: Color, val bright: Color) {
  Emerald(Color(0xFF046C4E), Color(0xFF4FD1A5)),
  Teal(Color(0xFF0F6E75), Color(0xFF5CD0D8)),
  Blue(Color(0xFF0B63A8), Color(0xFF7CC4FF)),
  Indigo(Color(0xFF3F46C4), Color(0xFFAEB4FF)),
  Violet(Color(0xFF6D32C9), Color(0xFFC7A6FF)),
  Rose(Color(0xFFB4234F), Color(0xFFFF9DB5)),
  Orange(Color(0xFFA34A06), Color(0xFFFFB277)),
  Slate(Color(0xFF43546A), Color(0xFFB4C4DA)),
}

/** The two ends of the gradient on the big cards. */
val LocalHeroColors = staticCompositionLocalOf { listOf(Color(0xFF04573F), Color(0xFF0A8A66)) }

fun Accent.heroColors(): List<Color> =
  if (this == Accent.Emerald) {
    listOf(Color(0xFF04573F), Color(0xFF0A8A66))
  } else {
    listOf(lerp(seed, Color.Black, .22f), lerp(seed, Color.White, .12f))
  }

/** Emerald keeps the hand-tuned scheme, other colours replace its accent roles. */
fun ColorScheme.withAccent(accent: Accent, dark: Boolean): ColorScheme {
  if (accent == Accent.Emerald) return this
  val main = if (dark) accent.bright else accent.seed
  val onMain = if (dark) lerp(accent.seed, Color.Black, .55f) else Color.White
  val container = if (dark) lerp(accent.seed, surface, .35f) else lerp(accent.seed, Color.White, .88f)
  val onContainer = if (dark) lerp(accent.bright, Color.White, .6f) else lerp(accent.seed, Color.Black, .4f)
  return copy(
    primary = main,
    onPrimary = onMain,
    primaryContainer = container,
    onPrimaryContainer = onContainer,
    secondary = main,
    onSecondary = onMain,
    secondaryContainer = container,
    onSecondaryContainer = onContainer,
    inversePrimary = if (dark) accent.seed else accent.bright,
  )
}
