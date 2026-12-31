package ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.datetime.Clock
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import mehiz.abdallah.progres.domain.algerianSortedDayOfWeek
import mehiz.abdallah.progres.domain.models.SubjectScheduleModel
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.preference.collectAsState
import ui.home.transcripts.TranscriptScreen

@Composable
fun StudiesPage(
  data: PlusData,
  section: Int,
  onSection: (Int) -> Unit,
  onSimulator: () -> Unit,
) {
  Segments(
    listOf(
      tr("Marks", "Notes", "النقاط"),
      tr("Transcript", "Relevé", "الكشف"),
      tr("Schedule", "Emploi", "التوقيت"),
      tr("Status", "Situation", "الوضعية"),
    ),
    section,
    onSection,
  )
  when (section) {
    0 -> Marks(data)
    1 -> Transcript(onSimulator)
    2 -> Timetable(data)
    else -> Status()
  }
}

@Composable
private fun Marks(data: PlusData) {
  var kind by rememberSaveable { mutableStateOf(0) }
  val arabic = isArabic()
  Segments(
    listOf(tr("Exams", "Examens", "الامتحانات"), tr("Continuous (CC)", "Contrôle continu", "المراقبة المستمرة")),
    kind,
    { kind = it },
  )
  val published = if (kind == 0) data.exams.count { it.grade != null } else data.cc.count { it.grade != null }
  val expected = if (kind == 0) data.exams.size else data.cc.size
  Text(tr("Published", "Publiées", "المنشورة") + ": $published / $expected", style = MaterialTheme.typography.labelLarge)
  if (kind == 0) {
    data.exams.forEach {
      MarkCard(
        if (arabic) it.subjectLabelArabic else it.subjectLabelLatin,
        tr("Coefficient", "Coefficient", "المعامل") + " " + it.coefficent.mark().removeSuffix(".00"),
        it.grade,
      )
    }
  } else {
    data.cc.forEach { MarkCard(if (arabic) it.subjectStringArabic else it.subjectStringLatin, it.ap, it.grade) }
  }
}

@Composable
private fun MarkCard(name: String, detail: String, grade: Double?) {
  Panel {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Column(Modifier.weight(1f)) {
        Text(name, fontWeight = FontWeight.Bold)
        Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Pill(grade?.mark() ?: "—")
    }
  }
}

@Composable
private fun Transcript(onSimulator: () -> Unit) {
  val navigator = LocalNavigator.currentOrThrow
  Button(onClick = onSimulator, modifier = Modifier.fillMaxWidth()) {
    Text(tr("Average simulator", "Simulateur de moyenne", "محاكي المعدل"))
  }
  OutlinedButton(onClick = { navigator.push(TranscriptScreen) }, modifier = Modifier.fillMaxWidth()) {
    Text(tr("Official transcripts and past years", "Relevés officiels et années passées", "الكشوف الرسمية والسنوات السابقة"))
  }
}

@Composable
private fun Status() {
  val navigator = LocalNavigator.currentOrThrow
  val hidden = listOf(0, 1, 5, 6, 7, 8)
  screens.filter { it.enabled && it.destination != null }.filterIndexed { index, _ -> index !in hidden }.forEach { item ->
    Panel(onClick = { item.destination?.let { navigator.push(it) } }) {
      Text(dev.icerock.moko.resources.compose.stringResource(item.title), fontWeight = FontWeight.Bold)
    }
  }
  // Discharge is the first entry of the list and belongs here too.
  screens.first().let { item ->
    Panel(onClick = { item.destination?.let { navigator.push(it) } }) {
      Text(dev.icerock.moko.resources.compose.stringResource(item.title), fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
fun dayName(day: DayOfWeek): String = when (day) {
  DayOfWeek.SUNDAY -> tr("Sun", "Dim", "أحد")
  DayOfWeek.MONDAY -> tr("Mon", "Lun", "إثن")
  DayOfWeek.TUESDAY -> tr("Tue", "Mar", "ثلا")
  DayOfWeek.WEDNESDAY -> tr("Wed", "Mer", "أرب")
  DayOfWeek.THURSDAY -> tr("Thu", "Jeu", "خمي")
  DayOfWeek.FRIDAY -> tr("Fri", "Ven", "جمع")
  else -> tr("Sat", "Sam", "سبت")
}

@Composable
private fun Timetable(data: PlusData) {
  var kind by rememberSaveable { mutableStateOf(0) }
  val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
  var day by rememberSaveable { mutableStateOf(today.dayOfWeek.ordinal) }
  val arabic = isArabic()
  Segments(listOf(tr("Classes", "Séances", "الحصص"), tr("Exams", "Examens", "الامتحانات")), kind, { kind = it })

  if (kind == 1) {
    if (data.examDates.isEmpty()) Panel { Text(tr("No exam dates published", "Aucune date publiée", "لا توجد مواعيد منشورة")) }
    data.examDates.forEach {
      Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text(if (arabic) it.subjectStringArabic else it.subjectStringLatin, fontWeight = FontWeight.Bold)
            Text(
              it.examDate.toString() + if (it.examDate == today) " • " + tr("today", "aujourd'hui", "اليوم") else "",
              style = MaterialTheme.typography.labelMedium,
            )
          }
          Pill(it.examStartHour.formatHHmm())
        }
      }
    }
    return
  }

  Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    algerianSortedDayOfWeek.forEach { item ->
      val active = item.ordinal == day
      val color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
      Column(
        Modifier
          .weight(1f)
          .clip(RoundedCornerShape(14.dp))
          .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer)
          .clickable { day = item.ordinal }
          .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(dayName(item), color = color, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        val dot = if (data.classes.none { it.day == item }) Color.Transparent else color
        Box(Modifier.padding(top = 4.dp).size(6.dp).clip(CircleShape).background(dot))
      }
    }
  }
  val list = data.classes.filter { it.day?.ordinal == day }.sortedBy { it.hourlyRangeStart }
  if (list.isEmpty()) Panel { Text(tr("No classes this day", "Aucune séance ce jour", "لا توجد حصص هذا اليوم")) }
  list.forEach { ClassCard(it, arabic) }
}

@Composable
private fun ClassCard(item: SubjectScheduleModel, arabic: Boolean) {
  val preferences = koinInject<BasePreferences>()
  val preference = preferences.absences("${item.subjectStringLatin}_${item.ap}")
  val absences by preference.collectAsState()
  Panel {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (arabic) item.subjectStringArabic else item.subjectStringLatin, fontWeight = FontWeight.Bold)
        Text(
          listOfNotNull(item.ap, item.locationDesignation).joinToString(" • "),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Counted by hand: each tap adds one, and after 3 it goes back to 0.
        Pill(tr("Absences", "Absences", "الغياب") + " $absences/3", onClick = { preference.set((absences + 1) % 4) })
      }
      Pill(item.hourlyRangeStart?.formatHHmm() ?: "—")
    }
  }
}
