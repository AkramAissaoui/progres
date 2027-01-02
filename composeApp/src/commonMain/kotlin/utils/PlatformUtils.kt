package utils

import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource

expect class PlatformUtils {
  val platform: Platform
  val platformVersion: Int

  fun openURI(uri: String)

  fun installUpdate(apkUrl: String)

  fun cancelUpdate()

  fun openUpdateInstaller()

  val appVersion: String

  fun notificationsEnabled(): Boolean

  fun openNotificationSettings()

  fun openAppSettings()

  fun batteryUnrestricted(): Boolean

  fun requestUnrestrictedBattery()

  fun setGradeAlerts(enabled: Boolean)

  /** The jobs that only make sense with an account: sign-in renewal and mark alerts. */
  fun startAccountWork(gradeAlerts: Boolean)

  /** Stops them, and drops the booked reminders. */
  fun stopAccountWork()

  fun copyTextToClipboard(text: String)

  fun shareText(text: String)

  /** Draws the timetable as a phone-sized picture, saves it to Downloads and offers to share it. */
  fun shareTimetableImage(title: String, sections: List<ImageSection>, rightToLeft: Boolean)

  /** Replaces every timetable reminder booked earlier. */
  fun setReminders(reminders: List<Reminder>)

  fun getString(res: StringResource, vararg args: Any): String

  fun getPlural(res: PluralsResource, amount: Int, vararg args: Any): String

  fun downloadByteArray(byteArray: ByteArray, fileName: String, contentType: String)

  fun shareByteArray(byteArray: ByteArray, fileName: String, contentType: String)

  fun toast(text: String, length: ToastLength = ToastLength.Short)
}

data class Reminder(val atMillis: Long, val title: String, val text: String)

/** A heading and its rows of (main line, small line). */
data class ImageSection(val title: String, val rows: List<Pair<String, String>>)

enum class ToastLength {
  Short, Long
}

enum class Platform {
  Ios,
  Desktop, // soon
  Android,
}
