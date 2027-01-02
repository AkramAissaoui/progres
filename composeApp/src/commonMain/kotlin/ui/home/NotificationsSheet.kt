package ui.home

import AppUpdateCheck
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Grading
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.preference.collectAsState
import presentation.BlurBehind
import presentation.installLatestUpdate
import utils.PlatformUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(onDismiss: () -> Unit, onOpenMarks: () -> Unit, onOpenTranscript: () -> Unit) {
  val preferences = koinInject<BasePreferences>()
  val platformUtils = koinInject<PlatformUtils>()
  val checker = koinInject<AppUpdateCheck>()
  val update by checker.isThereAnUpdate.collectAsState()
  val text by preferences.notificationLog.collectAsState()
  val entries = remember(text) { NotificationLog.parse(text).filter { it.time > 0 }.sortedByDescending { it.time } }
  // what was unread when the sheet opened stays marked until it is closed
  val seenBefore = remember { preferences.notificationsSeen.get() }
  DisposableEffect(text) {
    preferences.notificationsSeen.set(Clock.System.now().toEpochMilliseconds().toString())
    onDispose { }
  }
  val arabic = isArabic()

  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  BlurBehind(sheet)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheet,
  ) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          tr("Notifications", "Notifications", "الإشعارات"),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.weight(1f),
        )
        if (entries.isNotEmpty()) {
          TextButton(onClick = { NotificationLog(preferences).clear() }) {
            Text(tr("Clear all", "Tout effacer", "مسح الكل"))
          }
        }
      }
      LazyColumn(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (update) {
          item {
            NoticeRow(
              icon = { IconBox(Icons.Rounded.SystemUpdate, Amber) },
              title = tr("A new version is available", "Une nouvelle version est disponible", "تتوفر نسخة جديدة"),
              detail = tr("Tap to download", "Touchez pour télécharger", "المس للتنزيل"),
              unread = true,
              onClick = {
                onDismiss()
                platformUtils.installLatestUpdate()
              },
            )
          }
        }
        if (entries.isEmpty() && !update) {
          item {
            Text(
              tr(
                "Nothing new yet. New marks will be listed here.",
                "Rien de nouveau. Les nouvelles notes apparaîtront ici.",
                "لا جديد بعد. ستظهر النقاط الجديدة هنا.",
              ),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 24.dp),
            )
          }
        }
        items(entries, key = { it.key }) { entry ->
          val date = Instant.fromEpochMilliseconds(entry.time).toLocalDateTime(TimeZone.currentSystemDefault())
          val kind = when (entry.kind) {
            NoticeKind.EXAM -> tr("Exam mark", "Note d'examen", "نقطة الامتحان")
            NoticeKind.CC -> tr("Continuous mark", "Note de contrôle continu", "نقطة المراقبة")
            NoticeKind.TRANSCRIPT -> tr("Transcript", "Relevé de notes", "كشف النقاط")
          }
          val icon = when (entry.kind) {
            NoticeKind.EXAM -> Icons.Rounded.Grading
            NoticeKind.CC -> Icons.Rounded.Assignment
            NoticeKind.TRANSCRIPT -> Icons.Rounded.Description
          }
          NoticeRow(
            icon = { IconBox(icon, MaterialTheme.colorScheme.primary) },
            title = if (arabic) entry.arabic else entry.latin,
            detail = "$kind • ${date.date}",
            unread = entry.time > (seenBefore.toLongOrNull() ?: 0),
            value = entry.value,
            onClick = {
              onDismiss()
              if (entry.kind == NoticeKind.TRANSCRIPT) onOpenTranscript() else onOpenMarks()
            },
          )
        }
      }
    }
  }
}

@Composable
private fun NoticeRow(
  icon: @Composable () -> Unit,
  title: String,
  detail: String,
  unread: Boolean,
  onClick: () -> Unit,
  value: Double? = null,
) {
  Panel(onClick = onClick) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      icon()
      Column(Modifier.weight(1f)) {
        Text(title, fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal)
        Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      if (value != null) MarkBadge(value)
    }
  }
}
