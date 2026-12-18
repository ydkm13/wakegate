package com.wakegate
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

class Aurora(c: Context) : View(c) {
    var t = 0f
    var shift = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sp = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cols = intArrayOf(0xC8FFA9C4.toInt(), 0xC8FFD2A0.toInt(), 0xB4FFC4DA.toInt(), 0xB4FFE6B0.toInt())
    private val fx = intArrayOf(1, 2, 1, 2)
    private val fy = intArrayOf(1, 1, 2, 3)
    private var sh: List<RadialGradient> = emptyList()
    private var r = 0f
    private val n = 28
    private val px = FloatArray(n) { ((it * 37) % 100) / 100f }
    private val py = FloatArray(n) { ((it * 53) % 100) / 100f }
    private val ps = FloatArray(n) { 1.2f + (it % 4) * 0.8f }
    private val pc = IntArray(n) { 1 + it % 3 }
    private val twoPi = (2 * Math.PI).toFloat()

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        r = Math.max(w, h) * 0.7f
        sh = cols.map { RadialGradient(0f, 0f, r, it, it and 0x00FFFFFF, Shader.TileMode.CLAMP) }
    }

    override fun onDraw(cv: Canvas) {
        cv.drawColor(0xFFFFEEF1.toInt())
        val w = width.toFloat()
        val h = height.toFloat()
        for (i in sh.indices) {
            val x = w * (0.5f + 0.4f * sin(t * fx[i] + i * 1.7f)) - shift * (0.12f + 0.05f * i)
            val y = h * (0.5f + 0.4f * cos(t * fy[i] + i * 2.3f))
            p.shader = sh[i]
            cv.save(); cv.translate(x, y); cv.drawCircle(0f, 0f, r, p); cv.restore()
        }
        val d = context.dp(1).toFloat()
        for (i in 0 until n) {
            val yf = (((py[i] - t / twoPi * pc[i]) % 1f) + 1f) % 1f
            val x0 = px[i] * w + sin(t * 3 + i) * d * 12 - shift * 0.25f * (0.5f + ps[i] / 6f)
            val xm = ((x0 % w) + w) % w
            val tw = 0.5f + 0.5f * sin(t * (4 + i % 3) + i * 1.3f)
            sp.color = Color.argb((25 * tw).toInt(), 255, 170, 200)
            cv.drawCircle(xm, yf * h, ps[i] * d * 3.4f, sp)
            sp.color = Color.argb((70 + 160 * tw).toInt(), 255, 255, 255)
            cv.drawCircle(xm, yf * h, ps[i] * d * (0.7f + 0.4f * tw), sp)
        }
    }
}
