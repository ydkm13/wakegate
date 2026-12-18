package com.wakegate
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import java.util.Calendar

fun Context.dp(x: Int): Int = (x * resources.displayMetrics.density).toInt()

object Pal {
    val ink = Color.parseColor("#F2F4FF")
    val muted = Color.parseColor("#A7B2D2")
    val rose = Color.parseColor("#D7B7FF")
    val gold = Color.parseColor("#65E8D5")
    val cyan = Color.parseColor("#65E8D5")
    val violet = Color.parseColor("#A98BFF")
    val surface = Color.parseColor("#17213B")
    val surfaceRaised = Color.parseColor("#202C4B")
    val outline = Color.parseColor("#465779")
}

class DotText(c: Context, var cell: Float) : View(c) {
    var text = " "
        set(v) { field = v; requestLayout(); invalidate() }
    private val on = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val off = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1A65E8D5 }

    companion object {
        val F = mapOf(
            '0' to "01110 10001 10011 10101 11001 10001 01110",
            '1' to "00100 01100 00100 00100 00100 00100 01110",
            '2' to "01110 10001 00001 00010 00100 01000 11111",
            '3' to "11110 00001 00001 01110 00001 00001 11110",
            '4' to "00010 00110 01010 10010 11111 00010 00010",
            '5' to "11111 10000 11110 00001 00001 10001 01110",
            '6' to "00110 01000 10000 11110 10001 10001 01110",
            '7' to "11111 00001 00010 00100 01000 01000 01000",
            '8' to "01110 10001 10001 01110 10001 10001 01110",
            '9' to "01110 10001 10001 01111 00001 00010 01100",
            ':' to "0 0 1 0 1 0 0")
    }

    private fun cols(ch: Char) = if (ch == ':') 1 else 5

    override fun onMeasure(w: Int, h: Int) {
        var cells = 0
        for (ch in text) cells += cols(ch) + 1
        setMeasuredDimension((cells * cell).toInt(), (7 * cell).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val g = LinearGradient(0f, 0f, Math.max(w, 1).toFloat(), 0f, Pal.cyan, Pal.violet, Shader.TileMode.CLAMP)
        on.shader = g
        glow.shader = g
        glow.alpha = 60
    }

    override fun onDraw(cv: Canvas) {
        var x = 0f
        for (ch in text) {
            val rows = F[ch]?.split(" ")
            val n = cols(ch)
            if (rows != null) {
                for (r in 0 until 7) for (k in 0 until n) {
                    val cx = x + (k + 0.5f) * cell
                    val cy = (r + 0.5f) * cell
                    if (rows[r][k] == '1') {
                        cv.drawCircle(cx, cy, cell * 0.62f, glow)
                        cv.drawCircle(cx, cy, cell * 0.36f, on)
                    } else cv.drawCircle(cx, cy, cell * 0.2f, off)
                }
            }
            x += (n + 1) * cell
        }
    }
}

class DialView(c: Context) : View(c) {
    var frac = 0f
    var center = ""
    var caption = ""
    private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.SERIF }
    private var anim: ValueAnimator? = null

    fun animateTo(f: Float) {
        val t = f.coerceIn(0f, 1f)
        anim?.cancel()
        anim = ValueAnimator.ofFloat(frac, t).apply {
            duration = 900
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener { frac = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onMeasure(w: Int, h: Int) {
        val ww = MeasureSpec.getSize(w)
        setMeasuredDimension(ww, (ww * 0.56f).toInt())
    }

    override fun onDraw(cv: Canvas) {
        val cx = width / 2f
        val cy = height * 0.92f
        val rr = Math.min(width / 2f - context.dp(6), cy - context.dp(6))
        val n = 48
        for (i in 0..n) {
            val a = Math.PI * (1.0 - i / n.toDouble())
            val long = i % 4 == 0
            val r0 = rr * (if (long) 0.76f else 0.83f)
            tick.color = if (i / n.toFloat() <= frac) Pal.cyan else 0x335F789D
            tick.strokeWidth = context.dp(if (long) 3 else 2).toFloat()
            val ca = Math.cos(a).toFloat()
            val sa = Math.sin(a).toFloat()
            cv.drawLine(cx + r0 * ca, cy - r0 * sa, cx + rr * ca, cy - rr * sa, tick)
        }
        tp.color = Pal.ink
        tp.textSize = rr * 0.42f
        cv.drawText(center, cx, cy - rr * 0.30f, tp)
        tp.color = Pal.muted
        tp.textSize = rr * 0.13f
        cv.drawText(caption, cx, cy - rr * 0.08f, tp)
    }
}

class WaterView(c: Context) : View(c) {
    private var level = 0f
    private var phase = 0f
    private var wave: ValueAnimator? = null
    private var lv: ValueAnimator? = null
    private val gl = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 5f; color = Color.argb(210, 255, 255, 255) }
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 255, 255, 255) }
    private val path = Path()
    private val wp = Path()

    fun setLevel(f: Float, anim: Boolean) {
        val t = f.coerceIn(0f, 1f)
        lv?.cancel()
        if (!anim) { level = t; invalidate(); return }
        lv = ValueAnimator.ofFloat(level, t).apply {
            duration = 700
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener { level = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        wave = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
            duration = 2600
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { phase = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() { wave?.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val pad = 6f
        path.reset()
        path.moveTo(w * 0.1f, pad); path.lineTo(w * 0.9f, pad); path.lineTo(w * 0.78f, h - pad); path.lineTo(w * 0.22f, h - pad); path.close()
        cv.drawPath(path, body)
        cv.save()
        cv.clipPath(path)
        val top = h - pad - level * (h - 2 * pad)
        fillP.shader = LinearGradient(0f, top, 0f, h, Color.argb(235, 101, 232, 213), Color.argb(255, 76, 143, 232), Shader.TileMode.CLAMP)
        wp.reset()
        wp.moveTo(0f, h); wp.lineTo(0f, top)
        var x = 0f
        while (x <= w) {
            wp.lineTo(x, top + Math.sin((x / w * 6.0 + phase)).toFloat() * 5f)
            x += 6f
        }
        wp.lineTo(w, h); wp.close()
        if (level > 0.001f) cv.drawPath(wp, fillP)
        cv.restore()
        cv.drawPath(path, gl)
    }
}

class SlideView(c: Context) : View(c) {
    var onDone: (() -> Unit)? = null
    var label = "slide to complete"
    private var k = 0f
    private var dragging = false
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x663C5276 }
    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; setShadowLayer(8f, 0f, 3f, 0x44000000) }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.SERIF; color = Pal.muted }
    private val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; color = Pal.cyan }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    private fun r() = height / 2f
    private fun travel() = width - 2 * r()

    private fun animTo(t: Float) {
        ValueAnimator.ofFloat(k, t).apply {
            duration = 320
            interpolator = DecelerateInterpolator()
            addUpdateListener { k = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(cv: Canvas) {
        val r = r()
        val h = height.toFloat()
        val w = width.toFloat()
        cv.drawRoundRect(0f, 0f, w, h, r, r, bg)
        val kx = r + k * travel()
        fillP.shader = LinearGradient(0f, 0f, w, 0f, Pal.cyan, Pal.violet, Shader.TileMode.CLAMP)
        cv.drawRoundRect(0f, 0f, kx + r, h, r, r, fillP)
        txt.textSize = h * 0.3f
        txt.alpha = ((1f - k) * 255).toInt()
        cv.drawText(label, w / 2f + r / 2f, h / 2f + txt.textSize * 0.35f, txt)
        cv.drawCircle(kx, h / 2f, r - context.dp(4), knob)
        arrow.textSize = h * 0.4f
        cv.drawText("\u2192", kx, h / 2f + arrow.textSize * 0.35f, arrow)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val kx = r() + k * travel()
                if (Math.abs(e.x - kx) < r() * 1.4f) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
                return false
            }
            MotionEvent.ACTION_MOVE -> if (dragging) {
                k = ((e.x - r()) / travel()).coerceIn(0f, 1f)
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (dragging) {
                dragging = false
                if (k > 0.85f) {
                    animTo(1f)
                    onDone?.invoke()
                    postDelayed({ animTo(0f) }, 900)
                } else animTo(0f)
            }
        }
        return true
    }
}

class OrbView(c: Context) : View(c) {
    private var s = 1f
    private var label = "Tap"
    private var anim: ValueAnimator? = null
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.SERIF; color = Pal.ink }
    private val gp = Paint(Paint.ANTI_ALIAS_FLAG)

    init { setOnClickListener { toggle() } }

    private fun ease(x: Float) = x * x * (3 - 2 * x)

    private fun toggle() {
        if (anim != null) { anim?.cancel(); anim = null; s = 1f; label = "Tap"; invalidate(); return }
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 12000
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedFraction
                if (t < 0.33f) { s = 1f + 0.35f * ease(t / 0.33f); label = "Breathe in" }
                else if (t < 0.5f) { s = 1.35f; label = "Hold" }
                else { s = 1.35f - 0.35f * ease((t - 0.5f) / 0.5f); label = "Breathe out" }
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() { anim?.cancel(); anim = null; super.onDetachedFromWindow() }

    override fun onDraw(cv: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = Math.min(width, height) * 0.3f * s
        gp.shader = RadialGradient(cx, cy, r * 1.9f, Color.argb(105, 101, 232, 213), Color.argb(0, 101, 232, 213), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r * 1.9f, gp)
        gp.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.35f, r * 1.2f,
            intArrayOf(Color.rgb(219, 255, 250), Color.rgb(117, 211, 222), Color.rgb(133, 111, 219)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r, gp)
        tp.textSize = r * 0.28f
        cv.drawText(label, cx, cy + tp.textSize * 0.35f, tp)
    }
}

class YearGrid(c: Context, private val done: (Int) -> Float) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cols = 23
    private val rows = 16

    override fun onMeasure(w: Int, h: Int) {
        val ww = MeasureSpec.getSize(w)
        setMeasuredDimension(ww, (ww / cols.toFloat() * rows).toInt())
    }

    override fun onDraw(cv: Canvas) {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val doy = cal.get(Calendar.DAY_OF_YEAR)
        val today = if (y == 2027) doy - 1 else if (y < 2027) -1 else 365
        val cs = width / cols.toFloat()
        val g = cs * 0.16f
        for (i in 0 until 365) {
            val x = (i % cols) * cs
            val yy = (i / cols) * cs
            p.color = when {
                i < today -> Color.argb((90 + 165 * done(i)).toInt(), 169, 139, 255)
                i == today -> Pal.gold
                else -> Color.argb(48, 101, 232, 213)
            }
            cv.drawRoundRect(x + g, yy + g, x + cs - g, yy + cs - g, cs * 0.28f, cs * 0.28f, p)
        }
    }
}