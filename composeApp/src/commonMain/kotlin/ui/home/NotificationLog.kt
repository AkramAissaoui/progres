package ui.home

import kotlinx.datetime.Clock
import mehiz.abdallah.progres.domain.models.CCGradeModel
import mehiz.abdallah.progres.domain.models.ExamGradeModel
import mehiz.abdallah.progres.domain.models.TranscriptModel
import preferences.BasePreferences

enum class NoticeKind { EXAM, CC, TRANSCRIPT }

/** One published mark. [key] makes sure the same mark is only listed once. */
data class NoticeEntry(
  val key: String,
  val kind: NoticeKind,
  val latin: String,
  val arabic: String,
  val value: Double,
  /** When the app first saw it. 0 means it is known but not listed. */
  val time: Long = 0,
)

private const val MAX_ENTRIES = 400

/** The list behind the bell button, kept as one line of text per mark. */
class NotificationLog(private val preferences: BasePreferences) {

  fun exams(grades: List<ExamGradeModel>) = record(
    NoticeKind.EXAM,
    grades.mapNotNull {
      val grade = it.grade ?: return@mapNotNull null
      NoticeEntry("e:${it.id}:$grade", NoticeKind.EXAM, it.subjectLabelLatin, it.subjectLabelArabic, grade)
    },
  )

  fun cc(grades: List<CCGradeModel>) = record(
    NoticeKind.CC,
    grades.mapNotNull {
      val grade = it.grade ?: return@mapNotNull null
      val key = "c:${it.period.id}:${it.subjectStringLatin}:${it.ap}:$grade"
      NoticeEntry(key, NoticeKind.CC, "${it.subjectStringLatin} (${it.ap})", "${it.subjectStringArabic} (${it.ap})", grade)
    },
  )

  fun transcripts(list: List<TranscriptModel>) = record(
    NoticeKind.TRANSCRIPT,
    list.mapNotNull {
      val average = it.average ?: return@mapNotNull null
      val period = it.period
      NoticeEntry("t:${it.id}:$average", NoticeKind.TRANSCRIPT, period.periodStringLatin, period.periodStringArabic, average)
    },
  )

  private fun record(kind: NoticeKind, found: List<NoticeEntry>) {
    if (found.isEmpty()) return
    val old = parse(preferences.notificationLog.get())
    val known = old.map { it.key }.toSet()
    // The first time, marks that already exist are remembered without being announced as new.
    val first = old.none { it.kind == kind }
    val now = Clock.System.now().toEpochMilliseconds()
    val fresh = found.filter { it.key !in known }.map { it.copy(time = if (first) 0 else now) }
    if (fresh.isNotEmpty()) save((fresh + old).take(MAX_ENTRIES))
  }

  /** Empties the list while still remembering the marks, so they don't come back. */
  fun clear() = save(parse(preferences.notificationLog.get()).map { it.copy(time = 0) })

  private fun save(entries: List<NoticeEntry>) {
    preferences.notificationLog.set(
      entries.joinToString("\n") {
        listOf(it.key, it.kind.name, it.latin, it.arabic, it.value.toString(), it.time.toString())
          .joinToString("\t") { field -> field.replace('\t', ' ').replace('\n', ' ') }
      },
    )
  }

  companion object {
    fun parse(text: String): List<NoticeEntry> = text.split('\n').mapNotNull { line ->
      val parts = line.split('\t')
      if (parts.size != 6) return@mapNotNull null
      NoticeEntry(
        key = parts[0],
        kind = NoticeKind.entries.firstOrNull { it.name == parts[1] } ?: return@mapNotNull null,
        latin = parts[2],
        arabic = parts[3],
        value = parts[4].toDoubleOrNull() ?: return@mapNotNull null,
        time = parts[5].toLongOrNull() ?: 0,
      )
    }
  }
}
