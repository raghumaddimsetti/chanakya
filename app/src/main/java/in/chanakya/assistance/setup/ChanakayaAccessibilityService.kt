package `in`.chanakya.assistance.setup

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.os.*
import android.view.accessibility.*
import android.widget.Toast

class ChanakayaAccessibilityService : AccessibilityService() {
    companion object {
        internal var connected:ChanakayaAccessibilityService?=null
            private set
    }
    private data class Draft(val name:String,val body:String,val expires:Long)
    private var pending:Draft?=null
    private val handler=Handler(Looper.getMainLooper())
    private val check=Runnable { inspect() }
    private val expire=Runnable {
        if(pending!=null) {
            clear()
            Toast.makeText(this,"No verified Send action. Check WhatsApp.",Toast.LENGTH_LONG).show()
        }
    }
    override fun onServiceConnected() { super.onServiceConnected(); connected=this }
    internal fun arm(name:String,body:String) {
        clear()
        pending=Draft(name,body,SystemClock.elapsedRealtime()+10000L)
        handler.postDelayed(expire,10000)
    }
    internal fun clear() {
        pending=null
        handler.removeCallbacks(check)
        handler.removeCallbacks(expire)
    }
    override fun onAccessibilityEvent(event:AccessibilityEvent?) {
        if(pending==null || event?.packageName?.toString()!="com.whatsapp") return
        handler.removeCallbacks(check)
        handler.postDelayed(check,250)
    }
    private fun inspect() {
        val d=pending ?: return
        if(SystemClock.elapsedRealtime()>=d.expires || getSystemService(KeyguardManager::class.java).isDeviceLocked) {
            clear(); return
        }
        runCatching {
            val root=rootInActiveWindow ?: return
            if(root.packageName?.toString()!="com.whatsapp") return
            fun node(id:String)=root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/$id")
                .filter { it.isVisibleToUser && it.packageName?.toString()=="com.whatsapp" }.singleOrNull()
            val title=node("conversation_contact_name") ?: return
            val entry=node("entry") ?: return
            val send=node("send") ?: return
            if(title.text?.toString()!=d.name || !entry.isEditable || entry.text?.toString()!=d.body) return
            if(!send.isClickable || !send.isEnabled || send.windowId!=entry.windowId) return
            clear()
            if(!send.performAction(AccessibilityNodeInfo.ACTION_CLICK))
                Toast.makeText(this,"Send manually in WhatsApp.",Toast.LENGTH_LONG).show()
        }.onFailure { clear() }
    }
    override fun onInterrupt()=clear()
    override fun onUnbind(intent:Intent?):Boolean {
        clear(); connected=null
        return super.onUnbind(intent)
    }
    override fun onDestroy() { clear(); connected=null; super.onDestroy() }
}
