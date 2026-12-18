package com.wakegate
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.animation.PathInterpolator
import android.widget.FrameLayout

class Pager(c: Context, private val count: Int) : FrameLayout(c) {
    var pos = 1f
    var onPos: ((Float) -> Unit)? = null
    var onSettle: ((Int) -> Unit)? = null
    private val slop = ViewConfiguration.get(c).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var drag = false
    private var startIdx = 1
    private var vt: VelocityTracker? = null
    private var anim: ValueAnimator? = null

    fun go(p: Float) { pos = p; place(); onPos?.invoke(p) }

    private fun place() {
        for (i in 0 until childCount) getChildAt(i).translationX = (i - pos) * width
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        place()
        onPos?.invoke(pos)
    }

    fun settle(target: Int) {
        anim?.cancel()
        anim = ValueAnimator.ofFloat(pos, target.toFloat()).apply {
            duration = 520
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            addUpdateListener { go(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(a: Animator) { cancelled = true }
                override fun onAnimationEnd(a: Animator) { if (!cancelled) onSettle?.invoke(target) }
            })
            start()
        }
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x; drag = false
                anim?.cancel()
                vt?.recycle(); vt = VelocityTracker.obtain(); vt?.addMovement(e)
                startIdx = Math.round(pos)
            }
            MotionEvent.ACTION_MOVE -> {
                vt?.addMovement(e)
                val dx = e.x - downX
                val dy = e.y - downY
                if (!drag && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                    drag = true; lastX = e.x
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!drag && Math.abs(pos - Math.round(pos)) > 0.001f) settle(Math.round(pos).coerceIn(0, count - 1))
            }
        }
        return drag
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        vt?.addMovement(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (drag) {
                val dx = e.x - lastX
                lastX = e.x
                var np = pos - dx / width
                if (np < 0f || np > count - 1f) np = pos - dx / width * 0.35f
                go(np.coerceIn(-0.3f, count - 0.7f))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (drag) {
                    vt?.computeCurrentVelocity(1000)
                    val v = -(vt?.xVelocity ?: 0f) / width
                    val d = pos - startIdx
                    var t = startIdx
                    if (v > 1.1f || d > 0.28f) t = startIdx + 1 else if (v < -1.1f || d < -0.28f) t = startIdx - 1
                    drag = false
                    settle(t.coerceIn(0, count - 1))
                } else settle(Math.round(pos).coerceIn(0, count - 1))
                vt?.recycle(); vt = null
            }
        }
        return true
    }
}
