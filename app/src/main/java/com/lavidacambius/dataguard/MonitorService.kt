package com.lavidacambius.dataguard

import android.app.*
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Intent
import android.net.ConnectivityManager
import android.os.*
import java.util.Calendar

class MonitorService : Service() {
    private val thread = HandlerThread("monitor").apply { start() }
    private val handler by lazy { Handler(thread.looper) }
    private val manager by lazy { getSystemService(NotificationManager::class.java) }

    private val check = object : Runnable {
        override fun run() {
            try { checkLimits() } catch (e: Exception) { e.printStackTrace() }
            handler.postDelayed(this, 60_000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        manager.createNotificationChannel(NotificationChannel(
            "monitor", "Monitoring", NotificationManager.IMPORTANCE_LOW))
        manager.createNotificationChannel(NotificationChannel(
            "warnings", "Data warnings", NotificationManager.IMPORTANCE_HIGH))
        startForeground(1, notice("monitor", "DataGuard", "Watching your Wi-Fi limits"))
        handler.removeCallbacks(check)
        handler.post(check)
        return START_STICKY
    }

    @Suppress("DEPRECATION")
    private fun checkLimits() {
        val now = Calendar.getInstance()
        val day = now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR)
        now.set(Calendar.HOUR_OF_DAY, 0)
        now.set(Calendar.MINUTE, 0)
        now.set(Calendar.SECOND, 0)

        val totals = HashMap<Int, Long>()
        val stats = getSystemService(NetworkStatsManager::class.java).querySummary(
            ConnectivityManager.TYPE_WIFI, null, now.timeInMillis, System.currentTimeMillis())
        val bucket = NetworkStats.Bucket()
        while (stats.hasNextBucket()) {
            stats.getNextBucket(bucket)
            totals[bucket.uid] = (totals[bucket.uid] ?: 0L) + bucket.rxBytes + bucket.txBytes
        }
        stats.close()

        val prefs = getSharedPreferences("dataguard", MODE_PRIVATE)
        warn("total", "All Wi-Fi", totals.values.sum(), prefs.getLong("limitMb", 500), day)
        prefs.all.keys.filter { it.startsWith("app_") }.forEach { key ->
            val pkg = key.removePrefix("app_")
            val info = try { packageManager.getApplicationInfo(pkg, 0) }
                       catch (e: Exception) { return@forEach }
            warn(pkg, info.loadLabel(packageManager).toString(),
                totals[info.uid] ?: 0L, prefs.getLong(key, 0), day)
        }
    }

    private fun warn(id: String, name: String, used: Long, limitMb: Long, day: Int) {
        if (limitMb <= 0) return
        val limit = limitMb * 1048576
        val left = (limit - used) * 100 / limit
        val level = when {
            used >= limit -> 0
            left <= 10 -> 10
            left <= 20 -> 20
            left <= 50 -> 50
            else -> return
        }
        val state = getSharedPreferences("warned", MODE_PRIVATE)
        val tag = "$day:$limitMb:"
        val last = state.getString(id, "") ?: ""
        if (last.startsWith(tag) && last.removePrefix(tag).toInt() <= level) return
        state.edit().putString(id, tag + level).apply()
        val text = if (level == 0) "Daily limit of $limitMb MB used up"
                   else "$level% or less left of $limitMb MB"
        manager.notify(id.hashCode(), notice("warnings", name, text))
    }

    private fun notice(channel: String, title: String, text: String) =
        Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(text)
            .build()

    override fun onDestroy() {
        thread.quit()
        super.onDestroy()
    }
}
