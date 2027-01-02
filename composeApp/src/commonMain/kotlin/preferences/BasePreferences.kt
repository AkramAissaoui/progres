package preferences

import dev.icerock.moko.resources.StringResource
import mehiz.abdallah.progres.i18n.MR
import preferences.preference.PreferenceStore
import preferences.preference.getEnum
import presentation.theme.Accent
import presentation.theme.DarkMode

class BasePreferences(
  private val preferences: PreferenceStore
) {
  val isLoggedIn = preferences.getBoolean("is_logged_in")

  val darkMode = preferences.getEnum("dark_mode", DarkMode.System)
  val materialYou = preferences.getBoolean("material_you")
  val accent = preferences.getEnum("accent", Accent.Emerald)
  val notifiedUpdate = preferences.getString("notified_update")
  val notificationLog = preferences.getString("notification_log")
  val notificationsSeen = preferences.getString("notifications_seen")
  val gradeAlerts = preferences.getBoolean("grade_alerts", true)
  val language = preferences.getEnum("lang", Language.System)
  val scheduleEdits = preferences.getString("schedule_edits")
  val appealsSent = preferences.getString("appeals_sent")
  val classReminders = preferences.getBoolean("class_reminders")
  val examReminders = preferences.getBoolean("exam_reminders")

  fun absences(key: String) = preferences.getInt("absences_$key", 0)
}

enum class Language(val locale: String?, val string: StringResource) {
  System(null, MR.strings.lang_sys),
  English("en-US", MR.strings.lang_en),
  Arabic("ar-DZ", MR.strings.lang_ar),
  French("fr-FR", MR.strings.lang_fr),
}
