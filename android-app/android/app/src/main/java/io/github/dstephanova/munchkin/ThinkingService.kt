package io.github.dstephanova.munchkin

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
import android.os.PowerManager

/**
 * Keeps Munchkin awake while the AI is answering, so leaving the app doesn't cut the answer off.
 * Shows a quiet "Munchkin is thinking…" notification while it runs, and stops by itself after 3 minutes.
 */
class ThinkingService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels(this)
        val text = intent?.getStringExtra("text") ?: "Munchkin is thinking…"
        val n = baseNotification(this, CHANNEL_THINKING, text).setOngoing(true).setProgress(0, 0, true).build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(ID_THINKING, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(ID_THINKING, n)
        }
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "munchkin:thinking").apply { acquire(3 * 60 * 1000L) }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_THINKING = "thinking"
        const val CHANNEL_DONE = "answers"
        const val ID_THINKING = 4101
        const val ID_DONE = 4102

        fun ensureChannels(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_THINKING) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL_THINKING, "Munchkin is thinking", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shown while Munchkin finishes an answer in the background"
                    setShowBadge(false)
                })
            }
            if (nm.getNotificationChannel(CHANNEL_DONE) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL_DONE, "Munchkin's answers", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "When an answer arrives while you're not in the app"
                })
            }
        }

        fun baseNotification(ctx: Context, channel: String, text: String): Notification.Builder {
            val open = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP }
            val pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(ctx, channel) else @Suppress("DEPRECATION") Notification.Builder(ctx)
            return b.setSmallIcon(R.drawable.ic_stat_munchkin).setContentTitle("Munchkin").setContentText(text).setContentIntent(pi).setColor(0xFF8B5CF6.toInt())
        }
    }
}
