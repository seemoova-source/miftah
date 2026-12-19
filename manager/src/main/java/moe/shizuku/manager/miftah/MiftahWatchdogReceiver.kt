package moe.shizuku.manager.miftah

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import moe.shizuku.manager.MainActivity
import moe.shizuku.manager.R
import rikka.shizuku.Shizuku

class MiftahWatchdogReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("miftah", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("watchdog", false)) return
        if (prefs.getBoolean("battery_mode", true)) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager
            val level = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
            if (level in 0..15) return
        }
        if (Shizuku.pingBinder()) return
        notifyDown(context, prefs.getBoolean("watchdog_sound", false))
    }

    private fun notifyDown(context: Context, sound: Boolean) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "حرس المِفتاح", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val pi = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("مِفتاح: الخدمة وقعت")
            .setContentText("اضغط لإعادة التفعيل")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(true)
            .apply { if (sound) setDefaults(NotificationCompat.DEFAULT_SOUND) else setSilent(true) }
            .build()
        nm.notify(9911, n)
    }

    companion object {
        const val CHANNEL = "miftah_watchdog"
    }
}
