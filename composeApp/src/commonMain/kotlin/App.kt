import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import presentation.UpdateFeedback
import presentation.UpdateSheetHost
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.transitions.ScreenTransition
import com.dokar.sonner.Toaster
import com.dokar.sonner.rememberToasterState
import com.svenjacobs.reveal.RevealCanvas
import com.svenjacobs.reveal.rememberRevealCanvasState
import dev.icerock.moko.resources.compose.stringResource
import dev.jordond.connectivity.Connectivity
import dev.jordond.connectivity.HttpConnectivityOptions
import dev.jordond.connectivity.compose.rememberConnectivityState
import mehiz.abdallah.progres.i18n.MR
import mehiz.abdallah.progres.domain.UserAuthUseCase
import org.koin.compose.koinInject
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import preferences.BasePreferences
import presentation.AppStateBanners
import presentation.blurredBehindOverlays
import presentation.languageMorph
import presentation.UpdatePopup
import presentation.theme.AppTheme
import ui.home.HomeScreen
import ui.onboarding.LoginScreen

@Composable
fun App(onReady: () -> Unit, modifier: Modifier = Modifier) {
  val preferences = koinInject<BasePreferences>()
  val revealCanvasState = rememberRevealCanvasState()
  val toasterState = rememberToasterState()
  val state = rememberConnectivityState().apply { startMonitoring() }
  val httpConnectivity = Connectivity(
    options = HttpConnectivityOptions(
      urls = listOf(stringResource(MR.strings.progres_api_url)),
      pollingIntervalMs = 10 * 1000,
      timeoutMs = 10 * 1000,
    ),
  )
  httpConnectivity.start()
  val httpStatus by httpConnectivity.statusUpdates.collectAsState(Connectivity.Status.Connected(false))
  LaunchedEffect(state.isConnected) {
    httpConnectivity.stop()
    httpConnectivity.start()
  }
  loadKoinModules(
    module {
      single { revealCanvasState }
      single { toasterState }
    },
  )
  var isThereABannerVisible by remember { mutableStateOf(false) }
  LaunchedEffect(state.isConnected, httpStatus, isThereABannerVisible) {
    isThereABannerVisible = !state.isConnected || httpStatus !is Connectivity.Status.Connected
  }
  AppTheme {
    RevealCanvas(revealCanvasState) {
      Column(modifier.blurredBehindOverlays().languageMorph()) {
        AppStateBanners(
          noInternet = !state.isConnected && state.isMonitoring,
          cantReach = httpStatus !is Connectivity.Status.Connected && httpConnectivity.isMonitoring,
          modifier = Modifier.fillMaxWidth(),
        )
        // a restored backup keeps the settings but not the account, so both are checked
        val userAuth = koinInject<UserAuthUseCase>()
        val signedIn = remember { preferences.isLoggedIn.get() && userAuth.hasAccount() }
        Navigator(screen = if (signedIn) HomeScreen else LoginScreen) {
          onReady()
          Box {
            ScreenTransition(
              it,
              transition = {
                (fadeIn(tween(280, delayMillis = 60)) + scaleIn(tween(360), .92f))
                  .togetherWith(fadeOut(tween(160)) + scaleOut(tween(260), 1.06f))
              },
              modifier = if (isThereABannerVisible) {
                Modifier.consumeWindowInsets(WindowInsets.statusBars)
              } else {
                Modifier
              },
            )
            // the home screen places it above its navigation bar
            if (it.lastItem == LoginScreen) {
              UpdateFeedback(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp))
            }
          }
        }
      }
      UpdatePopup()
      UpdateSheetHost()
      Toaster(toasterState, richColors = true)
    }
  }
}
