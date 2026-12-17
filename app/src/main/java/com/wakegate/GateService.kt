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
    private val h = Handler(Looper.getMainLooper())
    private val loop = object : Runnable { override fun run() { check(); h.postDelayed(this, 2000) } }

    override fun onServiceConnected() {
        super.onServiceConnected()
        rec = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { Gate.autoAwake(c) } }
        registerReceiver(rec, IntentFilter(Intent.ACTION_USER_PRESENT))
        h.post(loop)
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        rec?.let { unregisterReceiver(it) }
        super.onDestroy()
    }

    private fun check() {
        if (cur in Gate.BLOCKED && !Gate.allowed(this)) {
            cur = ""
            performGlobalAction(GLOBAL_ACTION_HOME)
            Toast.makeText(this, Gate.message(this), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null) return
        val p = e.packageName?.toString() ?: return
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (p != "com.android.systemui" && !p.contains("inputmethod")) cur = p
        } else if (p in Gate.BLOCKED) cur = p
        check()
    }

    override fun onInterrupt() {}
}
