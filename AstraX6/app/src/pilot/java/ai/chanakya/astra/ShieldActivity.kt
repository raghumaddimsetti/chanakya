package ai.chanakya.astra

import android.Manifest
import android.app.*
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.widget.*

class ShieldActivity : Activity() {
    private fun toast(s: String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun set(key: String,on: Boolean) { shieldPrefs().edit().putBoolean(key,on).apply(); page() }
    private fun roleHeld() = Build.VERSION.SDK_INT >= 29 &&
        getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    private fun redirect(i: Intent) {
        runCatching { startActivity(i) }.onFailure { toast("Open this option in Android Settings.") }
    }

    override fun onResume() {
        super.onResume()
        page()
    }
    private fun page() {
        val prefs = shieldPrefs()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48,120,48,120)
            setBackgroundColor(Color.rgb(8,19,36))
        }
        fun label(s: String,size: Float = 16f) {
            col.addView(TextView(this).apply {
                text = s; textSize = size; setTextColor(Color.WHITE); setPadding(8,24,8,22)
            })
        }
        fun button(s: String,action: () -> Unit) {
            col.addView(Button(this).apply { text = s; isAllCaps = false; setOnClickListener { action() } })
        }
        label("Guardian  /  Scam Shield",25f)
        label("Local checks are estimates. They can miss fraud and flag genuine messages. No SMS or audio is saved by this shield. Warnings may be audible to others.")
        if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS))
            button("Allow alert notifications") { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),1) }
        val speech = prefs.getBoolean("speak",true)
        button(if (speech) "Voice alerts on • mute" else "Voice alerts off • enable") {set("speak",!speech)}
        label("Calls  •  140 and your local list",20f)
        label("Saved contacts are excluded. Reject appears briefly during screening when overlays are allowed. If you do nothing the call is allowed. No automatic blocking.")
        if (Build.VERSION.SDK_INT < 29) label("Call screening requires Android 10 or newer.")
        else if (!roleHeld()) button("Choose caller ID and spam app") {
            val role = getSystemService(RoleManager::class.java)
            if (role.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING))
                redirect(role.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
            else toast("Call screening is unavailable on this device.")
        } else {
            val calls = prefs.getBoolean("calls",false)
            button(if (calls) "Disable call warnings" else "Enable call warnings") {set("calls",!calls)}
            button("Manage default caller ID app") {redirect(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))}
        }
        if (!Settings.canDrawOverlays(this)) button("Allow floating Reject button") {
            redirect(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        button("Add or remove an Indian spam number") {
            val field = EditText(this).apply { hint = "10 digits or +91"; inputType = android.text.InputType.TYPE_CLASS_PHONE }
            fun save(add: Boolean) {
                val n = ShieldRules.national(field.text.toString()) ?: return toast("Check the number.")
                Thread {
                    val ok = runCatching {SpamDb(applicationContext).use {it.change(n,add)}}.isSuccess
                    runOnUiThread { toast(if (ok) "Local list updated" else "Storage unavailable") }
                }.start()
            }
            AlertDialog.Builder(this).setView(field).setTitle("Stored as a keyed fingerprint")
                .setPositiveButton("Add") {_,_->save(true)}.setNeutralButton("Remove") {_,_->save(false)}
                .setNegativeButton("Cancel",null).show()
        }
        label("SMS  •  private mobile senders",20f)
        label("Scans new messages on this device, including texts that may contain private codes. No inbox history is needed. Messages stay in your SMS app.")
        val sms = prefs.getBoolean("sms",false)
        if (!granted(Manifest.permission.RECEIVE_SMS) && !sms)
            button("Allow incoming SMS access") {requestPermissions(arrayOf(Manifest.permission.RECEIVE_SMS),2)}
        else button(if (sms) "Disable SMS warnings" else "Enable SMS warnings") {set("sms",!sms)}
        if (sms && !granted(Manifest.permission.RECEIVE_SMS)) label("SMS permission missing. Monitoring paused.")
        label("Live call  •  experimental",20f)
        label("Start during an active speakerphone call. Stop Vosk and Talk first. Android may block microphone audio. Only proceed with everyone’s consent. Ends on first alert, speaker off, 10 seconds of silence or 30 minutes. Voice warnings may be heard on the call.")
        val service = Intent(this,LiveCallScamMonitor::class.java)
        button("Start local speakerphone check") {
            if (!granted(Manifest.permission.RECORD_AUDIO)) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),3)
            else if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS))
                toast("Enable notifications for the Stop control first.")
            else AlertDialog.Builder(this).setTitle("Use microphone for this call?")
                .setMessage("All participants agree to local speech analysis. No recording is saved.")
                .setPositiveButton("Start") {_,_->
                    runCatching { startForegroundService(service.setAction("START")) }.onFailure { toast("Microphone unavailable") }
                }.setNegativeButton("Cancel",null).show()
        }
        button("Stop live check") {stopService(service)}
        button("Close") {finish()}
        setContentView(ScrollView(this).apply { addView(col) })
    }
}
