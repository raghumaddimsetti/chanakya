package `in`.chanakya.assistance.guard

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.net.Uri
import android.os.*
import android.provider.ContactsContract.PhoneLookup
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallScreeningService
import android.view.*
import android.widget.Button
import java.util.concurrent.Executors

class ChanakayaCallScreeningService:CallScreeningService() {
    private val main=Handler(Looper.getMainLooper())
    private val worker=Executors.newSingleThreadExecutor()
    private var current:Call.Details?=null
    private var overlay:Button?=null
    private val timeout=Runnable { resolve(false) }

    override fun onScreenCall(details:Call.Details) {
        if(Build.VERSION.SDK_INT<29 || details.callDirection!=Call.Details.DIRECTION_INCOMING) return
        resolve(false)
        current=details
        val raw=details.handle?.takeIf { it.scheme=="tel" }?.schemeSpecificPart
        if(raw.isNullOrBlank()) { resolve(false); return }
        val deadline=SystemClock.elapsedRealtime()+3900
        main.postDelayed(timeout,3900)
        worker.execute {
            val flagged=runCatching {
                // Without READ_CONTACTS Android itself filters saved callers.
                val known=if(checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED) {
                    val uri=Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI,Uri.encode(raw))
                    contentResolver.query(uri,arrayOf(PhoneLookup._ID),null,null,null)?.use { it.moveToFirst() } ?: true
                } else false
                ShieldRules.spam(raw,known) { n -> SpamStore(applicationContext).use { it.contains(n) } }
            }.getOrDefault(false)
            main.post {
                if(current!==details) return@post
                if(!flagged || SystemClock.elapsedRealtime()>=deadline) { resolve(false); return@post }
                ShieldAlerts.warn(this,730,"Suspected spam call",ShieldAlerts.CALL)
                if(!Settings.canDrawOverlays(this)) { resolve(false); return@post }
                runCatching {
                    val view=Button(this).apply {
                        text="Reject suspected spam • ${raw.takeLast(4)}"
                        textSize=18f
                        setTextColor(0xffffffff.toInt())
                        setBackgroundColor(0xffa51e32.toInt())
                        setPadding(32,30,32,30)
                        setOnClickListener {
                            if(current===details) resolve(SystemClock.elapsedRealtime()<deadline)
                        }
                    }
                    val params=WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                        PixelFormat.TRANSLUCENT).apply {
                        gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL
                        y=(92*resources.displayMetrics.density).toInt()
                    }
                    getSystemService(WindowManager::class.java).addView(view,params)
                    overlay=view
                }.onFailure { resolve(false) }
            }
        }
    }
    private fun resolve(reject:Boolean) {
        val details=current ?: return
        current=null
        main.removeCallbacks(timeout)
        overlay?.let { runCatching { getSystemService(WindowManager::class.java).removeViewImmediate(it) } }
        overlay=null
        runCatching { respondToCall(details,CallResponse.Builder().setDisallowCall(reject).setRejectCall(reject).build()) }
    }
    override fun onDestroy() {
        resolve(false)
        worker.shutdownNow()
        super.onDestroy()
    }
}
