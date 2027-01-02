package utils

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.work.BackoffPolicy
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.icerock.moko.resources.PluralsResource
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.format
import mehiz.abdallah.progres.BuildConfig
import mehiz.abdallah.progres.i18n.MR
import utils.workers.ReminderWorker
import java.io.File
import java.time.Duration
import java.util.concurrent.TimeUnit

private const val AUTH_REFRESH_WORK = "auth_refresh"

actual class PlatformUtils(private var context: Context) {

  actual val platform: Platform = Platform.Android
  actual val platformVersion: Int = Build.VERSION.SDK_INT

  fun updateContext(context: Context) {
    this.context = context
  }

  actual fun openURI(uri: String) {
    val intent = Intent(Intent.ACTION_VIEW, uri.toUri())
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
  }

  actual fun installUpdate(apkUrl: String) {
    val activity = context as? Activity
    if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
      activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
    }
    UpdateDownloadService.start(context.applicationContext, apkUrl)
  }

  actual fun cancelUpdate() {
    UpdateDownloadService.cancel(context.applicationContext)
  }

  actual fun openUpdateInstaller() {
    UpdateDownloadService.openInstaller(context.applicationContext)
  }

  actual val appVersion: String
    get() = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

  actual fun notificationsEnabled(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

  actual fun openNotificationSettings() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return openAppSettings()
    context.startActivity(
      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
  }

  actual fun openAppSettings() {
    context.startActivity(
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
  }

  actual fun batteryUnrestricted(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
    val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return power.isIgnoringBatteryOptimizations(context.packageName)
  }

  @SuppressLint("BatteryLife")
  actual fun requestUnrestrictedBattery() {
    if (batteryUnrestricted()) return openAppSettings()
    try {
      context.startActivity(
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
      )
    } catch (e: Exception) {
      openAppSettings()
    }
  }

  actual fun setGradeAlerts(enabled: Boolean) {
    if (enabled) UpdatesWorkers.scheduleGradeAlerts(context) else UpdatesWorkers.cancelGradeAlerts(context)
  }

  actual fun startAccountWork(gradeAlerts: Boolean) {
    setGradeAlerts(gradeAlerts)
    val renewal = PeriodicWorkRequestBuilder<AuthRefreshWorker>(1, TimeUnit.DAYS)
      .apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          setBackoffCriteria(BackoffPolicy.LINEAR, Duration.ofDays(7))
          setInitialDelay(Duration.ofDays(7))
        }
      }
      .build()
    WorkManager.getInstance(context.applicationContext)
      .enqueueUniquePeriodicWork(AUTH_REFRESH_WORK, ExistingPeriodicWorkPolicy.UPDATE, renewal)
  }

  actual fun stopAccountWork() {
    setGradeAlerts(false)
    WorkManager.getInstance(context.applicationContext).cancelUniqueWork(AUTH_REFRESH_WORK)
    ReminderWorker.replace(context.applicationContext, emptyList())
  }

  actual fun getString(res: StringResource, vararg args: Any): String {
    return res.format(args).toString(context)
  }

  actual fun getPlural(
    res: PluralsResource,
    amount: Int,
    vararg args: Any,
  ): String {
    return res.format(amount, args).toString(context)
  }

  actual fun copyTextToClipboard(text: String) {
    val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboardManager.setPrimaryClip(ClipData.newPlainText(null, text))
  }

  actual fun shareText(text: String) {
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }

  actual fun shareTimetableImage(title: String, sections: List<ImageSection>, rightToLeft: Boolean) {
    val bytes = TimetableImage.draw(title, sections, rightToLeft)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      downloadByteArray(bytes, "timetable.png", "image/png")
      toast("Downloads: timetable.png")
    }
    shareByteArray(bytes, "timetable.png", "image/png")
  }

  actual fun setReminders(reminders: List<Reminder>) {
    ReminderWorker.replace(context.applicationContext, reminders)
  }

  actual fun toast(text: String, length: ToastLength) {
    Toast.makeText(context, text, length.toAndroidToastLength()).show()
  }

  @SuppressLint("NewApi")
  actual fun downloadByteArray(byteArray: ByteArray, fileName: String, contentType: String) {
    assert(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { "Android 10+ only" }
    var newFileName = fileName
    var counter = 1
    val projection = arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
    val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
    val selectionArgs = arrayOf(newFileName.substringBeforeLast('.'))

    val cursor = context.contentResolver.query(
      MediaStore.Downloads.EXTERNAL_CONTENT_URI,
      projection,
      selection,
      selectionArgs,
      null,
    )

    if (cursor != null && cursor.count > 0) {
      while (cursor.moveToNext()) {
        val existingFileName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME))
        if (existingFileName.startsWith(fileName.substringBeforeLast("."))) {
          newFileName = context.getString(
            MR.strings.photo_filename_format.resourceId,
            fileName.substringBeforeLast("."),
            counter,
            fileName.substringAfterLast("."),
          )
          counter++
          cursor.moveToPosition(-1)
        }
      }
      cursor.close()
    }

    val contentValues = ContentValues().apply {
      put(MediaStore.MediaColumns.DISPLAY_NAME, newFileName)
      put(MediaStore.MediaColumns.MIME_TYPE, contentType)
      put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
    }

    context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)?.let {
      context.contentResolver.openOutputStream(it).use { outputStream ->
        outputStream?.write(byteArray)
      }
    }
  }

  actual fun shareByteArray(byteArray: ByteArray, fileName: String, contentType: String) {
    val file = File(context.cacheDir, fileName)
    if (file.exists()) file.delete()
    file.createNewFile()
    file.writeBytes(byteArray)
    val uri = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".provider", file)
    val intent = Intent(Intent.ACTION_SEND)
    intent.putExtra(Intent.EXTRA_STREAM, uri)
    intent.clipData = ClipData.newRawUri(null, uri)
    intent.type = contentType
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, MR.strings.generic_share.getString(context)))
  }
}

fun ToastLength.toAndroidToastLength(): Int = if (this == ToastLength.Short) Toast.LENGTH_SHORT else Toast.LENGTH_LONG
