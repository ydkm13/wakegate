package com.wakegate
import android.content.Context
import java.util.Calendar

object Gate {
    val BLOCKED = setOf("com.instagram.android", "com.snapchat.android", "com.google.android.youtube",
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
    fun p(c: Context) = c.getSharedPreferences("gate", 0)
    fun day(): String { val c = Calendar.getInstance(); return "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}" }
    fun weekday(): Boolean = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) in Calendar.MONDAY..Calendar.FRIDAY
    fun allowed(c: Context): Boolean = !weekday() || System.currentTimeMillis() < p(c).getLong("until", 0)
    fun logAwake(c: Context): Boolean {
        if (p(c).getString("day", "") == day()) return false
        p(c).edit().putString("day", day()).putLong("until", System.currentTimeMillis() + 30 * 60 * 1000).apply()
        return true
    }
    fun autoAwake(c: Context) {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (weekday() && h in 4..11) logAwake(c)
    }
    fun message(c: Context) =
        if (p(c).getString("day", "") == day()) "Your 30 minutes are up. See you tomorrow."
        else "Locked until you wake up tomorrow."
}
