package ai.chanakya.astra

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.*
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

internal fun Context.screenReady() = getSystemService(PowerManager::class.java).isInteractive &&
    !getSystemService(KeyguardManager::class.java).isDeviceLocked

class ChanakayaAccessibilityService : AccessibilityService() {
    companion object {
        private const val WA = "com.whatsapp"
        internal var connected: ChanakayaAccessibilityService? = null
            private set
    }
    private data class Draft(val title: String, val text: String, val until: Long,
                             var typed: Boolean = false, var window: Int? = null)
    private var pending: Draft? = null
    private val main = Handler(Looper.getMainLooper())
    private var freshChat = false

    override fun onServiceConnected() { connected = this }

    internal fun open(intent: Intent): Boolean {
        if (!screenReady()) return false
        return runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }
            .getOrDefault(false)
    }

    // Resolve by exact phone number instead of choosing a potentially ambiguous search result.
    internal fun compose(target: VoiceCalls.Target, text: String): Boolean {
        if (pending != null || !screenReady()) return false
        val phone = android.telephony.PhoneNumberUtils.formatNumberToE164(target.number, "IN")
            ?: return false
        val uri = Uri.parse("whatsapp://send").buildUpon()
            .appendQueryParameter("phone",phone.removePrefix("+")).build()
        val draft = Draft(target.name, text, SystemClock.elapsedRealtime() + 10000)
        freshChat = false
        pending = draft
        if (!open(Intent(Intent.ACTION_VIEW, uri).setPackage(WA))) { cancel(); return false }
        main.postDelayed({
            if (pending === draft) {
                cancel()
                Toast.makeText(this, "WhatsApp could not be verified. Check the chat.", Toast.LENGTH_LONG).show()
            }
        }, 10000)
        return true
    }

    private fun AccessibilityNodeInfo.one(id: String) =
        findAccessibilityNodeInfosByViewId("$WA:id/$id").filter { it.isVisibleToUser }.singleOrNull()

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val draft = pending ?: return
        if (event?.packageName?.toString() != WA) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.className?.toString()?.endsWith(".Conversation") == true) freshChat = true
        if (!freshChat) return
        if (!screenReady() || SystemClock.elapsedRealtime() >= draft.until) return cancel()
        runCatching {
            val root = rootInActiveWindow ?: return
            if (root.packageName?.toString() != WA || root.windowId != event.windowId) return
            if (draft.window != null && draft.window != root.windowId) return cancel()
            val title = root.one("conversation_contact_name")?.text?.toString() ?: return
            if (!title.equals(draft.title, true)) {
                if (draft.typed) cancel()
                return
            }
            val field = root.one("entry") ?: return
            if (!field.isEditable || !field.isEnabled || field.isPassword) return cancel()
            if (!draft.typed) {
                if (!field.isShowingHintText && !field.text.isNullOrEmpty()) return cancel()
                draft.window = root.windowId
                draft.typed = true
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, draft.text)
                }
                if (!field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) cancel()
                return
            }
            if (field.text?.toString() != draft.text) return
            val send = root.one("send") ?: return
            if (!send.isEnabled || !send.isClickable || !screenReady()) return cancel()
            cancel()
            if (!send.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                Toast.makeText(this, "Review the WhatsApp draft", Toast.LENGTH_LONG).show()
        }.onFailure { cancel() }
    }

    internal fun cancel() { pending = null; main.removeCallbacksAndMessages(null) }
    override fun onInterrupt() = cancel()
    override fun onDestroy() {
        cancel()
        if (connected === this) connected = null
        super.onDestroy()
    }
}
