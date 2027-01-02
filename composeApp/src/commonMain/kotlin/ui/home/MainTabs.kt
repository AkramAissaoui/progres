package ui.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import presentation.pageSlide
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import mehiz.abdallah.progres.domain.StudentCardUseCase
import io.github.aakira.napier.Napier
import mehiz.abdallah.progres.core.TAG
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import presentation.UpdateFeedback
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.preference.collectAsState
import presentation.BlurBehind
import presentation.CardType
import presentation.FlipCard
import presentation.rememberFlipState
import presentation.StudentCard
import presentation.StudentCardDialog
import utils.PlatformUtils

private const val HOME = 0
private const val CARD = 1
private const val STUDIES = 2
private const val MEALS = 3

private const val NOTES_SECTION = 0
private const val TRANSCRIPT_SECTION = 1
private const val TIMETABLE_SECTION = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTabs(
  screenModel: HomeScreenModel,
  isRefreshing: Boolean,
  refreshFailed: Boolean,
  onRefresh: () -> Unit,
) {
  var tab by rememberSaveable { mutableStateOf(HOME) }
  var section by rememberSaveable { mutableStateOf(NOTES_SECTION) }
  val base by screenModel.data.collectAsState()

  val sources = PlusSources(
    koinInject(), koinInject(), koinInject(), koinInject(), koinInject(), koinInject(), koinInject(),
    NotificationLog(koinInject()),
  )
  val cardUseCase = koinInject<StudentCardUseCase>()
  var refreshCount by remember { mutableStateOf(0) }
  var plus by remember { mutableStateOf<PlusData?>(null) }
  var modules by remember { mutableStateOf(SimulatorStore.modules) }
  var loadingPlus by remember { mutableStateOf(false) }
  LaunchedEffect(refreshCount) {
    val loaded = withContext(Dispatchers.IO) { sources.load(refreshCount > 0) }
    plus = loaded
    modules = SimulatorStore.merge(loaded.simModules())
    loadingPlus = false
  }
  val refreshing = isRefreshing || loadingPlus
  // The timetable as the student corrected it.
  val settings = koinInject<BasePreferences>()
  val storedEdits by settings.scheduleEdits.collectAsState()
  val shown = remember(plus, storedEdits) { plus?.withEdits(ScheduleEdits.decode(storedEdits)) }
  ScheduleReminders(shown)
  // Only a swipe shows the pull circle; the button just spins its own arrow.
  var pulled by remember { mutableStateOf(false) }
  var requested by remember { mutableStateOf(false) }
  var lastSuccess by remember { mutableStateOf<TimeMark?>(null) }
  var notice by remember { mutableStateOf<RefreshNotice?>(null) }
  var noticeCount by remember { mutableStateOf(0) }
  var shine by remember { mutableStateOf(0) }
  val refresh = { fromSwipe: Boolean ->
    val tooSoon = lastSuccess?.let { it.elapsedNow() < 15.seconds } == true
    when {
      refreshing -> {}
      tooSoon -> {
        notice = RefreshNotice.TOO_SOON
        noticeCount++
        shine++
      }
      else -> {
        pulled = fromSwipe
        requested = true
        notice = null
        loadingPlus = true
        onRefresh()
        refreshCount++
      }
    }
  }
  LaunchedEffect(refreshing) {
    if (refreshing || !requested) return@LaunchedEffect
    requested = false
    pulled = false
    if (!refreshFailed && plus?.failed != true) {
      lastSuccess = TimeSource.Monotonic.markNow()
      notice = RefreshNotice.DONE
      noticeCount++
    }
  }
  LaunchedEffect(noticeCount) {
    delay(2500)
    notice = null
  }

  var simulator by remember { mutableStateOf(false) }
  var notifications by remember { mutableStateOf(false) }
  var profile by remember { mutableStateOf(false) }
  val card = base.getSuccessDataOrNull()?.studentCard
  val preferences = koinInject<BasePreferences>()
  val log by preferences.notificationLog.collectAsState()
  val seen by preferences.notificationsSeen.collectAsState()
  val unread = remember(log, seen) { NotificationLog.parse(log).any { it.time > (seen.toLongOrNull() ?: 0) } }

  val haze = remember { HazeState() }
  val glass = HazeStyle(
    backgroundColor = MaterialTheme.colorScheme.background,
    tint = HazeTint(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .62f)),
    blurRadius = 24.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .96f)),
  )
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      Row(
        Modifier.hazeEffect(haze, glass).statusBarsPadding().fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          when (tab) {
            HOME -> tr("Home", "Accueil", "الرئيسية")
            CARD -> tr("My cards", "Mes cartes", "بطاقاتي")
            STUDIES -> tr("Studies", "Études", "الدراسة")
            else -> tr("Meals", "Restauration", "الإطعام")
          },
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { notice?.let { NoticePill(it) } }
        SquareButton(onClick = { refresh(false) }) { RefreshIcon(refreshing) }
        Box {
          SquareButton(onClick = { notifications = true }) { Icon(Icons.Rounded.Notifications, null) }
          if (unread) {
            Box(
              Modifier.align(Alignment.TopEnd).padding(7.dp).size(10.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.error),
            )
          }
        }
        SquareButton(onClick = { profile = true }) {
          val name = if (isArabic()) card?.individualFirstNameArabic else card?.individualFirstNameLatin
          Text(name?.take(1).orEmpty(), fontWeight = FontWeight.Bold)
        }
      }
    },
    bottomBar = {
      Column {
      UpdateFeedback()
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = Color.Transparent,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f)),
          modifier = Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp)).hazeEffect(haze, glass),
        ) {
          BoxWithConstraints(Modifier.fillMaxWidth().padding(6.dp)) {
          // one highlight that glides between the tabs
          val itemWidth = maxWidth / 4
          val position by animateDpAsState(itemWidth * tab, spring(dampingRatio = .7f, stiffness = Spring.StiffnessMediumLow))
          Box(Modifier.matchParentSize()) {
            Box(
              Modifier.offset(x = position).width(itemWidth).fillMaxHeight().clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            )
          }
          Row(Modifier.fillMaxWidth()) {
            BarItem(Icons.Rounded.Home, tr("Home", "Accueil", "الرئيسية"), tab == HOME, Modifier.weight(1f)) { tab = HOME }
            BarItem(Icons.Rounded.Badge, tr("Cards", "Cartes", "بطاقاتي"), tab == CARD, Modifier.weight(1f)) { tab = CARD }
            BarItem(Icons.Rounded.School, tr("Studies", "Études", "الدراسة"), tab == STUDIES, Modifier.weight(1f)) { tab = STUDIES }
            BarItem(Icons.Rounded.Restaurant, tr("Meals", "Repas", "الإطعام"), tab == MEALS, Modifier.weight(1f)) { tab = MEALS }
          }
          }
        }
      }
    },
  ) { padding ->
    val scroll = rememberScrollState()
    LaunchedEffect(tab) { scroll.scrollTo(0) }
    val pull = rememberPullToRefreshState()
    PullToRefreshBox(
      isRefreshing = pulled && refreshing,
      onRefresh = { refresh(true) },
      state = pull,
      indicator = {
        PullToRefreshDefaults.Indicator(
          state = pull,
          isRefreshing = pulled && refreshing,
          modifier = Modifier.align(Alignment.TopCenter).padding(top = padding.calculateTopPadding()),
        )
      },
      modifier = Modifier.fillMaxSize().hazeSource(haze).background(MaterialTheme.colorScheme.background),
    ) {
      Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(
          start = 16.dp,
          end = 16.dp,
          top = padding.calculateTopPadding() + 12.dp,
          bottom = padding.calculateBottomPadding() + 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        val loaded = shown
        if (loaded == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (loaded?.failed == true) {
          Text(
            tr("Some data could not be loaded. Pull down to retry.", "Certaines données manquent. Tirez pour réessayer.", "تعذر تحميل بعض البيانات. اسحب للمحاولة."),
            color = MaterialTheme.colorScheme.error,
          )
        }
        // Each tab rises softly into place.
        AnimatedContent(
          targetState = tab,
          transitionSpec = { pageSlide(rtl) },
        ) { page ->
          Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (page) {
              MEALS -> MealsPage()
              STUDIES -> StudiesPage(loaded ?: PlusData(), section, { section = it }, { simulator = true }, { refresh(false) })
              else -> base.DisplayResult(
                onLoading = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
                onSuccess = {
                  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (page == HOME) {
                      HomePage(
                        it,
                        loaded ?: PlusData(),
                        modules.generalAverage(),
                        refreshing = refreshing,
                        shine = shine,
                        responseMs = cardUseCase.lastResponseMs,
                        onRefresh = { refresh(false) },
                        onCards = { tab = CARD },
                        onSimulator = { simulator = true },
                        onStudies = { target ->
                          section = target
                          tab = STUDIES
                        },
                        onMeals = { tab = MEALS },
                      )
                    } else {
                      CardTab(it)
                      if (it.studentCard.photo == null) {
                        val report = koinInject<StudentCardUseCase>().photoReport
                        LaunchedEffect(report) { report?.let { Napier.d(tag = TAG) { "Student photo: $it" } } }
                        Text(
                          tr(
                            "Your photo is not available on the server yet.",
                            "Votre photo n'est pas encore disponible sur le serveur.",
                            "صورتك غير متوفرة على الخادم حالياً.",
                          ),
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                },
                onError = { error ->
              Panel {
                Text(
                  tr("Your data could not be loaded", "Impossible de charger vos données", "تعذر تحميل بياناتك"),
                  fontWeight = FontWeight.Bold,
                )
                Text(error.message?.take(200) ?: error.toString().take(200), style = MaterialTheme.typography.labelMedium)
                Button(onClick = { refresh(false) }, modifier = Modifier.fillMaxWidth()) {
                  Text(tr("Try again", "Réessayer", "أعد المحاولة"))
                }
              }
            },
              )
            }
          }
        }
      }
    }
  }

  if (simulator) SimulatorSheet(
    modules,
    {
      SimulatorStore.modules = it
      modules = it
    },
    { simulator = false },
  )
  if (notifications) {
    NotificationsSheet(
      onDismiss = { notifications = false },
      onOpenMarks = {
        section = NOTES_SECTION
        tab = STUDIES
      },
      onOpenTranscript = {
        section = TRANSCRIPT_SECTION
        tab = STUDIES
      },
    )
  }
  if (profile) ProfileSheet(base.getSuccessDataOrNull(), onDismiss = { profile = false })
}

/** Keeps the booked reminders in step with the timetable. */
@Composable
private fun ScheduleReminders(data: PlusData?) {
  val preferences = koinInject<BasePreferences>()
  val platformUtils = koinInject<PlatformUtils>()
  val withClasses by preferences.classReminders.collectAsState()
  val withExams by preferences.examReminders.collectAsState()
  val arabic = isArabic()
  val classTitle = tr("Class in 15 minutes", "Cours dans 15 minutes", "حصة بعد 15 دقيقة")
  val examTomorrow = tr("Exam tomorrow", "Examen demain", "امتحان غداً")
  val examToday = tr("Exam today", "Examen aujourd'hui", "امتحان اليوم")
  LaunchedEffect(data, withClasses, withExams, arabic) {
    // A failed load must not cancel what is already booked.
    if (data == null || data.failed && data.classes.isEmpty() && data.examDates.isEmpty()) return@LaunchedEffect
    platformUtils.setReminders(
      reminders(
        data.classes,
        data.examDates,
        arabic,
        withClasses,
        withExams,
        classTitle,
        examTomorrow,
        examToday,
      ),
    )
  }
}

private enum class RefreshNotice { DONE, TOO_SOON }

@Composable
private fun NoticePill(notice: RefreshNotice) {
  val done = notice == RefreshNotice.DONE
  Text(
    if (done) {
      tr("Data updated", "Données à jour", "تم تحديث البيانات بنجاح")
    } else {
      tr("Just updated, wait a few seconds", "Déjà à jour, patientez un peu", "البيانات محدّثة للتو، انتظر بضع ثوانٍ")
    },
    style = MaterialTheme.typography.labelSmall,
    fontWeight = FontWeight.Bold,
    maxLines = 2,
    color = if (done) Color.White else MaterialTheme.colorScheme.inverseOnSurface,
    modifier = Modifier
      .clip(RoundedCornerShape(12.dp))
      .background(if (done) Color(0xFF046C4E) else MaterialTheme.colorScheme.inverseSurface)
      .padding(horizontal = 10.dp, vertical = 8.dp),
  )
}

/** The refresh arrow, spinning while a refresh is running. */
@Composable
private fun RefreshIcon(spinning: Boolean) {
  if (!spinning) {
    Icon(Icons.Rounded.Refresh, null)
    return
  }
  val angle by rememberInfiniteTransition().animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing)),
  )
  Icon(Icons.Rounded.Refresh, null, Modifier.graphicsLayer { rotationZ = angle })
}

@Composable
private fun BarItem(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
  Column(
    modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(icon, null, tint = color)
    Text(label, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
  }
}

@Composable
private fun MealsPage() {
  val platformUtils = koinInject<PlatformUtils>()
  Panel {
    Text(
      tr(
        "Meal booking is done in the official WebEtu app.",
        "La réservation se fait dans l'application officielle WebEtu.",
        "يتم الحجز في تطبيق WebEtu الرسمي.",
      ),
    )
    Button(
      onClick = { platformUtils.openURI("https://play.google.com/store/apps/details?id=app.progres.webetu") },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(tr("Open official WebEtu", "Ouvrir WebEtu officiel", "فتح WebEtu الرسمي"))
    }
  }
}

@Composable
private fun ColumnScope.CardTab(data: HomeScreenUIData) {
  val platformUtils = koinInject<PlatformUtils>()
  val flip = rememberFlipState()
  var fullScreen by remember { mutableStateOf(false) }
  val card = data.studentCard

  val backType = when {
    data.accommodationStateModel != null -> CardType.ACCOMMODATION
    card.isTransportPaid -> CardType.TRANSPORT
    else -> CardType.EMPTY
  }
  // The card is laid out at screen width, then turned and enlarged, as in the full-screen view.
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val cardWidth = maxWidth + 32.dp
    val zoom = 1.4f
    val turned = Modifier
      .requiredWidth(cardWidth)
      .graphicsLayer {
        rotationZ = -90f
        scaleX = zoom
        scaleY = zoom
      }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      FlipCard(
        state = flip,
        modifier = Modifier.fillMaxWidth().height(cardWidth * zoom),
        front = { StudentCard(card = card, accommodationState = null, type = CardType.FRONT, modifier = turned) },
        back = {
          StudentCard(card = card, accommodationState = data.accommodationStateModel, type = backType, modifier = turned)
        },
      )
    }
  }
  Text(tr("Tap or swipe the card to flip it", "Touchez ou balayez la carte pour la retourner", "المس البطاقة أو اسحبها لقلبها"), Modifier.align(Alignment.CenterHorizontally))
  OutlinedButton(onClick = { fullScreen = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
    Text(tr("Full screen", "Plein écran", "ملء الشاشة"))
  }
  if (fullScreen) {
    BlurBehind()
    StudentCardDialog(
      card = card,
      accommodationState = data.accommodationStateModel,
      onDismissRequest = { fullScreen = false },
      canShare = false,
      canSave = false,
      onSave = {},
      onShare = { platformUtils.shareByteArray(it, "card.jpg", "image/jpeg") },
    )
  }
}

