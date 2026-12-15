package `in`.chanakya.assistance.guard

import android.Manifest.permission.*
import android.app.*
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.widget.*
import `in`.chanakya.assistance.wake.ChanakyaWakeService
import java.util.concurrent.Executors

class ShieldSettingsActivity:Activity() {
    private val prefs by lazy { getSharedPreferences("shield3",0) }
    private val io=Executors.newSingleThreadExecutor()
    private lateinit var summary:TextView
    private lateinit var entries:TextView
    private lateinit var sms:Button
    private lateinit var panel:LinearLayout
    private fun granted(p:String)=checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED
    private fun tell(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun note(s:String)=TextView(this).apply {
        text=s; textSize=17f; setPadding(12,24,12,16); panel.addView(this)
    }
    private fun button(s:String,action:()->Unit)=Button(this).apply {
        text=s; isAllCaps=false; minHeight=(54*resources.displayMetrics.density).toInt()
        setOnClickListener { runCatching { action() }.onFailure { tell("Unavailable. Check Android Settings.") } }
        panel.addView(this)
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(32,16,32,32) }
        setContentView(ScrollView(this).apply {
            addView(panel)
            setOnApplyWindowInsetsListener { v,i -> v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom); i }
        })
        button("‹ Scam Guard") { finish() }
        note("Local scam shield • స్థానిక రక్షణ").textSize=24f
        summary=note("")
        if(Build.VERSION.SDK_INT>=33) button("Allow warning notifications") { requestPermissions(arrayOf(POST_NOTIFICATIONS),10) }
        button("App permissions") { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName"))) }
        note("Unknown callers only. The 140 prefix and numbers you add trigger warnings. A brief Reject button appears before ringing when overlays are allowed. No tap means allow.")
        button("Choose Chanakya as caller ID and spam app") {
            if(Build.VERSION.SDK_INT>=29) {
                val roles=getSystemService(RoleManager::class.java)
                if(roles.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && !roles.isRoleHeld(RoleManager.ROLE_CALL_SCREENING))
                    startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),20)
                else tell("Already selected or role unavailable.")
            } else tell("Call screening requires Android 10 or newer.")
        }
        button("Allow floating Reject button") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))
        }
        val number=EditText(this).apply { hint="Spam number"; inputType=android.text.InputType.TYPE_CLASS_PHONE; panel.addView(this) }
        button("Add to local spam list") { refresh(number.text.toString(),true) }
        button("Remove from list") { refresh(number.text.toString(),false) }
        entries=note("")
        refresh()
        note("SMS • Check new messages from Indian mobile numbers locally for bank, KYC, electricity, lottery and short links. No inbox scan, storage or upload. A match is a suspicion, not proof.")
        sms=button("") {
            if(prefs.getBoolean("sms",false)) setSms(false)
            else if(granted(RECEIVE_SMS)) setSms(true)
            else requestPermissions(arrayOf(RECEIVE_SMS),11)
        }
        note("Speakerphone • Turn off Alexa Mode first. Arm for one cellular call within five minutes. With everyone’s consent, use speakerphone. Only microphone sound is checked locally. Nothing is saved. Android may mute input or warnings. Silence never means a call is safe.")
        button("Arm speakerphone shield") {
            if(ChanakyaWakeService.instance!=null) tell("Turn off Alexa Mode first.")
            else {
                val missing=mutableListOf(RECORD_AUDIO,READ_PHONE_STATE)
                if(Build.VERSION.SDK_INT>=33) missing.add(POST_NOTIFICATIONS)
                val needed=missing.filterNot(::granted)
                if(needed.isNotEmpty()) requestPermissions(needed.toTypedArray(),12)
                else AlertDialog.Builder(this).setTitle("Start local microphone checks?")
                    .setMessage("Confirm you have everyone’s consent. The microphone runs only during speakerphone calls. Tap Stop in the notification to end.")
                    .setNegativeButton("Cancel",null)
                    .setPositiveButton("I agree • Arm") { _,_ ->
                        runCatching { startForegroundService(Intent(this,LiveCallScamMonitor::class.java)) }
                            .onFailure { tell("Cannot start microphone service.") }
                    }.show()
            }
        }
        button("Stop speakerphone shield") { stopService(Intent(this,LiveCallScamMonitor::class.java)) }
    }
    private fun setSms(on:Boolean) {
        prefs.edit().putBoolean("sms",on).apply()
        update()
    }
    private fun refresh(raw:String?=null,add:Boolean=false) {
        val n=raw?.let(ShieldRules::number)
        if(raw!=null && n==null) { tell("Enter a valid number."); return }
        io.execute {
            val result=runCatching {
                SpamStore(applicationContext).use { db ->
                    if(n!=null) db.update(n,add)
                    db.entries().joinToString("\n").ifEmpty { "No saved spam numbers" }
                }
            }.getOrDefault("Local database unavailable.")
            runOnUiThread { if(!isDestroyed) entries.text=result }
        }
    }
    private fun update() {
        val role=Build.VERSION.SDK_INT>=29 && getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        val enabled=prefs.getBoolean("sms",false)
        fun state(value:Boolean)=if(value) "on" else "off"
        summary.text="Caller screening: "+state(role)+" • Overlay: "+state(Settings.canDrawOverlays(this))+
            "\nSMS: "+state(enabled && granted(RECEIVE_SMS))+" • Alerts: "+state(getSystemService(NotificationManager::class.java).areNotificationsEnabled())
        sms.text=if(enabled) "Disable SMS checks" else "Enable incoming SMS checks"
    }
    override fun onResume() { super.onResume(); update() }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==11) setSms(granted(RECEIVE_SMS))
        if(results.isEmpty() || results.any { it!=PackageManager.PERMISSION_GRANTED }) tell("Access unavailable. Android may restrict SMS or phone permissions.")
        else if(code==12) tell("Tap Arm again to confirm.")
        update()
    }
    override fun onDestroy() { io.shutdown(); super.onDestroy() }
}
