package ui.home

import presentation.theme.LocalHeroColors
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.Clock
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

private const val NOTES_SECTION = 0
private const val TIMETABLE_SECTION = 2

private const val SLOW_MS = 2000

@Composable
fun HomePage(
  data: HomeScreenUIData,
  plus: PlusData,
  average: Double?,
  refreshing: Boolean,
  shine: Int,
  responseMs: Long?,
  onRefresh: () -> Unit,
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

  Row(verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Text(
        tr("Good day", "Bonjour", "طاب يومك") + " • " + dayName(now.dayOfWeek) + " " +
          "${now.date.dayOfMonth}/${now.date.monthNumber}",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        if (arabic) card.individualFirstNameArabic else card.individualFirstNameLatin,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
    }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Pill(card.academicYearString)
      ServerBadge(plus.failed, refreshing, responseMs, onRefresh)
    }
  }

  // Classes today: follow the day. No classes: follow the marks instead.
  val onMarks = today.isEmpty() && plus.expectedMarks > 0
  val progress = when {
    onMarks -> plus.publishedMarks.toFloat() / plus.expectedMarks
    today.isEmpty() -> 0f
    else -> done.toFloat() / today.size
  }
  val heroSection = if (onMarks) NOTES_SECTION else TIMETABLE_SECTION
  Column(
    Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(28.dp))
      .background(Brush.linearGradient(LocalHeroColors.current))
      .clickable { onStudies(heroSection) }
      .shine(shine)
      .padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // While refreshing, the ring and the bar fill up again and again.
    val shown = if (refreshing) loadingSweep() else progress
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      Column(Modifier.weight(1f)) {
        Text(
          when {
            onMarks -> tr("Marks and average", "Notes et moyenne", "متابعة النقاط والمعدل")
            today.isEmpty() -> tr("No classes today", "Pas de cours aujourd'hui", "لا توجد حصص اليوم")
            done == today.size -> tr("Classes finished!", "Cours terminés !", "أنهيت حصص اليوم!")
            else -> tr("Today at university", "Vos cours du jour", "حصص اليوم")
          },
          color = Color.White,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        Text(
          if (onMarks) {
            tr("Published marks", "Notes publiées", "النقاط المنشورة") + " ${plus.publishedMarks} / ${plus.expectedMarks}"
          } else {
            tr("Done", "Terminés", "أتممت") + " $done / ${today.size}"
          },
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
      if (onMarks) {
        tr("View marks", "Voir les notes", "عرض النقاط")
      } else {
        tr("View timetable", "Voir l'emploi du temps", "عرض التوقيت")
      },
      color = LocalHeroColors.current.first(),
      fontWeight = FontWeight.Bold,
      modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).padding(horizontal = 20.dp, vertical = 10.dp),
    )
  }

  // Dates that are all identical are placeholders, not a real schedule.
  val placeholder = plus.examDates.size > 2 &&
    plus.examDates.distinctBy { it.examDate to it.examStartHour }.size == 1
  val upcoming = if (placeholder) emptyList() else plus.examDates.filter { it.examDate >= now.date }
  upcoming.minByOrNull { it.examDate }?.let { exam ->
    val days = now.date.daysUntil(exam.examDate)
    Panel(onClick = { onStudies(TIMETABLE_SECTION) }) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconBox(Icons.Rounded.Event, if (days <= 1) MaterialTheme.colorScheme.error else Amber)
        Column(Modifier.weight(1f)) {
          Text(
            tr("Next exam", "Prochain examen", "أقرب امتحان") + " • " + upcoming.size,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(if (arabic) exam.subjectStringArabic else exam.subjectStringLatin, fontWeight = FontWeight.Bold)
          Text("${exam.examDate} • ${exam.examStartHour.formatHHmm()}", style = MaterialTheme.typography.labelMedium)
        }
        Pill(if (days == 0) tr("Today", "Auj.", "اليوم") else "$days " + tr("d", "j", "يوم"))
      }
    }
  }

  Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Tile(Icons.Rounded.Badge, tr("My cards", "Mes cartes", "بطاقاتي"), Mint, Modifier.weight(1f), onCards)
    Tile(Icons.Rounded.Calculate, tr("Simulator", "Simulateur", "المحاكي"), Sky, Modifier.weight(1f), onSimulator)
    Tile(Icons.Rounded.School, tr("Marks", "Notes", "النقاط"), Lavender, Modifier.weight(1f)) { onStudies(NOTES_SECTION) }
  }

  SectionTitle(tr("Up next", "Au programme", "برنامج اليوم"), tr("View all", "Tout voir", "عرض الكل")) {
    onStudies(TIMETABLE_SECTION)
  }
  // The next class that has not started yet, today or on a following day.
  val laterToday = today.firstOrNull { item -> item.hourlyRangeStart?.let { it > time } == true }
  val next = laterToday ?: (1..7).firstNotNullOfOrNull { offset ->
    val day = DayOfWeek.entries[(now.dayOfWeek.ordinal + offset) % 7]
    plus.classes.filter { it.day == day }.minByOrNull { it.hourlyRangeStart ?: LocalTime(23, 59) }
  }
  Panel {
    Row(
      Modifier.fillMaxWidth().clickable { onStudies(TIMETABLE_SECTION) },
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      IconBox(Icons.Rounded.School, Mint)
      val wait = laterToday?.hourlyRangeStart?.let { (it.toSecondOfDay() - time.toSecondOfDay()) / 60 }
      Column(Modifier.weight(1f)) {
        Text(
          next?.let { if (arabic) it.subjectStringArabic else it.subjectStringLatin }
            ?: tr("No class found", "Aucun cours trouvé", "لا توجد حصص"),
          fontWeight = FontWeight.Bold,
        )
        if (next != null) {
          val whenText = when {
            wait == null -> next.day?.let { dayName(it) }
            wait < 60 -> tr("In $wait min", "Dans $wait min", "بعد $wait د")
            else -> tr("In", "Dans", "بعد") + " ${wait / 60} h ${wait % 60}"
          }
          Text(
            listOfNotNull(whenText, next.ap, next.locationDesignation).joinToString(" • "),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      next?.hourlyRangeStart?.let { start ->
        // The ring closes as the class gets nearer, over the last three hours.
        val near = wait?.let { 1f - (it.coerceAtMost(180) / 180f) } ?: 0f
        Box(contentAlignment = Alignment.Center) {
          CircularProgressIndicator(
            progress = { near },
            strokeWidth = 3.dp,
            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f),
            modifier = Modifier.size(50.dp),
          )
          Text(start.formatHHmm(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
      }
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
      val official = plus.officialAverage
      val value = official ?: average
      Column(Modifier.weight(1f).clickable { if (official == null) onSimulator() else onStudies(1) }) {
        Text(
          if (official != null) {
            tr("Last official average", "Dernière moyenne", "آخر معدل رسمي")
          } else {
            tr("Expected average", "Moyenne prévue", "المعدل المتوقع")
          },
          style = MaterialTheme.typography.labelMedium,
        )
        Text(
          value?.mark() ?: "—",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = when {
            value == null -> MaterialTheme.colorScheme.onSurface
            value >= 10 -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.error
          },
        )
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

/** Says how fast PROGRES answered last. Tapping it refreshes. */
@Composable
private fun ServerBadge(failed: Boolean, refreshing: Boolean, responseMs: Long?, onClick: () -> Unit) {
  val (label, color) = when {
    refreshing -> tr("Syncing…", "Synchro…", "جارٍ التحديث…") to Amber
    failed -> tr("PROGRES problem", "PROGRES indisponible", "مشكل في PROGRES") to MaterialTheme.colorScheme.error
    responseMs == null -> tr("Saved data", "Données enregistrées", "بيانات محفوظة") to MaterialTheme.colorScheme.outline
    responseMs >= SLOW_MS -> tr("PROGRES slow", "PROGRES lent", "PROGRES بطيء") + " • $responseMs ms" to Amber
    else -> tr("PROGRES fast", "PROGRES rapide", "PROGRES سريع") + " • $responseMs ms" to Mint
  }
  Row(
    Modifier
      .clip(RoundedCornerShape(12.dp))
      .background(color.copy(alpha = .14f))
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(Modifier.size(7.dp).clip(CircleShape).background(color))
    Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
  }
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
