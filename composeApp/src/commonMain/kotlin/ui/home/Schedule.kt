package ui.home

import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import mehiz.abdallah.progres.domain.models.ExamScheduleModel
import mehiz.abdallah.progres.domain.models.SubjectScheduleModel
import utils.Reminder
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Where a timetable entry comes from: the university, the student, or the first corrected by the second. */
enum class Origin { OFFICIAL, EDITED, CUSTOM }

data class ClassItem(
  val key: String,
  val latin: String,
  val arabic: String,
  val day: DayOfWeek,
  val start: LocalTime?,
  val end: LocalTime?,
  val type: String,
  val room: String?,
  val origin: Origin,
  /** Kept through edits so that the absence count stays with the class. */
  val absenceKey: String = "${latin}_$type",
)

data class ExamItem(
  val key: String,
  val latin: String,
  val arabic: String,
  val date: LocalDate?,
  val start: LocalTime?,
  val room: String?,
  val origin: Origin,
)

fun List<SubjectScheduleModel>.toClassItems(): List<ClassItem> = mapNotNull {
  val day = it.day ?: return@mapNotNull null
  ClassItem(
    key = "c|${it.subjectStringLatin}|${it.ap}|${day.ordinal}|${it.hourlyRangeStart}",
    latin = it.subjectStringLatin,
    arabic = it.subjectStringArabic,
    day = day,
    start = it.hourlyRangeStart,
    end = it.hourlyRangeEnd,
    type = it.ap,
    room = it.locationDesignation,
    origin = Origin.OFFICIAL,
  )
}

fun List<ExamScheduleModel>.toExamItems(): List<ExamItem> {
  // When every exam carries the same date and time, the university has not set real dates yet.
  val placeholder = size > 2 && distinctBy { it.examDate to it.examStartHour }.size == 1
  return map {
    ExamItem(
      key = "e|${it.subjectStringLatin}|${it.sessionTypeLatin}",
      latin = it.subjectStringLatin.trim().trimEnd('-').trim(),
      arabic = it.subjectStringArabic.trim().trimEnd('-').trim(),
      date = if (placeholder) null else it.examDate,
      start = if (placeholder) null else it.examStartHour,
      room = null,
      origin = Origin.OFFICIAL,
    )
  }
}

/** The student's own changes, laid over whatever the university publishes. */
data class ScheduleEdits(
  val hidden: Set<String> = emptySet(),
  val classes: List<ClassItem> = emptyList(),
  val exams: List<ExamItem> = emptyList(),
) {
  fun applyToClasses(official: List<ClassItem>): List<ClassItem> {
    val mine = classes.associateBy { it.key }
    val officialKeys = official.map { it.key }.toSet()
    return official.filter { it.key !in hidden }.map { mine[it.key] ?: it } +
      classes.filter { it.key !in officialKeys }
  }

  fun applyToExams(official: List<ExamItem>): List<ExamItem> {
    val mine = exams.associateBy { it.key }
    val officialKeys = official.map { it.key }.toSet()
    return (official.filter { it.key !in hidden }.map { mine[it.key] ?: it } + exams.filter { it.key !in officialKeys })
      .sortedWith(compareBy<ExamItem> { it.date == null }.thenBy { it.date }.thenBy { it.start })
  }

  fun save(item: ClassItem) = copy(classes = classes.filter { it.key != item.key } + item)

  fun save(item: ExamItem) = copy(exams = exams.filter { it.key != item.key } + item)

  /** Deletes an added entry, or hides an official one. */
  fun remove(key: String, origin: Origin) = copy(
    hidden = if (origin == Origin.CUSTOM) hidden else hidden + key,
    classes = classes.filter { it.key != key },
    exams = exams.filter { it.key != key },
  )

  fun restore(key: String) = copy(
    hidden = hidden - key,
    classes = classes.filter { it.key != key },
    exams = exams.filter { it.key != key },
  )

  fun encode(): String = buildJsonObject {
    put("hidden", buildJsonArray { hidden.forEach { add(JsonPrimitive(it)) } })
    put("classes", buildJsonArray { classes.forEach { add(it.json()) } })
    put("exams", buildJsonArray { exams.forEach { add(it.json()) } })
  }.toString()

  companion object {
    fun decode(text: String): ScheduleEdits = runCatching {
      val root = Json.parseToJsonElement(text) as JsonObject
      ScheduleEdits(
        hidden = (root["hidden"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.toSet(),
        classes = (root["classes"] as? JsonArray).orEmpty().mapNotNull { classFrom(it as? JsonObject) },
        exams = (root["exams"] as? JsonArray).orEmpty().mapNotNull { examFrom(it as? JsonObject) },
      )
    }.getOrDefault(ScheduleEdits())
  }
}

fun newKey(): String = "x${Clock.System.now().toEpochMilliseconds()}"

private fun JsonObject.text(name: String) = (get(name) as? JsonPrimitive)?.contentOrNull

private fun time(text: String?) = text?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

private fun ClassItem.json() = buildJsonObject {
  put("key", key)
  put("latin", latin)
  put("arabic", arabic)
  put("day", day.ordinal)
  put("start", start?.toString())
  put("end", end?.toString())
  put("type", type)
  put("room", room)
  put("origin", origin.name)
  put("absence", absenceKey)
}

private fun ExamItem.json() = buildJsonObject {
  put("key", key)
  put("latin", latin)
  put("arabic", arabic)
  put("date", date?.toString())
  put("start", start?.toString())
  put("room", room)
  put("origin", origin.name)
}

private fun classFrom(o: JsonObject?): ClassItem? = runCatching {
  requireNotNull(o)
  val latin = o.text("latin")!!.take(120)
  val type = o.text("type").orEmpty().take(30)
  ClassItem(
    key = o.text("key")!!,
    latin = latin,
    arabic = (o.text("arabic") ?: latin).take(120),
    day = DayOfWeek.entries[o.text("day")!!.toInt()],
    start = time(o.text("start")),
    end = time(o.text("end")),
    type = type,
    room = o.text("room")?.take(60),
    origin = o.text("origin")?.let { Origin.valueOf(it) } ?: Origin.CUSTOM,
    absenceKey = o.text("absence") ?: "${latin}_$type",
  )
}.getOrNull()

private fun examFrom(o: JsonObject?): ExamItem? = runCatching {
  requireNotNull(o)
  val latin = o.text("latin")!!.take(120)
  ExamItem(
    key = o.text("key")!!,
    latin = latin,
    arabic = (o.text("arabic") ?: latin).take(120),
    date = o.text("date")?.let { LocalDate.parse(it) },
    start = time(o.text("start")),
    room = o.text("room")?.take(60),
    origin = o.text("origin")?.let { Origin.valueOf(it) } ?: Origin.CUSTOM,
  )
}.getOrNull()

private const val CLASSES_PREFIX = "PROGRES-CLASSES-V1:"
private const val EXAMS_PREFIX = "PROGRES-EXAMS-V1:"
private val CODE = Regex("PROGRES-(CLASSES|EXAMS)-V1:([A-Za-z0-9_-]+)")
private val TIME = Regex("([01]\\d|2[0-3]):[0-5]\\d")
private val DATE = Regex("\\d{4}-\\d{2}-\\d{2}")
private const val MAX_CLASSES = 60
private const val MAX_EXAMS = 40
private const val MAX_CODE = 60_000

@OptIn(ExperimentalEncodingApi::class)
private val shareBase64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

@OptIn(ExperimentalEncodingApi::class)
private fun code(prefix: String, items: List<JsonObject>): String {
  val body = buildJsonObject { put("items", JsonArray(items)) }.toString()
  return prefix + shareBase64.encode(body.encodeToByteArray())
}

/** The class timetable as a short text a classmate can paste into their app. */
fun classesCode(classes: List<ClassItem>) = code(
  CLASSES_PREFIX,
  classes.take(MAX_CLASSES).map {
    buildJsonObject {
      put("title", it.latin.trim().take(80))
      put("ar", it.arabic.trim().take(80))
      put("day", it.day.ordinal)
      it.start?.let { time -> put("start", time.hhmm()) }
      it.end?.let { time -> put("end", time.hhmm()) }
      put("type", it.type.take(20))
      it.room?.let { room -> put("room", room.take(40)) }
    }
  },
)

/** The exam dates in the same form. Exams without a date are left out. */
fun examsCode(exams: List<ExamItem>) = code(
  EXAMS_PREFIX,
  exams.filter { it.date != null }.take(MAX_EXAMS).map {
    buildJsonObject {
      put("title", it.latin.trim().take(80))
      put("ar", it.arabic.trim().take(80))
      put("date", it.date.toString())
      it.start?.let { time -> put("start", time.hhmm()) }
      it.room?.let { room -> put("room", room.take(40)) }
    }
  },
)

private fun LocalTime.hhmm() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

private fun JsonObject.label(name: String, max: Int) = text(name)?.trim()?.take(max)?.ifEmpty { null }

/** An absent time is fine, a badly written one is not. */
private fun JsonObject.clock(name: String): LocalTime? = text(name)?.let {
  require(TIME.matches(it))
  LocalTime.parse(it)
}

/** What a pasted code holds: either classes or exams. */
data class Shared(val classes: List<ClassItem> = emptyList(), val exams: List<ExamItem> = emptyList())

/** Finds a code inside a pasted message. One bad entry rejects the whole code. */
@OptIn(ExperimentalEncodingApi::class)
fun readShareCode(text: String): Shared? = runCatching {
  val match = CODE.find(text.take(MAX_CODE))!!
  val root = Json.parseToJsonElement(shareBase64.decode(match.groupValues[2]).decodeToString()) as JsonObject
  val items = (root["items"] as JsonArray).map { it as JsonObject }
  val stamp = newKey()
  if (match.groupValues[1] == "CLASSES") {
    require(items.size in 1..MAX_CLASSES)
    Shared(
      classes = items.mapIndexed { i, o ->
        val title = requireNotNull(o.label("title", 80))
        val day = o.text("day")!!.toInt()
        require(day in 0..6)
        val start = o.clock("start")
        val type = o.label("type", 20).orEmpty()
        ClassItem(
          key = "$stamp-c$i",
          latin = title,
          arabic = o.label("ar", 80) ?: title,
          day = DayOfWeek.entries[day],
          start = start,
          end = o.clock("end")?.takeIf { start != null && it > start },
          type = type,
          room = o.label("room", 40),
          origin = Origin.CUSTOM,
        )
      },
    )
  } else {
    require(items.size in 1..MAX_EXAMS)
    Shared(
      exams = items.mapIndexed { i, o ->
        val title = requireNotNull(o.label("title", 80))
        val date = o.text("date")!!
        require(DATE.matches(date))
        ExamItem(
          key = "$stamp-e$i",
          latin = title,
          arabic = o.label("ar", 80) ?: title,
          date = LocalDate.parse(date),
          start = o.clock("start"),
          room = o.label("room", 40),
          origin = Origin.CUSTOM,
        )
      },
    )
  }
}.getOrNull()

private fun ClassItem.identity() = "${day.ordinal}|$start|${latin.trim().lowercase()}"

private fun ExamItem.identity() = "$date|$start|${latin.trim().lowercase()}"

/** The entries of a code that are not already in the timetable, each once. */
fun Shared.without(classes: List<ClassItem>, exams: List<ExamItem>): Shared {
  val knownClasses = classes.map { it.identity() }.toSet()
  val knownExams = exams.map { it.identity() }.toSet()
  return Shared(
    this.classes.distinctBy { it.identity() }.filter { it.identity() !in knownClasses },
    this.exams.distinctBy { it.identity() }.filter { it.identity() !in knownExams },
  )
}

/** Classes: 15 minutes ahead, for two weeks. Exams: the evening before and two hours ahead. */
fun reminders(
  classes: List<ClassItem>,
  exams: List<ExamItem>,
  arabic: Boolean,
  withClasses: Boolean,
  withExams: Boolean,
  classTitle: String,
  examTomorrow: String,
  examToday: String,
): List<Reminder> {
  val zone = TimeZone.currentSystemDefault()
  val now = Clock.System.now()
  val today = now.toLocalDateTime(zone).date
  fun millis(date: LocalDate, time: LocalTime) = LocalDateTime(date, time).toInstant(zone).toEpochMilliseconds()
  val list = mutableListOf<Reminder>()
  if (withClasses) {
    (0..13).forEach { offset ->
      val date = today.plus(offset, DateTimeUnit.DAY)
      classes.filter { it.day == date.dayOfWeek }.forEach {
        val start = it.start ?: return@forEach
        val detail = listOfNotNull(start.toString(), it.type.ifBlank { null }, it.room).joinToString(" • ")
        list += Reminder(
          millis(date, start) - 15 * 60_000,
          classTitle,
          (if (arabic) it.arabic else it.latin) + " • " + detail,
        )
      }
    }
  }
  if (withExams) {
    exams.forEach {
      val date = it.date ?: return@forEach
      val name = (if (arabic) it.arabic else it.latin) +
        listOfNotNull(it.start?.toString(), it.room).joinToString(" • ", prefix = " • ").removeSuffix(" • ")
      list += Reminder(millis(date.minus(1, DateTimeUnit.DAY), LocalTime(18, 0)), examTomorrow, name)
      val morning = it.start?.let { start -> millis(date, start) - 2 * 3_600_000 } ?: millis(date, LocalTime(7, 0))
      list += Reminder(morning, examToday, name)
    }
  }
  return list.filter { it.atMillis > now.toEpochMilliseconds() }.sortedBy { it.atMillis }.take(80)
}
