package presentation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val FLIP_MILLIS = 750
private const val LIFT = 0.14f

/** A two-sided card. Each tap or swipe turns it exactly half a turn. */
@Stable
class FlipState(initialHalfTurns: Int = 0) {
  var halfTurns by mutableIntStateOf(initialHalfTurns)
    private set
  val angle = Animatable(initialHalfTurns * 180f)
  val showBack by derivedStateOf { ((angle.value % 360f) + 360f) % 360f in 90f..270f }

  /** [direction] is 1 to turn with a rightward swipe, -1 with a leftward one. */
  fun flip(direction: Int = 1) {
    halfTurns += direction
  }
}

@Composable
fun rememberFlipState(): FlipState {
  val state = rememberSaveable(saver = Saver({ it.halfTurns }, { FlipState(it) })) { FlipState() }
  LaunchedEffect(state.halfTurns) {
    state.angle.animateTo(state.halfTurns * 180f, tween(FLIP_MILLIS, easing = FastOutSlowInEasing))
  }
  return state
}

/** One flip per swipe, whatever its length. Vertical drags are left to the parent scroll. */
fun Modifier.swipeToFlip(state: FlipState): Modifier = pointerInput(state) {
  var travelled = 0f
  detectHorizontalDragGestures(
    onDragStart = { travelled = 0f },
    onDragEnd = { if (abs(travelled) > 32.dp.toPx()) state.flip(if (travelled > 0) 1 else -1) },
  ) { change, amount ->
    change.consume()
    travelled += amount
  }
}

@Composable
fun FlipCard(
  state: FlipState,
  front: @Composable () -> Unit,
  back: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier
      .swipeToFlip(state)
      .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { state.flip() }
      .graphicsLayer {
        val angle = state.angle.value
        // The card draws back a little while it is edge-on, so the turn reads as depth.
        val shrink = 1f - LIFT * abs(sin(angle * PI / 180.0)).toFloat()
        rotationY = angle
        scaleX = shrink
        scaleY = shrink
        cameraDistance = 12f * density
      },
    contentAlignment = Alignment.Center,
  ) {
    Box(
      Modifier.matchParentSize().graphicsLayer { alpha = if (state.showBack) 0f else 1f },
      contentAlignment = Alignment.Center,
    ) { front() }
    // Mirrored in advance so that it reads normally once the card has turned over.
    Box(
      Modifier.matchParentSize().graphicsLayer {
        alpha = if (state.showBack) 1f else 0f
        rotationY = 180f
      },
      contentAlignment = Alignment.Center,
    ) { back() }
  }
}
