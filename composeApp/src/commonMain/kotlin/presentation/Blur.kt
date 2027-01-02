package presentation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp

/** One open sheet or dialog. [amount] is how strongly it wants the screen behind blurred, 0 to 1. */
private class Overlay(val amount: () -> Float)

private val overlays = mutableStateListOf<Overlay>()

/**
 * Put next to a sheet or dialog: the screens behind it blur in while it is shown.
 * With a [sheet], the blur follows the finger as the sheet is dragged down.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlurBehind(sheet: SheetState? = null) {
  val appear = remember { Animatable(0f) }
  LaunchedEffect(Unit) { appear.animateTo(1f, tween(320)) }
  val height = LocalWindowInfo.current.containerSize.height
  DisposableEffect(sheet, height) {
    var highest = Float.MAX_VALUE
    val overlay = Overlay {
      val offset = sheet?.let { runCatching { it.requireOffset() }.getOrNull() }
      val shown = if (offset == null || height <= 0) {
        1f
      } else {
        highest = minOf(highest, offset)
        ((height - offset) / (height - highest).coerceAtLeast(1f)).coerceIn(0f, 1f)
      }
      appear.value * shown
    }
    overlays.add(overlay)
    onDispose { overlays.remove(overlay) }
  }
}

/** For the root of the screens. Android 12 and newer; older versions only keep the usual dimming. */
fun Modifier.blurredBehindOverlays(): Modifier = graphicsLayer {
  val radius = 18.dp.toPx() * (overlays.maxOfOrNull { it.amount() } ?: 0f)
  renderEffect = if (radius > .5f) BlurEffect(radius, radius, TileMode.Clamp) else null
}
