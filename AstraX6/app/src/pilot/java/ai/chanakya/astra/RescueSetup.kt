package ai.chanakya.astra

import android.Manifest.permission.*
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import android.widget.*
import android.view.WindowManager
import android.text.InputType

object Rescue {
    fun prefs(c:Context)=c.getSharedPreferences("rescue108",0)
    fun allowed(c:Context,p:String)=c.checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED
    fun armed(c:Context)=prefs(c).getBoolean("armed",false)
    fun normalize(raw:String):String? {
        val number=raw.replace(Regex("""[ ()-]"""),"")
        return when {
            number.matches(Regex("[6-9][0-9]{9}")) -> "+91$number"
            number.matches(Regex("""\+[1-9][0-9]{7,14}""")) -> number
            else -> null
        }
    }
    fun contacts(c:Context):List<String> = runCatching {
        Vault.get(c,"sos108").orEmpty().lines().mapNotNull(::normalize).distinct().take(3)
    }.getOrDefault(emptyList())
    fun clearWord(word:String, confidence:Double, seconds:Double) =
        confidence >= 0.85 && seconds >= (if(word=="emergency") 0.40 else 0.21)
    fun trigger(raw:String):Boolean {
        val phrase=Commands.normalize(raw)
        return phrase in setOf("emergency","ఎమర్జెన్సీ","అత్యవసరం","chanakaya help","chanakya help","చాణక్య హెల్ప్") ||
            VoiceControl.sounds.any {phrase=="$it help"}
    }
}

class RescueSetup : Activity() {
    private val fields=mutableListOf<EditText>()
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    override fun onCreate(b:Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        page(false)
    }
    @Deprecated("Platform credential result")
    override fun onActivityResult(code:Int,result:Int,data:Intent?) {
        super.onActivityResult(code,result,data)
        if(code==818 && result==RESULT_OK) page(true)
    }
    private fun page(unlocked:Boolean) {
        val col=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;setPadding(48,112,48,96)}
        fun label(s:String,size:Float=16f) {
            col.addView(TextView(this).apply { text=s;textSize=size;setPadding(0,20,0,20);setTextColor(-1) })
        }
        fun button(s:String,f:()->Unit) {
            col.addView(Button(this).apply {text=s;isAllCaps=false;setOnClickListener { f() }})
        }
        label("Emergency contacts",26f)
        label(if(Rescue.armed(this)) "Automatic SOS enabled" else "Automatic SOS off")
        label("Voice SOS works during Vosk listening. Anyone nearby can trigger it, even while locked. After a 10-second Cancel window it texts your location to up to three people and requests a speakerphone call to the first. SMS fees may apply. No automatic emergency-service call.")
        if (Rescue.armed(this)) button("Disable automatic SOS") {
            Rescue.prefs(this).edit().putBoolean("armed",false).apply()
            OfflineWake.stop(this)
            page(false)
        }
        fields.clear()
        if (!unlocked) button("Unlock to edit or enable SOS") {Advanced.unlock(this,818)}
        else {
            val numbers=Rescue.contacts(this).ifEmpty { listOfNotNull(runCatching {Vault.get(this,"trusted")}.getOrNull()) }
            label("Indian mobile or international +number. Confirm each person has agreed to receive your location.")
            repeat(3) { n ->
                val field=EditText(this).apply {
                    inputType=InputType.TYPE_CLASS_PHONE
                    isSaveEnabled=false
                    importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO
                    hint=if(n==0) "Primary • call and SMS" else "Backup • SMS"
                    setText(numbers.getOrNull(n).orEmpty())
                }
                col.addView(field);fields.add(field)
            }
            button("Save contacts • keep SOS off") {save(false)}
            button("Review and enable automatic SOS") {save(true)}
        }
        label("Permissions and utilities",21f)
        label("SMS and phone access are required to arm. Location is optional. If a fresh fix is unavailable the alert says so. Camera permission is for the torch.")
        button("Allow SMS and phone") { requestPermissions(arrayOf(SEND_SMS,CALL_PHONE),811) }
        button("Allow location during listening") {requestPermissions(arrayOf(ACCESS_COARSE_LOCATION,ACCESS_FINE_LOCATION),812)}
        button("Allow camera for torch") {requestPermissions(arrayOf(CAMERA),813)}
        button("Close") {finish()}
        setContentView(ScrollView(this).apply {addView(col)})
    }

    private fun save(on:Boolean) {
        val raw=fields.map {it.text.toString().trim()}
        val nums=raw.filter {it.isNotBlank()}.map {Rescue.normalize(it) ?: return toast("Check each phone number")}
        if(nums.distinct().size!=nums.size || (nums.isNotEmpty() && raw.first().isEmpty())) return toast("Choose a primary contact and remove duplicates.")
        if(on && (nums.isEmpty() || !Rescue.allowed(this,SEND_SMS) || !Rescue.allowed(this,CALL_PHONE)))
            return toast("Check primary number and SMS and Phone permissions.")
        fun commit() {
            if(getSystemService(KeyguardManager::class.java).isDeviceLocked) return
            runCatching {
                Rescue.prefs(this).edit().putBoolean("armed",false).apply()
                if (OfflineWake.active) OfflineWake.stop(this)
                if(nums.isEmpty()) Vault.remove(this,"sos108") else Vault.put(this,"sos108",nums.joinToString("\n"))
                Rescue.prefs(this).edit().putBoolean("armed",on).apply()
                toast("Saved. Start the voice service on Home.")
                finish()
            }.onFailure {toast("Contacts unavailable. SOS is off.")}
        }
        if(!on) return commit()
        AlertDialog.Builder(this).setTitle("Allow automatic SMS and calling?")
            .setMessage("Say Emergency or Chanakaya help. Anyone can trigger this. Cancel from the notification within 10 seconds. Share your location with these contacts and call the first?\n\n"+nums.joinToString("\n"))
            .setPositiveButton("Enable") {_,_->commit()}.setNegativeButton("Cancel",null).show()
    }
    override fun onStop() {
        if (fields.isNotEmpty()) page(false)
        super.onStop()
    }
}
