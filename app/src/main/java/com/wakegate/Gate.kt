package com.wakegate
import android.content.Context
import java.util.Calendar

object Gate {
    val BLOCKED = setOf("com.instagram.android", "com.snapchat.android", "com.google.android.youtube",
        "com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
    const val BUDGET = 90L * 60 * 1000
    const val WAIT = 30L * 60 * 1000

    fun p(c: Context) = c.getSharedPreferences("gate", 0)
    fun day(): String { val c = Calendar.getInstance(); return "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}" }
    fun weekday(): Boolean = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) in Calendar.MONDAY..Calendar.FRIDAY

    fun used(c: Context): Long {
        val q = p(c)
        return if (q.getString("usedDay", "") == day()) q.getLong("used", 0L) else 0L
    }
    fun addUsed(c: Context, ms: Long) { p(c).edit().putString("usedDay", day()).putLong("used", used(c) + ms).apply() }
    fun left(c: Context): Long = (BUDGET - used(c)).coerceAtLeast(0L)

    fun wakeAt(c: Context): Long = if (p(c).getString("day", "") == day()) p(c).getLong("wakeAt", 0L) else 0L
    fun unlockAt(c: Context): Long {
        if (!weekday()) return 0L
        val w = wakeAt(c)
        return if (w == 0L) Long.MAX_VALUE else w + WAIT
    }
    fun allowed(c: Context): Boolean = left(c) > 0L && System.currentTimeMillis() >= unlockAt(c)

    fun logAwake(c: Context): Boolean {
        if (p(c).getString("day", "") == day()) return false
        p(c).edit().putString("day", day()).putLong("wakeAt", System.currentTimeMillis()).apply()
        return true
    }
    fun autoAwake(c: Context) {
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (weekday() && h in 4..11) logAwake(c)
    }
    fun message(c: Context): String {
        val now = System.currentTimeMillis()
        return when {
            left(c) <= 0L -> "Daily limit reached. See you tomorrow."
            weekday() && wakeAt(c) == 0L -> "Locked until you wake up."
            now < unlockAt(c) -> "Unlocks in ${(unlockAt(c) - now) / 60000 + 1} min."
            else -> ""
        }
    }
}
