package ui.home

import presentation.languageMorph
import AppUpdateCheck
import UpdateStatus
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mehiz.abdallah.progres.domain.AccountUseCase
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.Language
import preferences.preference.collectAsState
import presentation.BlurBehind
import presentation.installLatestUpdate
import presentation.theme.Accent
import presentation.theme.DarkMode
import presentation.theme.LocalHeroColors
import presentation.theme.isMaterialYouAvailable
import ui.onboarding.LoginScreen
import ui.preferences.AboutScreen
import utils.PlatformUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(data: HomeScreenUIData?, onDismiss: () -> Unit) {
  val navigator = LocalNavigator.currentOrThrow
  val preferences = koinInject<BasePreferences>()
  val platformUtils = koinInject<PlatformUtils>()
  var confirmLogout by remember { mutableStateOf(false) }
  val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  BlurBehind(sheet)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheet,
  ) {
    Column(
      Modifier.languageMorph().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      data?.let { Identity(it) }
      Appearance()
      Alerts()
      SectionTitle(tr("App", "Application", "التطبيق"))
      Group {
        UpdateRow()
        Divider()
        SettingRow(
          Icons.Rounded.Info,
          tr("About", "À propos", "حول التطبيق"),
          tr("Unofficial app, not affiliated with the ministry", "Application non officielle, sans lien avec le ministère", "تطبيق غير رسمي ولا يتبع للوزارة"),
          onClick = {
            onDismiss()
            navigator.push(AboutScreen)
          },
        )
      }
      Button(
        onClick = { confirmLogout = true },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.padding(end = 8.dp))
        Text(tr("Log out", "Se déconnecter", "تسجيل الخروج"), fontWeight = FontWeight.Bold)
      }
      Text(
        platformUtils.appVersion,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.align(Alignment.CenterHorizontally),
      )
    }
  }

  if (confirmLogout) {
    val accountUseCase = koinInject<AccountUseCase>()
    val scope = rememberCoroutineScope()
    BlurBehind()
    AlertDialog(
      onDismissRequest = { confirmLogout = false },
      title = { Text(tr("Log out?", "Se déconnecter ?", "تسجيل الخروج؟")) },
      text = {
        Text(
          tr(
            "Your saved data will be removed from this phone.",
            "Vos données enregistrées seront supprimées de ce téléphone.",
            "ستُحذف بياناتك المحفوظة من هذا الهاتف.",
          ),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            scope.launch(Dispatchers.IO) {
              platformUtils.stopAccountWork()
              accountUseCase.logout()
              preferences.isLoggedIn.set(false)
              navigator.replaceAll(LoginScreen)
            }
          },
        ) {
          Text(tr("Log out", "Se déconnecter", "خروج"), color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmLogout = false }) { Text(tr("Cancel", "Annuler", "إلغاء")) }
      },
    )
  }
}

/** Who is signed in, drawn like a small student card. Tapping the number copies it. */
@Composable
private fun Identity(data: HomeScreenUIData) {
  val platformUtils = koinInject<PlatformUtils>()
  val card = data.studentCard
  val arabic = isArabic()
  val name = if (arabic) {
    card.individualLastNameArabic + " " + card.individualFirstNameArabic
  } else {
    card.individualFirstNameLatin + " " + card.individualLastNameLatin
  }
  val copied = tr("Number copied", "Numéro copié", "تم نسخ الرقم")
  Column(
    Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(22.dp))
      .background(Brush.linearGradient(LocalHeroColors.current))
      .padding(18.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      Box(
        Modifier.size(58.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f))
          .border(2.dp, Color.White.copy(alpha = .6f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        val first = if (arabic) card.individualFirstNameArabic else card.individualFirstNameLatin
        Text(
          first.orEmpty().take(1),
          color = Color.White,
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
      }
      Column(Modifier.weight(1f)) {
        Text(name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
          (if (arabic) card.establishmentStringArabic else card.establishmentStringLatin).orEmpty(),
          color = Color.White.copy(alpha = .85f),
          style = MaterialTheme.typography.bodySmall,
        )
      }
    }
    Row(
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(Color.Black.copy(alpha = .18f))
        .clickable {
          platformUtils.copyTextToClipboard(card.registrationNumber)
          platformUtils.toast(copied)
        }
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(card.registrationNumber, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
      Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp), tint = Color.White)
    }
  }
}

@Composable
private fun Appearance() {
  val preferences = koinInject<BasePreferences>()
  val darkMode by preferences.darkMode.collectAsState()
  val language by preferences.language.collectAsState()
  val accent by preferences.accent.collectAsState()
  val materialYou by preferences.materialYou.collectAsState()
  SectionTitle(tr("Appearance", "Apparence", "المظهر"))
  Group {
    Label(tr("Language", "Langue", "اللغة"))
    val languages = listOf(Language.Arabic, Language.French, Language.English)
    Segments(listOf("العربية", "FR", "EN"), languages.indexOf(language), { preferences.language.set(languages[it]) })
    Label(tr("Mode", "Mode", "الوضع"))
    val modes = listOf(DarkMode.System, DarkMode.Light, DarkMode.Dark)
    Segments(
      listOf(tr("System", "Système", "النظام"), tr("Light", "Clair", "فاتح"), tr("Dark", "Sombre", "داكن")),
      modes.indexOf(darkMode),
      { preferences.darkMode.set(modes[it]) },
    )
    Label(tr("App colour", "Couleur de l'application", "لون التطبيق"))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Accent.entries.forEach {
        val selected = !materialYou && it == accent
        Box(
          Modifier
            .size(34.dp)
            .border(2.dp, if (selected) it.seed else Color.Transparent, CircleShape)
            .padding(4.dp)
            .clip(CircleShape)
            .background(it.seed)
            .clickable(role = Role.RadioButton, onClickLabel = it.name) {
              preferences.materialYou.set(false)
              preferences.accent.set(it)
            },
          contentAlignment = Alignment.Center,
        ) {
          if (selected) Icon(Icons.Rounded.Check, it.name, Modifier.size(16.dp), tint = Color.White)
        }
      }
    }
    if (isMaterialYouAvailable) {
      SwitchRow(
        tr("Use my wallpaper's colours", "Couleurs du fond d'écran", "ألوان خلفية الهاتف"),
        null,
        materialYou,
      ) { preferences.materialYou.set(it) }
    }
  }
}

@Composable
private fun Alerts() {
  val preferences = koinInject<BasePreferences>()
  val platformUtils = koinInject<PlatformUtils>()
  val gradeAlerts by preferences.gradeAlerts.collectAsState()
  var allowed by remember { mutableStateOf(platformUtils.notificationsEnabled()) }
  var unrestricted by remember { mutableStateOf(platformUtils.batteryUnrestricted()) }
  // the permission is changed outside the app, so look again while the sheet is open
  LaunchedEffect(Unit) {
    while (true) {
      delay(1000)
      allowed = platformUtils.notificationsEnabled()
      unrestricted = platformUtils.batteryUnrestricted()
    }
  }
  SectionTitle(tr("Notifications", "Notifications", "الإشعارات"))
  Group {
    SwitchRow(
      tr("New mark alerts", "Alertes de nouvelles notes", "تنبيهات النقاط الجديدة"),
      tr("Checks PROGRES about every hour", "Vérifie PROGRES environ chaque heure", "يفحص PROGRES كل ساعة تقريباً"),
      gradeAlerts,
    ) {
      preferences.gradeAlerts.set(it)
      platformUtils.setGradeAlerts(it)
    }
    Divider()
    SettingRow(
      Icons.Rounded.Notifications,
      tr("Phone notifications", "Notifications du téléphone", "إشعارات الهاتف"),
      if (allowed) {
        tr("Allowed", "Autorisées", "مسموحة")
      } else {
        tr("Blocked, tap to allow", "Bloquées, touchez pour autoriser", "محظورة، المس للسماح")
      },
      warn = !allowed,
      onClick = { platformUtils.openNotificationSettings() },
    )
    Divider()
    SettingRow(
      Icons.Rounded.BatteryChargingFull,
      tr("Background activity", "Activité en arrière-plan", "العمل في الخلفية"),
      if (unrestricted) {
        tr("Allowed, no restrictions", "Autorisée, sans restriction", "مسموح، بدون قيود")
      } else {
        tr("Restricted, tap to allow", "Limitée, touchez pour autoriser", "مقيد، المس للسماح")
      },
      warn = !unrestricted,
      onClick = { platformUtils.requestUnrestrictedBattery() },
    )
  }
}

@Composable
private fun UpdateRow() {
  val platformUtils = koinInject<PlatformUtils>()
  val checker = koinInject<AppUpdateCheck>()
  val status by checker.status.collectAsState()
  val scope = rememberCoroutineScope()
  LaunchedEffect(Unit) { withContext(Dispatchers.IO) { checker.check() } }
  SettingRow(
    Icons.Rounded.SystemUpdate,
    tr("Updates", "Mises à jour", "التحديثات"),
    when (status) {
      UpdateStatus.Available -> tr("A new version is ready, tap to download", "Nouvelle version, touchez pour télécharger", "نسخة جديدة، المس للتنزيل")
      UpdateStatus.UpToDate -> tr("The app is up to date", "L'application est à jour", "التطبيق محدث")
      UpdateStatus.Checking -> tr("Checking…", "Vérification…", "جارٍ البحث…")
      UpdateStatus.Unknown -> tr("Tap to check", "Touchez pour vérifier", "المس للتحقق")
    },
    warn = status == UpdateStatus.Available,
    onClick = {
      if (status == UpdateStatus.Available) {
        platformUtils.installLatestUpdate()
      } else {
        scope.launch(Dispatchers.IO) { checker.check() }
      }
    },
  )
}

@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
  }
}

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

@Composable
private fun SettingRow(icon: ImageVector, title: String, detail: String, warn: Boolean = false, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    IconBox(icon, if (warn) Amber else MaterialTheme.colorScheme.primary)
    Column(Modifier.weight(1f)) {
      Text(title, fontWeight = FontWeight.Bold)
      Text(
        detail,
        style = MaterialTheme.typography.bodySmall,
        color = if (warn) Amber else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SwitchRow(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    if (detail != null) IconBox(Icons.Rounded.School, MaterialTheme.colorScheme.primary)
    Column(Modifier.weight(1f)) {
      Text(title, fontWeight = FontWeight.Bold)
      detail?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    Switch(checked, onChange)
  }
}
