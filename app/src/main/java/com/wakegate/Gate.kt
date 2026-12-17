package com.wakegate
import android.content.Context
import java.util.Calendar

object Gate {
    fun p(c: Context) = c.getSharedPreferences("gate", 0)
    fun day(): String { val c = Calendar.getInstance(); return "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}" }
    fun weekday(): Boolean = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) in Calendar.MONDAY..Calendar.FRIDAY
    fun allowed(c: Context): Boolean = !weekday() || System.currentTimeMillis() < p(c).getLong("until", 0)
    fun logAwake(c: Context): Boolean {
        if (p(c).getString("day", "") == day()) return false
        p(c).edit().putString("day", day()).putLong("until", System.currentTimeMillis() + 30 * 60 * 1000).apply()
        return true
    }
    fun message(c: Context) =
        if (p(c).getString("day", "") == day()) "Your 30 minutes are up. See you tomorrow."
        else "Log that you're awake in Wake Gate first."
}
