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
import kotlin.math.abs
import kotlin.math.roundToInt

class Pager(c: Context, private val count: Int) : FrameLayout(c) {
    var pos = 1f
    var onPos: ((Float) -> Unit)? = null
    var onSettle: ((Int) -> Unit)? = null
    private val slop = (ViewConfiguration.get(c).scaledTouchSlop * 0.48f).coerceAtLeast(4f)
    private val minFling = ViewConfiguration.get(c).scaledMinimumFlingVelocity * 0.65f
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var dragging = false
    private var startIndex = 1
    private var tracker: VelocityTracker? = null
    private var anim: ValueAnimator? = null

    private fun moveTo(value: Float) {
        pos = value.coerceIn(0f, count - 1f)
        for (i in 0 until childCount) getChildAt(i).translationX = (i - pos) * width
        onPos?.invoke(pos)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        moveTo(pos)
    }

    fun settle(target: Int) {
        val end = target.coerceIn(0, count - 1).toFloat()
        anim?.cancel()
        anim = ValueAnimator.ofFloat(pos, end).apply {
            duration = 420
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            addUpdateListener { moveTo(it.animatedValue as Float) }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) { if (!cancelled) onSettle?.invoke(end.roundToInt()) }
            })
            start()
        }
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x
                dragging = false
                anim?.cancel()
                tracker?.recycle(); tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                startIndex = pos.roundToInt()
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(e)
                val dx = e.x - downX
                val dy = e.y - downY
                if (!dragging && abs(dx) > slop && abs(dx) > abs(dy) * 1.18f) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    lastX = e.x
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) settle(pos.roundToInt())
                tracker?.recycle(); tracker = null
            }
        }
        return dragging
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; downY = e.y; lastX = e.x
                dragging = false
                tracker?.recycle(); tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                startIndex = pos.roundToInt()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(e)
                val dx = e.x - downX
                if (!dragging && abs(dx) > slop && abs(dx) > abs(e.y - downY) * 1.12f) dragging = true
                if (dragging) {
                    val delta = e.x - lastX
                    lastX = e.x
                    moveTo(pos - delta / width.coerceAtLeast(1))
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                tracker?.addMovement(e)
                if (dragging) {
                    tracker?.computeCurrentVelocity(1000)
                    val velocity = -(tracker?.xVelocity ?: 0f)
                    val distance = pos - startIndex
                    val target = when {
                        velocity > minFling -> startIndex + 1
                        velocity < -minFling -> startIndex - 1
                        distance > 0.22f -> startIndex + 1
                        distance < -0.22f -> startIndex - 1
                        else -> pos.roundToInt()
                    }
                    val destination = target.coerceIn(0, count - 1)
                    settle(destination)
                    if (destination != startIndex) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                } else settle(pos.roundToInt())
                tracker?.recycle(); tracker = null
                dragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return true
    }
}
