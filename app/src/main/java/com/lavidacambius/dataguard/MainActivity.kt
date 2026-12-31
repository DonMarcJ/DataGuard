package com.lavidacambius.dataguard

import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Calendar

class MainActivity : Activity() {

    private class Row(val pkg: String?, val name: String, val icon: Drawable?, val bytes: Long)

    private val bg = Color.rgb(13, 15, 22)
    private val card = Color.rgb(25, 29, 41)
    private val accent = Color.rgb(79, 140, 255)
    private val muted = Color.rgb(150, 158, 178)
    private val danger = Color.rgb(255, 92, 92)
    private var days = 1
    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(24))
        }
                val screen = FrameLayout(this)
        screen.addView(ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            addView(root)
        })
        val splash = android.webkit.WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            isClickable = true
            loadUrl("file:///android_asset/splash.html")
        }
        screen.addView(splash)
        setContentView(screen)

        splash.postDelayed({
            splash.animate().alpha(0f).setDuration(300).withEndAction {
                screen.removeView(splash)
                splash.destroy()
            }.start()
        }, 3500)
    }

           private var askedVpn = false

    override fun onResume() {
        super.onResume()
        load()
        if (!allowed()) return
        startForegroundService(Intent(this, MonitorService::class.java))
        val consent = VpnService.prepare(this)
        if (consent != null && !askedVpn) {
            askedVpn = true
            startActivityForResult(consent, 1)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(18).toFloat()
    }

    private fun label(value: String, size: Float, color: Int = Color.WHITE) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
        }

    private fun size(bytes: Long): String {
        val mb = bytes / 1048576.0
        return if (mb >= 1024) "%.2f GB".format(mb / 1024) else "%.1f MB".format(mb)
    }

    private fun bar(percent: Int, color: Int) =
        ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = percent
            progressTintList = ColorStateList.valueOf(color)
            progressBackgroundTintList = ColorStateList.valueOf(muted)
        }

    private fun button(value: String, selected: Boolean, action: () -> Unit) =
        label(value, 15f).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(14), dp(12), dp(14))
            background = shape(if (selected) accent else card)
            setOnClickListener { action() }
        }

    private fun spaced(view: View, top: Int = 12) {
        val params = LinearLayout.LayoutParams(-1, -2)
        params.topMargin = dp(top)
        root.addView(view, params)
    }

    @Suppress("DEPRECATION")
    private fun allowed() = getSystemService(AppOpsManager::class.java).checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName
    ) == AppOpsManager.MODE_ALLOWED

    private fun load() {
        root.removeAllViews()
        spaced(label("DataGuard", 28f).apply { typeface = Typeface.DEFAULT_BOLD }, 0)
        if (!allowed()) {
            spaced(label("Turn on usage access so DataGuard can see your Wi-Fi data.", 16f, muted))
            spaced(button("Grant access", true) {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }, 20)
            return
        }
        spaced(label("Loading...", 16f, muted))
        val period = days
        Thread {
            val rows = query(period)
            runOnUiThread { if (period == days) show(rows) }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun query(period: Int): List<Row> {
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1 - period)
        }.timeInMillis

        val totals = HashMap<Int, Long>()
        val stats = getSystemService(NetworkStatsManager::class.java).querySummary(
            ConnectivityManager.TYPE_WIFI, null, start, System.currentTimeMillis()
        )
        val bucket = NetworkStats.Bucket()
        while (stats.hasNextBucket()) {
            stats.getNextBucket(bucket)
            totals[bucket.uid] =
                (totals[bucket.uid] ?: 0L) + bucket.rxBytes + bucket.txBytes
        }
        stats.close()

        return totals.map { (uid, bytes) ->
            val pkg = packageManager.getPackagesForUid(uid)?.firstOrNull()
            val info = pkg?.let { packageManager.getApplicationInfo(it, 0) }
            Row(
                pkg,
                info?.loadLabel(packageManager)?.toString() ?: "System and other",
                info?.loadIcon(packageManager),
                bytes
            )
        }.filter { it.bytes > 0 }.sortedByDescending { it.bytes }
    }

    private fun show(rows: List<Row>) {
        root.removeViews(1, root.childCount - 1)
        val total = rows.sumOf { it.bytes }
        val prefs = getSharedPreferences("dataguard", MODE_PRIVATE)
        val limit = prefs.getLong("limitMb", 500)
        val percent = (total * 100 / (limit * 1048576)).toInt()

        val tabs = LinearLayout(this)
        listOf(1 to "Today", 7 to "7 days").forEach { (value, name) ->
            val params = LinearLayout.LayoutParams(0, -2, 1f)
            params.marginEnd = dp(8)
            tabs.addView(button(name, days == value) { days = value; load() }, params)
        }
        spaced(tabs, 16)

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(22))
            background = shape(card)
            addView(label("Wi-Fi used", 14f, muted))
            addView(label(size(total), 44f).apply { typeface = Typeface.DEFAULT_BOLD })
        }
        if (days == 1) {
            val over = percent >= 100
            hero.addView(bar(percent.coerceAtMost(100), if (over) danger else accent))
            hero.addView(label(
                "$percent% of $limit MB daily limit. Tap to change.",
                14f, if (over) danger else muted
            ))
            hero.setOnClickListener { editLimit(limit) }
        }
        spaced(hero)

        spaced(label("Apps", 18f), 24)
        if (rows.isEmpty()) spaced(label("No Wi-Fi data used yet.", 15f, muted))
        val biggest = rows.firstOrNull()?.bytes ?: 1L
        rows.forEach { row ->
            val line = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(14), dp(14), dp(14))
                background = shape(card)
            }
            line.addView(
                ImageView(this).apply { setImageDrawable(row.icon) },
                LinearLayout.LayoutParams(dp(42), dp(42))
            )
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), 0, 0, 0)
                addView(label(row.name, 16f))
                                val max = getSharedPreferences("dataguard", MODE_PRIVATE)
                    .getLong("app_${row.pkg}", 0)
                val note = if (max > 0) " · limit $max MB/day" else " · tap to set limit"
                addView(label(size(row.bytes) + note, 13f, muted))
                addView(bar((row.bytes * 100 / biggest).toInt(), accent))
            }
            line.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
                        row.pkg?.let { pkg ->
                line.setOnClickListener { editAppLimit(pkg, row.name) }
                        }
            spaced(line, 10)
        }
    }

    private fun editLimit(current: Long) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(current.toString())
        }
        AlertDialog.Builder(this)
            .setTitle("Daily limit (MB)")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val mb = input.text.toString().toLongOrNull()
                if (mb != null && mb > 0) {
                    getSharedPreferences("dataguard", MODE_PRIVATE)
                        .edit().putLong("limitMb", mb).apply()
                    load()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
        private fun editAppLimit(pkg: String, name: String) {
        val prefs = getSharedPreferences("dataguard", MODE_PRIVATE)
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "MB per day (empty = no limit)"
        }
        AlertDialog.Builder(this)
            .setTitle("$name limit")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val mb = input.text.toString().toLongOrNull()
                if (mb != null && mb > 0) prefs.edit().putLong("app_$pkg", mb).apply()
                else prefs.edit().remove("app_$pkg").apply()
                load()
            }
            .setNegativeButton("Cancel", null)
            .show()
        }
}
