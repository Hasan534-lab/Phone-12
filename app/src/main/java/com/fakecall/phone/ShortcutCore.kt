package com.fakecall.phone

import android.content.Context
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.KeyEvent

/** Counts quick volume presses and starts the call when the configured pattern is reached. */
object ShortcutCore {
    private var count = 0
    private var last = 0L

    fun prefs(c: Context) = c.getSharedPreferences("sc", Context.MODE_PRIVATE)

    fun note(c: Context, via: String) {
        val sp = prefs(c)
        sp.edit().putLong("seenAt", System.currentTimeMillis()).putString("seenVia", via)
            .putInt("seenCnt", sp.getInt("seenCnt", 0) + 1).apply()
    }

    fun press(c: Context, k: Int) {
        val sp = prefs(c)
        if (!sp.getBoolean("on", true)) return
        val btn = sp.getString("btn", "down")
        val match = btn == "any" ||
            (btn == "down" && k == KeyEvent.KEYCODE_VOLUME_DOWN) ||
            (btn == "up" && k == KeyEvent.KEYCODE_VOLUME_UP)
        if (!match) return
        val now = SystemClock.uptimeMillis()
        count = if (now - last <= 800) count + 1 else 1
        last = now
        if (count >= sp.getInt("cnt", 2)) {
            count = 0
            sp.edit().putLong("trigAt", System.currentTimeMillis()).apply()
            try {
                val v = c.getSystemService(Vibrator::class.java)
                v.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
            } catch (e: Exception) { }
            CallLauncher.schedule(c, (sp.getFloat("delay", 1f) * 1000).toLong())
        }
    }
}
