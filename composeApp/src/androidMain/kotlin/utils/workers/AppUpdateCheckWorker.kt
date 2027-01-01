package utils.workers

import AppUpdateCheck
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import mehiz.abdallah.progres.R
import mehiz.abdallah.progres.core.TAG
import mehiz.abdallah.progres.i18n.MR
import preferences.BasePreferences
import utils.FirebaseUtils
import utils.UpdateDownloadService

class AppUpdateCheckWorker(
  appContext: Context,
  workerParams: WorkerParameters,
  private val appUpdateCheck: AppUpdateCheck,
  private val preferences: BasePreferences,
) : CoroutineWorker(appContext, workerParams) {

  companion object {
    const val CHANNEL_ID = "app_update_channel"
    const val NOTIFICATION_ID = 1005
  }

  override suspend fun doWork(): Result {
    Log.d(TAG, "App update check started")

    return try {
      appUpdateCheck.check()
      val latest = appUpdateCheck.latestTag.value
      // one notification for each new version
      if (appUpdateCheck.isThereAnUpdate.value && preferences.notifiedUpdate.get() != latest &&
        NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
      ) {
        Log.d(TAG, "New app update available")
        sendUpdateNotification()
        preferences.notifiedUpdate.set(latest)
      } else {
        Log.d(TAG, "App is up to date")
      }

      Result.success()
    } catch (e: Exception) {
      Log.e(TAG, "Error checking for app updates: ${e.message}")
      FirebaseUtils.reportException(e)
      Result.failure()
    }
  }

  private fun sendUpdateNotification() {
    val notificationManager = applicationContext.getSystemService<NotificationManager>()
    createNotificationChannel(notificationManager)

    val pendingIntent = UpdateDownloadService.showUpdatePendingIntent(applicationContext)

    val notificationBuilder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
      .setSmallIcon(R.drawable.notifications_icon)
      .setContentTitle(applicationContext.getString(MR.strings.new_update_available.resourceId))
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setContentIntent(pendingIntent)
      .setAutoCancel(true)

    notificationManager?.notify(NOTIFICATION_ID, notificationBuilder.build())
  }

  private fun createNotificationChannel(notificationManager: NotificationManager?) {
    if (notificationManager == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

    val name = "App Updates"
    val importance = NotificationManager.IMPORTANCE_DEFAULT
    val channel = NotificationChannel(CHANNEL_ID, name, importance)

    notificationManager.createNotificationChannel(channel)
  }
}
