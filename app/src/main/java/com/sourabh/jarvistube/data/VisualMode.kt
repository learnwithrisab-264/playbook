package com.sourabh.jarvistube.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Visual Study mode: only the Visual Study tab (and You, to switch it off) stays in the bar.
 * Visual Study lock: for a chosen number of hours, only the Visual Study tab, and no way to
 * switch it off until the time is up.
 *
 * The lock counts like the study lock: by the trusted clock and by a floor that only runs down
 * while the phone is on, whichever is longer. Changing the phone's clock or restarting it never
 * shortens it.
 */
object VisualMode {
    const val MAX_HOURS = 24

    private lateinit var p: SharedPreferences

    /** The Visual Study tab in the bar outside the mode (off: hidden; the mode and the lock still show it). */
    var tabShown by mutableStateOf(false); private set

    fun showTab(value: Boolean) {
        tabShown = value
        p.edit().putBoolean("tabShown", value).apply()
    }

    /** Mode on (switch in You). Always on while locked. */
    var on by mutableStateOf(false); private set

    private var lockEndAt = 0L
    private var lockFloor = 0L
    private var lockFloorAt = 0L

    var locked by mutableStateOf(false); private set
    /** Time left on the lock, refreshed by [tick] (for the countdown). */
    var leftMs by mutableLongStateOf(0L); private set

    fun init(context: Context) {
        p = context.getSharedPreferences("visual_mode", Context.MODE_PRIVATE)
        on = p.getBoolean("on", false)
        tabShown = p.getBoolean("tabShown", false)
        lockEndAt = p.getLong("lockEndAt", 0L)
        lockFloor = p.getLong("lockFloor", 0L)
        lockFloorAt = SystemClock.elapsedRealtime()
        leftMs = remaining()
        locked = leftMs > 0L
        if (!locked && lockEndAt != 0L) release()
    }

    private fun remaining(): Long =
        if (lockEndAt == 0L) 0L else com.sourabh.jarvistube.lock.lockLeftMs(
            lockEndAt - TrustedClock.now(),
            lockFloor - (SystemClock.elapsedRealtime() - lockFloorAt),
            clockTrusted = false
        )

    /** The switch in You. Can't be turned off while locked. */
    fun switch(value: Boolean) {
        if (!value && locked) return
        on = value
        p.edit().putBoolean("on", value).apply()
    }

    /** Locks Visual Study for [hours] (1..24). Saved at once, so a crash can't drop it. */
    fun lock(hours: Int) {
        if (hours in 1..MAX_HOURS) lockMinutes(hours * 60)
    }

    /** Minutes, for a short test lock from adb (LockEndReceiver); the app offers whole hours. */
    fun lockMinutes(minutes: Int) {
        if (locked || minutes !in 1..MAX_HOURS * 60) return
        val ms = minutes * 60_000L
        lockEndAt = TrustedClock.now() + ms
        lockFloor = ms
        lockFloorAt = SystemClock.elapsedRealtime()
        on = true
        locked = true
        leftMs = ms
        p.edit().putBoolean("on", true).putLong("lockEndAt", lockEndAt).putLong("lockFloor", lockFloor).commit()
    }

    /** Every second while the app is open: the countdown, and the end of the lock. */
    fun tick() {
        if (!locked) return
        leftMs = remaining()
        if (leftMs <= 0L) { release(); return }
        val now = SystemClock.elapsedRealtime()
        if (now - lockFloorAt >= 5_000L) {
            lockFloor = leftMs
            lockFloorAt = now
            p.edit().putLong("lockFloor", lockFloor).apply()
        }
    }

    /** Lock over: back to the mode (still on; switch it off in You when you like). */
    private fun release() {
        locked = false
        leftMs = 0L
        lockEndAt = 0L
        lockFloor = 0L
        p.edit().putLong("lockEndAt", 0L).putLong("lockFloor", 0L).apply()
    }

    /** Only for adb on a computer (LockEndReceiver), like the study lock. */
    fun endLockEarly() { if (locked) release() }

    fun leftText(ms: Long = leftMs): String {
        val m = (ms + 59_999L) / 60_000L
        return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
    }
}
