package utils.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import mehiz.abdallah.progres.R
import utils.Reminder
import java.util.concurrent.TimeUnit

/** Shows one class or exam reminder at the time it was booked for. */
class ReminderWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

  override suspend fun doWork(): Result {
    // A reminder that Android held back for over an hour is no longer useful.
    if (System.currentTimeMillis() - inputData.getLong(AT, 0) > 3_600_000) return Result.success()
    val manager = applicationContext.getSystemService<NotificationManager>() ?: return Result.success()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      manager.createNotificationChannel(NotificationChannel(CHANNEL, "Timetable", NotificationManager.IMPORTANCE_HIGH))
    }
    val open = applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName)
    val text = inputData.getString(TEXT).orEmpty()
    val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
      .setSmallIcon(R.drawable.notifications_icon)
      .setContentTitle(inputData.getString(TITLE))
      .setContentText(text)
      .setStyle(NotificationCompat.BigTextStyle().bigText(text))
      .setContentIntent(PendingIntent.getActivity(applicationContext, 0, open, PendingIntent.FLAG_IMMUTABLE))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .build()
    manager.notify(inputData.getLong(AT, 0).hashCode() xor text.hashCode(), notification)
    return Result.success()
  }

  companion object {
    private const val TAG = "timetable_reminder"
    private const val CHANNEL = "timetable_reminders"
    private const val AT = "at"
    private const val TITLE = "title"
    private const val TEXT = "text"

    fun replace(context: Context, reminders: List<Reminder>) {
      val work = WorkManager.getInstance(context)
      work.cancelAllWorkByTag(TAG)
      val now = System.currentTimeMillis()
      reminders.forEach {
        work.enqueue(
          OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(it.atMillis - now, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(AT to it.atMillis, TITLE to it.title, TEXT to it.text))
            .addTag(TAG)
            .build(),
        )
      }
    }
  }
}
