package mehiz.abdallah.progres

import android.content.res.Resources
import presentation.LanguageMorph
import presentation.LocalUiLang
import presentation.theme.LocalAppFont
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import App
import AppUpdateCheck
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.work.BackoffPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.icerock.moko.resources.desc.StringDesc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.preference.collectAsState
import presentation.UpdateDownload
import presentation.theme.DarkMode
import utils.AuthRefreshWorker
import utils.PlatformUtils
import utils.UpdateDownloadService
import utils.UpdatesWorkers
import java.time.Duration
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private const val UI_SCALE = 0.87f
private const val UPDATE_CHECK_MS = 5 * 60 * 1000L

class MainActivity : ComponentActivity() {
  private val platformUtils by inject<PlatformUtils>()
  private var isLoading by mutableStateOf(false)
  private val preferences by inject<BasePreferences>()
  private val updateCheck by inject<AppUpdateCheck>()

  // Draws the whole app, sheets and dialogs included, a bit smaller than the phone's default.
  // The phone's own font size setting still applies on top.
  override fun attachBaseContext(newBase: Context) {
    val config = Configuration(newBase.resources.configuration)
    config.densityDpi = (config.densityDpi * UI_SCALE).roundToInt()
    super.attachBaseContext(newBase.createConfigurationContext(config))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    installSplashScreen().setKeepOnScreenCondition { isLoading }
    platformUtils.updateContext(this)
    if (savedInstanceState == null) showUpdateIfAsked(intent)
    val authRefreshWorker = PeriodicWorkRequestBuilder<AuthRefreshWorker>(
      repeatInterval = 1,
      repeatIntervalTimeUnit = TimeUnit.DAYS,
    )
      .apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          setBackoffCriteria(BackoffPolicy.LINEAR, Duration.ofDays(7))
          setInitialDelay(Duration.ofDays(7))
        }
      }
      .build()

    if (preferences.gradeAlerts.get()) {
      UpdatesWorkers.scheduleGradeAlerts(this)
    } else {
      UpdatesWorkers.cancelGradeAlerts(this)
    }
    UpdatesWorkers.scheduleAppUpdateCheckWork(this)

    // while the app is on screen, look for a new version on every return and every few minutes
    lifecycleScope.launch(Dispatchers.IO) {
      repeatOnLifecycle(Lifecycle.State.RESUMED) {
        while (true) {
          updateCheck.check()
          delay(UPDATE_CHECK_MS)
        }
      }
    }

    WorkManager
      .getInstance(applicationContext)
      .enqueueUniquePeriodicWork("auth_refresh", ExistingPeriodicWorkPolicy.UPDATE, authRefreshWorker)

    applyLanguage()

    setContent {
      val preferences = koinInject<BasePreferences>()
      val darkMode by preferences.darkMode.collectAsState()
      val isSystemInDarkTheme = isSystemInDarkTheme()
      enableEdgeToEdge(
        SystemBarStyle.auto(
          lightScrim = Color.Transparent.toArgb(),
          darkScrim = Color.Transparent.toArgb(),
        ) { darkMode == DarkMode.Dark || (darkMode == DarkMode.System && isSystemInDarkTheme) },
      )
      val language by preferences.language.collectAsState()
      // The language is swapped in place, hidden in the middle of a short blur, without a restart.
      var shown by remember { mutableStateOf(language) }
      LaunchedEffect(language) {
        if (language != shown) {
          LanguageMorph.out()
          applyLanguage()
          shown = language
          withFrameNanos { }
        }
        LanguageMorph.back()
      }
      val rtl = shown.locale?.startsWith("ar")
        ?: (Resources.getSystem().configuration.layoutDirection == Configuration.SCREENLAYOUT_LAYOUTDIR_RTL shr 6)
      val direction = if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
      val font = FontFamily(
        Font(R.font.cairo_regular, FontWeight.Normal),
        Font(R.font.cairo_medium, FontWeight.Medium),
        Font(R.font.cairo_semibold, FontWeight.SemiBold),
        Font(R.font.cairo_bold, FontWeight.Bold),
      )
      CompositionLocalProvider(
        LocalLayoutDirection provides direction,
        LocalAppFont provides font,
        LocalUiLang provides shown,
      ) {
        App(onReady = { isLoading = false })
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    showUpdateIfAsked(intent)
  }

  // set by the update notifications
  private fun showUpdateIfAsked(intent: Intent?) {
    if (intent?.getBooleanExtra(UpdateDownloadService.EXTRA_SHOW_UPDATE, false) == true) {
      UpdateDownload.sheetOpen.value = true
    }
  }

  override fun onResume() {
    applyLanguage()
    super.onResume()
  }

  @Suppress("DEPRECATION")
  private fun applyLanguage() {
    val tag = preferences.language.get().locale
    val config = resources.configuration
    if (tag == null) {
      // back to the phone's language, which a previous choice may have replaced
      val system = Resources.getSystem().configuration.locale
      Locale.setDefault(system)
      config.setLocale(system)
      resources.updateConfiguration(config, resources.displayMetrics)
      StringDesc.localeType = StringDesc.LocaleType.System
      return
    }
    val locale = Locale.forLanguageTag(tag)
    Locale.setDefault(locale)
    config.setLocale(locale)
    resources.updateConfiguration(config, resources.displayMetrics)
    StringDesc.localeType = StringDesc.LocaleType.Custom(locale.language)
  }
}
