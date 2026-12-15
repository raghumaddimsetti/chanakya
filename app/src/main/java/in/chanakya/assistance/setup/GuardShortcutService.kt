package `in`.chanakya.assistance.setup

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import `in`.chanakya.assistance.guard.GuardActivity

/** Only responds to a user pressing Android's accessibility shortcut. */
class GuardShortcutService : AccessibilityService() {
    private val button = object : AccessibilityButtonController.AccessibilityButtonCallback() {
        override fun onClicked(controller: AccessibilityButtonController) {
            runCatching {
                startActivity(Intent(this@GuardShortcutService, GuardActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        accessibilityButtonController.unregisterAccessibilityButtonCallback(button)
        accessibilityButtonController.registerAccessibilityButtonCallback(button)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        accessibilityButtonController.unregisterAccessibilityButtonCallback(button)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}
