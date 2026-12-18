package com.wakegate
import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class GateService : AccessibilityService() {
    private var rec: BroadcastReceiver? = null
    private var cur = ""
    private var last = 0L
    private val h = Handler(Looper.getMainLooper())
    private val loop = object : Runnable { override fun run() { scan(); h.postDelayed(this, 2000) } }

    override fun onServiceConnected() {
        super.onServiceConnected()
        rec = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (i.action == Intent.ACTION_SCREEN_OFF) { cur = ""; last = 0L } else Gate.autoAwake(c)
            }
        }
        val f = IntentFilter(Intent.ACTION_USER_PRESENT)
        f.addAction(Intent.ACTION_SCREEN_OFF)
        registerReceiver(rec, f)
        h.post(loop)
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        rec?.let { unregisterReceiver(it) }
        super.onDestroy()
    }

    private fun scan() {
        val now = System.currentTimeMillis()
        if (cur in Gate.BLOCKED) {
            if (!Gate.allowed(this)) {
                cur = ""; last = 0L
                performGlobalAction(GLOBAL_ACTION_HOME)
                Toast.makeText(this, Gate.message(this), Toast.LENGTH_SHORT).show()
            } else {
                if (last > 0L) Gate.addUsed(this, Math.min(now - last, 5000L))
                last = now
            }
        } else last = 0L
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null) return
        val p = e.packageName?.toString() ?: return
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (p != "com.android.systemui" && !p.contains("inputmethod")) cur = p
        } else if (p in Gate.BLOCKED) cur = p
        scan()
    }

    override fun onInterrupt() {}
}
