/*
Copyright © 2015 Javier Tomás
Copyright © 2024 Mihon Open Source Project

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
 */
package presentation

import AppUpdateCheck
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import ui.home.tr
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import mehiz.abdallah.progres.i18n.MR
import org.koin.compose.koinInject
import utils.PlatformUtils

@Composable
fun AppStateBanners(
  noInternet: Boolean,
  cantReach: Boolean,
  modifier: Modifier = Modifier,
) {
  AnimatedVisibility(
    visible = noInternet || cantReach,
    enter = expandVertically(),
    exit = shrinkVertically(),
    modifier = modifier,
  ) {
    NoInternet(
      modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
      noInternet = noInternet,
    )
  }
}

/** Opens the download card and starts downloading the latest APK if that isn't already done. */
fun PlatformUtils.installLatestUpdate() {
  UpdateDownload.sheetOpen.value = true
  installUpdate(getString(MR.strings.repository_url) + "/releases/latest/download/progres.apk")
}

/** Floating message at the bottom of the screen about a new version or its download. */
@Composable
fun UpdateFeedback(modifier: Modifier = Modifier) {
  val platformUtils = koinInject<PlatformUtils>()
  val checker = koinInject<AppUpdateCheck>()
  val available by checker.isThereAnUpdate.collectAsState()
  val state by UpdateDownload.state.collectAsState()
  val latest by checker.latestTag.collectAsState()
  // closing the message only hides that version, a newer one shows it again
  var dismissedTag by rememberSaveable { mutableStateOf("") }
  val idle = state == UpdateState.Idle
  if (idle && (!available || dismissedTag == latest)) return
  Surface(
    onClick = { UpdateDownload.sheetOpen.value = true },
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.inverseSurface,
    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    shadowElevation = 6.dp,
    modifier = modifier.padding(horizontal = 12.dp),
  ) {
    Column {
      Row(
        Modifier.padding(start = 16.dp, end = 4.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          when (val current = state) {
            is UpdateState.Downloading ->
              tr("Downloading update", "Téléchargement", "جارٍ تنزيل التحديث") + " ${current.percent}%"
            UpdateState.Ready -> tr("Update ready", "Mise à jour prête", "التحديث جاهز")
            UpdateState.Failed -> tr("Download failed", "Échec du téléchargement", "فشل التنزيل")
            UpdateState.Idle -> tr("Update available", "Mise à jour disponible", "يتوفر تحديث")
          },
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        TextButton(
          onClick = {
            when (state) {
              UpdateState.Idle, UpdateState.Failed -> platformUtils.installLatestUpdate()
              UpdateState.Ready -> platformUtils.openUpdateInstaller()
              is UpdateState.Downloading -> UpdateDownload.sheetOpen.value = true
            }
          },
        ) {
          Text(
            when (state) {
              UpdateState.Idle, UpdateState.Ready -> tr("Install", "Installer", "تثبيت")
              UpdateState.Failed -> tr("Try again", "Réessayer", "إعادة المحاولة")
              is UpdateState.Downloading -> tr("Show", "Afficher", "عرض")
            },
            color = MaterialTheme.colorScheme.inversePrimary,
          )
        }
        if (idle) IconButton(onClick = { dismissedTag = latest }) { Icon(Icons.Rounded.Close, null) }
      }
      (state as? UpdateState.Downloading)?.let {
        LinearProgressIndicator(
          progress = { it.fraction },
          modifier = Modifier.fillMaxWidth().height(3.dp),
          color = MaterialTheme.colorScheme.inversePrimary,
          gapSize = 0.dp,
          drawStopIndicator = {},
        )
      }
    }
  }
}

@Composable
private fun NoInternet(
  noInternet: Boolean,
  modifier: Modifier = Modifier,
) {
  Text(
    stringResource(
      if (noInternet) MR.strings.connectivity_no_internet else MR.strings.connectivity_no_progres,
    ),
    color = MaterialTheme.colorScheme.onErrorContainer,
    textAlign = TextAlign.Center,
    style = MaterialTheme.typography.labelMedium,
    modifier = Modifier
      .background(MaterialTheme.colorScheme.errorContainer)
      .fillMaxWidth()
      .padding(4.dp)
      .then(modifier),
  )
}
