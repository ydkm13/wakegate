package com.wakegate
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.ActivityOptions
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*

class Aurora(c: Context) : View(c) {
    var t = 0f
    var shift = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cols = intArrayOf(0xC8FFA9C4.toInt(), 0xC8FFD2A0.toInt(), 0xB4FFC4DA.toInt(), 0xB4FFE6B0.toInt())
    private val fx = intArrayOf(1, 2, 1, 2)
    private val fy = intArrayOf(1, 1, 2, 3)
    private var sh: List<RadialGradient> = emptyList()
    private var r = 0f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        r = Math.max(w, h) * 0.7f
        sh = cols.map { RadialGradient(0f, 0f, r, it, it and 0x00FFFFFF, Shader.TileMode.CLAMP) }
    }

    override fun onDraw(cv: Canvas) {
        cv.drawColor(0xFFFFEEF1.toInt())
        val w = width.toFloat(); val h = height.toFloat()
        for (i in sh.indices) {
            val x = w * (0.5f + 0.4f * Math.sin((t * fx[i] + i * 1.7f).toDouble()).toFloat()) - shift * (0.12f + 0.05f * i)
            val y = h * (0.5f + 0.4f * Math.cos((t * fy[i] + i * 2.3f).toDouble()).toFloat())
            p.shader = sh[i]
            cv.save(); cv.translate(x, y); cv.drawCircle(0f, 0f, r, p); cv.restore()
        }
    }
}

class MainActivity : Activity() {
    private lateinit var aurora: Aurora
    private lateinit var pager: HorizontalScrollView
    private lateinit var greet: TextView
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var status: TextView
    private lateinit var warn: TextView
    private lateinit var dot: View
    private lateinit var track: View
    private lateinit var fill: View
    private lateinit var homeGrid: LinearLayout
    private lateinit var dock: LinearLayout
    private lateinit var libGrid: LinearLayout
    private lateinit var dots: LinearLayout
    private lateinit var search: EditText
    private lateinit var thread: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var input: EditText
    private val contents = mutableListOf<LinearLayout>()
    private val pages = mutableListOf<View>()
    private val hist = JSONArray()
    private val h = Handler(Looper.getMainLooper())
    private var W = 0
    private var startPage = 1
    private var lastPage = 1
    private var showHidden = false
    private var snap: ValueAnimator? = null
    private var auroraAnim: ValueAnimator? = null
    private var vt: VelocityTracker? = null
    private var all: List<ResolveInfo> = emptyList()
    private var byPkg: Map<String, ResolveInfo> = emptyMap()
    private val ink = Color.parseColor("#3B1F2B")
    private val muted = Color.parseColor("#8A6572")
    private val rose = Color.parseColor("#D9547C")
    private val gold = Color.parseColor("#F0A63A")
    private val sys = "You are a warm, concise personal assistant for a student's 2027 plan: wake at 5:30, lights out 9:30, a daily homework block, workouts, more water, fewer energy drinks, a clean room, reading, and baking. Keep answers short and kind."

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()
    private fun lab(ri: ResolveInfo) = ri.loadLabel(packageManager).toString()
    private fun getL(k: String) = (Gate.p(this).getString(k, "") ?: "").split(",").filter { it.isNotEmpty() }
    private fun putL(k: String, l: List<String>) { Gate.p(this).edit().putString(k, l.joinToString(",")).apply() }
    private fun glass(r: Int, a: String) = GradientDrawable().apply { cornerRadius = dp(r).toFloat(); setColor(Color.parseColor(a)) }

    private fun loadApps() {
        val pm = packageManager
        all = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { lab(it).lowercase() }
        byPkg = all.associateBy { it.activityInfo.packageName }
    }

    private fun defaults(): List<String> {
        val pm = packageManager
        val ints = listOf(Intent(Intent.ACTION_DIAL), Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")), Intent("android.media.action.IMAGE_CAPTURE"))
        return ints.mapNotNull { pm.resolveActivity(it, 0)?.activityInfo?.packageName }
            .filter { it != "android" && it != packageName }.distinct().take(4)
    }

    private fun blockingOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return s.contains("$packageName/")
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.setBackgroundDrawable(ColorDrawable(0xFFFFEEF1.toInt()))
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        W = resources.displayMetrics.widthPixels
        loadApps()
        if (!Gate.p(this).contains("dock")) putL("dock", defaults())

        aurora = Aurora(this)
        val root = FrameLayout(this)
        root.addView(aurora, FrameLayout.LayoutParams(-1, -1))
        pager = object : HorizontalScrollView(this@MainActivity) { override fun fling(v: Int) {} }.apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(chatPage(), homePage(), libPage()).forEach {
            row.addView(it, LinearLayout.LayoutParams(W, -1)); pages.add(it)
        }
        pager.addView(row)
        root.addView(pager, FrameLayout.LayoutParams(-1, -1))

        dots = LinearLayout(this).apply { gravity = Gravity.CENTER }
        repeat(3) { dots.addView(View(this).apply {
            background = glass(4, "#D9547C"); layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { setMargins(dp(4), 0, dp(4), 0) }
        }) }
        dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6)); background = glass(34, "#38FFFFFF")
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), dp(18))
            addView(dots, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            addView(dock, LinearLayout.LayoutParams(-1, -2))
        }
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)

        pager.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    snap?.cancel(); vt?.recycle(); vt = VelocityTracker.obtain(); vt?.addMovement(e)
                    startPage = Math.round(pager.scrollX / W.toFloat())
                }
                MotionEvent.ACTION_MOVE -> vt?.addMovement(e)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    vt?.addMovement(e); vt?.computeCurrentVelocity(1000)
                    val vx = vt?.xVelocity ?: 0f
                    vt?.recycle(); vt = null
                    val dx = pager.scrollX - startPage * W
                    var t = startPage
                    if (vx < -700 || dx > W * 0.25) t = startPage + 1
                    else if (vx > 700 || dx < -W * 0.25) t = startPage - 1
                    goTo(t.coerceIn(0, 2))
                }
            }
            false
        }
        pager.setOnScrollChangeListener { _, x, _, _, _ -> motion(x) }
        rebuild()
        pager.post { pager.scrollTo(W, 0); motion(W); stagger(contents[1]) }
    }

    private fun goTo(i: Int) {
        snap?.cancel()
        val to = i * W
        snap = ValueAnimator.ofInt(pager.scrollX, to).apply {
            duration = 430; interpolator = DecelerateInterpolator(2.2f)
            addUpdateListener { pager.scrollTo(it.animatedValue as Int, 0) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: Animator) { if (pager.scrollX == to) settle(i) }
            })
            start()
        }
    }

    private fun settle(i: Int) { if (i != lastPage) { lastPage = i; stagger(contents[i]) } }

    private fun stagger(g: ViewGroup) {
        for (i in 0 until g.childCount) {
            val v = g.getChildAt(i)
            v.alpha = 0f; v.translationY = dp(22).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 60L).setDuration(520)
                .setInterpolator(DecelerateInterpolator(2f)).start()
        }
    }

    private fun motion(x: Int) {
        aurora.shift = x.toFloat()
        pages.forEachIndexed { i, p ->
            val d = (x - i * W).toFloat()
            val a = Math.abs(d / W).coerceAtMost(1f)
            p.alpha = 1f - a * 0.7f
            p.scaleX = 1f - a * 0.05f; p.scaleY = p.scaleX
            p.translationX = -d * 0.15f
        }
        val da = 1f - ((x - W).coerceAtLeast(0).toFloat() / W).coerceAtMost(1f)
        dock.alpha = da
        dock.visibility = if (da <= 0.02f) View.INVISIBLE else View.VISIBLE
        val near = Math.round(x / W.toFloat()).coerceIn(0, 2)
        for (i in 0 until 3) dots.getChildAt(i).alpha = if (i == near) 1f else 0.3f
    }

    private fun chatPage(): View {
        chatScroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(28), dp(36), dp(28), dp(170)) }
        c.addView(TextView(this).apply { text = "Ask me"; textSize = 40f; typeface = Typeface.SERIF; setTextColor(ink) })
        thread = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(thread)
        addMsg("Hi! Ask me anything about your day.", false)
        input = EditText(this).apply {
            hint = "Type here"; background = null; textSize = 17f
            setTextColor(ink); setHintTextColor(muted); setPadding(0, dp(22), 0, dp(8))
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND; setSingleLine()
            setOnEditorActionListener { _, _, _ -> submit(); true }
        }
        c.addView(input)
        c.addView(View(this).apply { setBackgroundColor(Color.parseColor("#66D9547C")) }, LinearLayout.LayoutParams(-1, dp(1)))
        c.addView(TextView(this).apply {
            text = "Send  \u2192"; textSize = 16f; setTextColor(rose); setPadding(0, dp(14), 0, 0)
            setOnClickListener { submit() }
        })
        c.addView(TextView(this).apply {
            text = "Set AI key"; textSize = 12f; setTextColor(muted); setPadding(0, dp(30), 0, 0); setOnClickListener { setKey() }
        })
        c.addView(TextView(this).apply {
            text = "Turn on blocking (one time)"; textSize = 12f; setTextColor(muted); setPadding(0, dp(12), 0, 0)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        chatScroll.addView(c); contents.add(c); return chatScroll
    }

    private fun homePage(): View {
        val s = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(28), dp(36), dp(28), dp(170)) }
        greet = TextView(this).apply { textSize = 13f; letterSpacing = 0.14f; setTextColor(rose) }
        clock = TextView(this).apply {
            textSize = 88f; typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL); setTextColor(ink)
            includeFontPadding = false
        }
        date = TextView(this).apply { textSize = 17f; typeface = Typeface.SERIF; setTextColor(muted); setPadding(0, dp(2), 0, dp(22)) }
        dot = View(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(rose) }
            ObjectAnimator.ofFloat(this, "alpha", 0.3f, 1f).apply {
                duration = 1100; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; start()
            }
        }
        status = TextView(this).apply { textSize = 15f; typeface = Typeface.SERIF; setTextColor(ink); setPadding(dp(10), 0, 0, 0) }
        val srow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(dot, LinearLayout.LayoutParams(dp(9), dp(9))); addView(status)
        }
        fill = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(rose, gold)).apply { cornerRadius = dp(2).toFloat() }
            pivotX = 0f
        }
        track = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#22D9547C"))
            addView(fill, FrameLayout.LayoutParams(-1, -1))
            layoutParams = LinearLayout.LayoutParams(-1, dp(3)).apply { topMargin = dp(12) }
        }
        warn = TextView(this).apply {
            text = "Blocking is off. Tap to turn it on."; textSize = 13f; setTextColor(rose); setPadding(0, dp(12), 0, 0)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        homeGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(30), 0, 0) }
        c.addView(greet); c.addView(clock); c.addView(date); c.addView(srow); c.addView(track); c.addView(warn); c.addView(homeGrid)
        s.addView(c); contents.add(c); return s
    }

    private fun libPage(): View {
        val s = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(36), dp(24), dp(60)) }
        c.addView(TextView(this).apply { text = "App Library"; textSize = 36f; typeface = Typeface.SERIF; setTextColor(ink) })
        search = EditText(this).apply {
            hint = "Search apps"; setTextColor(ink); setHintTextColor(muted); setSingleLine()
            setPadding(dp(18), dp(10), dp(18), dp(10)); background = glass(26, "#40FFFFFF")
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14); bottomMargin = dp(6) }
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(e: Editable?) { buildLib() }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c2: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c2: Int, d: Int) {}
            })
        }
        libGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val toggle = TextView(this).apply {
            text = "Show hidden apps"; textSize = 13f; setTextColor(muted); gravity = Gravity.CENTER; setPadding(0, dp(26), 0, 0)
            setOnClickListener { showHidden = !showHidden; text = if (showHidden) "Hide hidden apps" else "Show hidden apps"; buildLib() }
        }
        c.addView(search); c.addView(libGrid); c.addView(toggle)
        s.addView(c); contents.add(c); return s
    }

    private fun appView(pkg: String, labels: Boolean, dim: Boolean = false): View? {
        val ri = byPkg[pkg] ?: return null
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(8), 0, dp(8)); alpha = if (dim) 0.45f else 1f
            addView(ImageView(context).apply {
                setImageDrawable(ri.loadIcon(packageManager))
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) }
                }
                clipToOutline = true; elevation = dp(3).toFloat()
                layoutParams = LinearLayout.LayoutParams(dp(58), dp(58))
            })
            if (labels) addView(TextView(context).apply {
                text = lab(ri); textSize = 11f; gravity = Gravity.CENTER; maxLines = 1; setTextColor(ink); setPadding(0, dp(5), 0, 0)
            })
            setOnClickListener { v ->
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                v.animate().scaleX(0.86f).scaleY(0.86f).setDuration(90).withEndAction {
                    v.animate().scaleX(1f).scaleY(1f).setInterpolator(OvershootInterpolator(3f)).setDuration(260).start()
                    open(pkg, v)
                }.start()
            }
            setOnLongClickListener { v -> v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); menu(pkg); true }
        }
    }

    private fun rows(parent: LinearLayout, pkgs: List<String>, labels: Boolean, dimIf: (String) -> Boolean = { false }) {
        pkgs.chunked(4).forEach { chunk ->
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            chunk.forEach { p -> appView(p, labels, dimIf(p))?.let { r.addView(it, LinearLayout.LayoutParams(0, -2, 1f)) } }
            repeat(4 - chunk.size) { r.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }
            parent.addView(r)
        }
    }

    private fun buildHome() {
        homeGrid.removeAllViews()
        val hp = getL("home").filter { byPkg.containsKey(it) }
        if (hp.isEmpty()) homeGrid.addView(TextView(this).apply {
            text = "Swipe left for your App Library.\nPress and hold an app to put it here."
            textSize = 14f; typeface = Typeface.SERIF; setTextColor(muted); setPadding(0, dp(10), 0, 0)
        }) else rows(homeGrid, hp, true)
    }

    private fun buildDock() {
        dock.removeAllViews()
        getL("dock").filter { byPkg.containsKey(it) }.forEach { p ->
            appView(p, false)?.let { dock.addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
        }
    }

    private fun buildLib() {
        libGrid.removeAllViews()
        val q = search.text.toString().trim().lowercase()
        val hid = getL("hidden")
        val list = all.filter {
            val p = it.activityInfo.packageName
            (showHidden || p !in hid) && (q.isEmpty() || lab(it).lowercase().contains(q))
        }
        if (q.isNotEmpty()) { rows(libGrid, list.map { it.activityInfo.packageName }, true) { it in hid }; return }
        list.groupBy { lab(it).firstOrNull()?.uppercaseChar()?.takeIf { c -> c.isLetter() }?.toString() ?: "#" }
            .toSortedMap().forEach { (l, items) ->
                libGrid.addView(TextView(this).apply {
                    text = l; textSize = 22f; typeface = Typeface.SERIF; setTextColor(rose); setPadding(dp(4), dp(20), 0, dp(2))
                })
                rows(libGrid, items.map { it.activityInfo.packageName }, true) { it in hid }
            }
    }

    private fun rebuild() { buildHome(); buildDock(); buildLib() }

    private fun menu(pkg: String) {
        val home = getL("home"); val hid = getL("hidden"); val dk = getL("dock")
        val items = arrayOf(
            if (pkg in home) "Remove from home screen" else "Add to home screen",
            if (pkg in dk) "Remove from dock" else "Put in dock",
            if (pkg in hid) "Unhide app" else "Hide app")
        AlertDialog.Builder(this).setItems(items) { _, w ->
            when (w) {
                0 -> putL("home", if (pkg in home) home - pkg else home + pkg)
                1 -> if (pkg in dk) putL("dock", dk - pkg)
                     else if (dk.size < 4) putL("dock", dk + pkg)
                     else Toast.makeText(this, "Dock is full", Toast.LENGTH_SHORT).show()
                else -> {
                    putL("hidden", if (pkg in hid) hid - pkg else hid + pkg)
                    if (pkg !in hid) { putL("home", home - pkg); putL("dock", dk - pkg) }
                }
            }
            rebuild()
        }.show()
    }

    private fun open(pkg: String, v: View) {
        if (pkg in Gate.BLOCKED && !Gate.allowed(this)) {
            Toast.makeText(this, Gate.message(this), Toast.LENGTH_SHORT).show(); return
        }
        val i = packageManager.getLaunchIntentForPackage(pkg) ?: return
        val o = ActivityOptions.makeScaleUpAnimation(v, 0, 0, v.width, v.height)
        startActivity(i, o.toBundle())
    }

    private fun setKey() {
        val e = EditText(this).apply { hint = "Paste your free Groq key" }
        AlertDialog.Builder(this).setTitle("AI key").setView(e)
            .setPositiveButton("Save") { _, _ -> Gate.p(this).edit().putString("key", e.text.toString().trim()).apply() }
            .show()
    }

    private fun addMsg(t: String, user: Boolean): TextView {
        val tv = TextView(this).apply {
            text = t; setTextColor(if (user) muted else ink); textSize = if (user) 14f else 17f
            typeface = if (user) Typeface.create(Typeface.SERIF, Typeface.ITALIC) else Typeface.SERIF
            setPadding(0, dp(16), 0, 0); alpha = 0f; translationY = dp(14).toFloat()
        }
        thread.addView(tv)
        tv.animate().alpha(1f).translationY(0f).setDuration(420).start()
        chatScroll.post { chatScroll.smoothScrollTo(0, chatScroll.getChildAt(0).height) }
        return tv
    }

    private fun typeOut(tv: TextView, full: String) {
        ValueAnimator.ofInt(0, full.length).apply {
            duration = (full.length * 16L).coerceIn(300L, 4000L)
            addUpdateListener { tv.text = full.substring(0, it.animatedValue as Int) }
            start()
        }
    }

    private fun submit() {
        val q = input.text.toString().trim()
        if (q.isNotEmpty()) { input.setText(""); ask(q) }
    }

    private fun ask(q: String) {
        val key = Gate.p(this).getString("key", "") ?: ""
        if (key.isEmpty()) { setKey(); return }
        addMsg(q, true)
        val tv = addMsg("...", false)
        val pa = ObjectAnimator.ofFloat(tv, "alpha", 0.3f, 1f).apply {
            duration = 700; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; start()
        }
        hist.put(JSONObject().put("role", "user").put("content", q))
        val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", sys))
        for (i in maxOf(0, hist.length() - 8) until hist.length()) msgs.put(hist.get(i))
        Thread {
            try {
                val body = JSONObject().put("model", "llama-3.3-70b-versatile").put("messages", msgs)
                val c = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.setRequestProperty("Authorization", "Bearer $key")
                c.setRequestProperty("Content-Type", "application/json")
                c.doOutput = true
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                val txt = (if (c.responseCode < 300) c.inputStream else c.errorStream).bufferedReader().readText()
                val out = JSONObject(txt).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
                runOnUiThread {
                    pa.cancel(); tv.alpha = 1f; typeOut(tv, out)
                    hist.put(JSONObject().put("role", "assistant").put("content", out))
                }
            } catch (e: Exception) {
                runOnUiThread { pa.cancel(); tv.alpha = 1f; tv.text = "Couldn't reach the AI. Check your key and internet." }
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        Gate.autoAwake(this)
        val n = all.size
        loadApps()
        if (n != all.size) rebuild()
        if (auroraAnim == null) {
            auroraAnim = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
                duration = 70000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
                addUpdateListener { aurora.t = it.animatedValue as Float; aurora.invalidate() }
                start()
            }
        }
        tick()
    }

    override fun onPause() {
        super.onPause()
        h.removeCallbacksAndMessages(null)
        auroraAnim?.cancel(); auroraAnim = null
    }

    override fun onNewIntent(i: Intent?) { super.onNewIntent(i); goTo(1) }
    override fun onBackPressed() { goTo(1) }
    private fun tick() { refresh(); h.postDelayed({ tick() }, 1000) }

    private fun refresh() {
        val now = Date()
        clock.text = SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
        date.text = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now)
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        greet.text = (if (hr < 12) "Good morning" else if (hr < 17) "Good afternoon" else "Good evening").uppercase()
        val left = Gate.p(this).getLong("until", 0) - System.currentTimeMillis()
        val dc = dot.background as GradientDrawable
        when {
            !Gate.weekday() -> { status.text = "Weekend: your apps are open"; dc.setColor(gold) }
            left > 0 -> { status.text = "Social apps open for ${left / 60000}:${"%02d".format(left / 1000 % 60)}"; dc.setColor(gold) }
            Gate.p(this).getString("day", "") == Gate.day() -> { status.text = "Social apps locked until tomorrow"; dc.setColor(rose) }
            else -> { status.text = "Social apps locked until you wake up"; dc.setColor(rose) }
        }
        val show = Gate.weekday() && left > 0
        track.visibility = if (show) View.VISIBLE else View.INVISIBLE
        if (show) fill.animate().scaleX((left / 1800000f).coerceIn(0f, 1f)).setDuration(950).setInterpolator(LinearInterpolator()).start()
        warn.visibility = if (blockingOn()) View.GONE else View.VISIBLE
    }
}
