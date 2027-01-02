package presentation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import preferences.Language

/** The language on screen. Reading it makes a text update as soon as the language is switched. */
val LocalUiLang = staticCompositionLocalOf<Language?> { null }

/** Melts the screen away, lets the language be swapped while nothing is readable, and brings it back. */
object LanguageMorph {
  var progress by mutableStateOf(0f)
    private set

  suspend fun out() {
    animate(progress, 1f, animationSpec = tween(220, easing = FastOutSlowInEasing)) { value, _ -> progress = value }
  }

  suspend fun back() {
    animate(progress, 0f, animationSpec = tween(420, easing = FastOutSlowInEasing)) { value, _ -> progress = value }
  }
}

fun Modifier.languageMorph(): Modifier = graphicsLayer {
  val progress = LanguageMorph.progress
  alpha = 1f - progress * .92f
  scaleX = 1f - progress * .05f
  scaleY = 1f - progress * .05f
  val radius = 22.dp.toPx() * progress
  renderEffect = if (radius > .5f) BlurEffect(radius, radius, TileMode.Decal) else null
}
