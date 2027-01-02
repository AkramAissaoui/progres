package presentation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp

private var overlays by mutableStateOf(0)

/** Put next to a sheet or dialog: the screens behind it are blurred while it is shown. */
@Composable
fun BlurBehind() {
  DisposableEffect(Unit) {
    overlays++
    onDispose { overlays-- }
  }
}

/** For the root of the screens. Android 12 and newer; older versions only keep the usual dimming. */
@Composable
fun Modifier.blurredBehindOverlays(): Modifier {
  val radius by animateDpAsState(if (overlays > 0) 16.dp else 0.dp, tween(280))
  return if (radius > 0.dp) blur(radius) else this
}
