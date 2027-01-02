package utils

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import dev.icerock.moko.resources.format
import mehiz.abdallah.progres.BuildConfig
import mehiz.abdallah.progres.MainActivity
import mehiz.abdallah.progres.R
import mehiz.abdallah.progres.core.TAG
import mehiz.abdallah.progres.i18n.MR
import presentation.SPEED_SAMPLES
import presentation.UpdateDownload
import presentation.UpdateState
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val MAX_REDIRECTS = 6
private val REDIRECTS = setOf(301, 302, 303, 307, 308)
private val DOWNLOAD_HOSTS = setOf("github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com")
import kotlin.concurrent.thread

/**
 * Downloads the new APK as a foreground service, so it keeps going when the app is closed or in the
 * background, with its progress in the notification bar.
 * Everything except the byte copying runs on the main thread.
 */
class UpdateDownloadService : Service() {

  private class Task {
    @Volatile var cancelled = false

    @Volatile var received = 0L

    @Volatile var total = 0L
    var lastReceived = 0L
    var lastTime = SystemClock.elapsedRealtime()
    var speed = 0L
    var speeds = listOf<Long>()
  }

  private val handler = Handler(Looper.getMainLooper())
  private var task: Task? = null
  private var wakeLock: PowerManager.WakeLock? = null

  private val tick = object : Runnable {
    override fun run() {
      val current = task ?: return
      publish(current)
      handler.postDelayed(this, TICK_MS)
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val url = intent?.getStringExtra(EXTRA_URL)
    // Android requires this right away after startForegroundService, even if we then stop.
    ServiceCompat.startForeground(
      this,
      PROGRESS_ID,
      progressNotification(this, UpdateDownload.state.value as? UpdateState.Downloading ?: UpdateState.Downloading()),
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
    )
    when {
      intent?.action == ACTION_CANCEL -> {
        task?.cancelled = true
        UpdateDownload.state.value = UpdateState.Idle
        finish()
      }
      url != null && task == null -> download(url)
      task == null -> finish()
    }
    return START_NOT_STICKY
  }

  private fun download(url: String) {
    val current = Task()
    task = current
    NotificationManagerCompat.from(this).cancel(RESULT_ID)
    wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
      .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "progres:update")
      .apply { acquire(WAKE_LOCK_MS) }
    publish(current)
    handler.postDelayed(tick, TICK_MS)

    thread {
      var part: File? = null
      val success = try {
        val file = File.createTempFile("update", ".part", cacheDir).also { part = it }
        copy(url, file, current)
        !current.cancelled && file.renameTo(apkFile(this))
      } catch (e: Exception) {
        Log.e(TAG, "Update download failed: ${e.message}")
        false
      }
      part?.delete()
      handler.post { if (task === current) onDownloadEnded(success) }
    }
  }

  /** Follows redirects by hand, so that every address on the way is checked. */
  private fun open(url: String): HttpURLConnection {
    var address = URL(url)
    repeat(MAX_REDIRECTS) {
      if (!address.isTrusted()) throw IOException("Untrusted download address: ${address.host}")
      val connection = address.openConnection() as HttpURLConnection
      connection.connectTimeout = TIMEOUT_MS
      connection.readTimeout = TIMEOUT_MS
      connection.instanceFollowRedirects = false
      // without compression the server tells the real size
      connection.setRequestProperty("Accept-Encoding", "identity")
      if (connection.responseCode !in REDIRECTS) return connection
      val next = connection.getHeaderField("Location")
      connection.disconnect()
      address = URL(address, next ?: throw IOException("Redirect without an address"))
    }
    throw IOException("Too many redirects")
  }

  private fun URL.isTrusted() = protocol == "https" && userInfo == null && host.lowercase() in DOWNLOAD_HOSTS

  private fun copy(url: String, file: File, current: Task) {
    val connection = open(url)
    try {
      if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
      current.total = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: 0
      connection.inputStream.use { input ->
        file.outputStream().use { output ->
          val buffer = ByteArray(BUFFER_SIZE)
          while (!current.cancelled) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            current.received += read
          }
        }
      }
      if (!current.cancelled && current.total > 0 && current.received != current.total) {
        throw IOException("Incomplete download")
      }
    } finally {
      connection.disconnect()
    }
  }

  private fun publish(current: Task) {
    val now = SystemClock.elapsedRealtime()
    val elapsed = now - current.lastTime
    if (elapsed >= TICK_MS / 2) {
      val received = current.received
      val instant = (received - current.lastReceived) * 1000 / elapsed
      // smoothed so the number stays readable
      current.speed = if (current.speed == 0L) instant else (current.speed * 6 + instant * 4) / 10
      current.speeds = (current.speeds + current.speed).takeLast(SPEED_SAMPLES)
      current.lastReceived = received
      current.lastTime = now
    }
    val notifications = NotificationManagerCompat.from(this)
    val state = UpdateState.Downloading(
      received = current.received,
      total = current.total,
      bytesPerSecond = current.speed,
      speeds = current.speeds,
      notificationsBlocked = !notifications.areNotificationsEnabled(),
    )
    UpdateDownload.state.value = state
    notify(this, PROGRESS_ID, progressNotification(this, state))
  }

  private fun onDownloadEnded(success: Boolean) {
    UpdateDownload.state.value = if (success) UpdateState.Ready else UpdateState.Failed
    val title = if (success) {
      text(this, "Update ready to install", "Mise à jour prête à installer", "التحديث جاهز للتثبيت")
    } else {
      text(this, "Update download failed", "Échec du téléchargement de la mise à jour", "فشل تنزيل التحديث")
    }
    val tap = if (success) {
      PendingIntent.getActivity(this, 2, installIntent(this), PENDING_FLAGS)
    } else {
      showUpdatePendingIntent(this)
    }
    val result = NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.notifications_icon)
      .setContentTitle(title)
      .setContentIntent(tap)
      .setAutoCancel(true)
      .build()
    finish()
    notify(this, RESULT_ID, result)
    // Android ignores this when the app is in the background; the notification covers that case.
    if (success) openInstaller(this)
  }

  private fun finish() {
    task = null
    handler.removeCallbacks(tick)
    wakeLock?.let { if (it.isHeld) it.release() }
    wakeLock = null
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  override fun onDestroy() {
    task?.let {
      it.cancelled = true
      UpdateDownload.state.value = UpdateState.Failed
    }
    task = null
    handler.removeCallbacks(tick)
    wakeLock?.let { if (it.isHeld) it.release() }
    super.onDestroy()
  }

  companion object {
    const val EXTRA_SHOW_UPDATE = "show_update"
    private const val EXTRA_URL = "url"
    private const val ACTION_CANCEL = "cancel_update"
    private const val CHANNEL_ID = "update_download_channel"
    private const val PROGRESS_ID = 1006
    private const val RESULT_ID = 1007
    private const val TICK_MS = 500L
    private const val TIMEOUT_MS = 30_000
    private const val BUFFER_SIZE = 64 * 1024
    private const val WAKE_LOCK_MS = 30 * 60 * 1000L
    private const val PENDING_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun start(context: Context, url: String) {
      val state = UpdateDownload.state.value
      if (state is UpdateState.Downloading || state == UpdateState.Ready && apkFile(context).exists()) return
      UpdateDownload.state.value = UpdateState.Downloading()
      val intent = Intent(context, UpdateDownloadService::class.java).putExtra(EXTRA_URL, url)
      ContextCompat.startForegroundService(context, intent)
    }

    fun cancel(context: Context) {
      if (UpdateDownload.state.value !is UpdateState.Downloading) return
      ContextCompat.startForegroundService(context, cancelIntent(context))
    }

    fun openInstaller(context: Context) {
      if (!apkFile(context).exists()) {
        UpdateDownload.state.value = UpdateState.Idle
        return
      }
      try {
        context.startActivity(installIntent(context))
      } catch (e: Exception) {
        Log.e(TAG, "Could not open the installer: ${e.message}")
      }
    }

    fun showUpdatePendingIntent(context: Context): PendingIntent {
      val intent = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        .putExtra(EXTRA_SHOW_UPDATE, true)
      return PendingIntent.getActivity(context, 1, intent, PENDING_FLAGS)
    }

    private fun apkFile(context: Context) = File(context.cacheDir, "update.apk")

    private fun cancelIntent(context: Context) =
      Intent(context, UpdateDownloadService::class.java).setAction(ACTION_CANCEL)

    private fun installIntent(context: Context): Intent {
      val uri = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".provider", apkFile(context))
      return Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun text(context: Context, en: String, fr: String, ar: String) =
      when (MR.strings.ui_lang.format().toString(context)) {
        "fr" -> fr
        "ar" -> ar
        else -> en
      }

    private fun createChannel(context: Context) {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
      // low importance: updating the progress never makes a sound
      val channel = NotificationChannel(
        CHANNEL_ID,
        text(context, "Update download", "Téléchargement de mise à jour", "تنزيل التحديث"),
        NotificationManager.IMPORTANCE_LOW,
      )
      (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
        .createNotificationChannel(channel)
    }

    private fun progressNotification(context: Context, state: UpdateState.Downloading): Notification {
      createChannel(context)
      val speed = state.bytesPerSecond
      val speedText = if (speed >= 1024 * 1024) {
        "${speed * 10 / (1024 * 1024) / 10.0} MB/s"
      } else {
        "${speed / 1024} KB/s"
      }
      return NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.notifications_icon)
        .setContentTitle(text(context, "Downloading update", "Téléchargement de la mise à jour", "جارٍ تنزيل التحديث"))
        .setContentText("${state.percent}%  |  $speedText")
        .setProgress(100, state.percent, state.total <= 0)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setContentIntent(showUpdatePendingIntent(context))
        .addAction(
          0,
          text(context, "Cancel", "Annuler", "إلغاء"),
          PendingIntent.getService(context, 3, cancelIntent(context), PENDING_FLAGS),
        )
        .build()
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun notify(context: Context, id: Int, notification: Notification) {
      val manager = NotificationManagerCompat.from(context)
      if (manager.areNotificationsEnabled()) manager.notify(id, notification)
    }
  }
}
