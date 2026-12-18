package com.wakegate

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

class Aurora(c: Context) : View(c) {
    var t = 0f
    var shift = 0f
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stars = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ribbon = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val starCount = 150
    private val sx = FloatArray(starCount) { ((it * 73 + 19) % 997) / 997f }
    private val sy = FloatArray(starCount) { ((it * 193 + 41) % 991) / 991f }
    private val ss = FloatArray(starCount) { 0.7f + ((it * 7) % 9) / 5f }
    private val phase = FloatArray(starCount) { it * 1.73f }
    private val path = Path()
    private var haloTop: RadialGradient? = null
    private var haloBottom: RadialGradient? = null
    private var w = 0f
    private var h = 0f

    override fun onSizeChanged(width: Int, height: Int, oldw: Int, oldh: Int) {
        w = width.toFloat(); h = height.toFloat()
        val radius = maxOf(w, h) * 0.78f
        haloTop = RadialGradient(w * 0.28f, h * 0.30f, radius,
            intArrayOf(0x663A5C9C.toInt(), 0x223D4A91, 0x00070B1B), null, Shader.TileMode.CLAMP)
        haloBottom = RadialGradient(w * 0.82f, h * 0.72f, radius,
            intArrayOf(0x553C246E.toInt(), 0x222B4A83, 0x00070B1B), null, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(0xFF070B1B.toInt())
        glow.shader = haloTop; canvas.drawRect(0f, 0f, w, h, glow)
        glow.shader = haloBottom; canvas.drawRect(0f, 0f, w, h, glow)
        glow.shader = null

        for (i in 0 until starCount) {
            val twinkle = 0.34f + 0.66f * (0.5f + 0.5f * sin(t * (1.2f + (i % 4) * 0.25f) + phase[i]))
            val x = (sx[i] * w - shift * 0.035f * (i % 3 + 1) + w) % w
            val y = sy[i] * h
            val radius = ss[i] * resources.displayMetrics.density * (if (i % 17 == 0) 1.45f else 1f)
            stars.color = Color.argb((95 + 150 * twinkle).toInt().coerceIn(0, 245),
                if (i % 9 == 0) 211 else 224, if (i % 9 == 0) 205 else 232, 255)
            canvas.drawCircle(x, y, radius, stars)
            if (i % 17 == 0) {
                stars.color = Color.argb((65 * twinkle).toInt(), 191, 207, 255)
                canvas.drawCircle(x, y, radius * 3.4f, stars)
            }
        }

        // Broad, soft northern-light curtains drifting slowly across the sky.
        drawCurtain(canvas, 0.34f, 0.17f, 0.23f, 0.13f, 0.0f, 0.62f)
        drawCurtain(canvas, 0.43f, 0.20f, 0.19f, 0.16f, 1.8f, 0.56f)
        drawCurtain(canvas, 0.52f, 0.15f, 0.25f, 0.12f, 3.1f, 0.50f)
    }

    private fun drawCurtain(canvas: Canvas, baseY: Float, amplitude: Float, frequency: Float,
                            drift: Float, phase: Float, strength: Float) {
        path.reset()
        val y0 = h * baseY
        val wave = sin(t * 0.22f + phase) * h * drift
        path.moveTo(-w * 0.12f, y0 + wave)
        path.cubicTo(w * 0.22f, y0 - h * amplitude + wave,
            w * 0.48f, y0 + h * amplitude * 0.72f - wave * 0.35f,
            w * 0.68f, y0 - h * amplitude * 0.48f + wave * 0.5f)
        path.cubicTo(w * 0.86f, y0 - h * amplitude * 0.9f - wave * 0.2f,
            w * 1.02f, y0 + h * amplitude * 0.42f + wave,
            w * 1.12f, y0 - h * amplitude * 0.2f)
        val colors = when ((phase * 10).toInt() % 3) {
            0 -> intArrayOf(0x0047E8D0, 0xAA43D9C5.toInt(), 0x884D8FEA.toInt(), 0x667F63D9, 0x00F08ACB)
            1 -> intArrayOf(0x004C9CF4, 0xAA5B9FF2.toInt(), 0x996D72DC.toInt(), 0x668F72D8, 0x00E88BCF)
            else -> intArrayOf(0x0046D8C8, 0x9956C8D9.toInt(), 0xAA9271E8.toInt(), 0x777A8DEB, 0x00F28AC7)
        }
        ribbon.shader = LinearGradient(0f, y0 - h * 0.25f, w, y0 + h * 0.25f,
            colors, null, Shader.TileMode.CLAMP)
        ribbon.alpha = (strength * 255).toInt().coerceIn(0, 255)
        ribbon.strokeWidth = h * 0.105f
        canvas.drawPath(path, ribbon)
        ribbon.alpha = (strength * 1.25f * 255).toInt().coerceIn(0, 255)
        ribbon.strokeWidth = h * 0.026f
        canvas.drawPath(path, ribbon)
        ribbon.shader = null
    }
}
