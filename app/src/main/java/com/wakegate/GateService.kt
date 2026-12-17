package com.wakegate
import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class GateService : AccessibilityService() {
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null) return
        if (!Gate.allowed(this)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            Toast.makeText(this, Gate.message(this), Toast.LENGTH_SHORT).show()
        }
    }
    override fun onInterrupt() {}
}
