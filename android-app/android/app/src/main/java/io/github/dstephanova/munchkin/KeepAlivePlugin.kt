package io.github.dstephanova.munchkin

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin

/** Lets the web app keep thinking when you leave it: start() before asking the AI, stop() when the answer is in. */
@CapacitorPlugin(name = "KeepAlive")
class KeepAlivePlugin : Plugin() {
    private var active = 0

    @PluginMethod
    fun start(call: PluginCall) {
        try {
            val i = Intent(context, ThinkingService::class.java).putExtra("text", call.getString("text") ?: "Munchkin is thinking…")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(i) else context.startService(i)
            active++
            call.resolve(JSObject().put("ok", true))
        } catch (e: Exception) {
            call.resolve(JSObject().put("ok", false).put("error", e.message))
        }
    }

    @PluginMethod
    fun stop(call: PluginCall) {
        active = maxOf(0, active - 1)
        if (active == 0) context.stopService(Intent(context, ThinkingService::class.java))
        // tell you the answer is ready, if you're not looking at the app
        val done = call.getString("done")
        if (done != null && !isVisible()) {
            ThinkingService.ensureChannels(context)
            val n = ThinkingService.baseNotification(context, ThinkingService.CHANNEL_DONE, done).setAutoCancel(true).build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                nm.notify(ThinkingService.ID_DONE, n)
            }
        }
        call.resolve()
    }

    /** Ask once to show notifications (Android 13+); the thinking still works without it. */
    @PluginMethod
    fun askNotifications(call: PluginCall) {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7301)
        }
        call.resolve()
    }

    private fun isVisible(): Boolean = activity?.hasWindowFocus() == true && !activity.isFinishing
}
