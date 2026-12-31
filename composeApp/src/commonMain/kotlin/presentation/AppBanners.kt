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
import androidx.compose.foundation.layout.Row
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

/** Downloads the latest APK and opens the installer. */
fun PlatformUtils.installLatestUpdate() {
  installUpdate(getString(MR.strings.repository_url) + "/releases/latest/download/progres.apk")
}

/** Floating message at the bottom of the screen telling that a new version is out. */
@Composable
fun UpdateFeedback(modifier: Modifier = Modifier) {
  val platformUtils = koinInject<PlatformUtils>()
  val checker = koinInject<AppUpdateCheck>()
  val available by checker.isThereAnUpdate.collectAsState()
  var dismissed by rememberSaveable { mutableStateOf(false) }
  if (!available || dismissed) return
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.inverseSurface,
    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    shadowElevation = 6.dp,
    modifier = modifier.padding(horizontal = 12.dp),
  ) {
    Row(
      Modifier.padding(start = 16.dp, end = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        tr("Update available", "Mise à jour disponible", "يتوفر تحديث"),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = { platformUtils.installLatestUpdate() }) {
        Text(tr("Install", "Installer", "تثبيت"), color = MaterialTheme.colorScheme.inversePrimary)
      }
      IconButton(onClick = { dismissed = true }) { Icon(Icons.Rounded.Close, null) }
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
