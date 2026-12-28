package com.fakecall.phone

import android.accessibilityservice.AccessibilityService
import android.os.PowerManager
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/** Volume-button detector through the accessibility key filter. */
class ShortcutService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(ev: KeyEvent): Boolean {
        val k = ev.keyCode
        if (k != KeyEvent.KEYCODE_VOLUME_DOWN && k != KeyEvent.KEYCODE_VOLUME_UP) return false
        if (ev.action == KeyEvent.ACTION_DOWN) ShortcutCore.note(this, "accessibility")
        if (RingController.ringing) {
            if (ev.action == KeyEvent.ACTION_DOWN) RingController.silence()
            return true
        }
        val sp = ShortcutCore.prefs(this)
        if (!sp.getBoolean("on", true)) return false
        val screenOff = !(getSystemService(POWER_SERVICE) as PowerManager).isInteractive
        if (sp.getBoolean("off", true) && !screenOff) return false
        if (ev.action == KeyEvent.ACTION_DOWN && ev.repeatCount == 0) ShortcutCore.press(this, k)
        return screenOff
    }
}
