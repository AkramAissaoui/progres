package ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.DpOffset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.School
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import ui.home.Panel
import ui.home.tr
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import mehiz.abdallah.progres.domain.UserAuthUseCase
import mehiz.abdallah.progres.i18n.MR
import org.koin.compose.koinInject
import preferences.BasePreferences
import preferences.Language
import preferences.preference.collectAsState
import presentation.WheelNumberPicker
import ui.home.HomeScreen
import utils.CredentialManager
import utils.FirebaseUtils

internal const val BAC_BEGINNING_YEAR = 1970

object LoginScreen : Screen {

  @Composable
  override fun Content() {
    val navigator = LocalNavigator.currentOrThrow
    val authUseCase = koinInject<UserAuthUseCase>()
    val basePreferences = koinInject<BasePreferences>()

    LoginScreen(
      onLoginPress = { id, password ->
        authUseCase.login(id, password)
        basePreferences.isLoggedIn.set(true)
        navigator.replaceAll(HomeScreen)
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, DelicateCoroutinesApi::class)
@Suppress("CyclomaticComplexMethod")
@Composable
fun LoginScreen(
  modifier: Modifier = Modifier,
  onLoginPress: suspend (String, String) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val credentialManager = koinInject<CredentialManager>()
  val preferences = koinInject<BasePreferences>()
  var number by rememberSaveable { mutableStateOf("") }
  var password by rememberSaveable { mutableStateOf("") }
  var isLoading by remember { mutableStateOf(false) }
  var isPasswordVisible by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  // Saveable: changing the language restarts the screen, and the confirmation must survive that.
  var languageChanged by rememberSaveable { mutableStateOf(false) }
  val updatedOnLoginPress by rememberUpdatedState(onLoginPress)
  val wrongLogin = tr("Wrong number or password", "Numéro ou mot de passe incorrect", "رقم التسجيل أو كلمة المرور خاطئة")
  val noServer = tr("Could not reach PROGRES. Try again.", "PROGRES ne répond pas. Réessayez.", "تعذر الاتصال بـ PROGRES. حاول مجددا.")
  val emptyFields = tr(
    "Enter your registration number and password",
    "Saisissez le numéro d'inscription et le mot de passe",
    "أدخل رقم التسجيل وكلمة المرور",
  )
  val explain = { e: Exception -> if (e.message?.contains("incorrect", ignoreCase = true) == true) wrongLogin else noServer }

  LaunchedEffect(Unit) {
    credentialManager.signIn()?.let {
      number = it.first
      password = it.second
      try {
        isLoading = true
        updatedOnLoginPress(it.first, it.second)
      } catch (e: Exception) {
        FirebaseUtils.reportException(e)
        error = explain(e)
        isLoading = false
      }
    }
  }
  LaunchedEffect(error, languageChanged) {
    if (error == null && !languageChanged) return@LaunchedEffect
    delay(3500)
    error = null
    languageChanged = false
  }

  val submit = {
    if (number.isBlank() || password.isBlank()) {
      error = emptyFields
    } else if (!isLoading) {
      error = null
      isLoading = true
      scope.launch(Dispatchers.IO) {
        try {
          updatedOnLoginPress(number, password)
          GlobalScope.launch(NonCancellable) { credentialManager.signUp(number, password) }
        } catch (e: Exception) {
          error = explain(e)
          isLoading = false
        }
      }
    }
    Unit
  }

  var shown by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { shown = true }
  // A new language fades the page out first; the restarted screen then fades back in.
  var picked by remember { mutableStateOf<Language?>(null) }
  LaunchedEffect(picked) {
    val language = picked ?: return@LaunchedEffect
    shown = false
    delay(260)
    preferences.language.set(language)
    picked = null
    shown = true
  }
  val appear by animateFloatAsState(if (shown) 1f else 0f, tween(if (shown) 450 else 240))

  Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(horizontal = 20.dp)) {
      Row(
        Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(Modifier.weight(1f)) {
          val message = error ?: if (languageChanged) tr("Language changed", "Langue mise à jour", "تم تغيير اللغة") else null
          if (message != null) {
            Text(
              message,
              color = Color.White,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (error != null) Color(0xFFB3261E) else Color(0xFF046C4E))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
        LanguagePicker(
          current = preferences.language.collectAsState().value,
          onPick = {
            languageChanged = true
            picked = it
          },
        )
      }

      Column(
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .graphicsLayer {
            alpha = appear
            translationY = (1f - appear) * 48f
          },
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Spacer(Modifier.height(16.dp))
        Box(
          Modifier.size(84.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.School, null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(16.dp))
        Text(
          tr("Your student space", "Votre espace étudiant", "فضاؤك الطلابي"),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )
        Text(
          tr("Marks, timetable and card in one place", "Notes, emploi du temps et carte réunis", "النقاط والتوقيت والبطاقة في مكان واحد"),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))

        Panel {
          Text(tr("Registration number", "Numéro d'inscription", "رقم التسجيل"), fontWeight = FontWeight.Bold)
          val passwordFocus = remember { FocusRequester() }
          OutlinedTextField(
            value = number,
            onValueChange = { value -> if (value.length <= 20) number = value.filter { it.isDigit() } },
            placeholder = { Text(tr("Your Bac year, then your number", "Année du Bac puis matricule", "سنة البكالوريا ثم الرقم")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(Modifier.height(4.dp))
          Text(tr("Password", "Mot de passe", "كلمة المرور"), fontWeight = FontWeight.Bold)
          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            trailingIcon = {
              IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                Icon(
                  if (isPasswordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                  "toggle password visibility",
                )
              }
            },
            visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().focusRequester(passwordFocus),
          )
          Spacer(Modifier.height(8.dp))
          Button(
            onClick = submit,
            enabled = !isLoading,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp),
          ) {
            if (isLoading) {
              CircularProgressIndicator(Modifier.size(24.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
            } else {
              Text(tr("Sign in", "Se connecter", "تسجيل الدخول"), fontWeight = FontWeight.Bold)
            }
          }
        }

        Spacer(Modifier.height(16.dp))
        Text(
          tr(
            "Unofficial app, not affiliated with MESRS or ONOU. Inspired by Progress Plus by Twezel.",
            "Application non officielle, non affiliée au MESRS ni à l'ONOU. Inspirée de Progress Plus de Twezel.",
            "تطبيق غير رسمي، غير تابع لوزارة التعليم العالي ولا للديوان الوطني للخدمات الجامعية. مستوحى من Progress Plus لـ Twezel.",
          ),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YearPickerAlert(
  value: Int,
  onValueChange: (Int) -> Unit,
  range: IntRange,
  onDismissRequest: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var index by remember {
    mutableStateOf(
      runCatching { range.indexOf(value) }.getOrNull() ?: range.indexOf(range.last),
    )
  }
  BasicAlertDialog(
    onDismissRequest = onDismissRequest,
    modifier = modifier,
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth(),
      color = MaterialTheme.colorScheme.surface,
      shape = AlertDialogDefaults.shape,
      tonalElevation = AlertDialogDefaults.TonalElevation,
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          stringResource(MR.strings.onboarding_select_year_picker),
          style = MaterialTheme.typography.headlineSmall,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
        WheelNumberPicker(
          startIndex = index,
          items = range.toImmutableList(),
          onSelectionChange = { index = it },
          modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(
            onClick = onDismissRequest,
          ) {
            Text(stringResource(MR.strings.generic_cancel))
          }
          TextButton(
            onClick = { onValueChange(range.elementAt(index)) },
          ) {
            Text(stringResource(MR.strings.generic_ok))
          }
        }
      }
    }
  }
}

/** Globe button showing the current language; it turns while its menu is open. */
@Composable
private fun LanguagePicker(current: Language, onPick: (Language) -> Unit) {
  var open by remember { mutableStateOf(false) }
  val turn by animateFloatAsState(if (open) 180f else 0f, tween(350))
  val edge by animateColorAsState(
    if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f),
    tween(250),
  )
  Box {
    Surface(
      onClick = { open = true },
      shape = RoundedCornerShape(50),
      color = MaterialTheme.colorScheme.surfaceContainer,
      border = BorderStroke(1.dp, edge),
      shadowElevation = 2.dp,
    ) {
      Row(
        Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          Icons.Outlined.Translate,
          null,
          Modifier.size(20.dp).graphicsLayer { rotationY = turn },
          tint = MaterialTheme.colorScheme.primary,
        )
        AnimatedContent(
          targetState = current,
          transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) },
        ) { LanguageBadge(it, selected = true) }
      }
    }
    DropdownMenu(
      expanded = open,
      onDismissRequest = { open = false },
      shape = RoundedCornerShape(20.dp),
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f)),
      offset = DpOffset(0.dp, 8.dp),
    ) {
      Column(
        Modifier.width(220.dp).padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        listOf(Language.Arabic, Language.French, Language.English, Language.System).forEach { language ->
          val selected = language == current
          Row(
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
              .clickable {
                open = false
                if (!selected) onPick(language)
              }
              .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            LanguageBadge(language, selected)
            Text(
              // Each language is written in itself, so it can be found from any other.
              when (language) {
                Language.Arabic -> "العربية"
                Language.French -> "Français"
                Language.English -> "English"
                Language.System -> tr("Phone language", "Langue du téléphone", "لغة الهاتف")
              },
              fontWeight = FontWeight.Bold,
              color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            if (selected) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }
}

@Composable
private fun LanguageBadge(language: Language, selected: Boolean) {
  Box(
    Modifier
      .size(32.dp)
      .clip(CircleShape)
      .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      when (language) {
        Language.Arabic -> "ع"
        Language.French -> "FR"
        Language.English -> "EN"
        Language.System -> "A"
      },
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
