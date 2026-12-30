package com.lavidacambius.dataguard

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

class MainActivity : Activity() {

    private lateinit var usage: TextView
    private lateinit var button: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 100, 56, 56)
            setBackgroundColor(Color.rgb(15, 17, 22))
        }
        val title = TextView(this).apply {
            text = "DATAGUARD\nWi-Fi used today"
            textSize = 22f
            setTextColor(Color.WHITE)
        }
        usage = TextView(this).apply {
            textSize = 40f
            setTextColor(Color.WHITE)
            setPadding(0, 40, 0, 40)
        }
        button = Button(this)

        layout.addView(title)
        layout.addView(usage)
        layout.addView(button)
        setContentView(layout)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    @Suppress("DEPRECATION")
    private fun refresh() {
        val ops = getSystemService(AppOpsManager::class.java)
        val allowed = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName
        ) == AppOpsManager.MODE_ALLOWED

        if (!allowed) {
            usage.text = "-- MB"
            button.text = "Grant usage access"
            button.setOnClickListener {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            return
        }

        val midnight = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val bucket = getSystemService(NetworkStatsManager::class.java)
            .querySummaryForDevice(
                ConnectivityManager.TYPE_WIFI, null,
                midnight, System.currentTimeMillis()
            )

        usage.text = "%.1f MB".format((bucket.rxBytes + bucket.txBytes) / 1048576.0)
        button.text = "Refresh"
        button.setOnClickListener { refresh() }
    }
}
