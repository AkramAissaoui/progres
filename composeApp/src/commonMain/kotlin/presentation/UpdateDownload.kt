package presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.compose.koinInject
import ui.home.tr
import utils.PlatformUtils
import kotlin.math.roundToInt

/** Number of speed readings kept for the graph, one every half second. */
const val SPEED_SAMPLES = 40

sealed interface UpdateState {
  data object Idle : UpdateState
  data class Downloading(
    val received: Long = 0,
    val total: Long = 0,
    val bytesPerSecond: Long = 0,
    val speeds: List<Long> = emptyList(),
    val notificationsBlocked: Boolean = false,
  ) : UpdateState {
    val fraction: Float get() = if (total > 0) (received.toFloat() / total).coerceIn(0f, 1f) else 0f
    val percent: Int get() = (fraction * 100).toInt()
  }
  data object Ready : UpdateState
  data object Failed : UpdateState
}

/** Shared between the screens and whatever is doing the download. */
object UpdateDownload {
  val state = MutableStateFlow<UpdateState>(UpdateState.Idle)
  val sheetOpen = MutableStateFlow(false)
}

private fun Long.megabytes(): String {
  val tenths = (this * 10.0 / (1024 * 1024)).roundToInt()
  return "${tenths / 10}.${tenths % 10}"
}

private fun Long.speed(): String =
  if (this >= 1024 * 1024) "${megabytes()} MB/s" else "${this / 1024} KB/s"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheetHost() {
  val open by UpdateDownload.sheetOpen.collectAsState()
  if (!open) return
  val state by UpdateDownload.state.collectAsState()
  val platformUtils = koinInject<PlatformUtils>()
  val close = { UpdateDownload.sheetOpen.value = false }
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  BlurBehind(sheet)
  ModalBottomSheet(
    onDismissRequest = close,
    sheetState = sheet,
  ) {
    Column(
      Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        when (state) {
          is UpdateState.Downloading -> tr("Downloading the update", "Téléchargement de la mise à jour", "جارٍ تنزيل التحديث")
          UpdateState.Ready -> tr("Ready to install", "Prête à installer", "جاهز للتثبيت")
          UpdateState.Failed -> tr("The download stopped", "Le téléchargement s'est arrêté", "توقف التنزيل")
          UpdateState.Idle -> tr("Update available", "Mise à jour disponible", "يتوفر تحديث")
        },
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      when (val current = state) {
        is UpdateState.Downloading -> {
          Downloading(current)
          Button(onClick = close, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Continue in the background", "Continuer en arrière-plan", "المتابعة في الخلفية"))
          }
          TextButton(
            onClick = {
              platformUtils.cancelUpdate()
              close()
            },
            modifier = Modifier.align(Alignment.CenterHorizontally),
          ) {
            Text(tr("Cancel download", "Annuler le téléchargement", "إلغاء التنزيل"), color = MaterialTheme.colorScheme.error)
          }
        }
        UpdateState.Ready -> {
          Text(
            tr(
              "The new version is on your phone. Android will ask you to confirm.",
              "La nouvelle version est sur votre téléphone. Android vous demandera de confirmer.",
              "النسخة الجديدة على هاتفك. سيطلب منك أندرويد التأكيد.",
            ),
          )
          Button(onClick = { platformUtils.openUpdateInstaller() }, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Install", "Installer", "تثبيت"))
          }
        }
        UpdateState.Failed -> {
          Text(
            tr(
              "Check your connection, then try again.",
              "Vérifiez votre connexion, puis réessayez.",
              "تحقق من اتصالك ثم أعد المحاولة.",
            ),
          )
          Button(onClick = { platformUtils.installLatestUpdate() }, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Try again", "Réessayer", "إعادة المحاولة"))
          }
        }
        UpdateState.Idle -> Button(
          onClick = { platformUtils.installLatestUpdate() },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(tr("Download", "Télécharger", "تنزيل"))
        }
      }
    }
  }
}

@Composable
private fun Downloading(download: UpdateState.Downloading) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
    Text(
      "${download.percent}%",
      style = MaterialTheme.typography.displayMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.weight(1f))
    Text(
      download.bytesPerSecond.speed(),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(bottom = 10.dp),
    )
  }
  SpeedGraph(download.speeds)
  if (download.total > 0) {
    LinearProgressIndicator(
      progress = { download.fraction },
      modifier = Modifier.fillMaxWidth().height(8.dp),
      gapSize = 0.dp,
      drawStopIndicator = {},
    )
  } else {
    LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp))
  }
  Row(Modifier.fillMaxWidth()) {
    val size = if (download.total > 0) {
      "${download.received.megabytes()} / ${download.total.megabytes()} MB"
    } else {
      "${download.received.megabytes()} MB"
    }
    Text(size, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.weight(1f))
    if (download.total > 0 && download.bytesPerSecond > 0) {
      val seconds = (download.total - download.received) / download.bytesPerSecond + 1
      val time = if (seconds < 60) "$seconds s" else "${seconds / 60} min ${seconds % 60} s"
      Text(tr("$time left", "Encore $time", "متبقي $time"), style = MaterialTheme.typography.bodyMedium)
    }
  }
  Text(
    if (download.notificationsBlocked) {
      tr(
        "Allow notifications to follow the download outside the app.",
        "Autorisez les notifications pour suivre le téléchargement hors de l'application.",
        "اسمح بالإشعارات لمتابعة التنزيل خارج التطبيق.",
      )
    } else {
      tr(
        "You can close this or switch apps. Progress stays in your notifications.",
        "Vous pouvez fermer ou changer d'application. La progression reste dans vos notifications.",
        "يمكنك الإغلاق أو تغيير التطبيق، ويبقى التقدم في الإشعارات.",
      )
    },
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

/** Download speed over the last seconds, newest reading at the right edge. */
@Composable
private fun SpeedGraph(speeds: List<Long>) {
  val color = MaterialTheme.colorScheme.primary
  val baseline = MaterialTheme.colorScheme.outlineVariant
  Canvas(Modifier.fillMaxWidth().height(72.dp)) {
    drawLine(baseline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
    if (speeds.size < 2) return@Canvas
    val top = speeds.max().coerceAtLeast(1) * 1.15f
    val step = size.width / (SPEED_SAMPLES - 1)
    val start = size.width - step * (speeds.size - 1)
    val line = Path()
    speeds.forEachIndexed { index, speed ->
      val x = start + step * index
      val y = size.height - size.height * (speed / top)
      if (index == 0) line.moveTo(x, y) else line.lineTo(x, y)
    }
    val area = Path().apply {
      addPath(line)
      lineTo(size.width, size.height)
      lineTo(start, size.height)
      close()
    }
    drawPath(area, color.copy(alpha = .16f))
    drawPath(line, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}
