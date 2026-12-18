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
import android.speech.RecognizerIntent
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
    private lateinit var appDockContainer: LinearLayout
    private lateinit var dock: LinearLayout
    private lateinit var libGrid: LinearLayout
    private lateinit var dots: LinearLayout
    private lateinit var search: EditText
    private lateinit var thread: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var input: EditText
    private lateinit var vaultBox: LinearLayout
    private lateinit var eventsCard: LinearLayout
    private lateinit var notesCard: LinearLayout
    private lateinit var moodCard: LinearLayout
    private lateinit var coachRow: LinearLayout
    private var activeCoach = "Daily coach"
    private val plannerAnchors = linkedMapOf<String, View>()
    private var selectedDate = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private var undoSnapshot: Map<String, Any?>? = null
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
    private val sys = """You are Wake Gate's personal planner coach. You are inspired by a connected planner: the user can speak or type naturally, you understand their day, and you can propose updates that flow into their widgets and calendar.
Be warm, practical, encouraging, concise, and age-appropriate. The user is a student. Help with school planning, routines, movement, sleep habits, hydration reminders, creativity, home tasks, reading, and goals. Never shame the user or make productivity feel like punishment. Never give medical, diet, calorie, supplement, or financial advice. Do not assume the user's schedule; use the supplied planner context.
Return one valid JSON object only, with exactly these top-level keys: "reply" (a natural conversational answer) and "actions" (an array). Do not wrap it in markdown.
Each action must be one of:
{"type":"add_task","title":"short task"}
{"type":"complete_task","title":"existing task title"}
{"type":"add_water","amount":1}
{"type":"add_event","title":"event title","date":"YYYY-MM-DD","time":"HH:mm"}
{"type":"set_mood","mood":"one or two words"}
{"type":"add_note","text":"short note"}
Only propose actions clearly requested or directly implied by the user's message. Never invent events, dates, times, or completed tasks. If date/time is unclear, ask a question and return no action. Keep add_water amount between 1 and 4. Do not claim anything has changed yet. Actions are only proposals and the user must approve them. If the user asks for a plan or advice without requesting a change, return an empty actions array.
"""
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
    private fun chip(t: String) = tv(t, 12f, Pal.cyan).apply {
        setPadding(dp(12), dp(7), dp(12), dp(7))
        background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0x263ED8C8); setStroke(dp(1), 0x6659BFB8) }
    }
    private fun pillBtn(t: String) = tv(t, 15f, Color.WHITE).apply {
        gravity = Gravity.CENTER
        setPadding(dp(22), dp(11), dp(22), dp(11))
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Pal.cyan, Pal.violet)).apply { cornerRadius = dp(26).toFloat() }
    }
    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(16))
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xE61B2947.toInt(), 0xE6121D36.toInt())).apply {
            cornerRadius = dp(26).toFloat(); setStroke(dp(1), 0x665E789F)
        }
        elevation = dp(3).toFloat()
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
    }
    private fun header(title: String, chipText: String? = null): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(tv(title, 19f, Pal.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        if (chipText != null) addView(chip(chipText).apply {
            setOnClickListener {
                activeCoach = when {
                    title.contains("Water", true) -> "Water coach"
                    title.contains("Move", true) || title.contains("Workout", true) -> "Movement"
                    title.contains("plan", true) || title.contains("Homework", true) -> "Study coach"
                    title.contains("Breathe", true) -> "Mindset"
                    title.contains("Social", true) -> "Daily coach"
                    else -> "Daily coach"
                }
                pager.settle(0)
            }
        })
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
        window.setBackgroundDrawable(ColorDrawable(0xFF080D20.toInt()))
        window.decorView.systemUiVisibility = 0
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
            setPadding(dp(12), dp(6), dp(12), dp(6)); background = glass(34, 0xD91B2947.toInt())
        }
        appDockContainer.addView(dock, LinearLayout.LayoutParams(-1, -2))
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), dp(18))
            addView(dots, LinearLayout.LayoutParams(-1, -2))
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
    private fun plannerDashboard(): View {
        plannerAnchors.clear()
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(28), dp(22), dp(150)) }
        c.addView(tv("YOUR PRIVATE SPACE", 11f, Pal.rose).apply { letterSpacing = .18f })
        c.addView(tv("Your planner", 34f, Pal.ink, true).apply { setPadding(0, dp(4), 0, dp(2)) })
        c.addView(tv("Everything in one calm, organized place.", 14f, Pal.muted).apply { setPadding(0, 0, 0, dp(8)) })
        val g = card()
        c.addView(sectionLabel("DAILY RHYTHM", "Your everyday essentials").also { plannerAnchors["Today"] = it })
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
        eventsCard = card()
        c.addView(eventsCard)
        buildEvents()
        notesCard = card()
        c.addView(notesCard)
        buildNotes()
        moodCard = card()
        c.addView(moodCard)
        buildMood()

        c.addView(sectionLabel("WELLNESS", "Small habits that support your day").also { plannerAnchors["Wellness"] = it })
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

        c.addView(sectionLabel("GROWTH & PROGRESS", "Your goals and little wins").also { plannerAnchors["Growth"] = it })
        val y = card()
        y.addView(header("\uD83C\uDF38  2027"))
        yearSub = tv("", 14f, Pal.muted, true)
        y.addView(yearSub, lp(-2, -2, 4))
        y.addView(YearGrid(this) { idx -> dayDone(idx) }, lp(-1, -2, 10))
        c.addView(y)
        updateYear()
        c.addView(sectionLabel("APP SHORTCUTS", "Your pinned apps, behind your PIN").also { plannerAnchors["Apps"] = it })
        homeGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(homeGrid)
        c.addView(sectionLabel("DOCK", "Your quick-launch favorites"))
        appDockContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(appDockContainer)

        return c
    }

    private fun plannerNav(): View {
        val scroller = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, dp(3), 0, dp(8))
            contentDescription = "Planner sections. Swipe horizontally or choose a section."
        }
        val rail = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val categories = listOf("Today" to "◷", "Wellness" to "✧", "Growth" to "↗", "Apps" to "▦", "AI" to "✦")
        categories.forEach { (label, mark) ->
            val selectedInitially = label == "Today"
            val item = tv("$mark  $label", 13f, if (selectedInitially) Color.WHITE else Pal.muted, true).apply {
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                minimumHeight = dp(42)
                setPadding(dp(15), dp(9), dp(15), dp(9))
                contentDescription = "Go to $label section"
                tag = label
                background = GradientDrawable().apply {
                    cornerRadius = dp(22).toFloat()
                    setColor(if (selectedInitially) 0xFF31516B.toInt() else 0xFF1B2947.toInt())
                    setStroke(dp(1), if (selectedInitially) 0xFF65E8D5.toInt() else 0xFF465779.toInt())
                }
                setOnClickListener {
                    animate().cancel()
                    scaleX = .96f; scaleY = .96f
                    animate().scaleX(1f).scaleY(1f).setDuration(210).setInterpolator(OvershootInterpolator(1.08f)).start()
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    val target = plannerAnchors[label]
                    if (target != null) {
                        val targetPos = IntArray(2)
                        val scrollPos = IntArray(2)
                        target.getLocationOnScreen(targetPos)
                        chatScroll.getLocationOnScreen(scrollPos)
                        chatScroll.smoothScrollTo(0, (chatScroll.scrollY + targetPos[1] - scrollPos[1] - dp(18)).coerceAtLeast(0))
                        scroller.post { scroller.smoothScrollTo((item.left - dp(24)).coerceAtLeast(0), 0) }
                    }
                    for (i in 0 until rail.childCount) {
                        val chip = rail.getChildAt(i) as TextView
                        val chosen = chip.tag == label
                        chip.setTextColor(if (chosen) Color.WHITE else Pal.muted)
                        chip.background = GradientDrawable().apply {
                            cornerRadius = dp(22).toFloat()
                            setColor(if (chosen) 0xFF31516B.toInt() else 0xFF1B2947.toInt())
                            setStroke(dp(1), if (chosen) 0xFF65E8D5.toInt() else 0xFF465779.toInt())
                        }
                    }
                }
            }
            rail.addView(item, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) })
        }
        scroller.addView(rail)
        return scroller
    }

    private fun sectionLabel(title: String, subtitle: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(4), dp(26), dp(4), dp(4))
        addView(tv(title, 10f, Pal.cyan).apply { letterSpacing = .2f })
        addView(tv(subtitle, 14f, Pal.ink, true).apply { setPadding(0, dp(4), 0, 0) })
    }

    private fun homePage(): View {
        val frame = FrameLayout(this)
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(40), dp(28), dp(130))
        }
        greet = tv("", 11f, 0xFFB9A4FF.toInt()).apply { letterSpacing = .18f; gravity = Gravity.CENTER }
        clock = DotText(this, dp(8).toFloat())
        date = tv("", 16f, 0xFFD4DDF5.toInt(), true).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(28)) }
        c.addView(greet)
        c.addView(clock, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER; topMargin = dp(14) })
        c.addView(date)
        c.addView(tv("✦  YOUR SPACE, YOUR PACE  ✦", 11f, 0xFF7CE9DA.toInt()).apply {
            letterSpacing = .16f; gravity = Gravity.CENTER; setPadding(0, dp(20), 0, dp(10))
        })
        c.addView(tv("A little room to breathe.\nA fresh start, every day.", 21f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setLineSpacing(dp(5).toFloat(), 1f); setPadding(dp(10), dp(4), dp(10), dp(22))
        })
        val openPlanner = pillBtn("Open planner  →").apply {
            textSize = 14f
            setPadding(dp(24), dp(13), dp(24), dp(13))
            isClickable = true
            isFocusable = true
            contentDescription = "Open your private planner. Enter your PIN to continue."
            setOnClickListener {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                pager.settle(0)
            }
        }
        c.addView(openPlanner, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER; topMargin = dp(10) })
        frame.addView(c, FrameLayout.LayoutParams(-1, -1))
        contents.add(c)
        return frame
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
        val custom = try { JSONArray(Gate.p(this).getString("customTasks", "[]")) } catch (_: Exception) { JSONArray() }
        for (i in 0 until custom.length()) {
            val o = custom.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val title = o.optString("title")
            if (id.isNotBlank() && title.isNotBlank()) l.add(id to title)
        }
        return if (Gate.p(this).getString("mood_" + Gate.day(), "") == "Stormy") l.take(3) else l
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
            setPadding(dp(18), dp(10), dp(18), dp(10)); background = glass(26, 0xCC1B2947.toInt())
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
        chatScroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false; clipToPadding = false }
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(42), dp(22), dp(150)) }
        c.addView(tv("Your private space", 34f, Pal.ink, true))
        c.addView(tv("Your planner, organized around you.", 14f, Pal.muted).apply { setPadding(0, dp(4), 0, dp(12)) })
        val dashboard = plannerDashboard()
        c.addView(plannerNav(), lp(-1, -2, 2))
        c.addView(dashboard, LinearLayout.LayoutParams(-1, -2))
        c.addView(tv("YOUR AI STUDIO", 11f, Pal.rose).apply { letterSpacing = .16f; setPadding(dp(2), dp(28), 0, dp(4)); plannerAnchors["AI"] = this })
        val hero = card().apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xF0212D4B.toInt(), 0xF0182542.toInt(), 0xF015203A.toInt())).apply {
                cornerRadius = dp(30).toFloat()
                setStroke(dp(1), 0x805E789F.toInt())
            }
        }
        hero.addView(tv("YOUR DAY, YOUR WAY", 11f, Pal.rose).apply { letterSpacing = .15f })
        hero.addView(tv("Tell me once. I’ll help put it in the right place.", 21f, Pal.ink, true).apply { setPadding(0, dp(7), 0, dp(5)) })
        hero.addView(tv("Tasks · calendar · habits · little wins", 13f, Pal.muted))
        c.addView(hero)
        c.addView(tv("Choose a coach", 21f, Pal.ink, true).apply { setPadding(dp(2), dp(22), 0, dp(8)) })
        val coachScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        coachRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val coaches = listOf(
            "Daily coach" to "✦", "Study coach" to "✎", "Movement" to "↗",
            "Sleep coach" to "☾", "Water coach" to "◇", "Mindset" to "♡",
            "Style coach" to "✧", "Home coach" to "⌂", "Creative" to "✿",
            "Reading" to "▤", "Language" to "文", "Quests" to "★"
        )
        coaches.forEach { (name, mark) ->
            val selected = name == activeCoach
            val item = tv("$mark  $name", 13f, if (selected) Color.WHITE else Pal.muted).apply {
                gravity = Gravity.CENTER
                isClickable = true; isFocusable = true; minimumHeight = dp(44)
                contentDescription = "$name. Select AI coach."
                setPadding(dp(15), dp(11), dp(15), dp(11))
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    if (selected) intArrayOf(Pal.cyan, Pal.violet) else intArrayOf(0xFF1B2947.toInt(), 0xFF17213B.toInt())).apply {
                    cornerRadius = dp(24).toFloat()
                    setStroke(dp(1), if (selected) 0xFF65E8D5.toInt() else 0xFF465779.toInt())
                }
                tag = name
                setOnClickListener {
                    animate().cancel()
                    scaleX = .97f; scaleY = .97f
                    animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(OvershootInterpolator(1.1f)).start()
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    activeCoach = name
                    for (j in 0 until coachRow.childCount) {
                        val child = coachRow.getChildAt(j) as TextView
                        val on = child.tag == name
                        child.setTextColor(if (on) Color.WHITE else Pal.muted)
                        child.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                            if (on) intArrayOf(Pal.cyan, Pal.violet) else intArrayOf(0xFF1B2947.toInt(), 0xFF17213B.toInt())).apply {
                            cornerRadius = dp(24).toFloat()
                            setStroke(dp(1), if (on) 0xFF65E8D5.toInt() else 0xFF465779.toInt())
                        }
                    }
                    addMsg("$name is ready. What would you like to work on?", false)
                }
            }
            coachRow.addView(item, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) })
        }
        coachScroll.addView(coachRow)
        c.addView(coachScroll)
        val vh = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(24), 0, dp(8)) }
        vh.addView(tv("Planner inspiration", 21f, Pal.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        vh.addView(pillBtn("+ Add").apply { textSize = 13f; setPadding(dp(16), dp(8), dp(16), dp(8)); setOnClickListener { pickImage() } })
        c.addView(vh)
        vaultBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(vaultBox)
        c.addView(tv("Talk to your coach", 22f, Pal.ink, true).apply { setPadding(0, dp(26), 0, dp(4)) })
        c.addView(tv("Try: “I finished homework and drank two glasses of water.”", 13f, Pal.muted).apply { setPadding(0, 0, 0, dp(10)) })
        thread = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(thread)
        addMsg("Hi! I know the planner context shown below, so you don't have to explain everything twice. Tell me what happened or what you want to plan. I'll show any changes before applying them.", false, false)
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(5), dp(7), dp(5))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xF01B2947.toInt(), 0xE61B2947.toInt())).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), 0x805E789F.toInt())
            }
            elevation = dp(5).toFloat()
        }
        input = EditText(this).apply {
            hint = "Tell me about your day..."
            background = null; textSize = 15f; minLines = 1; maxLines = 4
            setTextColor(ink); setHintTextColor(muted); setPadding(dp(6), dp(10), dp(4), dp(10))
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
            setOnEditorActionListener { _, action, _ ->
                if (action == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) { submit(); true } else false
            }
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        composer.addView(tv("●", 17f, Pal.rose).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(10))
            contentDescription = "Speak your message"
            isFocusable = true
            setOnClickListener { voiceInput() }
        })
        composer.addView(tv("↑", 23f, Color.WHITE).apply {
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(8), dp(15), dp(8))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Pal.cyan, Pal.violet)).apply { cornerRadius = dp(24).toFloat() }
            contentDescription = "Send message"
            isFocusable = true
            setOnClickListener { submit() }
        })
        c.addView(composer, lp(-1, -2, 12))
        c.addView(tv("Your AI key stays on this device.  ·  Set AI key", 12f, Pal.muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
            setOnClickListener { setKey() }
        })
        c.addView(tv("Turn on app blocking", 12f, Pal.muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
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
        lockLayer = FrameLayout(this).apply { background = ColorDrawable(0xFF080D20.toInt()); isClickable = true }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(30), dp(24), dp(30))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF1B2947.toInt(), 0xFF101A31.toInt())).apply {
                cornerRadius = dp(30).toFloat(); setStroke(dp(1), 0xFF536A91.toInt())
            }
            elevation = dp(12).toFloat()
        }
        col.addView(tv("✦  ✧  ✦", 18f, 0xFFB9A4FF.toInt()))
        pinTitle = tv("", 26f, Color.WHITE, true)
        pinSub = tv("", 14f, 0xFFC5D0EC.toInt(), true)
        col.addView(pinTitle, lp(-2, -2, 10)); col.addView(pinSub, lp(-2, -2, 4))
        pinDots = LinearLayout(this).apply { gravity = Gravity.CENTER }
        repeat(4) {
            pinDots.addView(View(this).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFB9A4FF.toInt()) }
                layoutParams = LinearLayout.LayoutParams(dp(14), dp(14)).apply { setMargins(dp(9), 0, dp(9), 0) }
            })
        }
        col.addView(pinDots, lp(-2, -2, 26))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "\u232B")
        keys.chunked(3).forEach { rw ->
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rw.forEach { k ->
                val kv = tv(k, 26f, Color.WHITE, true).apply {
                    gravity = Gravity.CENTER
                    if (k.isNotEmpty()) {
                        background = GradientDrawable().apply { cornerRadius = dp(40).toFloat(); setColor(0xFF273957.toInt()); setStroke(dp(1), 0xFF607DAA.toInt()) }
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
        col.addView(tv("Forgot code?", 12f, 0xFFB9C5E5.toInt()).apply {
            setPadding(0, dp(18), 0, 0)
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setMessage("To reset your code, clear Wake Gate's storage: Settings > Apps > Wake Gate > Storage > Clear data. This also removes your saved planners.")
                    .setPositiveButton("OK", null).show()
            }
        })
        lockLayer.addView(col, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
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
        if (requestCode == 8 && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) { input.setText(spoken); submit() }
            return
        }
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
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (user) Gravity.END else Gravity.START
            setPadding(0, dp(5), 0, dp(5))
        }
        val v = TextView(this).apply {
            text = t
            setTextColor(if (user) Color.WHITE else ink)
            textSize = 15f
            typeface = if (user) Typeface.DEFAULT else Typeface.create("serif", Typeface.NORMAL)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            maxWidth = (resources.displayMetrics.widthPixels * .78f).toInt()
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                if (user) intArrayOf(Pal.rose, 0xFFB9A4FF.toInt()) else intArrayOf(0xF01B2947.toInt(), 0xF0182542.toInt())).apply {
                cornerRadius = dp(22).toFloat()
                if (!user) setStroke(dp(1), 0xE61B2947.toInt())
            }
            alpha = 0f
            translationY = dp(12).toFloat()
            elevation = dp(2).toFloat()
        }
        row.addView(v)
        thread.addView(row, LinearLayout.LayoutParams(-1, -2))
        v.animate().alpha(1f).translationY(0f).setDuration(360).setInterpolator(DecelerateInterpolator(2f)).start()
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

    private fun voiceInput() {
        try {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Tell your planner coach")
            }
            startActivityForResult(i, 8)
        } catch (_: Exception) {
            Toast.makeText(this, "Voice input isn't available on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun plannerContext(): String {
        val q = Gate.p(this)
        val tasks = JSONArray()
        val d = Gate.day()
        taskList().forEach { (id, title) ->
            tasks.put(JSONObject().put("id", id).put("title", title).put("done", q.getBoolean("t_" + d + "_" + id, false)))
        }
        val events = JSONArray()
        val saved = try { JSONArray(q.getString("events", "[]")) } catch (_: Exception) { JSONArray() }
        for (i in 0 until saved.length()) {
            val e = saved.optJSONObject(i) ?: continue
            if (e.optString("date") >= selectedDate) events.put(e)
        }
        return JSONObject()
            .put("today", SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
            .put("selected_calendar_day", selectedDate)
            .put("active_coach", activeCoach)
            .put("today_tasks", tasks)
            .put("water_glasses_today", q.getInt("w_" + Gate.day(), 0))
            .put("mood_today", q.getString("mood_" + Gate.day(), "not logged"))
            .put("upcoming_events", events)
            .toString()
    }

    private fun coachGuidance(): String = when (activeCoach) {
        "Study coach" -> "Focus on school assignments, breaking work into clear steps, and realistic study blocks. Never invent homework or deadlines."
        "Movement" -> "Focus on enjoyable, age-appropriate movement and rest. Never discuss weight, calories, body shape, or appearance."
        "Sleep coach" -> "Focus on gentle evening routines and practical sleep habits. Do not diagnose sleep problems."
        "Water coach" -> "Help the user log ordinary water intake without pressure or extreme targets. Never recommend excessive drinking."
        "Mindset" -> "Be supportive and nonjudgmental. Help name a feeling and choose one manageable next step."
        "Style coach" -> "Help plan outfits and organize clothing. Never compare bodies or judge physical features."
        "Home coach" -> "Help with small room resets, chores, and household organization."
        "Creative" -> "Help brainstorm art, baking, writing, and creative projects."
        "Reading" -> "Help choose books, make gentle reading plans, and track pages or chapters."
        "Language" -> "Make short, beginner-friendly language practice plans."
        "Quests" -> "Suggest safe, realistic mini-challenges that build consistency without pressure."
        else -> "Help coordinate the user's whole day and connect tasks, calendar, habits, and notes."
    }

    private fun ask(q: String) {
        val key = Gate.p(this).getString("key", "") ?: ""
        if (key.isEmpty()) { setKey(); return }
        addMsg(q, true)
        val v = addMsg("Thinking about your day…", false)
        val pa = ObjectAnimator.ofFloat(v, "alpha", 0.45f, 1f).apply {
            duration = 720; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE; start()
        }
        val msgs = JSONArray()
            .put(JSONObject().put("role", "system").put("content", sys + "\nACTIVE COACH FOCUS:\n" + coachGuidance() + "\nCURRENT PLANNER CONTEXT:\n" + plannerContext()))
        for (i in maxOf(0, hist.length() - 8) until hist.length()) msgs.put(hist.get(i))
        hist.put(JSONObject().put("role", "user").put("content", q))
        msgs.put(JSONObject().put("role", "user").put("content", q))
        Thread {
            try {
                val body = JSONObject()
                    .put("model", "llama-3.3-70b-versatile")
                    .put("temperature", 0.45)
                    .put("response_format", JSONObject().put("type", "json_object"))
                    .put("messages", msgs)
                val c = URL("https://api.groq.com/openai/v1/chat/completions").openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.connectTimeout = 20000
                c.readTimeout = 45000
                c.setRequestProperty("Authorization", "Bearer " + key)
                c.setRequestProperty("Content-Type", "application/json")
                c.doOutput = true
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                val code = c.responseCode
                val txt = (if (code < 300) c.inputStream else c.errorStream).bufferedReader().readText()
                if (code >= 300) {
                    val m = try { JSONObject(txt).getJSONObject("error").getString("message") } catch (_: Exception) { txt.take(140) }
                    runOnUiThread { pa.cancel(); v.alpha = 1f; v.text = "AI error " + code + ": " + m }
                    return@Thread
                }
                val raw = JSONObject(txt).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
                val parsed = try {
                    val clean = raw.substring(raw.indexOf('{').coerceAtLeast(0), raw.lastIndexOf('}') + 1)
                    JSONObject(clean)
                } catch (_: Exception) { JSONObject().put("reply", raw).put("actions", JSONArray()) }
                val reply = parsed.optString("reply", raw)
                val actions = parsed.optJSONArray("actions") ?: JSONArray()
                runOnUiThread {
                    pa.cancel(); v.alpha = 1f; typeOut(v, reply)
                    hist.put(JSONObject().put("role", "assistant").put("content", reply))
                    if (actions.length() > 0) showActionProposal(actions)
                }
            } catch (_: Exception) {
                runOnUiThread { pa.cancel(); v.alpha = 1f; v.text = "I couldn't reach the AI. Check your connection and try again." }
            }
        }.start()
    }

    private fun actionLabel(a: JSONObject): String = when (a.optString("type")) {
        "add_task" -> "Add task: " + a.optString("title")
        "complete_task" -> "Complete: " + a.optString("title")
        "add_water" -> "Add " + a.optInt("amount", 1).coerceIn(1, 4) + " glass(es) of water"
        "add_event" -> "Add " + a.optString("title") + " · " + a.optString("date") + " " + a.optString("time")
        "set_mood" -> "Log mood: " + a.optString("mood")
        "add_note" -> "Save note: " + a.optString("text")
        else -> ""
    }

    private fun showActionProposal(actions: JSONArray) {
        val valid = JSONArray()
        val lines = mutableListOf<String>()
        for (i in 0 until actions.length()) {
            val a = actions.optJSONObject(i) ?: continue
            val type = a.optString("type")
            if (type !in setOf("add_task", "complete_task", "add_water", "add_event", "set_mood", "add_note")) continue
            if (type == "add_task" && a.optString("title").isBlank()) continue
            if (type == "complete_task" && a.optString("title").isBlank()) continue
            if (type == "add_event" && (a.optString("title").isBlank() || !a.optString("date").matches(Regex("\\d{4}-\\d{2}-\\d{2}")) || !a.optString("time").matches(Regex("\\d{2}:\\d{2}")))) continue
            if (type == "add_note" && a.optString("text").isBlank()) continue
            valid.put(a)
            actionLabel(a).takeIf { it.isNotBlank() }?.let { lines.add("• " + it) }
        }
        if (valid.length() == 0) return
        val panel = card().apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xF01B2947.toInt(), 0xF01B2947.toInt())).apply {
                cornerRadius = dp(24).toFloat(); setStroke(dp(1), 0x805E789F.toInt())
            }
        }
        panel.addView(tv("READY TO UPDATE YOUR PLANNER?", 10f, Pal.rose).apply { letterSpacing = .12f })
        panel.addView(tv(lines.joinToString("\n"), 14f, Pal.ink).apply { setPadding(0, dp(8), 0, dp(12)) })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(pillBtn("Apply changes").apply {
            textSize = 13f
            setOnClickListener { applyActions(valid); panel.animate().alpha(0f).setDuration(180).withEndAction { thread.removeView(panel) }.start() }
        })
        row.addView(chip("Not now").apply { setOnClickListener { thread.removeView(panel) } }, lp(-2, -2).apply { leftMargin = dp(10) })
        panel.addView(row)
        thread.addView(panel, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        chatScroll.post { chatScroll.smoothScrollTo(0, chatScroll.getChildAt(0).height) }
    }

    private fun applyActions(actions: JSONArray) {
        undoSnapshot = HashMap(Gate.p(this).all)
        val q = Gate.p(this)
        val custom = try { JSONArray(q.getString("customTasks", "[]")) } catch (_: Exception) { JSONArray() }
        val events = try { JSONArray(q.getString("events", "[]")) } catch (_: Exception) { JSONArray() }
        val notes = try { JSONArray(q.getString("notes", "[]")) } catch (_: Exception) { JSONArray() }
        val summary = mutableListOf<String>()
        for (i in 0 until actions.length()) {
            val a = actions.optJSONObject(i) ?: continue
            when (a.optString("type")) {
                "add_task" -> {
                    val title = a.optString("title").trim().take(90)
                    if (title.isNotBlank()) {
                        val id = "custom_" + UUID.randomUUID().toString().take(8)
                        custom.put(JSONObject().put("id", id).put("title", title))
                        summary.add("Added " + title)
                    }
                }
                "complete_task" -> {
                    val title = a.optString("title").trim()
                    val match = taskList().firstOrNull { it.second.equals(title, true) || it.second.contains(title, true) }
                    if (match != null) {
                        q.edit().putBoolean("t_" + Gate.day() + "_" + match.first, true).apply()
                        summary.add("Completed " + match.second)
                    }
                }
                "add_water" -> {
                    val amount = a.optInt("amount", 1).coerceIn(1, 4)
                    val k = "w_" + Gate.day()
                    q.edit().putInt(k, (q.getInt(k, 0) + amount).coerceIn(0, 20)).apply()
                    summary.add("Logged " + amount + " glass(es) of water")
                }
                "add_event" -> {
                    val title = a.optString("title").trim().take(90)
                    val date = a.optString("date")
                    val time = a.optString("time")
                    if (title.isNotBlank() && date.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && time.matches(Regex("\\d{2}:\\d{2}"))) {
                        events.put(JSONObject().put("id", UUID.randomUUID().toString()).put("title", title).put("date", date).put("time", time))
                        summary.add("Added " + title + " to your calendar")
                    }
                }
                "set_mood" -> {
                    val mood = a.optString("mood").trim().take(30)
                    if (mood.isNotBlank()) {
                        q.edit().putString("mood_" + Gate.day(), mood).apply()
                        summary.add("Logged mood: " + mood)
                    }
                }
                "add_note" -> {
                    val note = a.optString("text").trim().take(300)
                    if (note.isNotBlank()) { notes.put(JSONObject().put("text", note).put("date", Gate.day())); summary.add("Saved a note") }
                }
            }
        }
        q.edit().putString("customTasks", custom.toString()).putString("events", events.toString()).putString("notes", notes.toString()).apply()
        buildTasks()
        if (::eventsCard.isInitialized) buildEvents()
        if (::notesCard.isInitialized) buildNotes()
        if (::moodCard.isInitialized) buildMood()
        updateWater(true)
        addMsg(if (summary.isEmpty()) "Nothing changed. I couldn't match those updates to your planner." else summary.joinToString("\n") + "\n\nYou can undo this update with one tap.", false)
        val undo = chip("↶  Undo update")
        undo.setOnClickListener { undoLastUpdate(); (undo.parent as? ViewGroup)?.removeView(undo) }
        thread.addView(undo, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(6) })
    }

    private fun undoLastUpdate() {
        val snap = undoSnapshot ?: return
        val e = Gate.p(this).edit().clear()
        snap.forEach { (k, v) ->
            when (v) {
                is String -> e.putString(k, v)
                is Int -> e.putInt(k, v)
                is Long -> e.putLong(k, v)
                is Boolean -> e.putBoolean(k, v)
                is Float -> e.putFloat(k, v)
                is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
            }
        }
        e.apply()
        undoSnapshot = null
        buildTasks()
        if (::eventsCard.isInitialized) buildEvents()
        if (::notesCard.isInitialized) buildNotes()
        if (::moodCard.isInitialized) buildMood()
        updateWater(true)
        Toast.makeText(this, "Planner update undone.", Toast.LENGTH_SHORT).show()
    }

    private fun buildEvents() {
        if (!::eventsCard.isInitialized) return
        eventsCard.removeAllViews()
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(tv("Your week", 20f, Pal.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(chip("+ Event").apply { setOnClickListener { addCalendarEvent() } })
        eventsCard.addView(header)
        val week = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(12), 0, dp(8)) }
        val base = Calendar.getInstance()
        val dayNum = base.get(Calendar.DAY_OF_WEEK)
        base.add(Calendar.DAY_OF_YEAR, -(dayNum - Calendar.MONDAY + if (dayNum == Calendar.SUNDAY) 7 else 0))
        for (i in 0..6) {
            val cal = base.clone() as Calendar
            cal.add(Calendar.DAY_OF_YEAR, i)
            val key = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
            val active = key == selectedDate
            val dayName = SimpleDateFormat("EE", Locale.US).format(cal.time)
            val dayNo = SimpleDateFormat("d", Locale.US).format(cal.time)
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(dp(5), dp(8), dp(5), dp(8))
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    if (active) intArrayOf(Pal.rose, 0xFFB9A4FF.toInt()) else intArrayOf(0x805E789F.toInt(), 0xE61B2947.toInt())).apply {
                    cornerRadius = dp(18).toFloat()
                    if (!active) setStroke(dp(1), 0xE61B2947.toInt())
                }
                setOnClickListener { selectedDate = key; buildEvents() }
            }
            tile.addView(tv(dayName, 10f, if (active) Color.WHITE else Pal.muted))
            tile.addView(tv(dayNo, 16f, if (active) Color.WHITE else Pal.ink, true).apply { setPadding(0, dp(3), 0, 0) })
            week.addView(tile, LinearLayout.LayoutParams(0, dp(58), 1f).apply { rightMargin = dp(4) })
        }
        eventsCard.addView(week)
        val allEvents = try { JSONArray(Gate.p(this).getString("events", "[]")) } catch (_: Exception) { JSONArray() }
        val todays = mutableListOf<JSONObject>()
        for (i in 0 until allEvents.length()) {
            val o = allEvents.optJSONObject(i) ?: continue
            if (o.optString("date") == selectedDate) todays.add(o)
        }
        todays.sortBy { it.optString("time") }
        if (todays.isEmpty()) eventsCard.addView(tv("A little space to plan. Tap + Event or tell your coach what’s coming up.", 13f, Pal.muted).apply { setPadding(0, dp(4), 0, dp(4)) })
        todays.forEach { o ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(10), dp(10), dp(10))
                background = glass(16, 0x665E789F)
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity).setMessage("Remove " + o.optString("title") + " from your calendar?")
                        .setNegativeButton("Keep", null).setPositiveButton("Remove") { _, _ ->
                            val updated = JSONArray()
                            for (j in 0 until allEvents.length()) {
                                val item = allEvents.optJSONObject(j) ?: continue
                                if (item.optString("id") != o.optString("id")) updated.put(item)
                            }
                            Gate.p(this@MainActivity).edit().putString("events", updated.toString()).apply()
                            buildEvents()
                        }.show()
                    true
                }
            }
            row.addView(tv(o.optString("time"), 12f, Pal.rose, true))
            row.addView(tv(o.optString("title"), 14f, Pal.ink).apply { setPadding(dp(12), 0, 0, 0) }, LinearLayout.LayoutParams(0, -2, 1f))
            eventsCard.addView(row, lp(-1, -2, 5))
        }
    }

    private fun buildNotes() {
        if (!::notesCard.isInitialized) return
        notesCard.removeAllViews()
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(tv("Little notes", 20f, Pal.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(chip("+ Note").apply { setOnClickListener { addPlannerNote() } })
        notesCard.addView(head)
        val all = try { JSONArray(Gate.p(this).getString("notes", "[]")) } catch (_: Exception) { JSONArray() }
        if (all.length() == 0) {
            notesCard.addView(tv("Save ideas, reminders and little things to remember.", 13f, Pal.muted).apply { setPadding(0, dp(8), 0, 0) })
            return
        }
        for (i in all.length() - 1 downTo maxOf(0, all.length() - 3)) {
            val note = all.optJSONObject(i) ?: continue
            val row = tv(note.optString("text"), 14f, Pal.ink).apply {
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = glass(16, 0x665E789F)
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity).setMessage("Delete this note?")
                        .setNegativeButton("Keep", null).setPositiveButton("Delete") { _, _ ->
                            val updated = JSONArray()
                            for (j in 0 until all.length()) if (j != i) updated.put(all.get(j))
                            Gate.p(this@MainActivity).edit().putString("notes", updated.toString()).apply()
                            buildNotes()
                        }.show()
                    true
                }
            }
            notesCard.addView(row, lp(-1, -2, 7))
        }
    }

    private fun addPlannerNote() {
        val edit = EditText(this).apply {
            hint = "Write a thought or reminder"
            minLines = 3
            gravity = Gravity.TOP
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        AlertDialog.Builder(this).setTitle("A little note").setView(edit)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val text = edit.text.toString().trim().take(300)
                if (text.isNotBlank()) {
                    val a = try { JSONArray(Gate.p(this).getString("notes", "[]")) } catch (_: Exception) { JSONArray() }
                    a.put(JSONObject().put("text", text).put("date", Gate.day()))
                    Gate.p(this).edit().putString("notes", a.toString()).apply()
                    buildNotes()
                }
            }.show()
    }

    private fun buildMood() {
        if (!::moodCard.isInitialized) return
        moodCard.removeAllViews()
        moodCard.addView(tv("How is today feeling?", 20f, Pal.ink, true))
        val current = Gate.p(this).getString("mood_" + Gate.day(), "")
        val choices = listOf("Bright", "Steady", "Cloudy", "Stormy")
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) }
        choices.forEach { mood ->
            val active = mood == current
            val item = tv(mood, 11f, if (active) Color.WHITE else Pal.rose).apply {
                gravity = Gravity.CENTER
                setPadding(dp(9), dp(10), dp(9), dp(10))
                background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    if (active) intArrayOf(Pal.rose, Pal.gold) else intArrayOf(0xE61B2947.toInt(), 0xE61B2947.toInt())).apply {
                    cornerRadius = dp(18).toFloat()
                    if (!active) setStroke(dp(1), 0xE61B2947.toInt())
                }
                setOnClickListener {
                    Gate.p(this@MainActivity).edit().putString("mood_" + Gate.day(), mood).apply()
                    buildMood()
                    buildTasks()
                    Toast.makeText(this@MainActivity, if (mood == "Stormy") "Minimum day. Three small things are enough." else "Mood saved.", Toast.LENGTH_SHORT).show()
                }
            }
            row.addView(item, LinearLayout.LayoutParams(0, dp(42), 1f).apply { rightMargin = dp(5) })
        }
        moodCard.addView(row)
        moodCard.addView(tv(if (current == "Stormy") "Minimum day is on. Three small tasks count today." else "Your plan can flex with your day.", 12f, Pal.muted).apply { setPadding(0, dp(8), 0, 0) })
    }

    private fun addCalendarEvent() {
        val title = EditText(this).apply { hint = "Event name" }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0); addView(title) }
        AlertDialog.Builder(this).setTitle("Add to your week").setView(box)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Choose date and time") { _, _ ->
                val now = Calendar.getInstance()
                android.app.DatePickerDialog(this, { _, y, m, d ->
                    android.app.TimePickerDialog(this, { _, hour, minute ->
                        val date = "%04d-%02d-%02d".format(y, m + 1, d)
                        val time = "%02d:%02d".format(hour, minute)
                        val a = try { JSONArray(Gate.p(this).getString("events", "[]")) } catch (_: Exception) { JSONArray() }
                        a.put(JSONObject().put("id", UUID.randomUUID().toString()).put("title", title.text.toString().ifBlank { "New event" }).put("date", date).put("time", time))
                        Gate.p(this).edit().putString("events", a.toString()).apply()
                        selectedDate = date
                        buildEvents()
                    }, now.get(Calendar.HOUR_OF_DAY), 0, false).show()
                }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show()
            }.show()
    }

}