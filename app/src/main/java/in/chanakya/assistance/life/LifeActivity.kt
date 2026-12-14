package `in`.chanakya.assistance.life

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.*
import `in`.chanakya.assistance.BuildConfig
import `in`.chanakya.assistance.MainActivity
import `in`.chanakya.assistance.voice.TeluguVoice
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URL
import java.time.LocalDate
import java.util.Calendar
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection
import org.json.*

class LifeActivity:LifePage() {
    companion object {
        fun isRecordCommand(s:String):Boolean {
            val words=s.lowercase().filter(Char::isLetter)
            return listOf("chanakyarecordcheyi","chanakyarecordchey","చాణక్యరికార్డ్చేయి","చాణక్యరికార్డ్చెయ్యి","చాణక్యరికార్డుచేయి","చాణక్యrecordచేయి").any(words::contains)
        }
    }
    private lateinit var words:EditText
    private lateinit var price:EditText
    private lateinit var qty:EditText
    private lateinit var place:EditText
    private lateinit var district:EditText
    private lateinit var stateName:EditText
    private lateinit var ask:Button
    private lateinit var news:Button
    private var voiceTarget="words"
    private var tts:TextToSpeech?=null
    private var ready=false
    private var foreground=false
    private val worker=Executors.newSingleThreadExecutor()
    private var ticket=0
    private val warning="మోసం హెచ్చరిక: డిజిటల్ అరెస్ట్ పేరుతో ఎవరైనా డబ్బు అడిగితే పంపవద్దు. ఓటీపీ చెప్పవద్దు. ఆర్థిక సైబర్ మోసం జరిగితే వెంటనే 1930 కి కాల్ చేయండి."
    override fun onCreate(s:Bundle?) {
        super.onCreate(s); heading("Build & My Life • నా జీవితం")
        button("My Circle & Privacy • Settings") { startActivity(Intent(this,CircleActivity::class.java)) }
        button("Evidence recorder & complaint draft") { startActivity(Intent(this,RecorderActivity::class.java)) }
        words=field("Item, expense or reminder description",s?.getString("words").orEmpty())
        button("🎙 Speak description • తెలుగు") { speech("words") }
        price=field("Unit price or expense amount ₹",s?.getString("price").orEmpty())
        price.inputType=8194
        ask=button("Ask Gemini • Send description only") {
            val prompt=words.text.toString().trim()
            if(prompt.isBlank()) result.text="Type or speak a question in Description."
            else {
                ask.isEnabled=false
                news.isEnabled=false
                val token=++ticket
                result.text="ఒక్క క్షణం…"
                worker.execute {
                    val answer=runCatching {
                        `in`.chanakya.assistance.wake.Brain.generate(applicationContext,
                            "Help with student, farming or business tasks in simple Telugu. Draft templates with placeholders for missing details. Never claim to save items or schedule reminders. Do not invent live prices or forecasts.",
                            prompt.take(4000)) ?: "Save a Gemini key in My Circle."
                    }.getOrDefault("Gemini unavailable. Check connection and Settings.")
                    runOnUiThread {
                        if(foreground && ticket==token) {
                            ask.isEnabled=true
                            news.isEnabled=true
                            result.text=answer
                            if(ready) tts?.speak(answer,TextToSpeech.QUEUE_FLUSH,null,"life")
                        }
                    }
                }
            }
        }
        button("🎙 Speak amount") { speech("price") }
        qty=field("Quantity",s?.getString("qty") ?: "1"); qty.inputType=8194
        button("🎙 Speak quantity") { speech("qty") }
        button("Add item to catalog / bill") { addItem() }
        button("Generate catalog") { renderItems(false) }
        button("Generate bill") { renderItems(true) }
        button("Start fresh item list") {
            AlertDialog.Builder(this).setMessage("Clear the current catalog and bill items?").setNegativeButton("Keep",null)
                .setPositiveButton("Clear") { _,_-> data.edit().remove("items").apply(); result.text="Item list cleared." }.show()
        }
        button("Log expense today") { expense(true) }
        button("Show today’s expenses") { expense(false) }
        button("Schedule spoken reminder") { reminder() }
        heading("Chanakya Vani • Morning Bulletin")
        place=field("Town for weather",data.getString("town","Rajahmundry").orEmpty())
        district=field("Mandi district (market listing name)",data.getString("district","East Godavari").orEmpty())
        stateName=field("State",data.getString("state","Andhra Pradesh").orEmpty())
        news=button("▶ Morning Bulletin • వినండి") { bulletin() }
        button("Change my onboarding role") {
            getSharedPreferences("guardian",0).edit().remove("role").apply()
            startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        }
        output()
        voiceTarget=s?.getString("voiceTarget") ?: "words"
        tts=TextToSpeech(this) { code->if(!isDestroyed) ready=code==TextToSpeech.SUCCESS && tts?.let(TeluguVoice::configureSpeech)==true }
    }
    private fun speech(target:String) {
        voiceTarget=target; tts?.stop()
        try { startActivityForResult(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"te-IN"),8) }
        catch (_:ActivityNotFoundException) { result.text="Speech recognition unavailable. Type in the field." }
    }
    override fun onActivityResult(code:Int,status:Int,intent:Intent?) {
        super.onActivityResult(code,status,intent)
        if(code!=8 || status!=RESULT_OK) return
        val text=intent?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return
        if(isRecordCommand(text)) { startActivity(Intent(this,RecorderActivity::class.java)); return }
        if(voiceTarget=="words") words.setText(text)
        else {
            val normalized=text.map { ch->ch.digitToIntOrNull()?.let { ('0'.code+it).toChar() } ?: ch }.joinToString("")
            val number=Regex("[0-9]+(?:,[0-9]+)*(?:[.][0-9]+)?").find(normalized)?.value?.replace(",","")
            if(number==null) result.text="Recognized: $text. Please enter the number."
            else (if(voiceTarget=="price") price else qty).setText(number)
        }
    }
    private fun amount(input:EditText):BigDecimal?=input.text.toString().toBigDecimalOrNull()?.takeIf { it.signum()>0 && it.scale()<=2 && it<=BigDecimal("999999999") }
    private fun entries(key:String)=JSONArray(data.getString(key,"[]"))
    private fun addItem() {
        val description=words.text.toString().trim(); val value=amount(price); val n=amount(qty)
        if(description.isEmpty() || value==null || n==null) { result.text="Enter an item, positive unit price and quantity (up to two decimals)."; return }
        val items=entries("items").put(JSONObject().put("name",description).put("price",value.toPlainString()).put("qty",n.toPlainString()))
        data.edit().putString("items",items.toString()).apply(); renderItems(true)
    }
    private fun renderItems(bill:Boolean) {
        val items=entries("items"); var total=BigDecimal.ZERO
        result.text=buildString {
            appendLine(if(bill) "బిల్లు / Bill • "+LocalDate.now()+"\nSeller: ______  Customer: ______" else "ధరల జాబితా / Catalog • "+LocalDate.now()+"\nBusiness: ______")
            for(i in 0 until items.length()) {
                val item=items.getJSONObject(i); val unit=item.getString("price"); val n=item.getString("qty")
                val line=unit.toBigDecimal().multiply(n.toBigDecimal()).setScale(2,RoundingMode.HALF_UP); total+=line
                appendLine(item.getString("name")+" • ₹"+unit+if(bill) " × $n = ₹$line" else " per unit")
            }
            if(bill) appendLine("Total ₹"+total.setScale(2))
        }
    }
    private fun expense(add:Boolean) {
        val key="expenses-"+LocalDate.now(); val rows=entries(key)
        if(add) {
            val value=amount(price); val text=words.text.toString().trim()
            if(value==null || text.isBlank()) { result.text="Enter an expense description and amount."; return }
            rows.put(JSONObject().put("note",text).put("amount",value.toPlainString())); data.edit().putString(key,rows.toString()).apply()
        }
        var total=BigDecimal.ZERO
        result.text=buildString {
            appendLine("Daily expenses • "+LocalDate.now())
            for(i in 0 until rows.length()) { val row=rows.getJSONObject(i); val value=row.getString("amount"); total+=value.toBigDecimal(); appendLine(row.getString("note")+"  ₹"+value) }
            append("Total ₹"+total)
        }
    }
    private fun reminder() {
        if(words.text.isBlank()) { result.text="Speak or type a reminder first."; return }
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),19); return
        }
        val n=getSystemService(NotificationManager::class.java)
        if(!n.areNotificationsEnabled()) { result.text="Enable app notifications in Android Settings."; return }
        val whenAt=Calendar.getInstance()
        DatePickerDialog(this,{_,year,month,day->
            whenAt.set(year,month,day)
            TimePickerDialog(this,{_,hour,min->
                whenAt.set(Calendar.HOUR_OF_DAY,hour); whenAt.set(Calendar.MINUTE,min); whenAt.set(Calendar.SECOND,0); whenAt.set(Calendar.MILLISECOND,0)
                if(whenAt.timeInMillis<=System.currentTimeMillis()) result.text="Choose a future time."
                else { Reminders.add(this,words.text.toString(),whenAt.timeInMillis); result.text="Reminder scheduled • "+whenAt.time+". Android may delay delivery." }
            },whenAt.get(Calendar.HOUR_OF_DAY),whenAt.get(Calendar.MINUTE),false).show()
        },whenAt.get(Calendar.YEAR),whenAt.get(Calendar.MONTH),whenAt.get(Calendar.DAY_OF_MONTH)).show()
    }
    override fun onRequestPermissionsResult(code:Int,perms:Array<out String>,results:IntArray) {
        super.onRequestPermissionsResult(code,perms,results)
        if(code==19) { if(results.firstOrNull()==PackageManager.PERMISSION_GRANTED) reminder() else result.text="Reminder needs notification permission." }
    }
    private fun bulletin() {
        val town=place.text.toString().trim(); val dist=district.text.toString().trim(); val state=stateName.text.toString().trim()
        if(listOf(town,dist,state).any { it.isEmpty() || it.length>80 }) { result.text="Enter town, district and state (up to 80 characters each)."; return }
        data.edit().putString("town",town).putString("district",dist).putString("state",state).apply()
        val token=++ticket; ask.isEnabled=false; news.isEnabled=false; result.text="బులెటిన్ సిద్ధమవుతోంది…"
        worker.execute {
            val text=runCatching {
                val c=URL(URL(BuildConfig.API_URL),"bulletin").openConnection() as HttpsURLConnection
                try {
                    c.requestMethod="POST"; c.instanceFollowRedirects=false; c.connectTimeout=5000; c.readTimeout=14000; c.doOutput=true
                    c.setRequestProperty("Content-Type","application/json")
                    c.outputStream.use { it.write(JSONObject().put("place",town).put("district",dist).put("state",state).toString().toByteArray()) }
                    require(c.responseCode==200); val response=JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                    response.getString("weather")+"\n"+response.getString("market")
                } finally { c.disconnect() }
            }.getOrDefault("ప్రస్తుతం వాతావరణం, మార్కెట్ ధరలు అందుబాటులో లేవు.")+"\n"+warning
            runOnUiThread { if(foreground && ticket==token) { ask.isEnabled=true; news.isEnabled=true; result.text=text; if(ready) tts?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"bulletin") else result.announceForAccessibility(text) } }
        }
    }
    override fun onResume() { super.onResume(); foreground=true }
    override fun onPause() { foreground=false; ticket++; ask.isEnabled=true; news.isEnabled=true; tts?.stop(); super.onPause() }
    override fun onSaveInstanceState(out:Bundle) {
        out.putString("words",words.text.toString()); out.putString("price",price.text.toString()); out.putString("qty",qty.text.toString()); out.putString("voiceTarget",voiceTarget); super.onSaveInstanceState(out)
    }
    override fun onDestroy() { worker.shutdownNow(); tts?.shutdown(); super.onDestroy() }
}
