package `in`.chanakya.assistance

import android.Manifest
import `in`.chanakya.assistance.wake.*
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.*
import android.media.MediaPlayer
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import android.telephony.SmsManager
import android.view.*
import android.widget.*
import `in`.chanakya.assistance.voice.*
import `in`.chanakya.assistance.safety.*
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private var alexaSwitch:Switch? = null
    private var syncingAlexa=false
    private val wakeSettings by lazy { getSharedPreferences("alexa",MODE_PRIVATE) }
    private val wakeChanges=android.content.SharedPreferences.OnSharedPreferenceChangeListener { _,_ -> syncAlexa() }
    private fun syncAlexa() {
        syncingAlexa=true
        alexaSwitch?.isChecked=`in`.chanakya.assistance.wake.ChanakyaWakeService.instance!=null && wakeSettings.getBoolean("enabled",false)
        syncingAlexa=false
        wakeSettings.getString("error","")?.takeIf { it.isNotBlank() && ::status.isInitialized }?.let { status.text=it }
    }
    private fun startAlexa() {
        if(`in`.chanakya.assistance.guard.LiveCallScamMonitor.running) {
            status.text="Stop speakerphone shield before enabling Alexa Mode."
            syncAlexa()
            return
        }
        if(!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this,"Install an Android speech recognition provider for commands.",Toast.LENGTH_LONG).show();syncAlexa();return
        }
        val needed=mutableListOf(Manifest.permission.RECORD_AUDIO)
        if(Build.VERSION.SDK_INT>=33) needed+=Manifest.permission.POST_NOTIFICATIONS
        val missing=needed.filterNot(::permitted)
        if(missing.isNotEmpty()) { requestPermissions(missing.toTypedArray(),61);return }
        cancelVoice()
        runCatching { startForegroundService(Intent(this,`in`.chanakya.assistance.wake.ChanakayaVoiceService::class.java)) }.onFailure { status.text=it.message;syncAlexa() }
    }

    private val prefs by lazy { getSharedPreferences("guardian", MODE_PRIVATE) }
    private val roles = listOf("🛡  Crisis & Scam Shield", "🌾  Farmer Mode", "◉  Blind/Vision Mode", "✎  Student Mode", "▣  Business Mode")
    private val tabs = listOf("Talk", "Scam Guard", "Vision Eye", "Build & Life")
    private val sensors by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private val shake = Shake { listen() }
    private val worker = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var speechTurn:SpeechTurn?=null
    private var moodAction:Button?=null
    private var ready = false
    private var initialized = false
    private var player: MediaPlayer? = null
    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var waitingPermission = false
    private var thinking = false
    private var generation = 0
    private var tab = 0
    private var saidWelcome = false
    private var alert: AlertDialog? = null
    private var pendingSms: Runnable? = null
    private lateinit var panel: LinearLayout
    private lateinit var status: TextView
    private val home get() = prefs.contains("role")
    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt("tab") ?: 0
        render()
        tts = TextToSpeech(this) { result ->
            if (!isDestroyed) {
                initialized = true
                tts?.setOnUtteranceProgressListener(object:android.speech.tts.UtteranceProgressListener(){
                    override fun onStart(id:String?) {}
                    override fun onDone(id:String?) { handler.post { speechTurn?.complete(id,true) } }
                    override fun onError(id:String?) { handler.post { speechTurn?.complete(id,false) } }
                })
                ready = result == TextToSpeech.SUCCESS && tts?.let(TeluguVoice::configureSpeech) == true
                greet()
            }
        }
    }
    private fun greet() {
        if (!home && active && !saidWelcome && tts != null) {
            saidWelcome = true
            speak(getString(R.string.welcome), "welcome")
        }
    }
    override fun onResume() {
        super.onResume()
        active = true
        wakeSettings.registerOnSharedPreferenceChangeListener(wakeChanges)
        syncAlexa()
        if (home && `in`.chanakya.assistance.wake.WakeApp.pendingCrisis==null && !isFinishing)
            `in`.chanakya.assistance.setup.PermissionOnboardingActivity.afterLogin(this)
        if (home && `in`.chanakya.assistance.wake.WakeApp.pendingCrisis!=null) {
            `in`.chanakya.assistance.wake.WakeApp.pendingCrisis=null
            crisis()
        }
        sensorState()
        if (initialized) greet()
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("tab", tab)
        super.onSaveInstanceState(outState)
    }
    private fun sensorState() {
        sensors.unregisterListener(shake)
        shake.reset()
        if (home && active && tab == 0) sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensors.registerListener(shake,it,SensorManager.SENSOR_DELAY_GAME)
        }
    }
    private fun stopAudio() {
        speechTurn?.cancel()
        speechTurn=null
        player?.release()
        player = null
        tts?.stop()
    }
    private fun speak(text: String, recording: String = "offline_calm") {
        stopAudio()
        if (ready && tts?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"reply") == TextToSpeech.SUCCESS) return
        val id = resources.getIdentifier(recording,"raw",packageName)
        if (id != 0) player = MediaPlayer.create(this,id)?.apply { start() }
    }
    private fun cancelVoice() {
        generation++
        thinking = false
        recognizer?.destroy()
        recognizer = null
        stopAudio()
    }
    private fun cancelSms() {
        pendingSms?.let(handler::removeCallbacks)
        pendingSms = null
    }
    override fun onPause() {
        wakeSettings.unregisterOnSharedPreferenceChangeListener(wakeChanges)
        active = false
        cancelVoice()
        cancelSms()
        alert?.dismiss()
        sensors.unregisterListener(shake)
        super.onPause()
    }
    override fun onDestroy() {
        worker.shutdownNow()
        tts?.shutdown()
        super.onDestroy()
    }
    private fun label(textValue: String, size: Int) = TextView(this).apply {
        text = textValue
        textSize = size.toFloat()
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(dp(4),dp(8),dp(4),dp(8))
    }
    private fun button(title: String, action: () -> Unit) = Button(this).apply {
        text = title
        isAllCaps = false
        textSize = 18f
        minHeight = dp(58)
        setTextColor(Color.WHITE)
        backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(32,74,99))
        setOnClickListener { action() }
    }
    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(13,26,38))
            setOnApplyWindowInsetsListener { v, i ->
                v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom); i
            }
        }
        setContentView(root)
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18),dp(12),dp(18),dp(12))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(panel) }
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        if (!home) {
            panel.addView(label("నమస్కారం • Chanakya",30))
            panel.addView(label(getString(R.string.welcome),19))
            roles.forEachIndexed { index, role -> panel.addView(button(role) {
                prefs.edit().putInt("role",index).apply()
                cancelVoice(); render(); sensorState()
                `in`.chanakya.assistance.setup.PermissionOnboardingActivity.afterLogin(this@MainActivity)
            }) }
            return
        }
        panel.addView(Switch(this).apply {
            text="Hands-Free Continuous Conversation • మళ్లీ వినండి"
            textSize=18f
            minHeight=dp(60)
            isChecked=wakeSettings.getBoolean("continuous",false)
            setOnCheckedChangeListener { _,on ->
                wakeSettings.edit().putBoolean("continuous",on).apply()
                if(!on && recognizer!=null) { cancelVoice(); status.text="Listening stopped" }
            }
        })
        panel.addView(label("Offline wake • Chanakaya / చాణక్య\nVoice commands may use your Android speech provider. Calls and messages need an unlocked phone and spoken confirmation.",15))
        panel.addView(Switch(this).apply {
            text="English commands • en-IN (off = te-IN)"
            isChecked=wakeSettings.getBoolean("english",false)
            setOnCheckedChangeListener { _,on -> wakeSettings.edit().putBoolean("english",on).apply() }
        })
        alexaSwitch=Switch(this).apply {
            text="Alexa Mode (చాణక్య అని పిలవగానే పలుకుతుంది)"; textSize=20f;minHeight=dp(64)
            contentDescription=text; panel.addView(this)
            setOnCheckedChangeListener { _,enabled ->
                if(!syncingAlexa) {
                    if(enabled) { cancelVoice(); startAlexa() } else stopService(Intent(this@MainActivity,`in`.chanakya.assistance.wake.ChanakayaVoiceService::class.java))
                }
            }
        }
        syncAlexa()
        panel.addView(label(roles[prefs.getInt("role",0)],18))
        panel.addView(label(tabs[tab],28))
        status = label("",20).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        when (tab) {
            0 -> {
                val orb = button("◉\nమాట్లాడండి") { listen() }.apply {
                    contentDescription = "Chanakya Voice Orb. మాట్లాడటానికి నొక్కండి"
                    backgroundTintList = null
                    background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.rgb(20,105,116),Color.rgb(22,54,98))).apply {
                        shape = GradientDrawable.OVAL
                        setStroke(dp(4),Color.rgb(108,239,223))
                    }
                    elevation = dp(14).toFloat()
                    if (Build.VERSION.SDK_INT >= 28) outlineSpotShadowColor = Color.CYAN
                }
                panel.addView(orb,LinearLayout.LayoutParams(dp(188),dp(188)))
                panel.addView(button("Type a message • టైప్ చేయండి") {
                    val input=EditText(this)
                    AlertDialog.Builder(this).setView(input).setTitle("Talk").setNegativeButton("Cancel",null)
                        .setPositiveButton("Send") { _,_ ->
                            val text=input.text.toString().trim()
                            if(text.isNotEmpty()) { cancelVoice(); respond(text,generation) }
                        }.show()
                })
                status.text = "ఆర్బ్ నొక్కండి లేదా ఫోన్ రెండుసార్లు కుదపండి."
            }
            1 -> { status.text = "అనుమానంగా ఉంటే డబ్బు పంపడం ఆపండి."; dialButton(SafetyLine.CYBER_CRIME,"Cyber Crime • 1930") }
            2 -> status.text = "Talk ట్యాబ్‌లో ఆర్బ్ నొక్కి మాట్లాడండి."
            3 -> {
                panel.addView(button("Trusted contact") { contactDialog() })
                panel.addView(button("Change mode") {
                    prefs.edit().remove("role").apply()
                    saidWelcome = false; tab = 0; render(); sensorState(); greet()
                })
            }
        }
        panel.addView(status)
        moodAction=null
        val nav = LinearLayout(this)
        tabs.forEachIndexed { index, name ->
            nav.addView(button(name) {
                cancelVoice()
                if (index == 1) startActivity(Intent(this, `in`.chanakya.assistance.guard.GuardActivity::class.java))
                else if (index == 2) startActivity(Intent(this, `in`.chanakya.assistance.vision.VisionActivity::class.java))
                else if (index == 3) startActivity(Intent(this, `in`.chanakya.assistance.life.LifeActivity::class.java))
                else { tab = index; render(); sensorState() }
            }.apply { textSize = 14f; isSelected = index == tab; setPadding(0,dp(4),0,dp(4))
                if (isSelected) setTextColor(Color.YELLOW)
            },LinearLayout.LayoutParams(0,-2,1f))
        }
        root.addView(nav)
    }
    private fun dialButton(line: SafetyLine, name: String) {
        panel.addView(button(name) { dial(line) })
    }
    private fun dial(line: SafetyLine) {
        try { startActivity(line.dialIntent()) } catch (_: ActivityNotFoundException) { status.text = "Dialer unavailable" }
    }
    private fun contactDialog() {
        val input = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            hint = "Trusted phone number"
            setText(prefs.getString("contact",""))
        }
        AlertDialog.Builder(this).setTitle("Emergency SMS opt-in").setMessage("Saving enables an SMS to this number after a cancellable 10-second crisis alert.")
            .setView(input).setNegativeButton("Cancel",null).setNeutralButton("Disable") { _,_ -> prefs.edit().remove("contact").apply() }
            .setPositiveButton("Enable") { _,_ ->
                val number = input.text.toString().trim()
                if (Regex("[+]?[0-9]{7,15}").matches(number)) {
                    prefs.edit().putString("contact",number).apply()
                    if (!permitted(Manifest.permission.SEND_SMS)) requestPermissions(arrayOf(Manifest.permission.SEND_SMS),12)
                } else status.text = "Enter a valid phone number."
            }.show()
    }
    private fun permitted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun listen(language:String="te-IN") {
        if(`in`.chanakya.assistance.guard.LiveCallScamMonitor.running) {
            status.text="Stop speakerphone shield before using Talk."
            return
        }
        `in`.chanakya.assistance.wake.ChanakyaWakeService.instance?.let { it.manualWake();return }
        if (!active || !home || tab != 0 || thinking || recognizer != null || waitingPermission || alert?.isShowing == true) return
        if (!permitted(Manifest.permission.RECORD_AUDIO)) {
            waitingPermission = true
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),11)
            return
        }
        stopAudio()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { fallback(); return }
        val token = ++generation
        try {
            val session = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer = session
            session.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(type: Int, params: Bundle?) {}
                override fun onPartialResults(results: Bundle?) {}
                override fun onError(error: Int) {
                    if (token != generation || recognizer !== session) return
                    recognizer = null
                    session.destroy()
                    val nextLanguage=retryLanguage(language,error)
                    if(nextLanguage!=null) {
                        handler.postDelayed({ if(active && generation==token) listen(nextLanguage) },300)
                    } else status.text="Speech error $error • Tap Type a message to continue."
                }
                override fun onResults(results: Bundle?) {
                    if (token != generation || recognizer !== session) return
                    recognizer = null; session.destroy()
                    val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                    if (words.isNullOrEmpty()) fallback() else respond(words,token,true)
                }
            })
            status.text = "వింటున్నాను…"
            session.startListening(TeluguVoice.recognitionRequest().putExtra(RecognizerIntent.EXTRA_LANGUAGE,language))
        } catch (_: RuntimeException) { cancelVoice(); fallback() }
    }
    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==61) {
            if(results.isNotEmpty() && results.all { it==PackageManager.PERMISSION_GRANTED }) panel.post { if(active) startAlexa() }
            else { syncAlexa();status.text="Alexa Mode requires microphone and visible notifications." }
            return
        }
        if (code == 11) {
            waitingPermission = false
            if (permitted(Manifest.permission.RECORD_AUDIO)) panel.post { listen() }
            else status.text = "మాట్లాడటానికి మైక్ అనుమతి అవసరం."
        }
    }
    private fun fallback() {
        val text = getString(R.string.offline_calm)
        status.text = text
        stopAudio()
        val id = resources.getIdentifier("offline_calm","raw",packageName)
        if (id != 0) player = MediaPlayer.create(this,id)?.apply { start() }
        if (player == null) speak(text)
    }
    private fun respond(words: String, token: Int, spoken:Boolean=false) {
        val lower = words.lowercase()
        if (listOf("suicide","kill myself","end my life","self harm","చనిపోవా","చచ్చిపోవా","ఆత్మహత్య","చావాలని","chanipovali","chachipovali").any(lower::contains)) {
            crisis(); return
        }
        val situation=route(words)
        if(situation==Route.SCAM) {
            showMood(Route.SCAM,"జాగ్రత్త! డబ్బులు పంపకండి, ఓటీపీ చెప్పకండి. 1930కి కాల్ చేయండి.",words)
            return
        }
        if (`in`.chanakya.assistance.life.LifeActivity.isRecordCommand(words)) {
            startActivity(Intent(this, `in`.chanakya.assistance.life.RecorderActivity::class.java))
            return
        }
        val visionMode = `in`.chanakya.assistance.vision.VisionMode.command(words) ?: when(situation) { Route.VISION -> `in`.chanakya.assistance.vision.VisionMode.SCENE; Route.CROP -> `in`.chanakya.assistance.vision.VisionMode.CROP; else -> null }
        if (visionMode != null) {
            startActivity(Intent(this, `in`.chanakya.assistance.vision.VisionActivity::class.java).putExtra("capture",visionMode.name))
            return
        }
        thinking=true
        status.text="ఒక్క క్షణం…"
        moodAction?.let { panel.removeView(it) }
        panel.setBackgroundColor(Color.rgb(13,26,38))
        var received=false
        var successful=false
        val turn=SpeechTurn(tts?.takeIf { ready }) { ok ->
            if(active && generation==token) {
                thinking=false
                if(ok && successful && spoken && wakeSettings.getBoolean("continuous",false)
                    && ChanakyaWakeService.instance==null && hasWindowFocus()) listen()
            }
        }
        speechTurn=turn
        worker.execute {
            val response=runCatching { Brain.reply(this,words) { part ->
                runOnUiThread {
                    if(active && generation==token) {
                        if(!received) {
                            received=true
                            status.text=""
                            pulse(part.route)
                            val scam=part.route==Route.SCAM
                            if(scam || part.route==Route.CALM) {
                                panel.setBackgroundColor(if(scam) Color.rgb(130,16,26) else Color.rgb(0,80,77))
                                moodAction=button(if(scam) "Cyber Crime • 1930" else "Call trusted contact") {
                                    val number=if(scam) "1930" else prefs.getString("contact",null)
                                    if(number.isNullOrBlank()) contactDialog()
                                    else runCatching { startActivity(Intent(Intent.ACTION_DIAL,android.net.Uri.parse("tel:"+number))) }
                                }
                                panel.addView(moodAction,panel.indexOfChild(status))
                            }
                        }
                        status.append(part.text+" ")
                        turn.add(part)
                    }
                }
            } }
            runOnUiThread {
                if(active && generation==token) {
                    successful=response.isSuccess
                    response.exceptionOrNull()?.let { failure ->
                        if(!received) {
                            if(situation==Route.CALM) showMood(Route.CALM,"మీ బాధ అర్థమవుతోంది. కాసేపు నెమ్మదిగా ఊపిరి తీసుకోండి.")
                            else fallback()
                            thinking=false
                        }
                        status.append("\nGemini: "+(failure.message ?: failure.javaClass.simpleName))
                    }
                    turn.end()
                }
            }
        }
    }
    private fun showMood(mood:Route,text:String,question:String?=null) {
        pulse(mood)
        startActivity(Intent(this,WakeScreen::class.java).putExtra("route",mood.name)
            .putExtra("reply",text).putExtra("question",question))
    }
    private fun crisis() {
        pulse(Route.CRISIS)
        tts?.toneFor(Route.CRISIS)
        val contact = prefs.getString("contact",null)
        val enabled = contact != null && permitted(Manifest.permission.SEND_SMS)
        val message = "నేను మీతో ఉన్నాను. మీకు నమ్మకమైన వ్యక్తితో ఇప్పుడు మాట్లాడండి."
        status.text = message
        stopAudio()
        val familyClip = java.io.File(filesDir,"family.m4a")
        player = if (familyClip.isFile) runCatching {
            MediaPlayer().apply { setDataSource(familyClip.path); prepare(); start() }
        }.getOrNull() else null
        if (player == null) speak(message,"offline_support")
        val dialog = AlertDialog.Builder(this).setTitle("Tele-MANAS")
            .setMessage(message).setPositiveButton("Call 14416") { _,_ -> dial(SafetyLine.TELE_MANAS) }
            .setNegativeButton(if (enabled) "Cancel SMS" else "Close",null).create()
        alert = dialog
        dialog.setOnDismissListener { cancelSms(); alert = null }
        dialog.show()
        if (!enabled) return
        val deadline = SystemClock.elapsedRealtime() + SMS_CANCEL_WINDOW_MS
        pendingSms = object : Runnable {
            override fun run() {
                if (!active || !dialog.isShowing) return
                val remaining = deadline - SystemClock.elapsedRealtime()
                if (remaining > 0) {
                    dialog.setMessage(message + "\nTrusted contact SMS in " + ((remaining + 999)/1000) + " s")
                    handler.postDelayed(this,minOf(1000L,remaining))
                } else {
                    pendingSms = null
                    val result = runCatching {
                        SmsManager.getDefault().sendTextMessage(contact,null,"Please call me now. I need support.",null,null)
                    }
                    dialog.setMessage(if (result.isSuccess) "SMS submitted to phone. Delivery unconfirmed." else "SMS unavailable. Please call for support.")
                    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).text = "Close"
                }
            }
        }.also { it.run() }
    }
}
