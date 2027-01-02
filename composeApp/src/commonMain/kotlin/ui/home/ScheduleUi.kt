package ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.datetime.Clock
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import mehiz.abdallah.progres.domain.algerianSortedDayOfWeek
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.preference.collectAsState
import presentation.BlurBehind
import utils.ImageSection
import utils.PlatformUtils

private fun LocalTime.short() = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

/** The entry being added or changed. */
private data class Editing(val exam: Boolean, val item: ClassItem? = null, val examItem: ExamItem? = null)

@Composable
fun Timetable(data: PlusData, onFetch: () -> Unit) {
  var kind by rememberSaveable { mutableStateOf(0) }
  val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
  val today = now.date
  var day by rememberSaveable { mutableStateOf(today.dayOfWeek.ordinal) }
  val arabic = isArabic()
  val preferences = koinInject<BasePreferences>()
  val stored by preferences.scheduleEdits.collectAsState()
  val edits = remember(stored) { ScheduleEdits.decode(stored) }
  fun change(new: ScheduleEdits) = preferences.scheduleEdits.set(new.encode())
  var editing by remember { mutableStateOf<Editing?>(null) }

  ChoicePills(listOf(tr("Classes", "Séances", "الحصص"), tr("Exams", "Examens", "الامتحانات")), kind, { kind = it })
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(onClick = { editing = Editing(exam = kind == 1) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
      Text(
        if (kind == 0) {
          tr("Add class", "Ajouter un cours", "إضافة حصة")
        } else {
          tr("Add exam", "Ajouter un examen", "إضافة امتحان")
        },
      )
    }
    OutlinedButton(onClick = onFetch, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
      Text(tr("Fetch official", "Actualiser", "جلب الرسمي"))
    }
  }

  if (kind == 1) {
    if (data.examDates.isEmpty()) Panel { Text(tr("No exams yet. Add your own.", "Aucun examen. Ajoutez les vôtres.", "لا توجد امتحانات. أضف امتحاناتك.")) }
    data.examDates.forEach { exam ->
      Panel(onClick = { editing = Editing(exam = true, examItem = exam) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (arabic) exam.arabic else exam.latin, fontWeight = FontWeight.Bold)
            Text(
              exam.date?.let { listOfNotNull(it.toString(), exam.start?.short(), exam.room).joinToString(" • ") }
                ?: tr("Date not published. Tap to set it.", "Date non publiée. Touchez pour la fixer.", "التاريخ غير منشور. المس لتحديده."),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OriginChip(exam.origin)
          }
          exam.date?.let {
            val days = today.daysUntil(it)
            when {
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
    }
  } else {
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
    val list = data.classes.filter { it.day.ordinal == day }.sortedBy { it.start }
    if (list.isEmpty()) Panel { Text(tr("No classes this day", "Aucune séance ce jour", "لا توجد حصص هذا اليوم")) }
    val isToday = day == today.dayOfWeek.ordinal
    val next = if (isToday) list.firstOrNull { it.start?.let { start -> start > now.time } == true } else null
    list.forEach { item ->
      val start = item.start
      val end = item.end
      val running = isToday && start != null && end != null && now.time >= start && now.time < end
      ClassCard(item, arabic, running, item == next) { editing = Editing(exam = false, item = item) }
    }
  }

  val hidden = edits.hidden
  if (hidden.isNotEmpty()) {
    Panel(onClick = { change(edits.copy(hidden = emptySet())) }) {
      Text(tr("Show the ${hidden.size} hidden again", "Réafficher les ${hidden.size} masqués", "إظهار المخفية (${hidden.size})"))
    }
  }
  ScheduleTools(data, kind == 1, edits, ::change)
  Reminders()

  editing?.let { current ->
    EditorSheet(
      current,
      defaultDay = DayOfWeek.entries[day],
      onClose = { editing = null },
      onSaveClass = {
        change(edits.save(it))
        day = it.day.ordinal
      },
      onSaveExam = { change(edits.save(it)) },
      onRemove = { key, origin -> change(edits.remove(key, origin)) },
      onRestore = { change(edits.restore(it)) },
    )
  }
}

@Composable
private fun OriginChip(origin: Origin) {
  when (origin) {
    Origin.OFFICIAL -> {}
    Origin.EDITED -> Chip(tr("Edited", "Modifié", "معدلة"), Amber)
    Origin.CUSTOM -> Chip(tr("Added by you", "Ajouté par vous", "مخصصة"), MaterialTheme.colorScheme.primary)
  }
}

@Composable
private fun ClassCard(item: ClassItem, arabic: Boolean, running: Boolean, next: Boolean, onEdit: () -> Unit) {
  val preferences = koinInject<BasePreferences>()
  val preference = preferences.absences(item.absenceKey)
  val absences by preference.collectAsState()
  Panel(onClick = onEdit) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(item.start?.short() ?: "—", fontWeight = FontWeight.Bold)
        item.end?.let {
          Text(it.short(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (running) Chip(tr("Now", "En cours", "الآن"), passColor())
        if (next) Chip(tr("Next", "Prochaine", "التالية"), MaterialTheme.colorScheme.primary)
        Text(if (arabic) item.arabic else item.latin, fontWeight = FontWeight.Bold)
        Text(
          listOfNotNull(item.type.ifBlank { null }, item.room).joinToString(" • "),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OriginChip(item.origin)
        // Counted by hand: each tap adds one, and after 3 it goes back to 0.
        Pill(
          "●".repeat(absences) + "○".repeat(3 - absences) + "  " + tr("Absences", "Absences", "الغياب") + " $absences/3",
          onClick = { preference.set((absences + 1) % 4) },
        )
      }
    }
  }
}

@Composable
private fun ScheduleTools(data: PlusData, exams: Boolean, edits: ScheduleEdits, change: (ScheduleEdits) -> Unit) {
  val platformUtils = koinInject<PlatformUtils>()
  var importing by remember { mutableStateOf(false) }
  val arabic = isArabic()
  val empty = data.classes.isEmpty() && data.examDates.isEmpty()
  val nothing = tr("Your timetable is empty", "Votre emploi du temps est vide", "جدولك فارغ")
  val message = tr(
    "My timetable. Copy this whole message, then tap Import in the app.",
    "Mon emploi du temps. Copiez tout ce message puis touchez Importer dans l'application.",
    "جدولي. انسخ الرسالة كاملة ثم اضغط استيراد في التطبيق.",
  )
  // Classes or exams, whichever list is open.
  val shareable = if (exams) data.examDates.any { it.date != null } else data.classes.isNotEmpty()
  val shareText = { message + "\n\n" + if (exams) examsCode(data.examDates) else classesCode(data.classes) }
  val copied = tr("Copied", "Copié", "تم النسخ")
  val imageTitle = tr("Timetable", "Emploi du temps", "جدول الحصص")
  val examsTitle = tr("Exams", "Examens", "الامتحانات")
  val dayNames = algerianSortedDayOfWeek.associateWith { dayName(it) }

  SectionTitle(tr("Share and save", "Partager et enregistrer", "المشاركة والحفظ"))
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(
      onClick = { if (shareable) platformUtils.shareText(shareText()) else platformUtils.toast(nothing) },
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.weight(1f),
    ) { Text(tr("Share code", "Partager le code", "مشاركة الرمز"), maxLines = 1) }
    OutlinedButton(
      onClick = {
        if (shareable) {
          platformUtils.copyTextToClipboard(shareText())
          platformUtils.toast(copied)
        } else {
          platformUtils.toast(nothing)
        }
      },
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.weight(1f),
    ) { Text(tr("Copy code", "Copier le code", "نسخ الرمز"), maxLines = 1) }
  }
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton(onClick = { importing = true }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
      Text(tr("Import", "Importer", "استيراد"), maxLines = 1)
    }
    OutlinedButton(
      onClick = {
        if (empty) {
          platformUtils.toast(nothing)
        } else {
          val days = dayNames.mapNotNull { (day, name) ->
            val rows = data.classes.filter { it.day == day }.sortedBy { it.start }.map {
              listOfNotNull(it.start?.short(), if (arabic) it.arabic else it.latin).joinToString("  ") to
                listOfNotNull(it.type.ifBlank { null }, it.room).joinToString(" • ")
            }
            if (rows.isEmpty()) null else ImageSection(name, rows)
          }
          val exams = data.examDates.filter { it.date != null }.map {
            (if (arabic) it.arabic else it.latin) to listOfNotNull(it.date.toString(), it.start?.short(), it.room).joinToString(" • ")
          }
          val sections = if (days.isEmpty()) listOf(ImageSection(examsTitle, exams)) else days
          platformUtils.shareTimetableImage(imageTitle, sections, arabic)
        }
      },
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.weight(1f),
    ) { Text(tr("Image", "Image", "صورة"), maxLines = 1) }
  }

  if (importing) ImportDialog(edits, data, change) { importing = false }
}

@Composable
private fun ImportDialog(edits: ScheduleEdits, data: PlusData, change: (ScheduleEdits) -> Unit, onClose: () -> Unit) {
  var text by remember { mutableStateOf("") }
  val clipboard = LocalClipboardManager.current
  val read = remember(text) { readShareCode(text) }
  val fresh = read?.without(data.classes, data.examDates)
  BlurBehind()
  AlertDialog(
    onDismissRequest = onClose,
    title = { Text(tr("Import a timetable", "Importer un emploi du temps", "استيراد جدول")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          text,
          { text = it },
          label = { Text(tr("Paste the message", "Collez le message", "الصق الرسالة")) },
          maxLines = 4,
          modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = { text = clipboard.getText()?.text.orEmpty() }) { Text(tr("Paste", "Coller", "لصق")) }
        when {
          read != null && fresh != null -> Text(
            tr(
              "Found ${read.classes.size} classes and ${read.exams.size} exams, " +
                "${fresh.classes.size + fresh.exams.size} new",
              "${read.classes.size} cours et ${read.exams.size} examens trouvés, " +
                "dont ${fresh.classes.size + fresh.exams.size} nouveaux",
              "وجدنا ${read.classes.size} حصص و ${read.exams.size} امتحانات، " +
                "الجديد منها ${fresh.classes.size + fresh.exams.size}",
            ),
          )
          text.isNotBlank() -> Text(tr("No timetable in this text", "Aucun emploi du temps dans ce texte", "لا يوجد جدول في هذا النص"))
        }
      }
    },
    confirmButton = {
      // Replace hides what is shown now, so it can be brought back.
      TextButton(
        enabled = read != null,
        onClick = {
          read?.let {
            var new = edits
            if (it.classes.isNotEmpty()) data.classes.forEach { old -> new = new.remove(old.key, old.origin) }
            if (it.exams.isNotEmpty()) data.examDates.forEach { old -> new = new.remove(old.key, old.origin) }
            val added = it.without(emptyList(), emptyList())
            change(new.copy(classes = new.classes + added.classes, exams = new.exams + added.exams))
          }
          onClose()
        },
      ) { Text(tr("Replace mine", "Remplacer", "استبدال جدولي")) }
    },
    dismissButton = {
      TextButton(
        enabled = fresh != null && fresh.classes.size + fresh.exams.size > 0,
        onClick = {
          fresh?.let { change(edits.copy(classes = edits.classes + it.classes, exams = edits.exams + it.exams)) }
          onClose()
        },
      ) { Text(tr("Add to mine", "Ajouter", "إضافة إلى جدولي")) }
    },
  )
}

@Composable
private fun Reminders() {
  val preferences = koinInject<BasePreferences>()
  val platformUtils = koinInject<PlatformUtils>()
  val classes by preferences.classReminders.collectAsState()
  val exams by preferences.examReminders.collectAsState()
  fun toggle(preference: preferences.preference.Preference<Boolean>, value: Boolean) {
    preference.set(value)
    if (value && !platformUtils.notificationsEnabled()) platformUtils.openNotificationSettings()
  }
  Panel {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(tr("Class reminders", "Rappels de cours", "تذكير بالحصص"), fontWeight = FontWeight.Bold)
        Text(tr("15 minutes before", "15 minutes avant", "قبل 15 دقيقة"), style = MaterialTheme.typography.labelMedium)
      }
      Switch(classes, { toggle(preferences.classReminders, it) })
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(tr("Exam reminders", "Rappels d'examens", "تذكير بالامتحانات"), fontWeight = FontWeight.Bold)
        Text(
          tr("The evening before and 2 hours ahead", "La veille au soir et 2 h avant", "مساء اليوم السابق وقبل ساعتين"),
          style = MaterialTheme.typography.labelMedium,
        )
      }
      Switch(exams, { toggle(preferences.examReminders, it) })
    }
  }
}

private enum class Picker { NONE, DATE, START, END }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorSheet(
  editing: Editing,
  defaultDay: DayOfWeek,
  onClose: () -> Unit,
  onSaveClass: (ClassItem) -> Unit,
  onSaveExam: (ExamItem) -> Unit,
  onRemove: (String, Origin) -> Unit,
  onRestore: (String) -> Unit,
) {
  val item = editing.item
  val exam = editing.examItem
  val arabic = isArabic()
  val oldName = item?.let { if (arabic) it.arabic else it.latin } ?: exam?.let { if (arabic) it.arabic else it.latin }.orEmpty()
  var name by remember { mutableStateOf(oldName) }
  var room by remember { mutableStateOf(item?.room ?: exam?.room.orEmpty()) }
  var type by remember { mutableStateOf(item?.type ?: "Cours") }
  var day by remember { mutableStateOf(item?.day ?: defaultDay) }
  var date by remember { mutableStateOf(exam?.date) }
  var start by remember { mutableStateOf(if (editing.exam) exam?.start else item?.start) }
  var end by remember { mutableStateOf(item?.end) }
  var picker by remember { mutableStateOf(Picker.NONE) }
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val origin = item?.origin ?: exam?.origin
  val key = item?.key ?: exam?.key
  val choose = tr("Choose", "Choisir", "اختر")

  BlurBehind(sheet)
  ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet) {
    Column(
      Modifier.verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        if (key == null) tr("New entry", "Nouvel élément", "إضافة") else tr("Edit", "Modifier", "تعديل"),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      OutlinedTextField(
        name,
        { name = it },
        label = { Text(tr("Module", "Module", "المقياس")) },
        modifier = Modifier.fillMaxWidth(),
      )
      if (editing.exam) {
        OutlinedButton(onClick = { picker = Picker.DATE }, modifier = Modifier.fillMaxWidth()) {
          Text(tr("Date", "Date", "التاريخ") + ": " + (date?.toString() ?: choose))
        }
      } else {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          algerianSortedDayOfWeek.forEach {
            Pill((if (it == day) "✓ " else "") + dayName(it), onClick = { day = it })
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("Cours", "TD", "TP").forEach {
            Pill((if (type.equals(it, ignoreCase = true)) "✓ " else "") + it, onClick = { type = it })
          }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { picker = Picker.START }, modifier = Modifier.weight(1f)) {
          Text(tr("Starts", "Début", "البداية") + ": " + (start?.short() ?: choose))
        }
        if (!editing.exam) {
          OutlinedButton(onClick = { picker = Picker.END }, modifier = Modifier.weight(1f)) {
            Text(tr("Ends", "Fin", "النهاية") + ": " + (end?.short() ?: choose))
          }
        }
      }
      OutlinedTextField(
        room,
        { room = it },
        label = { Text(tr("Room (optional)", "Salle (facultatif)", "القاعة (اختياري)")) },
        modifier = Modifier.fillMaxWidth(),
      )
      val complete = name.isNotBlank() && if (editing.exam) date != null else start != null
      Button(
        enabled = complete,
        onClick = {
          val newOrigin = if (origin == null || origin == Origin.CUSTOM) Origin.CUSTOM else Origin.EDITED
          // An untouched name keeps both spellings.
          val renamed = name.trim() != oldName
          if (editing.exam) {
            onSaveExam(
              ExamItem(
                key = key ?: newKey(),
                latin = if (renamed) name.trim() else exam!!.latin,
                arabic = if (renamed) name.trim() else exam!!.arabic,
                date = date,
                start = start,
                room = room.trim().ifEmpty { null },
                origin = newOrigin,
              ),
            )
          } else {
            val latin = if (renamed) name.trim() else item!!.latin
            onSaveClass(
              ClassItem(
                key = key ?: newKey(),
                latin = latin,
                arabic = if (renamed) name.trim() else item!!.arabic,
                day = day,
                start = start,
                end = end?.takeIf { e -> start?.let { e > it } == true },
                type = type,
                room = room.trim().ifEmpty { null },
                origin = newOrigin,
                absenceKey = item?.absenceKey ?: "${latin}_$type",
              ),
            )
          }
          onClose()
        },
        modifier = Modifier.fillMaxWidth(),
      ) { Text(tr("Save", "Enregistrer", "حفظ")) }
      if (key != null && origin != null) {
        if (origin == Origin.EDITED) {
          OutlinedButton(
            onClick = {
              onRestore(key)
              onClose()
            },
            modifier = Modifier.fillMaxWidth(),
          ) { Text(tr("Restore the official version", "Rétablir la version officielle", "استرجاع النسخة الرسمية")) }
        }
        TextButton(
          onClick = {
            onRemove(key, origin)
            onClose()
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            if (origin == Origin.CUSTOM) tr("Delete", "Supprimer", "حذف") else tr("Hide", "Masquer", "إخفاء"),
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }

  if (picker == Picker.DATE) {
    val state = rememberDatePickerState(date?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds())
    DatePickerDialog(
      onDismissRequest = { picker = Picker.NONE },
      confirmButton = {
        TextButton(
          onClick = {
            state.selectedDateMillis?.let {
              date = Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date
            }
            picker = Picker.NONE
          },
        ) { Text("OK") }
      },
    ) { DatePicker(state) }
  } else if (picker != Picker.NONE) {
    val current = (if (picker == Picker.START) start else end ?: start) ?: LocalTime(8, 0)
    val state = rememberTimePickerState(current.hour, current.minute, is24Hour = true)
    AlertDialog(
      onDismissRequest = { picker = Picker.NONE },
      confirmButton = {
        TextButton(
          onClick = {
            val chosen = LocalTime(state.hour, state.minute)
            if (picker == Picker.START) start = chosen else end = chosen
            picker = Picker.NONE
          },
        ) { Text("OK") }
      },
      text = { TimePicker(state) },
    )
  }
}
