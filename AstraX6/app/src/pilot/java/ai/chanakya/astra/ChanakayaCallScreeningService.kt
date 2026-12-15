package ai.chanakya.astra

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.database.sqlite.*
import android.graphics.PixelFormat
import android.net.Uri
import android.os.*
import android.provider.ContactsContract.PhoneLookup
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallScreeningService
import android.view.*
import android.widget.Button
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.*

internal class SpamDb(c: Context) : SQLiteOpenHelper(c,"local-spam.db",null,1) {
    override fun onCreate(db: SQLiteDatabase) =
        db.execSQL("CREATE TABLE flagged(token TEXT PRIMARY KEY NOT NULL)")
    override fun onUpgrade(db: SQLiteDatabase, old: Int, next: Int) = Unit
    companion object {
        private const val ALIAS = "shield107Spam"
        @Synchronized private fun token(n: String): String {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val key = ks.getKey(ALIAS,null) ?: KeyGenerator.getInstance("HmacSHA256","AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_SIGN).build())
                generateKey()
            }
            val mac = Mac.getInstance("HmacSHA256").apply { init(key) }
            return android.util.Base64.encodeToString(mac.doFinal(n.toByteArray()),android.util.Base64.NO_WRAP)
        }
    }
    fun has(n: String) = readableDatabase.rawQuery("SELECT 1 FROM flagged WHERE token=?",
        arrayOf(token(n))).use { it.moveToFirst() }
    fun change(n: String, add: Boolean) {
        val sql = if (add) "INSERT OR IGNORE INTO flagged VALUES(?)" else "DELETE FROM flagged WHERE token=?"
        writableDatabase.execSQL(sql,arrayOf(token(n)))
    }
}

@android.annotation.TargetApi(29)
class ChanakayaCallScreeningService : CallScreeningService() {
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val open = mutableMapOf<Call.Details,Button?>()

    private fun answer(d: Call.Details, reject: Boolean) {
        if (!open.containsKey(d)) return
        open.remove(d)?.let { runCatching { getSystemService(WindowManager::class.java).removeViewImmediate(it) } }
        runCatching {
            respondToCall(d,CallResponse.Builder().setDisallowCall(reject).setRejectCall(reject).build())
            if (reject) SafetyLog.write(this,"Blocked spam call")
        }
    }

    override fun onScreenCall(d: Call.Details) {
        if (d.callDirection != Call.Details.DIRECTION_INCOMING) return
        open[d] = null
        val until = SystemClock.elapsedRealtime() + 3600
        main.postDelayed({ answer(d,false) },3600)
        val raw = d.handle?.takeIf { it.scheme == "tel" }?.schemeSpecificPart.orEmpty()
        val n = ShieldRules.national(raw)
        if (n == null || !shieldPrefs().getBoolean("calls",false)) return answer(d,false)
        io.execute {
            val suspicious = runCatching {
                // Without READ_CONTACTS Android screens non-contacts only.
                val saved = if (checkSelfPermission(Manifest.permission.READ_CONTACTS) ==
                    PackageManager.PERMISSION_GRANTED) {
                    contentResolver.query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(raw)),
                        arrayOf(PhoneLookup._ID),null,null,null)?.use { it.moveToFirst() } ?: true
                } else false
                val listed = !saved && !n.startsWith("140") && SpamDb(this).use { it.has(n) }
                ShieldRules.spam(n,saved,listed)
            }.getOrDefault(false)
            main.post {
                if (!open.containsKey(d)) return@post
                if (!suspicious || SystemClock.elapsedRealtime() >= until ||
                    !shieldPrefs().getBoolean("calls",false)) return@post answer(d,false)
                val shown = open.size == 1 && Settings.canDrawOverlays(this) && runCatching {
                    val button = Button(this).apply {
                        text = "Suspected spam • Reject …" + n.takeLast(4)
                        filterTouchesWhenObscured = true
                        setTextColor(android.graphics.Color.WHITE)
                        setBackgroundColor(0xffa32435.toInt())
                        setOnClickListener { answer(d,SystemClock.elapsedRealtime() < until) }
                    }
                    val params = WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_SECURE,
                        PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = 140 }
                    getSystemService(WindowManager::class.java).addView(button,params)
                    open[d] = button
                    true
                }.getOrDefault(false)
                if (!shown) answer(d,false)
                ShieldAlerts.warn(this,1071,"Warning, suspected spam call, do not lift.")
            }
        }
    }
    override fun onDestroy() {
        open.keys.toList().forEach {answer(it,false)}
        main.removeCallbacksAndMessages(null)
        io.shutdownNow()
        super.onDestroy()
    }
}
