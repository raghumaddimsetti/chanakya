package ai.chanakya.astra

import android.Manifest
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.speech.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import java.util.Locale
import java.util.concurrent.Executors

class ChanakayaVoiceService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val wake by lazy { VoskWake(applicationContext) }
    private val utilities by lazy { VoskWake(applicationContext, commandModel = true) }
    private val sos by lazy { SosDispatch(this) }
    private var locate = false
    private val settings by lazy { getSharedPreferences("settings",0) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private var cpu: PowerManager.WakeLock? = null
    private var display: PowerManager.WakeLock? = null
    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null
    @Volatile private var active = false
    @Volatile private var turn = 0
    private var retry = 0
    private var ready = false
    private var speechDone: ((Boolean) -> Unit)? = null
    private val lang get() = if (settings.getString("language","en-IN") == "te-IN") "te-IN" else "en-IN"
    private fun allowed(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun muted() = audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 ||
        ContextDesk.volume(this) == 0f ||
        (ContextDesk.mode(this) == "Headset only" && !ContextDesk.headset(this))
    private fun low() = ContextDesk.level(this) in 0..5 && !getSystemService(BatteryManager::class.java).isCharging
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "CANCEL_SOS") {
            if (!active) stopSelf()
            else if (sos.cancel(intent.getIntExtra("generation",-1))) {
                tts?.stop()
                speechDone=null
                standby()
            }
            return START_NOT_STICKY
        }
        if (intent?.action == "START" && OfflineWake.monitoring) { shutdown("Stop the live scam monitor first."); return START_NOT_STICKY }
        if (intent?.action != "START" || !allowed(Manifest.permission.RECORD_AUDIO)) {
            shutdown()
            return START_NOT_STICKY
        }
        if (active) return START_NOT_STICKY
        val channel = "vosk_voice"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, "Offline wake", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 806, Intent(this,javaClass).setAction("STOP"),
            PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this,channel)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Chanakaya • microphone active")
            .setContentText("Offline wake • say Chanakaya")
            .setContentIntent(PendingIntent.getActivity(this,806,Intent(this,MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE))
            .addAction(Notification.Action.Builder(null,"Stop",stop).build()).setOngoing(true).build()
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val mic = if (Build.VERSION.SDK_INT >= 30)
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
                locate = Rescue.armed(this) && allowed(Manifest.permission.ACCESS_COARSE_LOCATION) &&
                    getSystemService(android.location.LocationManager::class.java).isLocationEnabled
                if (locate) locate = runCatching {
                    startForeground(806,notification,mic or android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
                }.isSuccess
                if (!locate) startForeground(806,notification,mic)
            } else {
                locate = allowed(Manifest.permission.ACCESS_COARSE_LOCATION)
                startForeground(806,notification)
            }
            check(!OfflineWake.monitoring && VoiceService.phase in listOf(VoicePhase.OFF,VoicePhase.ERROR) && GeminiLive.status == "Idle")
            check(!low())
            active = true
            OfflineWake.phase = VoicePhase.STARTING
            OfflineWake.active = true
            cpu = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Chanakaya:WakeAudio").apply {
                setReferenceCounted(false)
                acquire(1800000)
            }
            main.postDelayed(monitor, 60000)
            tts = TextToSpeech(this) { status -> main.post {
                if (!active || ready) return@post
                ready = status == TextToSpeech.SUCCESS && (tts?.setLanguage(Locale("en","IN")) ?: -1) >= 0
                if (!ready) ready = (tts?.setLanguage(Locale.US) ?: -1) >= 0
                if (!ready) shutdown("Install an English Text-to-Speech voice") else standby()
            } }
            main.postDelayed({ if (active && !ready) shutdown("Voice initialization failed") },15000)
        } catch (_: Exception) { shutdown("Cannot start. Check microphone, battery and speech services.") }
        return START_NOT_STICKY
    }

    private val monitor = object: Runnable {
        override fun run() {
            if (!active) return
            if ((low() && !sos.pending) || !allowed(Manifest.permission.RECORD_AUDIO)) return shutdown()
            cpu?.acquire(1800000)
            main.postDelayed(this,60000)
        }
    }

    private fun standby(delay: Long = 350) {
        if (!active) return
        OfflineWake.emergencyPending = false
        OfflineWake.phase = if(delay>1500) VoicePhase.STARTING else VoicePhase.STANDBY
        val id = ++turn
        main.postDelayed({
            if (!active || id != turn) return@postDelayed
            if (audio.mode != AudioManager.MODE_NORMAL) return@postDelayed standby(2000)
            if (!allowed(Manifest.permission.RECORD_AUDIO)) return@postDelayed shutdown()
            OfflineWake.phase = VoicePhase.STANDBY
            worker.execute {
                var emergency = false
                val armed = Rescue.armed(this)
                val phrases = VoiceControl.sounds + if (armed)
                    VoiceControl.sounds.map { "$it help" } + listOf("emergency","emergency exit","where is the emergency exit","emergency contacts","no emergency","not an emergency","emergency number","call emergency","this is an emergency","hello","thank you","help")
                    else emptyList()
                val match = runCatching {
                    wake.listen(phrases, { text ->
                        emergency = armed && Rescue.trigger(text)
                        emergency || VoiceControl.wake(text)
                    }, finalOnly = armed) { active && id == turn && audio.mode == AudioManager.MODE_NORMAL }
                }
                if (match.getOrNull()==true && !emergency && (!ContextDesk.online(this) || muted() || !SpeechRecognizer.isRecognitionAvailable(this))) {
                    OfflineWake.phase = VoicePhase.STARTING
                    runCatching { utilities.prepare() }
                }
                main.post {
                    if (!active || id != turn) return@post
                    when {
                        match.isFailure -> if (++retry <= 3) standby(2000) else shutdown("Vosk model or microphone unavailable")
                        match.getOrNull() == true && emergency -> { wakeScreen(); emergencyCountdown() }
                        match.getOrNull() != true -> standby(1000)
                        muted() -> { wakeScreen(); offlineCommand() }
                        else -> {
                            retry = 0
                            wakeScreen()
                            speak("Yes, cheppandi") {
                                if (!ContextDesk.online(this) || !SpeechRecognizer.isRecognitionAvailable(this)) offlineCommand()
                                else listen { command(it) }
                            }
                        }
                    }
                }
            }
        },delay)
    }

    @Suppress("DEPRECATION")
    private fun wakeScreen() {
        if (power.isInteractive) return
        runCatching {
            display?.let { if (it.isHeld) it.release() }
            display = power.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                PowerManager.ACQUIRE_CAUSES_WAKEUP,"Chanakaya:WakeDisplay")
            display?.acquire(15000)
        }
    }

    private fun speak(text: String, next: () -> Unit = { standby() }) {
        if (!active || muted()) return standby()
        val id = ++turn
        OfflineWake.phase = VoicePhase.SPEAKING
        speechDone = { ok ->
            speechDone = null
            if (ok) next() else standby()
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(key: String?) = Unit
            override fun onDone(key: String?) = finish(key,true)
            override fun onError(key: String?) = finish(key,false)
            private fun finish(key: String?, ok: Boolean) {
                main.post { if (active && key == turn.toString()) speechDone?.invoke(ok) }
            }
        })
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,ContextDesk.volume(this@ChanakayaVoiceService)) }
        if (tts?.speak(text,TextToSpeech.QUEUE_FLUSH,params,id.toString()) != TextToSpeech.SUCCESS)
            speechDone?.invoke(false)
        main.postDelayed({ if (active && turn == id) { tts?.stop(); speechDone?.invoke(false) } },45000)
    }

    private fun listen(done: (String) -> Unit) {
        if (!active || audio.mode != AudioManager.MODE_NORMAL) return standby()
        val id = ++turn
        OfflineWake.phase = VoicePhase.LISTENING
        fun finish(raw: String?) {
            if (!active || turn != id) return
            ++turn
            recognizer?.destroy()
            recognizer = null
            if (raw.isNullOrBlank()) standby() else done(raw.trim())
        }
        try {
            val local = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
            val sr = if (Build.VERSION.SDK_INT >= 31 && local)
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this) else SpeechRecognizer.createSpeechRecognizer(this)
            recognizer = sr
            sr.setRecognitionListener(object: RecognitionListener {
                override fun onResults(results: Bundle?) =
                    finish(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
                override fun onError(error: Int) = finish(null)
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            sr.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE,lang)
                if (Build.VERSION.SDK_INT >= 34) {
                    putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION,true)
                    putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_BALANCED)
                    putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES,
                        arrayListOf("en-IN","te-IN"))
                }
            })
            main.postDelayed({ finish(null) },15000)
        } catch (_: Exception) { finish(null) }
    }

    private fun offlineCommand() {
        OfflineWake.phase = VoicePhase.LISTENING
        val id = ++turn
        val until = SystemClock.elapsedRealtime()+10000L
        worker.execute {
            var heard = ""
            val grammar = DailyVoice.utility + DailyVoice.alarmWords + listOf("help","emergency","stop listening","hello")
            val found = runCatching {
                utilities.listen(grammar,{ value ->
                    heard = value.trim()
                    heard in grammar && heard!="hello"
                },finalOnly=true) { active && turn==id && SystemClock.elapsedRealtime()<until }
            }.getOrDefault(false)
            main.post {
                if (active && turn==id) {
                    if (found) command(heard) else standby()
                }
            }
        }
    }

    private fun emergencyCountdown() {
        if (!sos.begin(locate) { standby(12000) }) {
            speak("SOS unavailable. Check your emergency setup or call for help directly.")
            return
        }
        val id=++turn
        OfflineWake.emergencyPending = true
        if (!muted()) tts?.speak("SOS in ten seconds. Say cancel to stop.",TextToSpeech.QUEUE_FLUSH,null,"sos")
        main.postDelayed({
            if(!active || turn!=id || !sos.pending) return@postDelayed
            worker.execute {
                val cancel = runCatching {
                    wake.listen(listOf("cancel","stop","hello"),{it=="cancel" || it=="stop"}) {
                        active && turn==id && audio.mode==AudioManager.MODE_NORMAL
                    }
                }.getOrDefault(false)
                main.post {
                    if(active && turn==id && cancel && sos.cancel()) { OfflineWake.emergencyPending=false; speak("SOS cancelled.") }
                }
            }
        },3500)
    }

    private fun command(text: String) {
        if (Rescue.trigger(text) || Commands.normalize(text) in setOf("help","హెల్ప్")) return emergencyCountdown()
        DailyVoice.handle(this,text)?.let { result ->
            if (Finder.playing) standby(30500) else speak(result)
            return
        }
        if (Commands.stop(text)) return shutdown()
        if (!screenReady()) return speak("Please unlock your phone and ask again.")
        when (val request = VoiceControl.parse(text)) {
            null -> {
                val question = VoiceControl.aiQuestion(text)
                if (question == null) speak("For questions, say Ask Gemini, then your question.")
                else askGemini(question)
            }
            is VoiceControl.Query -> search(request)
            is VoiceControl.Contact -> {
                val id = ++turn
                worker.execute {
                    val target = runCatching {
                        val hit = VoiceCalls.lookup(this,request.who)
                        if (hit == null || request.message == null) hit else verifyChat(hit)
                    }.getOrNull()
                    main.post {
                        if (!active || id != turn) return@post
                        if (!screenReady()) return@post standby()
                        if (target == null) return@post speak("No unique phone number found. Check Contacts permission and name.")
                        confirm(target,request.message)
                    }
                }
            }
        }
    }

    private fun askGemini(question: String) {
        val session = Brain.session
        if (session.key.isBlank()) return speak("Connect Gemini in Chat first.")
        if (Smart.sensitive(question) || !screenReady()) return speak("Please leave private details out.")
        if (!ContextDesk.online(this)) return speak("Gemini needs an internet connection.")
        val id = ++turn
        OfflineWake.phase = VoicePhase.THINKING
        val relation = settings.getString("relationship","Friend") ?: "Friend"
        Thread {
            val reply = runCatching {
                if (!active || id != turn || session !== Brain.session || !screenReady()) return@Thread
                Brain.ask(question,lang,relation,isolated=true)
            }.getOrDefault("Gemini connection unavailable.")
            main.post {
                if (active && turn == id) {
                    if (!screenReady() || session !== Brain.session) standby()
                    else speak(reply.take(600))
                }
            }
        }.start()
        main.postDelayed({
            if (active && turn == id) speak("Gemini timed out. Please try again.")
        },25000)
    }

    private fun verifyChat(target: VoiceCalls.Target): VoiceCalls.Target? {
        if (!allowed(Manifest.permission.READ_CONTACTS)) return null
        val lookup = android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI
        val column = android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME
        val names = mutableSetOf<String>()
        contentResolver.query(Uri.withAppendedPath(lookup,Uri.encode(target.number)),
            arrayOf(column), null,null,null)?.use { cursor ->
            while (cursor.moveToNext()) names.add(cursor.getString(0).orEmpty())
        }
        val name = names.singleOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val phone = android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val number = android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER
        val expected = android.telephony.PhoneNumberUtils.formatNumberToE164(target.number,"IN") ?: return null
        val matches = mutableSetOf<String>()
        contentResolver.query(phone, arrayOf(number), "$column = ? COLLATE NOCASE",
            arrayOf(name), null)?.use { cursor ->
            while (cursor.moveToNext()) {
                matches.add(android.telephony.PhoneNumberUtils.formatNumberToE164(cursor.getString(0),"IN")
                    ?: return null)
            }
        }
        return if (matches.singleOrNull() == expected) VoiceCalls.Target(name,expected) else null
    }

    private fun confirm(target: VoiceCalls.Target, message: String?) {
        if (message == null && (!settings.getBoolean("voiceCalls",false) || !allowed(Manifest.permission.CALL_PHONE)))
            return speak("Enable voice calls and phone permission first.")
        if (message != null && ChanakayaAccessibilityService.connected == null)
            return speak("Enable Chanakaya WhatsApp control first.")
        val end = target.number.takeLast(4).toList().joinToString(" ")
        val prompt = if (message == null) "Call ${target.name} ending $end? Say yes or no."
            else "WhatsApp to ${target.name} ending $end. Message: $message. Say yes send, or cancel."
        speak(prompt) {
            if (!screenReady()) return@speak standby()
            val start = SystemClock.elapsedRealtime()
            listen { reply ->
                val age = SystemClock.elapsedRealtime() - start
                if (audio.mode != AudioManager.MODE_NORMAL) return@listen standby()
                if (!screenReady() || age !in 0L..15000L || muted()) return@listen standby()
                if (message == null && VoiceCalls.approved(reply,age,false) &&
                    settings.getBoolean("voiceCalls",false) && allowed(Manifest.permission.CALL_PHONE)) {
                    val call = Intent(Intent.ACTION_CALL,Uri.fromParts("tel",target.number,null))
                    if (launch(call)) standby(12000) else speak("Could not open Phone.")
                } else if (message != null && VoiceControl.sendYes(reply)) {
                    if (ChanakayaAccessibilityService.connected?.compose(target,message) == true)
                        standby(10500) else speak("Could not open WhatsApp.")
                } else speak("Cancelled.")
            }
        }
    }

    private fun launch(intent: Intent): Boolean {
        if (!screenReady()) return false
        return runCatching {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    private fun search(q: VoiceControl.Query) {
        val app = if (q.youtube) "com.google.android.youtube" else "com.android.chrome"
        val url = if (q.youtube) "https://www.youtube.com/results?search_query=" else "https://www.google.com/search?q="
        val view = Intent(Intent.ACTION_VIEW,Uri.parse(url + Uri.encode(q.text)))
        val play = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(app)
            .putExtra(SearchManager.QUERY,q.text)
        if ((q.play && play.resolveActivity(packageManager) != null && launch(play)) ||
            launch(Intent(view).setPackage(app)) || launch(view)) standby()
        else speak("No compatible app found.")
    }

    private fun shutdown(reason: String? = null) {
        active = false
        if (reason != null) Toast.makeText(this,reason,Toast.LENGTH_LONG).show()
        stopSelf()
    }

    override fun onDestroy() {
        active = false
        sos.cancel()
        Finder.stop()
        OfflineWake.releasing = true
        OfflineWake.phase = VoicePhase.OFF
        OfflineWake.emergencyPending = false
        OfflineWake.active = false
        ++turn
        main.removeCallbacksAndMessages(null)
        ChanakayaAccessibilityService.connected?.cancel()
        speechDone = null
        recognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        worker.execute { try { wake.close(); utilities.close() } finally { OfflineWake.releasing = false } }
        worker.shutdown()
        listOf(cpu,display).forEach { if (it?.isHeld == true) it.release() }
        super.onDestroy()
    }
}
