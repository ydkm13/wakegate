package com.wakegate
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView
    private val h = Handler(Looper.getMainLooper())

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val l = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 140, 48, 48)
            setBackgroundColor(Color.parseColor("#FFE9EE"))
        }
        val title = TextView(this).apply { text = "Good morning"; textSize = 36f; typeface = Typeface.SERIF; setTextColor(Color.parseColor("#3B1F2B")) }
        status = TextView(this).apply { textSize = 18f; setPadding(0, 24, 0, 48); setTextColor(Color.parseColor("#8A6572")) }
        val awake = Button(this).apply {
            text = "I'm awake"
            setOnClickListener {
                if (!Gate.logAwake(this@MainActivity)) Toast.makeText(this@MainActivity, "Already logged today", Toast.LENGTH_SHORT).show()
                refresh()
            }
        }
        val acc = Button(this).apply {
            text = "Turn on blocking (one time)"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        l.addView(title); l.addView(status); l.addView(awake); l.addView(acc)
        setContentView(l)
    }

    override fun onResume() { super.onResume(); tick() }
    override fun onPause() { super.onPause(); h.removeCallbacksAndMessages(null) }
    private fun tick() { refresh(); h.postDelayed({ tick() }, 1000) }

    private fun refresh() {
        val left = Gate.p(this).getLong("until", 0) - System.currentTimeMillis()
        status.text = when {
            !Gate.weekday() -> "Weekend: your apps are open."
            left > 0 -> "Unlocked. ${left / 60000}:${"%02d".format(left / 1000 % 60)} left"
            Gate.p(this).getString("day", "") == Gate.day() -> "Locked until tomorrow."
            else -> "Locked. Tap I'm awake."
        }
    }
}
