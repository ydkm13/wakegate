package com.wakegate
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var status: TextView
    private lateinit var reply: TextView
    private lateinit var scroll: ScrollView
    private val h = Handler(Looper.getMainLooper())
    private val ink = Color.parseColor("#3B1F2B")
    private val muted = Color.parseColor("#8A6572")
    private val blocked = setOf("com.instagram.android", "com.snapchat.android", "com.google.android.youtube",
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
    private val sys = "You are a warm, concise personal assistant for a student's 2027 plan: wake at 5:30, lights out 9:30, a daily homework block, workouts, more water, fewer energy drinks, a clean room, reading, and baking. Keep answers short and kind."

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(18), dp(20), dp(18))
        background = GradientDrawable().apply { cornerRadius = dp(28).toFloat(); setColor(Color.parseColor("#B3FFFFFF")) }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
    }

    private fun pill(t: String, primary: Boolean) = Button(this).apply {
        text = t
        isAllCaps = false
        setTextColor(if (primary) Color.WHITE else ink)
        background = GradientDrawable().apply {
            cornerRadius = dp(30).toFloat()
            setColor(Color.parseColor(if (primary) "#D9547C" else "#33D9547C"))
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        scroll = ScrollView(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FFE9EE"), Color.parseColor("#FFD9B8")))
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(64), dp(20), dp(40))
        }
        clock = TextView(this).apply { textSize = 64f; typeface = Typeface.SERIF; setTextColor(ink) }
        date = TextView(this).apply { textSize = 16f; setTextColor(muted) }
        col.addView(clock); col.addView(date)

        val gate = card()
        status = TextView(this).apply { textSize = 18f; typeface = Typeface.SERIF; setTextColor(ink); setPadding(0, 0, 0, dp(10)) }
        val awake = pill("I'm awake", true).apply {
            setOnClickListener {
                if (!Gate.logAwake(this@MainActivity))
                    Toast.makeText(this@MainActivity, "Already logged today", Toast.LENGTH_SHORT).show()
                refresh()
            }
        }
        gate.addView(status); gate.addView(awake); col.addView(gate)

        val chat = card()
        reply = TextView(this).apply { text = "Hi! Ask me anything about your day."; textSize = 15f; setTextColor(ink); setPadding(0, 0, 0, dp(10)) }
        val input = EditText(this).apply { hint = "Ask me anything"; setTextColor(ink); setHintTextColor(muted) }
        val send = pill("Send", true).apply { setOnClickListener { val q = input.text.toString().trim(); if (q.isNotEmpty()) { input.setText(""); ask(q) } } }
        val key = TextView(this).apply { text = "Set AI key"; textSize = 12f; setTextColor(muted); setPadding(0, dp(8), 0, 0); setOnClickListener { setKey() } }
        chat.addView(reply); chat.addView(input); chat.addView(send); chat.addView(key); col.addView(chat)

        val pm = packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        val grid = card()
        apps.chunked(4).forEach { row ->
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.forEach { r.addView(cell(it), LinearLayout.LayoutParams(0, -2, 1f)) }
            repeat(4 - row.size) { r.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }
            grid.addView(r)
        }
        col.addView(grid)

        val acc = TextView(this).apply {
            text = "Turn on blocking (one time)"; textSize = 13f; setTextColor(muted); gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        col.addView(acc)
        scroll.addView(col)
        setContentView(scroll)

        for (i in 0 until col.childCount) {
            val v = col.getChildAt(i)
            v.alpha = 0f; v.translationY = dp(30).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 90L).setDuration(550).start()
        }
    }

    private fun cell(ri: ResolveInfo): View {
        val pm = packageManager
        val pkg = ri.activityInfo.packageName
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(10), 0, dp(10))
            addView(ImageView(context).apply {
                setImageDrawable(ri.loadIcon(pm))
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
            })
            addView(TextView(context).apply {
                text = ri.loadLabel(pm); textSize = 11f; gravity = Gravity.CENTER; maxLines = 1; setTextColor(ink)
            })
            setOnClickListener {
                animate().scaleX(.9f).scaleY(.9f).setDuration(90).withEndAction {
                    scaleX = 1f; scaleY = 1f; open(pkg)
                }.start()
            }
        }
    }

    private fun open(pkg: String) {
        if (pkg in blocked && !Gate.allowed(this)) {
            Toast.makeText(this, Gate.message(this), Toast.LENGTH_SHORT).show(); return
        }
        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
    }

    private fun setKey() {
        val e = EditText(this).apply { hint = "Paste your free Groq key" }
        AlertDialog.Builder(this).setTitle("AI key").setView(e)
            .setPositiveButton("Save") { _, _ -> Gate.p(this).edit().putString("key", e.text.toString().trim()).apply() }
            .show()
    }

    private fun ask(q: String) {
        val key = Gate.p(this).getString("key", "") ?: ""
        if (key.isEmpty()) { setKey(); return }
        reply.text = "Thinking..."
        Thread {
            try {
                val msgs = JSONArray()
                    .put(JSONObject().put("role", "system").put("content", sys))
                    .put(JSONObject().put("role", "user").put("content", q))
                val body = JSONObject().put("model", "llama-3.3-70b-versatile").put("messages", msgs)
                val c = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.setRequestProperty("Authorization", "Bearer $key")
                c.setRequestProperty("Content-Type", "application/json")
                c.doOutput = true
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                val txt = (if (c.responseCode < 300) c.inputStream else c.errorStream).bufferedReader().readText()
                val out = JSONObject(txt).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
                runOnUiThread { reply.text = out }
            } catch (e: Exception) {
                runOnUiThread { reply.text = "Couldn't reach the AI. Check your key and internet." }
            }
        }.start()
    }

    override fun onResume() { super.onResume(); tick() }
    override fun onPause() { super.onPause(); h.removeCallbacksAndMessages(null) }
    override fun onNewIntent(i: Intent?) { super.onNewIntent(i); scroll.smoothScrollTo(0, 0) }
    override fun onBackPressed() {}
    private fun tick() { refresh(); h.postDelayed({ tick() }, 1000) }

    private fun refresh() {
        val now = Date()
        clock.text = SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
        date.text = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now)
        val left = Gate.p(this).getLong("until", 0) - System.currentTimeMillis()
        status.text = when {
            !Gate.weekday() -> "Weekend: your apps are open."
            left > 0 -> "Unlocked. ${left / 60000}:${"%02d".format(left / 1000 % 60)} left"
            Gate.p(this).getString("day", "") == Gate.day() -> "Locked until tomorrow."
            else -> "Good morning. Tap I'm awake."
        }
    }
}
