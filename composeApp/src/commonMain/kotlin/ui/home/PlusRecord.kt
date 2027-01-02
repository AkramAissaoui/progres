package ui.home

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import mehiz.abdallah.progres.domain.AccommodationUseCase
import mehiz.abdallah.progres.domain.DischargeUseCase
import mehiz.abdallah.progres.domain.GroupUseCase
import mehiz.abdallah.progres.domain.StudentCardUseCase
import mehiz.abdallah.progres.domain.TranscriptUseCase
import mehiz.abdallah.progres.domain.models.AcademicDecisionModel
import mehiz.abdallah.progres.domain.models.AccommodationModel
import mehiz.abdallah.progres.domain.models.DischargeModel
import mehiz.abdallah.progres.domain.models.GroupModel
import mehiz.abdallah.progres.domain.models.StudentCardModel
import mehiz.abdallah.progres.domain.models.TranscriptModel
import org.koin.compose.koinInject

/** Runs a source and returns null if it fails, so one failure does not hide the other sections. */
private suspend fun <T> attempt(block: suspend () -> T): T? = try {
  block()
} catch (e: Exception) {
  e.printStackTrace()
  null
}

private class Record(val transcripts: List<TranscriptModel>?, val decisions: List<AcademicDecisionModel>?)

@Composable
fun TranscriptPage(data: PlusData, onSimulator: () -> Unit) {
  val useCase = koinInject<TranscriptUseCase>()
  var record by remember { mutableStateOf<Record?>(null) }
  LaunchedEffect(data) {
    record = withContext(Dispatchers.IO) {
      Record(
        attempt { useCase.getAllTranscripts(false, false) },
        attempt { useCase.getAllAcademicDecisions(false, false) },
      )
    }
  }
  val loaded = record
  if (loaded == null) {
    LinearProgressIndicator(Modifier.fillMaxWidth())
    return
  }
  val transcripts = loaded.transcripts.orEmpty()
  val decisions = loaded.decisions.orEmpty()
  val currentYear = data.exams.firstOrNull()?.period?.academicYearId
  var showPast by rememberSaveable { mutableStateOf(false) }

  val current = transcripts.filter { it.period.academicYearId == currentYear }
  if (current.isEmpty()) {
    Panel {
      Text(
        if (loaded.transcripts == null) {
          tr("Transcripts could not be loaded", "Impossible de charger les relevés", "تعذر تحميل الكشوف")
        } else {
          tr("No official transcript published yet", "Aucun relevé officiel publié", "لا يوجد كشف نقاط رسمي منشور بعد")
        },
      )
    }
  } else {
    current.forEach { SemesterCard(it) }
  }
  FilledTonalButton(onClick = onSimulator, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
    Text(tr("Average simulator", "Simulateur de moyenne", "محاكي الاستدراك والنجاح"))
  }

  val years = (transcripts.map { it.period } + decisions.map { it.period })
    .filter { it.academicYearId != currentYear }
    .distinctBy { it.academicYearId }
    .sortedByDescending { it.academicYearCode }
  if (years.isEmpty()) return
  OutlinedButton(onClick = { showPast = !showPast }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
    Text(tr("Previous years", "Années précédentes", "أرشيف السنوات السابقة") + " (${years.size})")
  }
  if (!showPast) return

  val averages = decisions.filter { it.period.academicYearId != currentYear }.mapNotNull { it.average }
  if (averages.isNotEmpty()) {
    Panel {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(tr("Cumulative average", "Moyenne cumulée", "المعدل التراكمي"), fontWeight = FontWeight.Bold)
          Text(
            tr("Years counted", "Années comptées", "السنوات المحسوبة") + ": ${averages.size}",
            style = MaterialTheme.typography.labelMedium,
          )
        }
        MarkBadge(averages.average())
      }
    }
  }
  var selected by rememberSaveable { mutableStateOf(0) }
  val index = selected.coerceIn(0, years.lastIndex)
  Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    years.forEachIndexed { i, year ->
      Pill((if (i == index) "✓ " else "") + year.academicYearCode, onClick = { selected = i })
    }
  }
  val year = years[index].academicYearId
  decisions.filter { it.period.academicYearId == year }.forEach {
    Panel {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(tr("Annual result", "Résultat annuel", "الكشف السنوي"), style = MaterialTheme.typography.labelMedium)
          val decision = if (isArabic()) it.decisionStringArabic else it.decisionStringLatin
          Text(decision.orEmpty(), fontWeight = FontWeight.Bold)
          it.creditAcquired?.let { credit ->
            Text(tr("Credits", "Crédits", "الرصيد") + ": ${credit.toInt()}", style = MaterialTheme.typography.labelMedium)
          }
        }
        MarkBadge(it.average)
      }
    }
  }
  transcripts.filter { it.period.academicYearId == year }.sortedBy { it.period.id }.forEach { SemesterCard(it) }
}

@Composable
private fun SemesterCard(transcript: TranscriptModel) {
  var open by rememberSaveable(transcript.id) { mutableStateOf(false) }
  val arabic = isArabic()
  Panel(onClick = { open = !open }) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        val name = if (arabic) transcript.period.periodStringArabic else transcript.period.periodStringLatin
        Text(name, fontWeight = FontWeight.Bold)
        transcript.creditObtained?.let {
          Text(tr("Credits", "Crédits", "الرصيد") + ": ${it.toInt()}", style = MaterialTheme.typography.labelMedium)
        }
      }
      MarkBadge(transcript.average)
    }
    if (open) {
      transcript.ues.forEach { unit ->
        Row(Modifier.padding(top = 10.dp)) {
          Text(
            if (arabic) unit.ueStringArabic else unit.ueStringLatin,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
          )
          Text(
            unit.average.mark() + "  |  " + unit.creditAcquired.toInt() + "/" + unit.credit.toInt(),
            style = MaterialTheme.typography.labelMedium,
          )
        }
        unit.subjects.forEach {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
              Text(if (arabic) it.subjectStringArabic else it.subjectStringLatin)
              Text(
                tr("Coefficient", "Coefficient", "المعامل") + " " + it.coefficient.mark().removeSuffix(".00") +
                  "  |  " + tr("Credits", "Crédits", "الرصيد") + " " + it.creditObtained.toInt(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            MarkBadge(it.average)
          }
        }
      }
    }
  }
}

private class Status(
  val cards: List<StudentCardModel>?,
  val groups: List<GroupModel>?,
  val housing: List<AccommodationModel>?,
  val discharge: DischargeModel?,
)

@Composable
fun StatusPage() {
  val cardUseCase = koinInject<StudentCardUseCase>()
  val groupUseCase = koinInject<GroupUseCase>()
  val housingUseCase = koinInject<AccommodationUseCase>()
  val dischargeUseCase = koinInject<DischargeUseCase>()
  var status by remember { mutableStateOf<Status?>(null) }
  LaunchedEffect(Unit) {
    status = withContext(Dispatchers.IO) {
      Status(
        attempt { cardUseCase.getAllStudentCards(false) },
        attempt { groupUseCase.getAllGroups(false) },
        attempt { housingUseCase.getAccommodationStates(false) },
        attempt { dischargeUseCase.getDischargeState(false) },
      )
    }
  }
  val loaded = status
  if (loaded == null) {
    LinearProgressIndicator(Modifier.fillMaxWidth())
    return
  }
  val arabic = isArabic()
  val failed = tr("Could not be loaded", "Chargement impossible", "تعذر التحميل")
  val cards = loaded.cards?.sortedByDescending { it.academicYearId }

  Panel {
    Text(tr("Specialities and path", "Spécialités et parcours", "التخصصات والمسار الجامعي"), fontWeight = FontWeight.Bold)
    if (cards == null) Text(failed)
    cards?.forEachIndexed { i, card ->
      Column(Modifier.padding(top = 4.dp)) {
        val speciality = if (arabic) {
          card.ofSpecialtyStringArabic ?: card.ofFieldStringArabic
        } else {
          card.ofSpecialtyStringLatin ?: card.ofFieldStringLatin
        }
        Text(speciality ?: "—")
        val level = if (arabic) card.levelStringLongArabic else card.levelStringLongLatin
        Text(
          "$level • ${card.academicYearString}" + if (i == 0) " • " + tr("current", "actuelle", "النشط") else "",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }

  Panel {
    Text(tr("Groups and sections", "Groupes et sections", "الأفواج والفروع"), fontWeight = FontWeight.Bold)
    if (loaded.groups == null) Text(failed)
    val latest = loaded.groups?.maxOfOrNull { it.periodId }
    loaded.groups?.filter { it.periodId == latest }?.forEach {
      Text("${it.groupName} • ${it.sectionName} • ${it.periodStringLatin}")
    }
  }

  Panel {
    Text(tr("Accommodation", "Hébergement", "الإيواء والإقامة الجامعية"), fontWeight = FontWeight.Bold)
    val home = loaded.housing?.maxByOrNull { it.academicYearId }
    Text(
      when {
        loaded.housing == null -> failed
        home == null -> tr("No accommodation recorded", "Aucun hébergement enregistré", "لا توجد طلبات إيواء مسجلة")
        else -> (if (arabic) home.residenceStringArabic else home.residenceStringLatin) +
          home.assignedPavillion?.let { " • $it" }.orEmpty()
      },
    )
  }

  Debts()

  Panel {
    Text(tr("Quitus (clearance)", "Quitus", "تبرئة الذمة (Quitus)"), fontWeight = FontWeight.Bold)
    val state = loaded.discharge
    // Shows each flag exactly as the server sends it, or "—" when there is none.
    listOf(
      tr("Department", "Département", "القسم") to state?.departmentLevel,
      tr("Faculty library", "Bibliothèque de faculté", "مكتبة الكلية") to state?.facultyLevel,
      tr("Central library", "Bibliothèque centrale", "المكتبة المركزية") to state?.centralLibraryLevel,
      tr("Residence", "Résidence", "الإقامة الجامعية") to state?.residenceLevel,
      tr("Scholarship", "Bourse", "المنحة") to state?.scholarshipLevel,
    ).forEach { (name, value) ->
      Row {
        Text(name, modifier = Modifier.weight(1f))
        Text(
          when (value) {
            true -> "✓"
            false -> "✗"
            null -> "—"
          },
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

/** A module still owed. The field names come from how another client reads this answer. */
private class Debt(val name: String, val detail: String, val mark: Double?)

private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

private fun parseDebts(body: String, arabic: Boolean, fallbackName: String): List<Debt> {
  if (body.isBlank()) return emptyList()
  val items = Json.parseToJsonElement(body) as? JsonArray ?: throw Exception("unexpected answer")
  return items.filterIsInstance<JsonObject>().map { item ->
    fun inLanguage(key: String): String? {
      val first = item.text(key + if (arabic) "Ar" else "Fr")
      return first ?: item.text(key + if (arabic) "Fr" else "Ar")
    }
    Debt(
      name = inLanguage("mcLibelle") ?: item.text("libelle") ?: fallbackName,
      detail = listOfNotNull(item.text("anneeAcademiqueCode"), inLanguage("periodeLibelle")).joinToString(" • "),
      mark = (item.text("moyenne") ?: item.text("note"))?.toDoubleOrNull(),
    )
  }
}

@Composable
private fun Debts() {
  val useCase = koinInject<DischargeUseCase>()
  var result by remember { mutableStateOf<Result<String>?>(null) }
  LaunchedEffect(Unit) { result = withContext(Dispatchers.IO) { runCatching { useCase.getDebts() } } }
  val arabic = isArabic()
  val module = tr("Module", "Module", "مقياس")
  Panel {
    Text(tr("Academic debts", "Dettes", "الديون"), fontWeight = FontWeight.Bold)
    val loaded = result
    if (loaded == null) {
      LinearProgressIndicator(Modifier.fillMaxWidth())
      return@Panel
    }
    val debts = loaded.mapCatching { parseDebts(it, arabic, module) }
    val list = debts.getOrNull()
    when {
      list == null -> Text(
        tr("Could not be loaded", "Chargement impossible", "تعذر التحميل") +
          " (${debts.exceptionOrNull()?.message?.take(60)})",
      )
      list.isEmpty() -> Text(tr("No academic debts", "Aucune dette", "لا توجد ديون"))
      else -> list.forEach {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Column(Modifier.weight(1f)) {
            Text(it.name)
            if (it.detail.isNotEmpty()) {
              Text(
                it.detail,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          MarkBadge(it.mark)
        }
      }
    }
  }
}
