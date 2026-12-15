package `in`.chanakya.assistance.guard

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaPlayer
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.speech.RecognizerIntent
import android.text.InputFilter
import android.view.View
import android.widget.*
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.*
import `in`.chanakya.assistance.R
import `in`.chanakya.assistance.safety.SafetyLine
import java.util.concurrent.Executors

class GuardActivity : Activity(), SharedPreferences.OnSharedPreferenceChangeListener {
    private lateinit var column:LinearLayout
    private lateinit var draft:EditText
    private lateinit var status:TextView
    private lateinit var dial:Button
    private lateinit var analyze:Button
    private lateinit var shield:Button
    private lateinit var night:Button
    private lateinit var banner:TextView
    private var kind = "text"
    private var selected:Uri? = null
    private var pendingOverlay = false
    private val worker = Executors.newSingleThreadExecutor()
    private var generation = 0
    private var player:MediaPlayer? = null
    private val clock = Handler(Looper.getMainLooper())
    private val refresh = object:Runnable {
        override fun run() { controls(); clock.postDelayed(this,60000) }
    }
    private fun dp(value:Int) = (value*resources.displayMetrics.density).toInt()
    private fun label(value:String,size:Float) = TextView(this).apply {
        text = value; textSize = size; setTextColor(Color.WHITE); setPadding(0,dp(8),0,dp(8)); column.addView(this)
    }
    private fun action(value:String, click:()->Unit) = Button(this).apply {
        text = value; isAllCaps = false; minHeight = dp(52); setOnClickListener { click() }; column.addView(this)
    }
    override fun onCreate(saved:Bundle?) {
        super.onCreate(saved)
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18),dp(12),dp(18),dp(20))
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(0xff101e2c.toInt()); addView(column)
            setOnApplyWindowInsetsListener { v,i -> v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom); i }
        }
        setContentView(scroll)
        action("‹ Home") { finish() }
        label("Pre-Scam Guard",30f)
        action("Call, SMS & speakerphone shield") { startActivity(Intent(this,ShieldSettingsActivity::class.java)) }
        banner = label(NIGHT_NOTE,18f)
        label("Paste a message, choose a screenshot, scan a QR, or describe a call. Analyze sends the selected evidence to Gemini when configured.",17f)
        draft = EditText(this).apply {
            hint = "SMS / WhatsApp text"; minLines = 3; filters = arrayOf(InputFilter.LengthFilter(8000)); column.addView(this)
            setText(saved?.getString("text") ?: intent.getStringExtra("draft").orEmpty())
        }
        action("Choose screenshot") { launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),10) }
        action("Scan QR code") {
            val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
            GmsBarcodeScanning.getClient(this,options).startScan()
                .addOnSuccessListener { code -> if (!isDestroyed && !isFinishing) useText("qr",code.rawValue) }
                .addOnFailureListener { if (!isDestroyed && !isFinishing) status.text = "QR scanner unavailable. Paste the QR text or choose its screenshot." }
        }
        action("Describe call • తెలుగు") {
            launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"te-IN"),11)
        }
        action("Use pasted text") { useText("text",draft.text.toString()) }
        analyze = action("Analyze • తనిఖీ చేయండి") { checkEvidence() }
        status = label("",20f).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE }
        dial = action("Call Cyber Crime • 1930") {
            try { startActivity(SafetyLine.CYBER_CRIME.dialIntent()) } catch (_:ActivityNotFoundException) { status.text = "Dial 1930 on a phone with calling service." }
        }
        shield = action("") { toggleShield() }
        night = action("") { toggleNight() }
        pendingOverlay = saved?.getBoolean("overlay") ?: false
        selected = saved?.getString("uri")?.let(Uri::parse)
        kind = saved?.getString("kind") ?: "text"
        draft.isEnabled = selected == null
        dial.visibility = View.GONE
        if (selected != null) status.text = "Screenshot selected"
        draft.addTextChangedListener(object:android.text.TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) { clearResult(); kind = "text" }
            override fun afterTextChanged(s:android.text.Editable?) {}
        })
    }
    private fun clearResult() {
        generation++; analyze.isEnabled = true; dial.visibility = View.GONE
        status.text = ""; status.background = null
        player?.release(); player = null
    }
    private fun useText(type:String,value:String?) {
        if (value.isNullOrBlank() && type != "text") { status.text = "No readable content. Try again."; return }
        clearResult(); selected = null; draft.isEnabled = true; draft.setText(value.orEmpty()); kind = type
        status.text = "Review text, then tap Analyze."
    }
    private fun launch(intent:Intent,code:Int) {
        try { startActivityForResult(intent,code) } catch (_:ActivityNotFoundException) { status.text = "This input is unavailable on this phone." }
    }
    override fun onActivityResult(request:Int,result:Int,data:Intent?) {
        super.onActivityResult(request,result,data)
        if (result != RESULT_OK) return
        if (request == 10) data?.data?.let {
            clearResult(); selected = it; kind = "image"; draft.isEnabled = false; status.text = "Screenshot selected. Tap Analyze."
        }
        if (request == 11) useText("voice",data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull())
    }
    private fun checkEvidence() {
        val image = selected
        val words = draft.text.toString().trim()
        if (image == null && words.isEmpty()) { status.text = "Add a message, QR, screenshot or call description."; return }
        clearResult()
        val token = generation
        val source = kind
        if(image==null && ScamAnalyzer.localRed(words)) {
            show(Verdict("RED","Local keyword alert • Verify independently"))
            return
        }
        analyze.isEnabled = false; status.text = "Checking…"
        worker.execute {
            val result = ScamAnalyzer.analyze(applicationContext,source,words,image)
            runOnUiThread {
                if (!isFinishing && !isDestroyed && token == generation) show(result)
            }
        }
    }
    private fun show(result:Verdict) {
        analyze.isEnabled = true
        val (title,color,audio) = when(result.level) {
            "RED" -> Triple("🔴 RED • జాగ్రత్త! ఇది సైబర్ మోసం",0xff941e27.toInt(),R.raw.guard_red)
            "GREEN" -> Triple("🟢 GREEN • Normal",0xff18563a.toInt(),R.raw.guard_green)
            else -> Triple("🟡 YELLOW • Caution",0xff705100.toInt(),R.raw.guard_yellow)
        }
        val words = when(result.level) { "RED" -> R.string.guard_red; "GREEN" -> R.string.guard_green; else -> R.string.guard_yellow }
        status.setBackgroundColor(color); status.text = title+"\n"+getString(words)+"\n"+result.detail
        if (result.level == "RED") {
            val smsStatus = `in`.chanakya.assistance.life.Circle.alert(this)
            if (smsStatus.isNotEmpty()) status.append("\n"+smsStatus)
        }
        dial.visibility = if (result.level == "RED") View.VISIBLE else View.GONE
        player?.release(); player = MediaPlayer.create(this,audio)?.apply {
            val volume = if (result.level == "RED") 1f else .8f
            setVolume(volume,volume); start()
        }
    }
    private fun toggleShield() {
        if (guardPrefs().getBoolean("shield",false)) {
            stopService(Intent(this,ShieldService::class.java)); guardPrefs().edit().putBoolean("shield",false).apply()
        } else if (Settings.canDrawOverlays(this)) startShield() else {
            pendingOverlay = true
            launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+packageName)),15)
        }
    }
    private fun startShield() {
        try {
            startForegroundService(Intent(this,ShieldService::class.java))
            guardPrefs().edit().putBoolean("shield",true).apply()
        } catch (_:RuntimeException) { status.text = "Floating Shield could not start." }
    }
    private fun toggleNight() {
        val enable = !guardPrefs().getBoolean("night",false)
        guardPrefs().edit().putBoolean("night",enable).apply()
        NightReminder.schedule(this)
        if (!enable) getSystemService(NotificationManager::class.java).cancel(41)
        else if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),20)
    }
    private fun controls() {
        val prefs = guardPrefs()
        val enabled = prefs.getBoolean("night",false)
        val notifications = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        night.text = "Night Guard  •  "+(if (enabled) (if (notifications) "On" else "On (in-app reminders)") else "Off")+"  •  11 PM–4 AM"
        shield.text = "Floating Shield  •  "+(if (prefs.getBoolean("shield",false) && Settings.canDrawOverlays(this)) "On" else "Off")
        banner.visibility = if (enabled && NightReminder.isNight()) View.VISIBLE else View.GONE
    }
    override fun onSharedPreferenceChanged(prefs:SharedPreferences?,key:String?) { controls() }
    override fun onResume() {
        super.onResume()
        if (pendingOverlay) { pendingOverlay = false; if (Settings.canDrawOverlays(this)) startShield() }
        guardPrefs().registerOnSharedPreferenceChangeListener(this); refresh.run()
    }
    override fun onPause() {
        clock.removeCallbacks(refresh); guardPrefs().unregisterOnSharedPreferenceChangeListener(this)
        generation++; analyze.isEnabled = true
        if (status.text == "Checking…") status.text = "Tap Analyze to check again."
        player?.release(); player = null
        super.onPause()
    }
    override fun onSaveInstanceState(out:Bundle) {
        out.putString("text",draft.text.toString()); out.putString("kind",kind); out.putString("uri",selected?.toString())
        out.putBoolean("overlay",pendingOverlay); super.onSaveInstanceState(out)
    }
    override fun onDestroy() { worker.shutdownNow(); super.onDestroy() }
}
