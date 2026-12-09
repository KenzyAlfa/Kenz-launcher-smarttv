package com.smarttv.launcher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock

/**
 * Refresh cuaca otomatis tiap 30 menit (AlarmManager).
 * WorkManager tidak tersedia (tanpa dependensi eksternal), jadi memakai
 * AlarmManager + BroadcastReceiver framework — gratis & bawaan Android.
 */
class WeatherRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> schedule(context)
            ACTION_REFRESH -> {
                val pending = goAsync()
                Thread {
                    try {
                        Prefs.init(context)
                        val w = Api.fetchWeather(Prefs.latitude, Prefs.longitude)
                        if (w != null) {
                            Prefs.lastWeatherJson = Api.weatherToJson(w)
                            context.sendBroadcast(Intent("com.smarttv.launcher.DATA_UPDATED"))
                        }
                    } catch (e: Exception) { } finally {
                        pending.finish()
                    }
                }.start()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.smarttv.launcher.WEATHER_REFRESH"
        private const val INTERVAL_MS = 30 * 60 * 1000L // 30 menit

        fun schedule(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                context, 0,
                Intent(context, WeatherRefreshReceiver::class.java).setAction(ACTION_REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + INTERVAL_MS,
                INTERVAL_MS, pi
            )
        }

        /** Refresh sekarang (dipanggil dari Pengaturan). */
        fun refreshNow(context: Context) {
            context.sendBroadcast(
                Intent(context, WeatherRefreshReceiver::class.java).setAction(ACTION_REFRESH)
            )
        }
    }
}
