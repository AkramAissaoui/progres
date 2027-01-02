package presentation

import AppUpdateCheck
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.koin.compose.koinInject
import presentation.theme.LocalHeroColors
import ui.home.tr
import utils.PlatformUtils

/** The versions already answered with "Later" since the app started. */
private var postponed by mutableStateOf("")

/**
 * The part of the release notes written in the app's language. The notes hold one
 * "## en", "## fr" and "## ar" section, each a list of "- " lines.
 */
private fun notesFor(notes: String, language: String): List<String> {
  val sections = notes.replace("\r", "").split("## ").associate {
    it.substringBefore('\n').trim() to it.substringAfter('\n', "")
  }
  val text = sections[language] ?: sections["en"] ?: notes
  return text.split('\n').map { it.trim().removePrefix("- ").trim() }.filter { it.isNotEmpty() }
}

/** Floating card announcing a new version and what it changes. */
@Composable
fun UpdatePopup() {
  val checker = koinInject<AppUpdateCheck>()
  val platformUtils = koinInject<PlatformUtils>()
  val available by checker.isThereAnUpdate.collectAsState()
  val tag by checker.latestTag.collectAsState()
  val notes by checker.latestNotes.collectAsState()
  val download by UpdateDownload.state.collectAsState()
  val sheetOpen by UpdateDownload.sheetOpen.collectAsState()
  if (!available || postponed == tag || sheetOpen || download != UpdateState.Idle) return

  val language = tr("en", "fr", "ar")
  val lines = remember(notes, language) { notesFor(notes, language) }
  val later = { postponed = tag }
  BlurBehind()
  Dialog(onDismissRequest = later) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = .68f, stiffness = 260f)) }
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      shadowElevation = 16.dp,
      modifier = Modifier.fillMaxWidth().graphicsLayer {
        alpha = appear.value.coerceIn(0f, 1f)
        scaleX = .85f + .15f * appear.value
        scaleY = .85f + .15f * appear.value
        translationY = (1f - appear.value) * 80.dp.toPx()
      },
    ) {
      Column {
        Row(
          Modifier.fillMaxWidth().background(Brush.linearGradient(LocalHeroColors.current)).padding(20.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Box(
            Modifier.size(52.dp).background(Color.White.copy(alpha = .18f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.RocketLaunch, null, tint = Color.White)
          }
          Column {
            Text(
              tr("New update", "Nouvelle mise à jour", "تحديث جديد"),
              color = Color.White,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              tag.replace("build-", tr("Build ", "Version ", "الإصدار ")),
              color = Color.White.copy(alpha = .85f),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(tr("What's new", "Nouveautés", "ما الجديد"), fontWeight = FontWeight.Bold)
          Column(
            Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            lines.forEach {
              Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.padding(top = 8.dp).size(6.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                Text(it, style = MaterialTheme.typography.bodyMedium)
              }
            }
          }
          Button(
            onClick = {
              later()
              platformUtils.installLatestUpdate()
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(54.dp),
          ) {
            Text(tr("Update now", "Mettre à jour", "حدّث الآن"), fontWeight = FontWeight.Bold)
          }
          TextButton(onClick = later, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(tr("Later", "Plus tard", "لاحقاً"))
          }
        }
      }
    }
  }
}
