package ai.chanakya.astra

import android.app.*
import android.content.Intent
import android.os.*
import android.speech.*
import android.speech.tts.*
import java.util.Locale

class VoiceService : Service(), RecognitionListener {
    companion object {
        fun aliases(c: android.content.Context): Map<String, Int> {
            return runCatching {
                    val data = org.json.JSONObject(Vault.get(c, "aliases") ?: "{}")
                    data
                        .keys()
                        .asSequence()
                        .associateWith { data.getInt(it) }
                        .filterValues { it in Routines.modes.indices }
                }
                .getOrDefault(emptyMap())
        }

        fun resolve(c: android.content.Context, raw: String): Action? =
            Routines.find(raw, aliases(c))?.let { Action.Routine(it) } ?: Actions.parse(raw)

        var phase = VoicePhase.OFF
            private set

        var review: ((Action) -> Unit)? = null
        var level = 0f
        var observer: ((VoicePhase) -> Unit)? = null
    }

    private fun show(value: VoicePhase) {
        phase = value
        observer?.invoke(value)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ready = false
    private var running = false
    private var awake = false
    private var speaking = false
    private var lang = "en-IN"
    private var thinking = false
    private var dedicated: WakeEngine? = null
    private var lastTurn = 0L

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        if (i?.action == "STOP") {
            stopSelf()
            return START_NOT_STICKY
        }
        if (running && i?.action == "INTERRUPT" && speaking) {
            player?.release()
            player = null
            tts?.stop()
            speaking = false
            awake = true
            lastTurn = SystemClock.elapsedRealtime()
            schedule(200)
            return START_NOT_STICKY
        }
        if (running) return START_NOT_STICKY
        show(VoicePhase.STARTING)
        awake = i?.action == "TALK"
        lastTurn = SystemClock.elapsedRealtime()
        val nm =
            getSystemService(NotificationManager::class.java)
                ?: run {
                    stopSelf()
                    return START_NOT_STICKY
                }
        nm.createNotificationChannel(
            NotificationChannel("voice", "Voice standby", NotificationManager.IMPORTANCE_LOW)
        )
        val stop =
            PendingIntent.getService(
                this,
                1,
                Intent(this, VoiceService::class.java).setAction("STOP"),
                PendingIntent.FLAG_IMMUTABLE,
            )
        startForeground(
            1,
            Notification.Builder(this, "voice")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("Chanakya voice standby")
                .setContentText("Experimental local recognition active")
                .addAction(Notification.Action.Builder(null, "Stop", stop).build())
                .setOngoing(true)
                .build(),
        )
        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            show(VoicePhase.ERROR)
            nm.notify(
                2,
                Notification.Builder(this, "voice")
                    .setSmallIcon(android.R.drawable.ic_dialog_alert)
                    .setContentTitle("Local recognition unavailable")
                    .setContentText("This device does not support the experimental voice engine.")
                    .build(),
            )
            stopSelf()
            return START_NOT_STICKY
        }
        lang = getSharedPreferences("settings", 0).getString("language", "en-IN") ?: "en-IN"
        running = true
        if (!awake && WakeEngine.access.isNotEmpty()) {
            dedicated =
                WakeEngine(
                    this,
                    {
                        awake = true
                        lastTurn = SystemClock.elapsedRealtime()
                        say(
                            when (lang) {
                                "te-IN" -> "చెప్పండి"
                                "hi-IN" -> "बोलिए"
                                else -> "Yes?"
                            }
                        )
                    },
                    {
                        show(VoicePhase.ERROR)
                        stopSelf()
                    },
                )
        }
        recognizer =
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this).apply {
                setRecognitionListener(this@VoiceService)
            }
        tts =
            TextToSpeech(this) { status ->
                if (running && status == TextToSpeech.SUCCESS) {
                    ready = true
                    tts?.language = Locale.forLanguageTag(lang)
                    tts?.voices
                        ?.filter {
                            it.locale.language == Locale.forLanguageTag(lang).language &&
                                !it.isNetworkConnectionRequired
                        }
                        ?.maxByOrNull {
                            it.quality + if (it.locale.toLanguageTag() == lang) 1000 else 0
                        }
                        ?.let { tts?.voice = it }
                    tts?.setSpeechRate(0.97f)
                }
            }
        tts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}

                override fun onDone(id: String?) {
                    resume()
                }

                override fun onError(id: String?) {
                    resume()
                }
            }
        )
        listen()
        return START_NOT_STICKY
    }

    private fun resume() {
        handler.post {
            speaking = false
            schedule(350)
        }
    }

    private fun schedule(delay: Long) {
        if (running && !speaking) {
            handler.removeCallbacksAndMessages(null)
            handler.postDelayed({ listen() }, delay)
        }
    }

    private fun listen() {
        if (!running || speaking || thinking) return
        try {
            if (awake && SystemClock.elapsedRealtime() - lastTurn > 90000) awake = false
            show(if (awake) VoicePhase.LISTENING else VoicePhase.STANDBY)
            if (!awake && dedicated != null) {
                dedicated?.start()
                return
            }
            recognizer?.startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            )
        } catch (e: Exception) {
            stopSelf()
        }
    }

    private var player: android.media.MediaPlayer? = null

    private fun speakReply(text: String, audio: SpeechAudio?) {
        if (audio == null) {
            say(text)
            return
        }
        val p = android.media.MediaPlayer()
        player = p
        speaking = true
        show(VoicePhase.SPEAKING)
        fun finish(failed: Boolean) {
            if (player !== p) return
            player = null
            p.release()
            speaking = false
            if (running) {
                if (failed) say(text) else schedule(350)
            }
        }
        try {
            p.setDataSource(audio)
            p.setOnCompletionListener { finish(false) }
            p.setOnErrorListener { _, _, _ ->
                finish(true)
                true
            }
            p.setOnPreparedListener { if (player === p && running) it.start() }
            p.prepareAsync()
        } catch (e: Exception) {
            finish(true)
        }
    }

    private fun say(s: String) {
        if (!ready) {
            schedule(1000)
            return
        }
        show(VoicePhase.SPEAKING)
        speaking = true
        if (tts?.speak(s, TextToSpeech.QUEUE_FLUSH, null, "reply") == TextToSpeech.ERROR) resume()
    }

    override fun onResults(b: Bundle?) {
        var raw =
            b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
                .trim()
        if (raw.isBlank()) {
            schedule(800)
            return
        }
        if (awake && SystemClock.elapsedRealtime() - lastTurn > 90000) awake = false
        if (!awake) {
            val command = Commands.activation(raw)
            if (command == null) {
                schedule(800)
                return
            }
            awake = true
            lastTurn = SystemClock.elapsedRealtime()
            if (command.isBlank()) {
                say(
                    when (lang) {
                        "te-IN" -> "చెప్పండి, వింటున్నాను"
                        "hi-IN" -> "जी, बोलिए"
                        else -> "Yes, I am listening"
                    }
                )
                return
            }
            raw = command
        }
        if (Commands.stop(raw)) {
            stopSelf()
            return
        }
        if (Commands.sleep(raw)) {
            awake = false
            say("Returning to standby.")
            return
        }
        lastTurn = SystemClock.elapsedRealtime()
        val action = resolve(this, raw)
        if (action != null) {
            val ui = review
            if (ui == null) {
                say("Open Chanakya and repeat the command to review it.")
                return
            }
            ui(action)
            stopSelf()
            return
        }
        if (Offline.list(raw) || Offline.recall(raw)) {
            say("Open Chanakya and unlock private memory to read saved information.")
            return
        }
        val local =
            try {
                Brain.local(this, raw.trimEnd('?', '.', '!'))
            } catch (e: Exception) {
                "Private storage unavailable."
            }
        if (local != null) {
            say(local)
            return
        }
        show(VoicePhase.THINKING)
        thinking = true
        val relationship =
            getSharedPreferences("settings", 0).getString("relationship", "Friend") ?: "Friend"
        val session = Brain.session
        Thread {
                val reply =
                    try {
                        Brain.ask(raw, lang, relationship)
                    } catch (e: Exception) {
                        "AI connection unavailable. Please try again."
                    }
                val audio =
                    if (
                        session === Brain.session &&
                            session.endpoint.isNotBlank() &&
                            getSharedPreferences("settings", 0).getBoolean("cloudVoice", false)
                    )
                        runCatching { SpeechAudio.request(session, reply, lang) }.getOrNull()
                    else null
                handler.post {
                    thinking = false
                    if (running) {
                        lastTurn = SystemClock.elapsedRealtime()
                        if (session === Brain.session) speakReply(reply, audio) else schedule(350)
                    }
                }
            }
            .start()
    }

    override fun onError(e: Int) {
        if (
            e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                e == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                e == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
        ) {
            show(VoicePhase.ERROR)
            stopSelf()
        } else schedule(2000)
    }

    override fun onReadyForSpeech(b: Bundle?) {}

    override fun onBeginningOfSpeech() {}

    override fun onRmsChanged(v: Float) {
        level = (v / 10f).coerceIn(0f, 1f)
    }

    override fun onBufferReceived(b: ByteArray?) {}

    override fun onEndOfSpeech() {}

    override fun onPartialResults(b: Bundle?) {}

    override fun onEvent(t: Int, b: Bundle?) {}

    override fun onDestroy() {
        if (phase != VoicePhase.ERROR) show(VoicePhase.OFF)
        running = false
        handler.removeCallbacksAndMessages(null)
        dedicated?.release()
        recognizer?.destroy()
        player?.release()
        player = null
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
