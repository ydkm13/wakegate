package com.wakegate
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.ActivityOptions
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private lateinit var aurora: Aurora
    private lateinit var pager: Pager
    private lateinit var greet: TextView
    private lateinit var clock: DotText
    private lateinit var date: TextView
    private lateinit var warn: TextView
    private lateinit var dial: DialView
    private lateinit var gateText: TextView
    private lateinit var wakeBtn: TextView
    private lateinit var tasksCard: LinearLayout
    private lateinit var water: WaterView
    private lateinit var waterNum: DotText
    private lateinit var waterSub: TextView
    private lateinit var yearSub: TextView
    private lateinit var homeGrid: LinearLayout
    private lateinit var dock: LinearLayout
    private lateinit var libGrid: LinearLayout
    private lateinit var dots: LinearLayout
    private lateinit var search: EditText
    private lateinit var thread: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var input: EditText
    private lateinit var vaultBox: LinearLayout
    private lateinit var lockLayer: FrameLayout
    private lateinit var pinTitle: TextView
    private lateinit var pinSub: TextView
    private lateinit var pinDots: LinearLayout
    private val contents = mutableListOf<LinearLayout>()
    private val pages = mutableListOf<View>()
    private val hist = JSONArray()
    private val h = Handler(Looper.getMainLooper())
    private var lastPage = 1
    private var lastFrac = -1f
    private var showHidden = false
    private var unlocked = false
    private var pinBuf = ""
    private var pinFirst = ""
    private var pendingId = ""
    private var auroraAnim: ValueAnimator? = null
    private var all: List<ResolveInfo> = emptyList()
    private var byPkg: Map<String, ResolveInfo> = emptyMap()
    private val ink = Pal.ink
    private val muted = Pal.muted
    private val rose = Pal.rose
    private val sys = "You are a warm, concise personal assistant for a student's 2027 plan: wake at 5:30, lights out 9:30, a daily homework block, workouts, more water, fewer energy drinks, a clean room, reading, and baking. Keep answers short and kind."
    private val offRec = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) { lock() } }

    // ---------- small helpers ----------
    private fun lab(ri: ResolveInfo) = ri.loadLabel(packageManager).toString()
    private fun getL(k: String) = (Gate.p(this).getString(k, "") ?: "").split(",").filter { it.isNotEmpty() }
    private fun putL(k: String, l: List<String>) { Gate.p(this).edit().putString(k, l.joinToString(",")).apply() }
    private fun glass(r: Int, a: Int) = GradientDrawable().apply { cornerRadius = dp(r).toFloat(); setColor(a) }
    private fun tv(t: String, sp: Float, col: Int = Pal.ink, serif: Boolean = false) = TextView(this).apply {
        text = t; textSize = sp; setTextColor(col); if (serif) typeface = Typeface.SERIF
    }
    private fun lp(w: Int, hh: Int, top: Int = 0) = LinearLayout.LayoutParams(w, hh).apply { topMargin = dp(top) }
    private fun chip(t: String) = tv(t, 12f, Pal.rose).apply { setPadding(dp(12), dp(5), dp(12), dp(5)); background = glass(20, 0x26D9547C) }
    private fun pillBtn(t: String) = tv(t, 15f, Color.WHITE).apply {
        gravity = Gravity.CENTER
        setPadding(dp(22), dp(11), dp(22), dp(11))
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Pal.rose, Pal.gold)).apply { cornerRadius = dp(26).toFloat() }
    }
    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(16))
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xB3FFFFFF.toInt(), 0x66FFFFFF)).apply {
            cornerRadius = dp(30).toFloat(); setStroke(dp(1), 0xCCFFFFFF.toInt())
        }
        elevation = dp(4).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
    }
    private fun header(title: String, chipText: String? = null): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(tv(title, 19f, Pal.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        if (chipText != null) addView(chip(chipText).apply { setOnClickListener { pager.settle(0) } })
    }
    private fun hm(ms: Long): String { val m = ms / 60000; return "${m / 60}:${"%02d".format(m % 60)}" }
    private fun mmss(ms: Long): String { val s = ms / 1000; return "${s / 60}:${"%02d".format(s % 60)}" }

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

    // ---------- lifecycle ----------
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.setBackgroundDrawable(ColorDrawable(0xFFFFEEF1.toInt()))
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        loadApps()
        if (!Gate.p(this).contains("dock")) putL("dock", defaults())

        aurora = Aurora(this)
        val root = FrameLayout(this)
        root.addView(aurora, FrameLayout.LayoutParams(-1, -1))
        pager = Pager(this, 3)
        pager.addView(chatPage(), FrameLayout.LayoutParams(-1, -1))
        pager.addView(homePage(), FrameLayout.LayoutParams(-1, -1))
        pager.addView(libPage(), FrameLayout.LayoutParams(-1, -1))
        for (i in 0 until 3) pages.add(pager.getChildAt(i))

        dots = LinearLayout(this).apply { gravity = Gravity.CENTER }
        repeat(3) {
            dots.addView(View(this).apply {
                background = glass(4, Pal.rose)
                layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply { setMargins(dp(4), 0, dp(4), 0) }
            })
        }
        dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6)); background = glass(34, 0x59FFFFFF)
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), dp(18))
            addView(dots, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
            addView(dock, LinearLayout.LayoutParams(-1, -2))
        }
        pager.onPos = { onPos(it) }
        pager.onSettle = { onSettle(it) }
        root.addView(pager, FrameLayout.LayoutParams(-1, -1))
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        setContentView(root)
        registerReceiver(offRec, IntentFilter(Intent.ACTION_SCREEN_OFF))
        rebuild()
        renderVault()
        pager.post { stagger(contents[1]) }
    }

    override fun onDestroy() { unregisterReceiver(offRec); super.onDestroy() }

    override fun onResume() {
        super.onResume()
        Gate.autoAwake(this)
        val n = all.size
        loadApps()
        if (n != all.size) rebuild()
        buildTasks(); updateWater(false); updateYear()
        if (auroraAnim == null) {
            auroraAnim = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
                duration = 70000; repeatCount = ValueAnimator.INFINITE
                interpolator = android.view.animation.LinearInterpolator()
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

    override fun onNewIntent(i: Intent?) { super.onNewIntent(i); pager.settle(1) }
    override fun onBackPressed() { pager.settle(1) }
    private fun tick() { refresh(); h.postDelayed({ tick() }, 1000) }

    // ---------- page motion ----------
    private fun onPos(p: Float) {
        for (i in pages.indices) {
            val a = Math.min(1f, Math.abs(p - i))
            pages[i].alpha = 1f - a * 0.8f
            pages[i].scaleX = 1f - a * 0.07f
            pages[i].scaleY = pages[i].scaleX
        }
        aurora.shift = p * resources.displayMetrics.widthPixels
        val da = 1f - Math.min(1f, Math.abs(p - 1f) * 1.6f)
        dock.alpha = da
        dock.visibility = if (da <= 0.02f) View.INVISIBLE else View.VISIBLE
        val near = Math.round(p).coerceIn(0, 2)
        for (i in 0 until 3) dots.getChildAt(i).alpha = if (i == near) 1f else 0.3f
    }

    private fun onSettle(i: Int) {
        if (i != 0) lock()
        if (i != lastPage) { lastPage = i; if (i != 0) stagger(contents[i]) }
    }

    private fun stagger(g: ViewGroup) {
        for (i in 0 until g.childCount) {
            val v = g.getChildAt(i)
            v.alpha = 0f; v.translationY = dp(22).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 60L).setDuration(520)
                .setInterpolator(DecelerateInterpolator(2f)).start()
        }
    }

    // ---------- home page ----------
    private fun homePage(): View {
        val s = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(52), dp(22), dp(170)) }
        greet = tv("", 12f, Pal.rose).apply { letterSpacing = 0.16f }
        clock = DotText(this, dp(8).toFloat())
        date = tv("", 16f, Pal.muted, true).apply { setPadding(0, dp(8), 0, dp(4)) }
        c.addView(greet); c.addView(clock, lp(-2, -2, 6)); c.addView(date)

        val g = card()
        g.addView(header("\uD83C\uDF19  Social time", "\u2726 AI coach"))
        warn = tv("Blocking is off. Tap to turn it on.", 13f, Pal.rose).apply {
            setPadding(0, dp(10), 0, 0)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        dial = DialView(this)
        gateText = tv("", 15f, Pal.ink, true).apply { gravity = Gravity.CENTER }
        wakeBtn = pillBtn("I'm awake").apply { setOnClickListener { Gate.logAwake(this@MainActivity); refresh() } }
        g.addView(warn); g.addView(dial, lp(-1, -2, 6)); g.addView(gateText, lp(-1, -2, 4))
        g.addView(wakeBtn, lp(-2, -2, 12).apply { gravity = Gravity.CENTER_HORIZONTAL })
        c.addView(g)

        tasksCard = card()
        c.addView(tasksCard)
        buildTasks()

        val w = card()
        w.addView(header("\uD83D\uDCA7  Water", "\u2726 AI coach"))
        val wr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        water = WaterView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, 0, 0) }
        waterNum = DotText(this, dp(5).toFloat())
        waterSub = tv("", 14f, Pal.muted, true)
        val br = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        br.addView(pillBtn("+ glass").apply { setOnClickListener { addWater(1) } })
        br.addView(chip("\u2212").apply { textSize = 18f; setOnClickListener { addWater(-1) } }, lp(-2, -2).apply { leftMargin = dp(10) })
        col.addView(waterNum); col.addView(waterSub, lp(-2, -2, 4)); col.addView(br, lp(-2, -2, 12))
        wr.addView(water, LinearLayout.LayoutParams(dp(96), dp(128))); wr.addView(col)
        w.addView(wr, lp(-1, -2, 10))
        c.addView(w)
        updateWater(false)

        val m = card()
        m.addView(header("\uD83C\uDFCB\uFE0F  Move my body", "\u2726 AI coach"))
        m.addView(tv("Goal: 3 workouts a week", 14f, Pal.muted, true), lp(-2, -2, 6))
        m.addView(SlideView(this).apply { onDone = { markTask("move", true) } }, lp(-1, dp(58), 12))
        c.addView(m)

        val b = card()
        b.addView(header("\uD83C\uDF2C  Breathe"))
        b.addView(OrbView(this), lp(-1, dp(210), 6))
        c.addView(b)

        val y = card()
        y.addView(header("\uD83C\uDF38  2027"))
        yearSub = tv("", 14f, Pal.muted, true)
        y.addView(yearSub, lp(-2, -2, 4))
        y.addView(YearGrid(this) { idx -> dayDone(idx) }, lp(-1, -2, 10))
        c.addView(y)
        updateYear()

        c.addView(tv("Apps", 22f, Pal.ink, true).apply { setPadding(dp(4), dp(24), 0, 0) })
        homeGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(homeGrid)
        s.addView(c)
        contents.add(c)
        return s
    }

    private fun taskList(): List<Pair<String, String>> {
        val d = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        val l = mutableListOf("bed" to "Make my bed")
        l.add("move" to when (d) {
            Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY -> "Workout 20 min"
            Calendar.TUESDAY, Calendar.THURSDAY -> "Walk or yoga 15 min"
            else -> "Easy stretch"
        })
        if (Gate.weekday()) l.add("hw" to "Homework block")
        l.add("room" to "5-minute room reset")
        l.add("read" to "Read 10 pages")
        l.add("night" to "Screens off 9:00, lights out 9:30")
        return l
    }

    private fun buildTasks() {
        tasksCard.removeAllViews()
        val list = taskList()
        val q = Gate.p(this)
        val d = Gate.day()
        val done = list.count { q.getBoolean("t_${d}_${it.first}", false) }
        tasksCard.addView(header("\u2728  Today's plan", "\u2726 AI coach"))
        tasksCard.addView(tv("$done of ${list.size} done", 13f, Pal.muted, true), lp(-2, -2, 2))
        list.forEach { (id, label) ->
            val on = q.getBoolean("t_${d}_$id", false)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            val ck = tv(if (on) "\u2713" else "", 15f, Color.WHITE).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (on) setColor(Pal.rose) else { setColor(0x00000000); setStroke(dp(2), Pal.rose) }
                }
            }
            val lb = tv(label, 17f, if (on) Pal.muted else Pal.ink, true).apply {
                if (on) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            }
            row.addView(ck, LinearLayout.LayoutParams(dp(28), dp(28)))
            row.addView(lb, lp(-2, -2).apply { leftMargin = dp(14) })
            row.setOnClickListener {
                row.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                markTask(id, !on)
            }
            tasksCard.addView(row)
        }
    }

    private fun markTask(id: String, v: Boolean) {
        val q = Gate.p(this)
        val d = Gate.day()
        val list = taskList()
        q.edit().putBoolean("t_${d}_$id", v).apply()
        val n = list.count { q.getBoolean("t_${d}_${it.first}", false) }
        q.edit().putInt("dn_$d", n * 100 / list.size).apply()
        buildTasks()
    }

    private fun dayDone(idx: Int): Float {
        val cal = Calendar.getInstance()
        cal.set(2027, 0, 1)
        cal.add(Calendar.DAY_OF_YEAR, idx)
        val key = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
        return Gate.p(this).getInt("dn_$key", 0) / 100f
    }

    private fun addWater(n: Int) {
        val k = "w_${Gate.day()}"
        val q = Gate.p(this)
        q.edit().putInt(k, (q.getInt(k, 0) + n).coerceIn(0, 20)).apply()
        updateWater(true)
    }

    private fun updateWater(anim: Boolean) {
        val g = Gate.p(this).getInt("w_${Gate.day()}", 0)
        waterNum.text = g.toString()
        waterSub.text = "of 8 glasses  \u00B7  ${"%.2f".format(g * 0.25f)} L"
        water.setLevel(g / 8f, anim)
    }

    private fun updateYear() {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val d = cal.get(Calendar.DAY_OF_YEAR)
        yearSub.text = if (y == 2027) "${365 - d} days left  \u00B7  day $d" else if (y < 2027) "Your year starts Jan 1" else "2027 is complete"
    }

    private fun refresh() {
        val now = Date()
        clock.text = SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
        date.text = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now)
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        greet.text = (if (hr < 12) "Good morning" else if (hr < 17) "Good afternoon" else "Good evening").uppercase()
        val left = Gate.left(this)
        val t = System.currentTimeMillis()
        val ua = Gate.unlockAt(this)
        gateText.text = when {
            left <= 0L -> "Daily limit reached. Social apps are locked until tomorrow."
            Gate.weekday() && Gate.wakeAt(this) == 0L -> "Locked until you wake up."
            t < ua -> "Unlocks in ${mmss(ua - t)}"
            else -> "Open now. 1h 30m is shared across all four apps."
        }
        dial.center = hm(left)
        dial.caption = "left today"
        val f = left / Gate.BUDGET.toFloat()
        if (Math.abs(f - lastFrac) > 0.004f) { lastFrac = f; dial.animateTo(f) } else dial.invalidate()
        wakeBtn.visibility = if (Gate.weekday() && Gate.wakeAt(this) == 0L) View.VISIBLE else View.GONE
        warn.visibility = if (blockingOn()) View.GONE else View.VISIBLE
    }

    // ---------- apps ----------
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
        if (hp.isEmpty()) homeGrid.addView(tv("Swipe left for your App Library.\nPress and hold an app to put it here.", 14f, Pal.muted, true).apply { setPadding(0, dp(10), 0, 0) })
        else rows(homeGrid, hp, true)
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
                libGrid.addView(tv(l, 22f, Pal.rose, true).apply { setPadding(dp(4), dp(20), 0, dp(2)) })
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
        lock()
        startActivity(i, ActivityOptions.makeScaleUpAnimation(v, 0, 0, v.width, v.height).toBundle())
    }

    private fun libPage(): View {
        val s = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(52), dp(24), dp(60)) }
        c.addView(tv("App Library", 36f, Pal.ink, true))
        search = EditText(this).apply {
            hint = "Search apps"; setTextColor(ink); setHintTextColor(muted); setSingleLine()
            setPadding(dp(18), dp(10), dp(18), dp(10)); background = glass(26, 0x66FFFFFF)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14); bottomMargin = dp(6) }
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(e: Editable?) { buildLib() }
                override fun beforeTextChanged(a: CharSequence?, b: Int, c2: Int, d: Int) {}
                override fun onTextChanged(a: CharSequence?, b: Int, c2: Int, d: Int) {}
            })
        }
        libGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val toggle = tv("Show hidden apps", 13f, Pal.muted).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(26), 0, 0)
            setOnClickListener { showHidden = !showHidden; text = if (showHidden) "Hide hidden apps" else "Show hidden apps"; buildLib() }
        }
        c.addView(search); c.addView(libGrid); c.addView(toggle)
        s.addView(c)
        contents.add(c)
        return s
    }

    // ---------- studio (locked) ----------
    private fun chatPage(): View {
        val frame = FrameLayout(this)
        chatScroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(52), dp(24), dp(170)) }
        c.addView(tv("Studio", 42f, Pal.ink, true))
        c.addView(tv("Your planner vault and AI coach", 15f, Pal.muted, true))
        val vh = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(24), 0, dp(8)) }
        vh.addView(tv("Planner vault", 22f, Pal.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        vh.addView(pillBtn("+ Add").apply { textSize = 13f; setPadding(dp(16), dp(8), dp(16), dp(8)); setOnClickListener { pickImage() } })
        c.addView(vh)
        vaultBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(vaultBox)
        c.addView(tv("Ask me", 22f, Pal.ink, true).apply { setPadding(0, dp(28), 0, dp(4)) })
        thread = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(thread)
        addMsg("Hi! Ask me anything about your day.", false, false)
        input = EditText(this).apply {
            hint = "Type here"; background = null; textSize = 17f
            setTextColor(ink); setHintTextColor(muted); setPadding(0, dp(22), 0, dp(8))
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND; setSingleLine()
            setOnEditorActionListener { _, _, _ -> submit(); true }
        }
        c.addView(input)
        c.addView(View(this).apply { setBackgroundColor(0x66D9547C) }, LinearLayout.LayoutParams(-1, dp(1)))
        c.addView(tv("Send  \u2192", 16f, Pal.rose).apply { setPadding(0, dp(14), 0, 0); setOnClickListener { submit() } })
        c.addView(tv("Set AI key", 12f, Pal.muted).apply { setPadding(0, dp(30), 0, 0); setOnClickListener { setKey() } })
        c.addView(tv("Turn on blocking (one time)", 12f, Pal.muted).apply {
            setPadding(0, dp(12), 0, 0)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        chatScroll.addView(c)
        contents.add(c)
        frame.addView(chatScroll, FrameLayout.LayoutParams(-1, -1))
        frame.addView(buildLock(), FrameLayout.LayoutParams(-1, -1))
        return frame
    }

    private fun hasPin() = Gate.p(this).contains("pin")
    private fun pinHash(s: String) = MessageDigest.getInstance("SHA-256").digest(("wg$s").toByteArray()).joinToString("") { "%02x".format(it) }

    private fun buildLock(): View {
        lockLayer = FrameLayout(this).apply { background = ColorDrawable(0xF2FFEEF1.toInt()); isClickable = true }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(30), dp(80), dp(30), dp(40))
        }
        col.addView(tv("\uD83D\uDD12", 34f))
        pinTitle = tv("", 26f, Pal.ink, true)
        pinSub = tv("", 14f, Pal.muted, true)
        col.addView(pinTitle, lp(-2, -2, 10)); col.addView(pinSub, lp(-2, -2, 4))
        pinDots = LinearLayout(this).apply { gravity = Gravity.CENTER }
        repeat(4) {
            pinDots.addView(View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Pal.rose) }
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { setMargins(dp(9), 0, dp(9), 0) }
            })
        }
        col.addView(pinDots, lp(-2, -2, 26))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "\u232B")
        keys.chunked(3).forEach { rw ->
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rw.forEach { k ->
                val kv = tv(k, 26f, Pal.ink, true).apply {
                    gravity = Gravity.CENTER
                    if (k.isNotEmpty()) {
                        background = glass(40, 0x59FFFFFF)
                        setOnClickListener { v ->
                            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            v.animate().scaleX(0.88f).scaleY(0.88f).setDuration(70).withEndAction {
                                v.animate().scaleX(1f).scaleY(1f).setInterpolator(OvershootInterpolator(3f)).setDuration(200).start()
                            }.start()
                            pinKey(k)
                        }
                    }
                }
                r.addView(kv, LinearLayout.LayoutParams(dp(76), dp(76)).apply { setMargins(dp(10), dp(8), dp(10), dp(8)) })
            }
            col.addView(r)
        }
        col.addView(tv("Forgot code?", 12f, Pal.muted).apply {
            setPadding(0, dp(18), 0, 0)
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setMessage("To reset your code, clear Wake Gate's storage: Settings > Apps > Wake Gate > Storage > Clear data. This also removes your saved planners.")
                    .setPositiveButton("OK", null).show()
            }
        })
        lockLayer.addView(col, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_HORIZONTAL))
        updatePinUi()
        return lockLayer
    }

    private fun updatePinUi() {
        pinTitle.text = if (!hasPin()) (if (pinFirst.isEmpty()) "Create a 4-digit code" else "Confirm your code") else "Welcome back"
        pinSub.text = if (!hasPin()) "This locks your planner vault and AI." else "Enter your code"
        for (i in 0 until 4) pinDots.getChildAt(i).alpha = if (i < pinBuf.length) 1f else 0.25f
    }

    private fun lock() {
        unlocked = false; pinBuf = ""; pinFirst = ""
        lockLayer.visibility = View.VISIBLE
        lockLayer.alpha = 1f
        lockLayer.translationY = 0f
        updatePinUi()
    }

    private fun unlock() {
        unlocked = true; pinBuf = ""; pinFirst = ""
        lockLayer.animate().alpha(0f).translationY(-dp(40).toFloat()).setDuration(450).withEndAction {
            lockLayer.visibility = View.GONE
        }.start()
    }

    private fun shake() {
        ObjectAnimator.ofFloat(pinDots, "translationX", 0f, -dp(10).toFloat(), dp(10).toFloat(), -dp(6).toFloat(), dp(6).toFloat(), 0f)
            .setDuration(380).start()
    }

    private fun pinKey(k: String) {
        if (k == "\u232B") pinBuf = pinBuf.dropLast(1) else if (pinBuf.length < 4) pinBuf += k
        updatePinUi()
        if (pinBuf.length == 4) h.postDelayed({ pinDone() }, 120)
    }

    private fun pinDone() {
        val code = pinBuf
        if (!hasPin()) {
            if (pinFirst.isEmpty()) { pinFirst = code; pinBuf = ""; updatePinUi() }
            else if (pinFirst == code) { Gate.p(this).edit().putString("pin", pinHash(code)).apply(); unlock() }
            else { shake(); pinFirst = ""; pinBuf = ""; updatePinUi() }
        } else {
            if (Gate.p(this).getString("pin", "") == pinHash(code)) unlock()
            else { shake(); pinBuf = ""; updatePinUi() }
        }
    }

    // ---------- planner vault ----------
    private fun vault(): JSONArray {
        val q = Gate.p(this)
        if (!q.contains("vault")) {
            val seed = JSONArray()
                .put(JSONObject().put("id", "s1").put("title", "Glass wellness planner")
                    .put("prompt", "Build me a personalized 2027 planner as a Claude artifact in a dark frosted-glass style. Cards for: Sleep (tick-mark dial gauge, 'phone away 30 min before bed'), Food and water (a glass that fills, +glass and +bottle buttons, segmented progress), Move my body (slide to complete, quick workout), Breathe (tap orb), Supplements, Habit of the week, a pink pixel heat-map of the year, an AI coach chip on every card, dotted LED numerals, and a 'Your stars' screen. Pre-fill it with my goals and schedule, and make it editable and mobile friendly."))
                .put(JSONObject().put("id", "s2").put("title", "Life balance dashboard")
                    .put("prompt", "Build me a 2027 life dashboard as a Claude artifact in a teal glass style: a vision quote card, '2027 in numbers' stat tiles (tasks done, books read, water, savings, journaling days), weekly task bars, a habits wave chart, goals of the year by life area with progress lines, an energy bar chart by day, a life balance wheel with a weeks-left grid, and an all-habits list with tick counters. Use my goals and pre-fill everything."))
            q.edit().putString("vault", seed.toString()).apply()
        }
        return JSONArray(q.getString("vault", "[]"))
    }

    private fun renderVault() {
        vaultBox.removeAllViews()
        val a = vault()
        if (a.length() == 0) vaultBox.addView(tv("Tap + Add to save a planner screenshot and its prompt.", 14f, Pal.muted, true))
        for (i in 0 until a.length()) vaultBox.addView(vaultCard(a.getJSONObject(i)), lp(-1, -2, 12))
    }

    private fun vaultCard(o: JSONObject): View {
        val id = o.getString("id")
        val title = o.getString("title")
        val prompt = o.getString("prompt")
        val c = card()
        val f = File(filesDir, "$id.jpg")
        if (f.exists()) {
            val iv = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageBitmap(BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = 2 }))
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, ol: Outline) { ol.setRoundRect(0, 0, v.width, v.height, dp(22).toFloat()) }
                }
                clipToOutline = true
            }
            c.addView(iv, LinearLayout.LayoutParams(-1, dp(190)))
        } else {
            c.addView(tv(title.take(1), 40f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Pal.rose, Pal.gold)).apply { cornerRadius = dp(22).toFloat() }
            }, LinearLayout.LayoutParams(-1, dp(120)))
        }
        c.addView(tv(title, 19f, Pal.ink, true), lp(-2, -2, 10))
        c.addView(tv(prompt, 13f, Pal.muted).apply { maxLines = 4; ellipsize = TextUtils.TruncateAt.END }, lp(-2, -2, 4))
        val br = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        br.addView(chip("Copy prompt").apply {
            setOnClickListener {
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("prompt", prompt))
                Toast.makeText(this@MainActivity, "Copied. Paste it into Claude.", Toast.LENGTH_SHORT).show()
            }
        })
        br.addView(chip("Ask AI").apply {
            setOnClickListener {
                ask("Here is a planner idea I love. Turn it into a concrete daily plan for me with sections and habits: $prompt")
                chatScroll.post { chatScroll.smoothScrollTo(0, thread.top) }
            }
        }, lp(-2, -2).apply { leftMargin = dp(8) })
        br.addView(chip("Delete").apply {
            setOnClickListener {
                val a = vault()
                val n = JSONArray()
                for (i in 0 until a.length()) if (a.getJSONObject(i).getString("id") != id) n.put(a.getJSONObject(i))
                Gate.p(this@MainActivity).edit().putString("vault", n.toString()).apply()
                File(filesDir, "$id.jpg").delete()
                renderVault()
            }
        }, lp(-2, -2).apply { leftMargin = dp(8) })
        c.addView(br, lp(-2, -2, 12))
        return c
    }

    private fun pickImage() {
        pendingId = "p" + System.currentTimeMillis()
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 7)
    }

    private fun saveImage(uri: Uri, id: String): Boolean {
        try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var s = 1
            while (o.outWidth / s > 1600 || o.outHeight / s > 1600) s *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = s }
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return false
            File(filesDir, "$id.jpg").outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            return true
        } catch (e: Exception) { return false }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 7 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        val id = pendingId
        if (!saveImage(uri, id)) { Toast.makeText(this, "Couldn't read that image", Toast.LENGTH_SHORT).show(); return }
        val t = EditText(this).apply { hint = "Name (for example Glass wellness planner)" }
        val p = EditText(this).apply {
            hint = "Paste the prompt"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4; gravity = Gravity.TOP
        }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0); addView(t); addView(p) }
        AlertDialog.Builder(this).setTitle("New planner").setView(box)
            .setPositiveButton("Save") { _, _ ->
                val a = vault()
                a.put(JSONObject().put("id", id).put("title", t.text.toString().ifBlank { "My planner" }).put("prompt", p.text.toString()))
                Gate.p(this).edit().putString("vault", a.toString()).apply()
                renderVault()
            }
            .setNegativeButton("Cancel") { _, _ -> File(filesDir, "$id.jpg").delete() }
            .show()
    }

    // ---------- AI chat ----------
    private fun setKey() {
        val e = EditText(this).apply { hint = "Paste your free Groq key" }
        AlertDialog.Builder(this).setTitle("AI key").setView(e)
            .setPositiveButton("Save") { _, _ -> Gate.p(this).edit().putString("key", e.text.toString().trim()).apply() }
            .show()
    }

    private fun addMsg(t: String, user: Boolean, scroll: Boolean = true): TextView {
        val v = TextView(this).apply {
            text = t; setTextColor(if (user) muted else ink); textSize = if (user) 14f else 17f
            typeface = if (user) Typeface.create(Typeface.SERIF, Typeface.ITALIC) else Typeface.SERIF
            setPadding(0, dp(16), 0, 0); alpha = 0f; translationY = dp(14).toFloat()
        }
        thread.addView(v)
        v.animate().alpha(1f).translationY(0f).setDuration(420).start()
        if (scroll) chatScroll.post { chatScroll.smoothScrollTo(0, chatScroll.getChildAt(0).height) }
        return v
    }

    private fun typeOut(v: TextView, full: String) {
        ValueAnimator.ofInt(0, full.length).apply {
            duration = (full.length * 16L).coerceIn(300L, 4000L)
            addUpdateListener { v.text = full.substring(0, it.animatedValue as Int) }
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
        val v = addMsg("...", false)
        val pa = ObjectAnimator.ofFloat(v, "alpha", 0.3f, 1f).apply {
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
                val code = c.responseCode
                val txt = (if (code < 300) c.inputStream else c.errorStream).bufferedReader().readText()
                if (code >= 300) {
                    val m = try { JSONObject(txt).getJSONObject("error").getString("message") } catch (e: Exception) { txt.take(120) }
                    runOnUiThread { pa.cancel(); v.alpha = 1f; v.text = "AI error $code: $m" }
                    return@Thread
                }
                val out = JSONObject(txt).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
                runOnUiThread {
                    pa.cancel(); v.alpha = 1f; typeOut(v, out)
                    hist.put(JSONObject().put("role", "assistant").put("content", out))
                }
            } catch (e: Exception) {
                runOnUiThread { pa.cancel(); v.alpha = 1f; v.text = "Couldn't reach the AI. Check your internet connection." }
            }
        }.start()
    }
}