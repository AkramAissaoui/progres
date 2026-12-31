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
import androidx.compose.material3.MaterialTheme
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
import kotlinx.datetime.Clock
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import mehiz.abdallah.progres.domain.algerianSortedDayOfWeek
import mehiz.abdallah.progres.domain.models.SubjectScheduleModel
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.preference.collectAsState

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
    1 -> TranscriptPage(data, onSimulator)
    2 -> Timetable(data)
    else -> StatusPage()
  }
}

@Composable
private fun Marks(data: PlusData) {
  var kind by rememberSaveable { mutableStateOf(0) }
  val arabic = isArabic()
  ChoicePills(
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
  ChoicePills(listOf(tr("Classes", "Séances", "الحصص"), tr("Exams", "Examens", "الامتحانات")), kind, { kind = it })

  if (kind == 1) {
    if (data.examDates.isEmpty()) Panel { Text(tr("No exam dates published", "Aucune date publiée", "لا توجد مواعيد منشورة")) }
    // When every exam carries the same date and time, the university has not set real dates yet.
    val placeholder = data.examDates.size > 2 &&
      data.examDates.distinctBy { it.examDate to it.examStartHour }.size == 1
    data.examDates.forEach {
      Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Column(Modifier.weight(1f)) {
            Text(
              (if (arabic) it.subjectStringArabic else it.subjectStringLatin).trim().trimEnd('-').trim(),
              fontWeight = FontWeight.Bold,
            )
            Text(
              when {
                placeholder -> tr("Date not published", "Date non publiée", "التاريخ غير منشور")
                it.examDate == today -> "${it.examDate} • " + tr("today", "aujourd'hui", "اليوم")
                else -> it.examDate.toString()
              },
              style = MaterialTheme.typography.labelMedium,
            )
          }
          if (!placeholder) Pill(it.examStartHour.formatHHmm())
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
        Pill("●".repeat(absences) + "○".repeat(3 - absences) + "  " + tr("Absences", "Absences", "الغياب") + " $absences/3", onClick = { preference.set((absences + 1) % 4) })
      }
      Pill(item.hourlyRangeStart?.formatHHmm() ?: "—")
    }
  }
}
