package ui.home

import AppUpdateCheck
import UpdateStatus
import mehiz.abdallah.progres.domain.StudentCardUseCase
import androidx.compose.material.icons.rounded.CheckCircle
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
import presentation.installLatestUpdate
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
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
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
import preferences.Language
import preferences.preference.collectAsState
import presentation.CardType
import presentation.ErrorScreenContent
import presentation.StudentCard
import presentation.StudentCardDialog
import presentation.theme.DarkMode
import ui.preferences.PreferencesScreen
import utils.PlatformUtils

private const val HOME = 0
private const val CARD = 1
private const val STUDIES = 2
private const val MEALS = 3

private const val NOTES_SECTION = 0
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
    koinInject(), koinInject(), koinInject(), koinInject(), koinInject(), koinInject(),
  )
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

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      Row(
        Modifier.statusBarsPadding().fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
        SquareButton(onClick = { notifications = true }) { Icon(Icons.Rounded.Notifications, null) }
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
          color = MaterialTheme.colorScheme.surfaceContainer,
          shadowElevation = 8.dp,
          modifier = Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Row(Modifier.fillMaxWidth().padding(6.dp)) {
            BarItem(Icons.Rounded.Home, tr("Home", "Accueil", "الرئيسية"), tab == HOME, Modifier.weight(1f)) { tab = HOME }
            BarItem(Icons.Rounded.Badge, tr("Cards", "Cartes", "بطاقاتي"), tab == CARD, Modifier.weight(1f)) { tab = CARD }
            BarItem(Icons.Rounded.School, tr("Studies", "Études", "الدراسة"), tab == STUDIES, Modifier.weight(1f)) { tab = STUDIES }
            BarItem(Icons.Rounded.Restaurant, tr("Meals", "Repas", "الإطعام"), tab == MEALS, Modifier.weight(1f)) { tab = MEALS }
          }
        }
      }
    },
  ) { padding ->
    PullToRefreshBox(
      isRefreshing = pulled && refreshing,
      onRefresh = { refresh(true) },
      modifier = Modifier.padding(padding).fillMaxSize(),
    ) {
      Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        val loaded = plus
        if (loaded == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (loaded?.failed == true) {
          Text(
            tr("Some data could not be loaded. Pull down to retry.", "Certaines données manquent. Tirez pour réessayer.", "تعذر تحميل بعض البيانات. اسحب للمحاولة."),
            color = MaterialTheme.colorScheme.error,
          )
        }
        when (tab) {
          MEALS -> MealsPage()
          STUDIES -> StudiesPage(loaded ?: PlusData(), section, { section = it }, { simulator = true })
          else -> base.DisplayResult(
            onLoading = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
            onSuccess = {
              Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (tab == HOME) {
                  HomePage(
                    it,
                    loaded ?: PlusData(),
                    modules.generalAverage(),
                    refreshing = refreshing,
                    shine = shine,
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
                    Text(
                      tr("Photo not received", "Photo non reçue", "لم يتم استلام الصورة") + ": " + (report ?: "—"),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            },
            onError = { ErrorScreenContent(it) },
          )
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
    ModalBottomSheet(onDismissRequest = { notifications = false }) {
      Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(tr("Notifications", "Notifications", "الإشعارات"), style = MaterialTheme.typography.titleLarge)
        Text(tr("No new notifications", "Aucune nouvelle notification", "لا توجد إشعارات جديدة"))
      }
    }
  }
  if (profile) ProfileSheet(base.getSuccessDataOrNull(), onDismiss = { profile = false })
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

@Composable
private fun loadingSweep(): Float {
  val value by rememberInfiniteTransition().animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(900)),
  )
  return value
}

/** A band of light that crosses the card once each time [count] goes up. */
@Composable
private fun Modifier.shine(count: Int): Modifier {
  val position = remember { Animatable(1f) }
  var seen by remember { mutableStateOf(count) }
  LaunchedEffect(count) {
    if (count == seen) return@LaunchedEffect
    seen = count
    position.snapTo(0f)
    position.animateTo(1f, tween(900))
  }
  return drawWithContent {
    drawContent()
    val p = position.value
    if (p < 1f) {
      val band = size.width * .35f
      val x = -band + (size.width + 2 * band) * p
      drawRect(
        Brush.linearGradient(
          listOf(Color.Transparent, Color.White.copy(alpha = .22f), Color.Transparent),
          start = Offset(x - band, 0f),
          end = Offset(x + band, size.height * .5f),
        ),
      )
    }
  }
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
  val fill = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
  Column(
    modifier.clip(RoundedCornerShape(20.dp)).background(fill).clickable(onClick = onClick).padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(icon, null, tint = color)
    Text(label, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
  }
}

@Composable
private fun HomePage(
  data: HomeScreenUIData,
  plus: PlusData,
  average: Double?,
  refreshing: Boolean,
  shine: Int,
  onCards: () -> Unit,
  onSimulator: () -> Unit,
  onStudies: (Int) -> Unit,
  onMeals: () -> Unit,
) {
  val arabic = isArabic()
  val card = data.studentCard
  val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
  val time = LocalTime(now.hour, now.minute)
  val today = plus.classes.filter { it.day == now.dayOfWeek }.sortedBy { it.hourlyRangeStart }
  // A class counts as done once its end time has passed.
  val done = today.count { item -> item.hourlyRangeEnd?.let { it <= time } == true }
  val next = today.firstOrNull { item -> item.hourlyRangeStart?.let { it > time } == true }
    ?: (1..7).firstNotNullOfOrNull { offset ->
      val day = kotlinx.datetime.DayOfWeek.entries[(now.dayOfWeek.ordinal + offset) % 7]
      plus.classes.filter { it.day == day }.minByOrNull { it.hourlyRangeStart ?: LocalTime(23, 59) }
    }

  Row(verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Text(
        tr("Good day", "Bonjour", "طاب يومك") + " • " + dayName(now.dayOfWeek) + " " + now.date.short(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        if (arabic) card.individualFirstNameArabic else card.individualFirstNameLatin,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
    }
    Pill(card.academicYearString)
  }

  Column(
    Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(28.dp))
      .background(Brush.linearGradient(listOf(Color(0xFF04573F), Color(0xFF0A8A66))))
      .clickable { onStudies(TIMETABLE_SECTION) }
      .shine(shine)
      .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    val progress = if (today.isEmpty()) 0f else done.toFloat() / today.size
    // While refreshing, the ring and the bar fill up again and again.
    val shown = if (refreshing) loadingSweep() else progress
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      Column(Modifier.weight(1f)) {
        Text(
          when {
            today.isEmpty() -> tr("No classes today", "Pas de cours aujourd'hui", "لا توجد حصص اليوم")
            done == today.size -> tr("Classes finished!", "Cours terminés !", "أنهيت حصص اليوم!")
            else -> tr("Today at university", "Vos cours du jour", "حصص اليوم")
          },
          color = Color.White,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        Text(
          tr("Done", "Terminés", "أتممت") + " $done / ${today.size}",
          color = Color.White.copy(alpha = .85f),
        )
      }
      Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
          progress = { shown },
          color = Color.White,
          trackColor = Color.White.copy(alpha = .25f),
          strokeWidth = 6.dp,
          modifier = Modifier.size(68.dp),
        )
        Text("${(progress * 100).toInt()}%", color = Color.White, fontWeight = FontWeight.Bold)
      }
    }
    LinearProgressIndicator(
      progress = { shown },
      color = Color.White,
      trackColor = Color.White.copy(alpha = .25f),
      drawStopIndicator = {},
      modifier = Modifier.fillMaxWidth(),
    )
    Text(
      tr("View timetable", "Voir l'emploi du temps", "عرض التوقيت"),
      color = Color(0xFF04573F),
      fontWeight = FontWeight.Bold,
      modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(horizontal = 20.dp, vertical = 10.dp),
    )
  }

  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Tile(Icons.Rounded.Badge, tr("My cards", "Mes cartes", "بطاقاتي"), Mint, Modifier.weight(1f), onCards)
    Tile(Icons.Rounded.Calculate, tr("Simulator", "Simulateur", "المحاكي"), Sky, Modifier.weight(1f), onSimulator)
    Tile(Icons.Rounded.School, tr("Marks", "Notes", "النقاط"), Lavender, Modifier.weight(1f)) { onStudies(NOTES_SECTION) }
  }

  SectionTitle(tr("Up next", "Au programme", "برنامج اليوم"), tr("View all", "Tout voir", "عرض الكل")) {
    onStudies(TIMETABLE_SECTION)
  }
  Panel {
    Row(
      Modifier.fillMaxWidth().clickable { onStudies(TIMETABLE_SECTION) },
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      IconBox(Icons.Rounded.School, Mint)
      Column(Modifier.weight(1f)) {
        Text(
          next?.let { if (arabic) it.subjectStringArabic else it.subjectStringLatin }
            ?: tr("No class found", "Aucun cours trouvé", "لا توجد حصص"),
          fontWeight = FontWeight.Bold,
        )
        if (next != null) {
          Text(
            listOfNotNull(next.day?.let { dayName(it) }, next.ap, next.locationDesignation).joinToString(" • "),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      next?.hourlyRangeStart?.let { Pill(it.formatHHmm()) }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
    Row(
      Modifier.fillMaxWidth().clickable(onClick = onMeals),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      IconBox(Icons.Rounded.Restaurant, Amber)
      Column(Modifier.weight(1f)) {
        Text(tr("Meal booking", "Réservation des repas", "حجوزات الإطعام"), fontWeight = FontWeight.Bold)
        Text(
          tr("In the official WebEtu app", "Dans l'application WebEtu officielle", "في تطبيق WebEtu الرسمي"),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }

  SectionTitle(tr("Academic record", "Parcours académique", "المسار الأكاديمي"))
  Panel {
    Row {
      Column(Modifier.weight(1f).clickable(onClick = onSimulator)) {
        Text(tr("Expected average", "Moyenne prévue", "المعدل المتوقع"), style = MaterialTheme.typography.labelMedium)
        Text(average?.mark() ?: "—", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
      }
      Column(Modifier.weight(1f).clickable { onStudies(NOTES_SECTION) }) {
        Text(tr("Published marks", "Notes publiées", "النقاط المنشورة"), style = MaterialTheme.typography.labelMedium)
        Text(
          "${plus.publishedMarks} / ${plus.expectedMarks}",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          "${plus.exams.size} " + tr("exams", "examens", "امتحان") + tr(", ", ", ", "، ") + "${plus.cc.size} CC",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

private fun LocalDate.short() = "$dayOfMonth/$monthNumber"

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSheet(data: HomeScreenUIData?, onDismiss: () -> Unit) {
  val navigator = LocalNavigator.currentOrThrow
  val preferences = koinInject<BasePreferences>()
  val darkMode by preferences.darkMode.collectAsState()
  val language by preferences.language.collectAsState()
  val platformUtils = koinInject<PlatformUtils>()
  val checker = koinInject<AppUpdateCheck>()
  val updateStatus by checker.status.collectAsState()
  val scope = rememberCoroutineScope()
  LaunchedEffect(Unit) { withContext(Dispatchers.IO) { checker.check() } }
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      data?.studentCard?.let {
        Panel {
          Text(it.individualFirstNameLatin + " " + it.individualLastNameLatin, fontWeight = FontWeight.Bold)
          Text(it.establishmentStringLatin)
          Pill(it.registrationNumber)
        }
      }
      Text(tr("Language", "Langue", "اللغة"), fontWeight = FontWeight.Bold)
      val languages = listOf(Language.Arabic, Language.French, Language.English)
      Segments(listOf("العربية", "FR", "EN"), languages.indexOf(language), { preferences.language.set(languages[it]) })
      Text(tr("Appearance", "Apparence", "الوضع"), fontWeight = FontWeight.Bold)
      val modes = listOf(DarkMode.System, DarkMode.Light, DarkMode.Dark)
      Segments(
        listOf(tr("System", "Système", "النظام"), tr("Light", "Clair", "فاتح"), tr("Dark", "Sombre", "داكن")),
        modes.indexOf(darkMode),
        { preferences.darkMode.set(modes[it]) },
      )
      when (updateStatus) {
        UpdateStatus.Available -> Button(onClick = { platformUtils.installLatestUpdate() }, modifier = Modifier.fillMaxWidth()) {
          Text(tr("Download and install the update", "Télécharger et installer la mise à jour", "تنزيل وتثبيت التحديث"))
        }
        UpdateStatus.UpToDate -> Row(
          Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
          Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
          Text(tr("The app is up to date", "L'application est à jour", "التطبيق محدث"), fontWeight = FontWeight.Bold)
        }
        UpdateStatus.Checking -> Text(
          tr("Checking for updates…", "Recherche de mises à jour…", "جارٍ البحث عن تحديثات…"),
          modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        UpdateStatus.Unknown -> Button(
          onClick = { scope.launch(Dispatchers.IO) { checker.check() } },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(tr("Check for updates", "Vérifier les mises à jour", "التحقق من التحديثات"))
        }
      }
      OutlinedButton(
        onClick = {
          onDismiss()
          navigator.push(PreferencesScreen)
        },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(tr("More settings and log out", "Autres réglages et déconnexion", "إعدادات أخرى وتسجيل الخروج"))
      }
    }
  }
}

@Composable
private fun ColumnScope.CardTab(data: HomeScreenUIData) {
  val platformUtils = koinInject<PlatformUtils>()
  var back by rememberSaveable { mutableStateOf(false) }
  var fullScreen by remember { mutableStateOf(false) }
  val card = data.studentCard

  val type = when {
    !back -> CardType.FRONT
    data.accommodationStateModel != null -> CardType.ACCOMMODATION
    card.isTransportPaid -> CardType.TRANSPORT
    else -> CardType.EMPTY
  }
  // The card is laid out at screen width, then turned and enlarged, as in the full-screen view.
  BoxWithConstraints(Modifier.fillMaxWidth()) {
    val cardWidth = maxWidth + 32.dp
    val zoom = 1.4f
    Box(Modifier.fillMaxWidth().height(cardWidth * zoom), contentAlignment = Alignment.Center) {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        StudentCard(
          card = card,
          accommodationState = if (back) data.accommodationStateModel else null,
          type = type,
          modifier = Modifier
            .requiredWidth(cardWidth)
            .graphicsLayer {
              rotationZ = -90f
              scaleX = zoom
              scaleY = zoom
            }
            .clickable { back = !back },
        )
      }
    }
  }
  Text(tr("Tap the card to turn it", "Touchez la carte pour la retourner", "المس البطاقة لقلبها"), Modifier.align(Alignment.CenterHorizontally))
  OutlinedButton(onClick = { fullScreen = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
    Text(tr("Full screen", "Plein écran", "ملء الشاشة"))
  }
  if (fullScreen) {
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

