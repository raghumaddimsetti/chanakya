package `in`.chanakya.assistance.life

import android.Manifest
import android.app.ActivityManager
import android.content.*
import android.content.pm.PackageManager
import android.os.Bundle
import android.telephony.SmsManager
import android.widget.*

object Circle {
    val labels=listOf("Amma","Nanna","Friend")
    fun entries(c:Context):List<String> {
        val p=c.getSharedPreferences("circle",0)
        val legacy=c.getSharedPreferences("guardian",0).getString("contact","").orEmpty()
        return labels.mapIndexed { i,k-> p.getString(k,if(i==0) legacy else "").orEmpty() }
    }
    fun alert(c:Context):String {
        val p=c.getSharedPreferences("circle",0)
        if(!p.getBoolean("raksha",false)) return ""
        val numbers=entries(c).filter(String::isNotBlank).distinct()
        if(numbers.isEmpty() || c.checkSelfPermission(Manifest.permission.SEND_SMS)!=PackageManager.PERMISSION_GRANTED) return "Family SMS unavailable. Call your circle."
        val now=System.currentTimeMillis()
        if(now-p.getLong("lastSms",0) in 0L..60000L) return "Repeat family alert suppressed for one minute."
        var submitted=0
        numbers.forEach { n ->
            runCatching { SmsManager.getDefault().sendTextMessage(n,null,"Chanakya flagged a possible scam. Please call me before I make a payment.",null,null) }.onSuccess { submitted++ }
        }
        if(submitted>0) p.edit().putLong("lastSms",now).apply()
        return "Family SMS submitted: $submitted of ${numbers.size}. Delivery unconfirmed."
    }
}
class CircleActivity:LifePage() {
    private val prefs by lazy { getSharedPreferences("circle",0) }
    private lateinit var toggle:Button
    override fun onCreate(s:Bundle?) {
        super.onCreate(s); heading("My Circle & Privacy")
        button(getString(`in`.chanakya.assistance.R.string.setup_title)) { startActivity(Intent(this,`in`.chanakya.assistance.setup.PermissionOnboardingActivity::class.java)) }
        note("The first saved number is used for SOS and the existing cancellable crisis SMS. Raksha Kavach is a separate opt-in for RED scam alerts.")
        val entries=Circle.entries(this)
        val inputs=Circle.labels.mapIndexed { i,label -> field(label,entries[i]).apply { inputType=android.text.InputType.TYPE_CLASS_PHONE } }
        button("Save family numbers") {
            val values=inputs.map { it.text.toString().replace(Regex("[ ()-]"),"") }
            if(values.any { it.isNotBlank() && !Regex("[+]?[0-9]{7,15}").matches(it) }) result.text="Check the phone numbers."
            else {
                val editor=prefs.edit(); Circle.labels.forEachIndexed { i,k->editor.putString(k,values[i]) }
                if(values.all(String::isBlank)) editor.putBoolean("raksha",false)
                editor.apply()
                val primary=getSharedPreferences("guardian",0).edit()
                val first=values.firstOrNull(String::isNotBlank)
                if(first==null) primary.remove("contact") else primary.putString("contact",first)
                primary.apply(); refresh(); result.text="Family numbers saved. The first saved number is the SOS contact."
            }
        }
        note("On this elderly parent’s phone, enable Raksha Kavach to send one SMS to each saved family number after a RED scam result. Carrier rates may apply.")
        toggle=button("") {
            if(prefs.getBoolean("raksha",false)) { prefs.edit().putBoolean("raksha",false).apply(); refresh() }
            else if(Circle.entries(this).all(String::isBlank)) result.text="Save at least one family number first."
            else if(checkSelfPermission(Manifest.permission.SEND_SMS)==PackageManager.PERMISSION_GRANTED) enable()
            else requestPermissions(arrayOf(Manifest.permission.SEND_SMS),31)
        }; refresh()
        button("Family calming voice • record with consent") { startActivity(Intent(this,RecorderActivity::class.java).putExtra("family",true)) }
        note("Delete all app data on this phone, including recordings, numbers, preferences, reminders and expenses. The app will close. Shared copies and carrier SMS are outside this wipe.")
        button("Delete All My Data • erase now") {
            if(!getSystemService(ActivityManager::class.java).clearApplicationUserData()) result.text="Android could not clear the data. Use App info → Storage → Clear data."
        }
        button("Wake screen on “Chanakya” • configure") {
            val p=getSharedPreferences("alexa",0)
            android.app.AlertDialog.Builder(this).setTitle("Show voice controls on the lock screen?")
                .setMessage("Android may require full-screen notification access. Personal text stays hidden until unlock.")
                .setNegativeButton("Disable") { _,_ -> p.edit().putBoolean("screenWake",false).apply() }
                .setPositiveButton("Enable") { _,_ ->
                    p.edit().putBoolean("screenWake",true).apply()
                    if(android.os.Build.VERSION.SDK_INT>=34 && !getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent())
                        runCatching { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,android.net.Uri.parse("package:"+packageName))) }
                            .onFailure { result.text="Full-screen controls unavailable. Use the voice notification." }
                }.show()
        }
        button(getString(`in`.chanakya.assistance.R.string.wa_voice)) {
            android.app.AlertDialog.Builder(this)
                .setMessage(`in`.chanakya.assistance.R.string.wa_disclosure)
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(android.R.string.ok) { _,_ ->
                    runCatching { startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                        .onFailure { result.text="Open Android Settings → Accessibility → Installed apps." }
                }.show()
        }
        heading("Gemini API key • personal device")
        note("Spoken requests use your saved key with Gemini 3.5 Flash Lite. Save an empty field to remove the key and use the configured relay.")
        val apiKey=field("Gemini API key").apply {
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            isSaveEnabled=false
            importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO
        }
        button("Save or remove key") {
            runCatching { `in`.chanakya.assistance.wake.Brain.save(this,apiKey.text.toString()) }
                .onSuccess { apiKey.text.clear(); result.text="Gemini settings saved." }
                .onFailure { result.text=it.message }
        }
        output()
    }
    private fun enable() { prefs.edit().putBoolean("raksha",true).apply(); refresh() }
    private fun refresh() { toggle.text="Chanakya Raksha Kavach • "+if(prefs.getBoolean("raksha",false)) "On" else "Off" }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==31 && results.firstOrNull()==PackageManager.PERMISSION_GRANTED) enable()
    }
}
