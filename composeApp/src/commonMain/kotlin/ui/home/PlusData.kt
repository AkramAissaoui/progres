package ui.home

import presentation.LocalUiLang
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.compose.stringResource
import mehiz.abdallah.progres.domain.AcademicPeriodUseCase
import mehiz.abdallah.progres.domain.CCGradeUseCase
import mehiz.abdallah.progres.domain.ExamGradeUseCase
import mehiz.abdallah.progres.domain.ExamScheduleUseCase
import mehiz.abdallah.progres.domain.SubjectScheduleUseCase
import mehiz.abdallah.progres.domain.SubjectUseCase
import mehiz.abdallah.progres.domain.TranscriptUseCase
import mehiz.abdallah.progres.domain.models.CCGradeModel
import mehiz.abdallah.progres.domain.models.ExamGradeModel
import mehiz.abdallah.progres.domain.models.SubjectModel
import mehiz.abdallah.progres.i18n.MR
import kotlin.math.roundToInt

/** Picks the text for the current app language. */
@Composable
fun tr(en: String, fr: String, ar: String): String {
  LocalUiLang.current // read so the text changes the moment the language does
  return when (stringResource(MR.strings.ui_lang)) {
    "fr" -> fr
    "ar" -> ar
    else -> en
  }
}

@Composable
fun isArabic(): Boolean {
  LocalUiLang.current
  return stringResource(MR.strings.ui_lang) == "ar"
}

fun Double.mark(): String {
  val cents = (this * 100).roundToInt()
  return "${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"
}

private fun String.key() = trim().lowercase()

data class PlusData(
  val exams: List<ExamGradeModel> = emptyList(),
  val cc: List<CCGradeModel> = emptyList(),
  val subjects: List<SubjectModel> = emptyList(),
  val classes: List<ClassItem> = emptyList(),
  val examDates: List<ExamItem> = emptyList(),
  val failed: Boolean = false,
  /** Average of the most recent published transcript. */
  val officialAverage: Double? = null,
) {
  val publishedMarks = exams.count { it.grade != null } + cc.count { it.grade != null }
  val expectedMarks = exams.size + cc.size

  fun withEdits(edits: ScheduleEdits) =
    copy(classes = edits.applyToClasses(classes), examDates = edits.applyToExams(examDates))
}

class PlusSources(
  private val periods: AcademicPeriodUseCase,
  private val exams: ExamGradeUseCase,
  private val cc: CCGradeUseCase,
  private val subjects: SubjectUseCase,
  private val classes: SubjectScheduleUseCase,
  private val examDates: ExamScheduleUseCase,
  private val transcripts: TranscriptUseCase,
  private val log: NotificationLog,
) {
  /** Loads the current semester. A source that fails leaves its list empty. */
  suspend fun load(refresh: Boolean): PlusData {
    var failed = false
    suspend fun <T> attempt(block: suspend () -> List<T>): List<T> = try {
      block()
    } catch (e: Exception) {
      e.printStackTrace()
      failed = true
      emptyList()
    }

    attempt { periods.getAcademicPeriods(refresh, refresh) }
    return coroutineScope {
      val examsLoad = async { attempt { exams.getExamGrades(refresh, false) } }
      val ccLoad = async { attempt { cc.getAllCCGrades(refresh) } }
      val subjectsLoad = async { attempt { subjects.getAllSubjects(refresh, false) } }
      val classesLoad = async { attempt { classes.getAllSubjectsSchedule(refresh, false) } }
      val datesLoad = async { attempt { examDates.getExamSchedules(refresh, false) } }
      val transcriptsLoad = async {
        // no published transcript is normal, so a failure here is not reported
        runCatching { transcripts.getAllTranscripts(refresh, false) }.getOrDefault(emptyList())
      }
      val allExams = examsLoad.await()
      val allTranscripts = transcriptsLoad.await()
      // The newest semester that has exam entries.
      val current = allExams.maxByOrNull { it.period.id }?.period
      val allCC = ccLoad.await()
      val allSubjects = subjectsLoad.await()
      val allClasses = classesLoad.await()
      val allDates = datesLoad.await()
      log.exams(allExams)
      log.cc(allCC)
      log.transcripts(allTranscripts)

      val semesterClasses = allClasses.filter { it.period?.id == current?.id }
      PlusData(
        exams = allExams.filter { it.period.id == current?.id },
        cc = allCC.filter { it.period.id == current?.id },
        subjects = allSubjects.filter { it.period.id == current?.id },
        classes = semesterClasses.ifEmpty {
          allClasses.filter { it.period?.academicYearId == current?.academicYearId }
        }.toClassItems(),
        examDates = allDates.filter { it.period.id == current?.id }.sortedBy { it.examDate }.toExamItems(),
        officialAverage = allTranscripts.filter { it.average != null }.maxByOrNull { it.period.id }?.average,
        failed = failed,
      )
    }
  }
}

data class SimModule(
  val latin: String,
  val arabic: String,
  val coefficient: String,
  val exam: String,
  val cc: String,
  /** Share of the exam in the module mark, as published by the university. */
  val autoExamShare: Double,
  val manualExamShare: Double? = null,
) {
  val examShare get() = manualExamShare ?: autoExamShare

  val average: Double?
    get() {
      val e = exam.toMark()
      val c = cc.toMark()
      return when {
        examShare >= 1.0 -> e
        e == null || c == null -> null
        else -> e * examShare + c * (1 - examShare)
      }
    }
}

/** Keeps typed estimates while the app is open. A published official mark always replaces them. */
object SimulatorStore {
  var modules: List<SimModule> = emptyList()

  fun merge(official: List<SimModule>): List<SimModule> {
    val old = modules.associateBy { it.latin }
    val merged = official.map { fresh ->
      val previous = old[fresh.latin] ?: return@map fresh
      fresh.copy(
        exam = fresh.exam.ifEmpty { previous.exam },
        cc = fresh.cc.ifEmpty { previous.cc },
        manualExamShare = previous.manualExamShare,
      )
    }
    modules = merged + modules.filter { it.latin.isEmpty() }
    return modules
  }
}

fun String.toMark(): Double? = replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..20.0 }

fun List<SimModule>.generalAverage(): Double? {
  if (isEmpty() || any { it.average == null }) return null
  val total = sumOf { it.coefficient.replace(',', '.').toDoubleOrNull() ?: 0.0 }
  if (total <= 0) return null
  return sumOf { it.average!! * (it.coefficient.replace(',', '.').toDoubleOrNull() ?: 0.0) } / total
}

fun PlusData.simModules(): List<SimModule> = exams.groupBy { it.subjectLabelLatin.key() }.map { (key, rows) ->
  val first = rows.first()
  val continuous = cc.filter { it.subjectStringLatin.key() == key }
  val subject = subjects.firstOrNull { it.subjectStringLatin.key() == key }
  val total = subject?.let { it.subjectExamCoefficient + it.subjectCCCoefficient + it.subjectCICoefficient } ?: 0.0
  SimModule(
    latin = first.subjectLabelLatin,
    arabic = first.subjectLabelArabic,
    coefficient = first.coefficent.mark().removeSuffix(".00"),
    exam = rows.mapNotNull { it.grade }.maxOrNull()?.mark().orEmpty(),
    cc = continuous.mapNotNull { it.grade }.takeIf { it.isNotEmpty() }?.average()?.mark().orEmpty(),
    autoExamShare = when {
      subject != null && total > 0 -> subject.subjectExamCoefficient / total
      continuous.isEmpty() -> 1.0
      else -> 0.6
    },
  )
}
