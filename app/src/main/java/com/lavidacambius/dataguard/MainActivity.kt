
package com.lavidacambius.dataguard

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 50, 28, 28)
            setBackgroundColor(Color.rgb(15, 17, 22))
        }

        val title = TextView(this).apply {
            text = "DATAGUARD"
            textSize = 27f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
        }

        val subtitle = TextView(this).apply {
            text = "Your data. Your rules."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(0, 8, 0, 35)
        }

        val heading = TextView(this).apply {
            text = "DAILY DATA CONTROL"
            textSize = 13f
            setTextColor(Color.rgb(120, 190, 255))
            typeface = Typeface.DEFAULT_BOLD
        }

        val status = TextView(this).apply {
            text = "Monitoring: Not active yet"
            textSize = 17f
            setTextColor(Color.WHITE)
            setPadding(0, 20, 0, 20)
        }

        val reset = TextView(this).apply {
            text = "Daily reset: 12:00 AM"
            textSize = 15f
            setTextColor(Color.LTGRAY)
        }

        val network = TextView(this).apply {
            text = "Network coverage: Wi-Fi only"
            textSize = 15f
            setTextColor(Color.LTGRAY)
            setPadding(0, 14, 0, 0)
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(heading)
        layout.addView(status)
        layout.addView(reset)
        layout.addView(network)

        setContentView(layout)
    }
}
