package ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.datetime.DayOfWeek
import mehiz.abdallah.progres.domain.models.SubjectScheduleModel
import mehiz.abdallah.progres.i18n.MR
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.Language
import presentation.CardType
import presentation.ErrorScreenContent
import presentation.StudentCard
import presentation.StudentCardDialog
import ui.home.ccgrades.CCGradesScreen
import ui.home.examgrades.ExamGradesScreen
import ui.home.subjectsschedule.SubjectsScheduleScreen
import ui.preferences.PreferencesScreen
import utils.PlatformUtils

private enum class Tab(val title: StringResource, val icon: ImageVector) {
  Home(MR.strings.tab_home, Icons.Rounded.Home),
  Card(MR.strings.tab_card, Icons.Rounded.Badge),
  Studies(MR.strings.tab_studies, Icons.Rounded.School),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTabs(
  screenModel: HomeScreenModel,
  isRefreshing: Boolean,
  onRefresh: () -> Unit,
) {
  val navigator = LocalNavigator.currentOrThrow
  var selected by rememberSaveable { mutableStateOf(0) }
  val tab = Tab.entries[selected]
  val data by screenModel.data.collectAsState()
  val nextClass by screenModel.nextSchedule.collectAsState()

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(tab.title), fontWeight = FontWeight.Bold) },
        actions = {
          IconButton(onClick = onRefresh, enabled = !isRefreshing) { Icon(Icons.Rounded.Refresh, null) }
          IconButton(onClick = { navigator.push(PreferencesScreen) }) { Icon(Icons.Rounded.Settings, null) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    bottomBar = {
      NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Tab.entries.forEach {
          NavigationBarItem(
            selected = it == tab,
            onClick = { selected = it.ordinal },
            icon = { Icon(it.icon, null) },
            label = { Text(stringResource(it.title)) },
          )
        }
      }
    },
  ) { padding ->
    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = onRefresh,
      modifier = Modifier.padding(padding).fillMaxSize(),
    ) {
      Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (tab == Tab.Studies) {
          StudiesTab()
        } else {
          data.DisplayResult(
            onLoading = { Text("…") },
            onSuccess = {
              Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (tab == Tab.Home) {
                  HomeTab(it, nextClass, onShowCard = { selected = Tab.Card.ordinal })
                } else {
                  CardTab(it)
                }
              }
            },
            onError = { ErrorScreenContent(it) },
          )
        }
      }
    }
  }
}

@Composable
private fun HomeTab(
  data: HomeScreenUIData,
  nextClass: SubjectScheduleModel?,
  onShowCard: () -> Unit,
) {
  val navigator = LocalNavigator.currentOrThrow
  val preferences = koinInject<BasePreferences>()
  val arabic = preferences.language.get() == Language.Arabic
  val card = data.studentCard

  Column {
    Text(stringResource(MR.strings.ui_hello), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
      if (arabic) card.individualFirstNameArabic else card.individualFirstNameLatin,
      style = MaterialTheme.typography.headlineMedium,
      fontWeight = FontWeight.Bold,
    )
    Text(card.academicYearString, style = MaterialTheme.typography.labelLarge)
  }

  // The whole card opens the timetable.
  Card(
    onClick = { navigator.push(SubjectsScheduleScreen) },
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.primary,
      contentColor = MaterialTheme.colorScheme.onPrimary,
    ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(stringResource(MR.strings.ui_next_class))
      if (nextClass == null) {
        Text(stringResource(MR.strings.ui_no_class), style = MaterialTheme.typography.titleLarge)
      } else {
        Text(
          if (arabic) nextClass.subjectStringArabic else nextClass.subjectStringLatin,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        val day = nextClass.day?.let { stringResource(it.label()) }.orEmpty()
        Text("$day  ${nextClass.hourlyRangeStart?.formatHHmm().orEmpty()}  •  ${nextClass.ap}")
        nextClass.locationDesignation?.let { Text(it) }
      }
      Text(stringResource(MR.strings.ui_view_timetable), fontWeight = FontWeight.Bold)
    }
  }

  Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Shortcut(Icons.Rounded.Badge, MR.strings.tab_card, Modifier.weight(1f), onShowCard)
    Shortcut(Icons.Rounded.EditNote, MR.strings.home_exams_results, Modifier.weight(1f)) {
      navigator.push(ExamGradesScreen)
    }
    Shortcut(Icons.Rounded.CalendarMonth, MR.strings.home_continuous_eval, Modifier.weight(1f)) {
      navigator.push(CCGradesScreen)
    }
  }
}

@Composable
private fun Shortcut(
  icon: ImageVector,
  title: StringResource,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  SoftCard(onClick, modifier) {
    Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
    Text(
      stringResource(title),
      style = MaterialTheme.typography.labelMedium,
      textAlign = TextAlign.Center,
      minLines = 2,
      maxLines = 2,
    )
  }
}

@Composable
private fun SoftCard(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = modifier.clickable(onClick = onClick),
  ) {
    Column(
      Modifier.fillMaxWidth().padding(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
      content = content,
    )
  }
}

@Composable
private fun ColumnScope.CardTab(data: HomeScreenUIData) {
  val platformUtils = koinInject<PlatformUtils>()
  var back by rememberSaveable { mutableStateOf(false) }
  var fullScreen by remember { mutableStateOf(false) }
  val card = data.studentCard

  // Lay the card out slightly smaller so that all of its text fits inside it.
  val density = LocalDensity.current
  CompositionLocalProvider(LocalDensity provides Density(density.density * .82f, 1f)) {
    StudentCard(
      card = card,
      accommodationState = data.accommodationStateModel,
      type = when {
        !back -> CardType.FRONT
        data.accommodationStateModel != null -> CardType.ACCOMMODATION
        card.isTransportPaid -> CardType.TRANSPORT
        else -> CardType.EMPTY
      },
      modifier = Modifier.clickable { back = !back },
    )
  }
  Text(stringResource(MR.strings.ui_flip_card), Modifier.align(Alignment.CenterHorizontally))
  OutlinedButton(onClick = { fullScreen = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
    Text(stringResource(MR.strings.ui_full_screen))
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

@Composable
private fun StudiesTab() {
  val navigator = LocalNavigator.currentOrThrow
  screens.filter { it.enabled && it.destination != null }.chunked(2).forEach { pair ->
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      pair.forEach { item ->
        SoftCard(onClick = { item.destination?.let { navigator.push(it) } }, modifier = Modifier.weight(1f)) {
          Icon(item.icon, null, tint = MaterialTheme.colorScheme.primary)
          Text(stringResource(item.title), textAlign = TextAlign.Center, minLines = 2, maxLines = 2)
        }
      }
    }
  }
}

private fun DayOfWeek.label(): StringResource = when (this) {
  DayOfWeek.SUNDAY -> MR.strings.ui_day_sunday
  DayOfWeek.MONDAY -> MR.strings.ui_day_monday
  DayOfWeek.TUESDAY -> MR.strings.ui_day_tuesday
  DayOfWeek.WEDNESDAY -> MR.strings.ui_day_wednesday
  DayOfWeek.THURSDAY -> MR.strings.ui_day_thursday
  DayOfWeek.FRIDAY -> MR.strings.ui_day_friday
  else -> MR.strings.ui_day_saturday
}
