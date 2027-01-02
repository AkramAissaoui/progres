package ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import presentation.pageSlide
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
import androidx.compose.material3.LinearProgressIndicator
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
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import mehiz.abdallah.progres.domain.algerianSortedDayOfWeek
import mehiz.abdallah.progres.domain.models.SubjectScheduleModel
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.preference.collectAsState
import kotlin.math.ceil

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
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  AnimatedContent(targetState = section, transitionSpec = { pageSlide(rtl) }) { page ->
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      when (page) {
        0 -> Marks(data)
        1 -> TranscriptPage(data, onSimulator)
        2 -> Timetable(data)
        else -> StatusPage()
      }
    }
  }
}

/** A mark, green when it passes and red when it doesn't. */
@Composable
fun MarkBadge(grade: Double?) {
  val color = when {
    grade == null -> MaterialTheme.colorScheme.onSurfaceVariant
    grade >= 10 -> passColor()
    else -> MaterialTheme.colorScheme.error
  }
  Text(
    grade?.mark() ?: "—",
    color = color,
    style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.Bold,
    textAlign = TextAlign.Center,
    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = .13f))
      .padding(horizontal = 12.dp, vertical = 6.dp),
  )
}

@Composable
private fun passColor() =
  // brighter on dark screens so it stays readable
  if (MaterialTheme.colorScheme.surface.red < .5f) Color(0xFF4FD1A5) else Color(0xFF0B7A56)

@Composable
private fun Chip(text: String, color: Color) {
  Text(
    text,
    color = color,
    style = MaterialTheme.typography.labelMedium,
    fontWeight = FontWeight.Bold,
    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = .12f))
      .padding(horizontal = 8.dp, vertical = 3.dp),
  )
}

/** What the exam still has to bring, once the continuous mark is known. */
@Composable
private fun NeededChip(module: SimModule?) {
  if (module == null || module.exam.toMark() != null) return
  val cc = module.cc.toMark() ?: return
  val share = module.examShare
  if (share <= 0) return
  // rounded up, so reaching the shown mark is always enough
  val needed = ceil((10 - cc * (1 - share)) / share * 100) / 100
  when {
    needed <= 0 -> Chip(tr("Already passing", "Déjà validé", "ناجح مسبقاً"), passColor())
    needed > 20 -> Chip(tr("10 is out of reach", "10 hors de portée", "المعدل 10 غير ممكن"), MaterialTheme.colorScheme.error)
    else -> Chip(
      tr("Need ${needed.mark()} in the exam", "Il faut ${needed.mark()} à l'examen", "تحتاج ${needed.mark()} في الامتحان"),
      if (needed > 10) Amber else passColor(),
    )
  }
}

@Composable
private fun Marks(data: PlusData) {
  var kind by rememberSaveable { mutableStateOf(0) }
  val arabic = isArabic()
  val modules = data.simModules().associateBy { it.latin.trim().lowercase() }
  Summary(data, modules.values.toList())
  ChoicePills(
    listOf(tr("Exams", "Examens", "الامتحانات"), tr("Continuous (CC)", "Contrôle continu", "المراقبة المستمرة")),
    kind,
    { kind = it },
  )
  if (kind == 0) {
    if (data.exams.isEmpty()) Panel { Text(tr("No exams listed yet", "Aucun examen pour l'instant", "لا توجد امتحانات بعد")) }
    data.exams.forEach {
      val module = modules[it.subjectLabelLatin.trim().lowercase()]
      MarkCard(
        if (arabic) it.subjectLabelArabic else it.subjectLabelLatin,
        tr("Coefficient", "Coefficient", "المعامل") + " " + it.coefficent.mark().removeSuffix(".00"),
        it.grade,
      ) {
        if (it.grade == null) {
          NeededChip(module)
        } else if (module?.cc?.toMark() != null) {
          module.average?.let { average ->
            Chip(
              tr("Module average", "Moyenne du module", "معدل المقياس") + " ${average.mark()}",
              if (average >= 10) passColor() else MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  } else {
    if (data.cc.isEmpty()) Panel { Text(tr("No continuous marks yet", "Aucune note de contrôle continu", "لا توجد نقاط مراقبة بعد")) }
    data.cc.forEach {
      val module = modules[it.subjectStringLatin.trim().lowercase()]
      MarkCard(if (arabic) it.subjectStringArabic else it.subjectStringLatin, it.ap, it.grade) { NeededChip(module) }
    }
  }
}

/** How far publication is, and the average so far from the modules that are complete. */
@Composable
private fun Summary(data: PlusData, modules: List<SimModule>) {
  val complete = modules.filter { it.average != null }
  val weights = complete.sumOf { it.coefficient.toDoubleOrNull() ?: 0.0 }
  val average = if (weights > 0) {
    complete.sumOf { it.average!! * (it.coefficient.toDoubleOrNull() ?: 0.0) } / weights
  } else {
    null
  }
  Panel {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(tr("Estimated average so far", "Moyenne estimée à ce jour", "المعدل التقديري حالياً"), fontWeight = FontWeight.Bold)
        Text(
          tr(
            "${complete.size} of ${modules.size} modules complete",
            "${complete.size} modules complets sur ${modules.size}",
            "${complete.size} من ${modules.size} مقاييس مكتملة",
          ),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      MarkBadge(average)
    }
    if (data.expectedMarks > 0) {
      LinearProgressIndicator(
        progress = { data.publishedMarks.toFloat() / data.expectedMarks },
        modifier = Modifier.fillMaxWidth(),
        gapSize = 0.dp,
        drawStopIndicator = {},
      )
      Text(
        tr("Published marks", "Notes publiées", "النقاط المنشورة") + ": ${data.publishedMarks} / ${data.expectedMarks}",
        style = MaterialTheme.typography.labelMedium,
      )
    }
  }
}

@Composable
private fun MarkCard(name: String, detail: String, grade: Double?, extra: @Composable () -> Unit) {
  Panel {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(name, fontWeight = FontWeight.Bold)
        Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        extra()
      }
      MarkBadge(grade)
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
  val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
  val today = now.date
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
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              (if (arabic) it.subjectStringArabic else it.subjectStringLatin).trim().trimEnd('-').trim(),
              fontWeight = FontWeight.Bold,
            )
            Text(
              if (placeholder) {
                tr("Date not published", "Date non publiée", "التاريخ غير منشور")
              } else {
                "${it.examDate} • ${it.examStartHour.formatHHmm()}"
              },
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          val days = today.daysUntil(it.examDate)
          when {
            placeholder -> {}
            days < 0 -> Chip(tr("Done", "Passé", "انتهى"), MaterialTheme.colorScheme.onSurfaceVariant)
            days == 0 -> Chip(tr("Today", "Aujourd'hui", "اليوم"), MaterialTheme.colorScheme.error)
            else -> Chip(
              tr("In $days d", "Dans $days j", "بعد $days يوم"),
              if (days <= 3) Amber else MaterialTheme.colorScheme.primary,
            )
          }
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
  val isToday = day == today.dayOfWeek.ordinal
  val next = if (isToday) list.firstOrNull { it.hourlyRangeStart?.let { start -> start > now.time } == true } else null
  list.forEach { item ->
    val start = item.hourlyRangeStart
    val end = item.hourlyRangeEnd
    val running = isToday && start != null && end != null && now.time >= start && now.time < end
    ClassCard(item, arabic, running, item == next)
  }
}

@Composable
private fun ClassCard(item: SubjectScheduleModel, arabic: Boolean, running: Boolean, next: Boolean) {
  val preferences = koinInject<BasePreferences>()
  val preference = preferences.absences("${item.subjectStringLatin}_${item.ap}")
  val absences by preference.collectAsState()
  Panel {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(item.hourlyRangeStart?.formatHHmm() ?: "—", fontWeight = FontWeight.Bold)
        item.hourlyRangeEnd?.let {
          Text(
            it.formatHHmm(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (running) Chip(tr("Now", "En cours", "الآن"), passColor())
        if (next) Chip(tr("Next", "Prochaine", "التالية"), MaterialTheme.colorScheme.primary)
        Text(if (arabic) item.subjectStringArabic else item.subjectStringLatin, fontWeight = FontWeight.Bold)
        Text(
          listOfNotNull(item.ap, item.locationDesignation).joinToString(" • "),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Counted by hand: each tap adds one, and after 3 it goes back to 0.
        Pill(
          "●".repeat(absences) + "○".repeat(3 - absences) + "  " + tr("Absences", "Absences", "الغياب") + " $absences/3",
          onClick = { preference.set((absences + 1) % 4) },
        )
      }
    }
  }
}
