package ai.chanakya.astra

import android.accessibilityservice.AccessibilityButtonController
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

class VoiceShortcutService : AccessibilityService() {
    private val shortcut = object : AccessibilityButtonController.AccessibilityButtonCallback() {
        override fun onClicked(controller: AccessibilityButtonController) {
            startActivity(Intent(this@VoiceShortcutService, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    override fun onServiceConnected() {
        
        accessibilityButtonController.registerAccessibilityButtonCallback(shortcut)
    }

    override fun onDestroy() {
        accessibilityButtonController.unregisterAccessibilityButtonCallback(shortcut)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}
