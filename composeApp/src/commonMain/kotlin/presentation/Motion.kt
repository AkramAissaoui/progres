package presentation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset

/** Neighbouring pages glide past each other, in the direction of travel. */
fun AnimatedContentTransitionScope<Int>.pageSlide(rtl: Boolean): ContentTransform {
  val direction = (if (targetState > initialState) 1 else -1) * (if (rtl) -1 else 1)
  val glide = spring<IntOffset>(dampingRatio = .82f, stiffness = Spring.StiffnessMediumLow)
  return (slideInHorizontally(glide) { direction * it / 4 } + fadeIn(tween(240, delayMillis = 40)) + scaleIn(tween(300), .95f))
    .togetherWith(slideOutHorizontally(glide) { -direction * it / 4 } + fadeOut(tween(110)) + scaleOut(tween(200), .95f))
}

/** Shrinks a little while a finger is on it, and springs back. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier {
  val pressed by interaction.collectIsPressedAsState()
  val scale by animateFloatAsState(
    if (pressed) .965f else 1f,
    spring(dampingRatio = .55f, stiffness = Spring.StiffnessMedium),
  )
  return graphicsLayer {
    scaleX = scale
    scaleY = scale
  }
}
