package ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import mehiz.abdallah.progres.domain.AppealOutcome
import mehiz.abdallah.progres.domain.AppealUseCase
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.preference.collectAsState
import presentation.BlurBehind
import utils.PlatformUtils
import utils.ToastLength
import kotlin.coroutines.cancellation.CancellationException

/** The appeal button of one mark, shown only while the university accepts appeals for it. */
@Composable
fun AppealAction(exam: Boolean, gradeId: Long, name: String, allowed: Boolean, from: LocalDateTime?, until: LocalDateTime?) {
  val preferences = koinInject<BasePreferences>()
  val sent by preferences.appealsSent.collectAsState()
  val key = (if (exam) "e" else "c") + gradeId
  if (key in sent.split(',')) {
    Chip(tr("Appeal sent", "Recours envoyé", "تم إرسال الطعن"), Amber)
    return
  }
  val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
  // a limit given as a bare day includes that whole day
  val ended = until != null && now.date > until.date
  if (!allowed || ended || from != null && now.date < from.date) return
  var open by remember { mutableStateOf(false) }
  Pill(tr("Appeal", "Recours", "طعن"), onClick = { open = true })
  if (open) {
    AppealDialog(
      exam,
      gradeId,
      name,
      onSent = { preferences.appealsSent.set((sent.split(',') + key).filter { it.isNotEmpty() }.joinToString(",")) },
      onClose = { open = false },
    )
  }
}

@Composable
private fun AppealDialog(exam: Boolean, gradeId: Long, name: String, onSent: () -> Unit, onClose: () -> Unit) {
  val useCase = koinInject<AppealUseCase>()
  val platformUtils = koinInject<PlatformUtils>()
  val scope = rememberCoroutineScope()
  var motif by remember { mutableStateOf(0) }
  var sending by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val done = tr("Appeal sent", "Recours envoyé", "تم إرسال الطعن")
  val closed = tr("Appeals are closed for this mark", "Les recours sont clos pour cette note", "انتهى أجل الطعن في هذه النقطة")
  val already = tr("An appeal was already filed", "Un recours a déjà été déposé", "تم تقديم طعن من قبل")
  val missing = tr("This mark was not found on the server", "Note introuvable sur le serveur", "لم نجد هذه النقطة على الخادم")
  val failed = tr("Not sent", "Non envoyé", "لم يتم الإرسال")

  BlurBehind()
  AlertDialog(
    onDismissRequest = { if (!sending) onClose() },
    title = { Text(tr("Appeal this mark?", "Contester cette note ?", "الطعن في هذه النقطة؟")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(name)
        listOf(
          tr("Marking error", "Erreur de correction", "خطأ في التصحيح"),
          tr("Missing mark", "Note manquante", "نقطة غير مسجلة"),
        ).forEachIndexed { i, label ->
          Row(
            Modifier.fillMaxWidth().selectable(selected = motif == i + 1, enabled = !sending) { motif = i + 1 },
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(motif == i + 1, null)
            Text("  $label")
          }
        }
        Text(
          tr(
            "This files an official appeal with your university. It can't be withdrawn from the app.",
            "Ceci dépose un recours officiel auprès de votre université. Il ne peut pas être retiré depuis l'application.",
            "سيتم تقديم طعن رسمي لدى جامعتك، ولا يمكن سحبه من التطبيق.",
          ),
          style = MaterialTheme.typography.labelMedium,
        )
        if (sending) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
      }
    },
    confirmButton = {
      TextButton(
        enabled = motif != 0 && !sending,
        onClick = {
          sending = true
          error = null
          scope.launch {
            try {
              when (withContext(Dispatchers.IO) { useCase.submit(exam, gradeId, motif) }) {
                AppealOutcome.SENT -> {
                  onSent()
                  platformUtils.toast(done, ToastLength.Long)
                  onClose()
                }
                AppealOutcome.ALREADY_SENT -> error = already
                AppealOutcome.CLOSED -> error = closed
                AppealOutcome.NOT_FOUND -> error = missing
              }
            } catch (e: CancellationException) {
              throw e
            } catch (e: Exception) {
              error = failed + ": " + (e.message ?: e.toString())
            }
            sending = false
          }
        },
      ) { Text(tr("Send appeal", "Envoyer", "إرسال الطعن")) }
    },
    dismissButton = {
      TextButton(enabled = !sending, onClick = onClose) { Text(tr("Cancel", "Annuler", "إلغاء")) }
    },
  )
}
