package com.codesun.sungrab.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

/**
 * Android 14+ / API 36 safe dataSync Foreground Service displaying real-time download progress.
 *
 * Avoids calling startForegroundService() repeatedly during progress updates: the service is
 * started once per active queue session and progress updates are posted directly through
 * NotificationManager.notify(). All foreground transitions are guarded so restricted OS
 * policies (e.g. HyperOS/MIUI/Android 15-16) can never crash the app.
 */
class DownloadForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSafely()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Downloading media…"
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: "Preparing transfer"
        val progress = intent?.getIntExtra(EXTRA_PROGRESS, -1) ?: -1
        val notification = buildNotification(this, title, text, progress)

        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        }.getOrElse {
            // Fall back to a normal notification and stop cleanly instead of crashing the process.
            postNotificationSafely(this, notification)
            false
        }

        isRunning = started
        if (!started) {
            stopSelf(startId)
        } else if (!shouldStayAlive) {
            stopSafely()
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15+ / API 35-36 dataSync timeout guard: stop gracefully without ANR/crash.
        stopSafely()
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    private fun stopSafely() {
        isRunning = false
        runCatching {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        runCatching {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            mgr?.cancel(NOTIFICATION_ID)
        }
        stopSelf()
    }

    companion object {
        const val CHANNEL_ID = "sungrab_downloads"
        const val UPDATE_CHANNEL_ID = "sungrab_engine_updates"
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.codesun.sungrab.ACTION_START_NOTIFICATION"
        const val ACTION_STOP = "com.codesun.sungrab.ACTION_STOP_SERVICE"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TEXT = "extra_text"
        const val EXTRA_PROGRESS = "extra_progress"

        @Volatile
        private var isRunning: Boolean = false

        @Volatile
        private var shouldStayAlive: Boolean = false

        @Volatile
        private var lastStartAttemptMs: Long = 0L

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                val dlChannel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_downloads),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.notification_channel_downloads_desc)
                    setShowBadge(false)
                }
                val updateChannel = NotificationChannel(
                    UPDATE_CHANNEL_ID,
                    context.getString(R.string.notification_channel_updates),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.notification_channel_updates_desc)
                }
                mgr.createNotificationChannel(dlChannel)
                mgr.createNotificationChannel(updateChannel)
            }
        }

        fun buildNotification(
            context: Context,
            title: String,
            text: String,
            progressPercent: Int
        ): Notification {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPendingIntent = PendingIntent.getActivity(
                context,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(contentPendingIntent)
                .setProgress(100, progressPercent.coerceIn(0, 100), progressPercent < 0)
                .build()
        }

        /**
         * Ensures the foreground service is started once when active downloads begin.
         * Falls back to a regular notification if the OS rejects foreground promotion.
         */
        fun startOrUpdate(context: Context, title: String, text: String, progressPercent: Int) {
            ensureChannel(context)
            shouldStayAlive = true
            val notification = buildNotification(context, title, text, progressPercent)
            val now = System.currentTimeMillis()
            if (isRunning || (now - lastStartAttemptMs < 1500L)) {
                postNotificationSafely(context, notification)
                return
            }
            lastStartAttemptMs = now
            val started = runCatching {
                val intent = Intent(context, DownloadForegroundService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_TITLE, title)
                    putExtra(EXTRA_TEXT, text)
                    putExtra(EXTRA_PROGRESS, progressPercent)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            }.getOrDefault(false)

            if (!started) {
                postNotificationSafely(context, notification)
            }
        }

        /**
         * Lightweight progress notification update that never invokes startForegroundService().
         */
        fun updateProgress(context: Context, title: String, text: String, progressPercent: Int) {
            postNotificationSafely(context, buildNotification(context, title, text, progressPercent))
        }

        /**
         * Stops the foreground service safely without triggering startForegroundService errors.
         */
        fun stop(context: Context) {
            shouldStayAlive = false
            isRunning = false
            runCatching {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                mgr?.cancel(NOTIFICATION_ID)
            }
            runCatching {
                context.stopService(Intent(context, DownloadForegroundService::class.java))
            }
        }

        private fun postNotificationSafely(context: Context, notification: Notification) {
            runCatching {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                mgr?.notify(NOTIFICATION_ID, notification)
            }
        }
    }
}
