package ai.chanakya.astra

import android.app.*
import android.content.Intent
import android.os.*
import android.speech.*
import android.speech.tts.*
import java.util.Locale

class VoiceService : Service(), RecognitionListener {
  companion object {
    fun supported(c: android.content.Context): Boolean =
        Build.VERSION.SDK_INT >= 31 && runCatching {
          SpeechRecognizer.isOnDeviceRecognitionAvailable(c)
        }.getOrDefault(false)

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

    fun resolve(c: android.content.Context, raw: String): Action? {
      val start = SystemClock.elapsedRealtime()
      val action =
          Smart.parse(raw)
              ?: Routines.defaults[Routines.key(raw)]?.let { Action.Routine(it) }
              ?: Actions.parse(raw)
              ?: if (c.getSharedPreferences("vault", 0).contains("aliases"))
                  Routines.find(raw, aliases(c))?.let { Action.Routine(it) }
              else null
      ContextDesk.ms = SystemClock.elapsedRealtime() - start
      return action
    }

    private var voiceStart = 0L
    private var initialBattery = -1
    private var previous = "No sessions yet"

    fun usage(c: android.content.Context): String {
      if (voiceStart == 0L) return previous
      val minutes = (SystemClock.elapsedRealtime() - voiceStart) / 60000
      return "$minutes min • device battery $initialBattery% → " +
          ContextDesk.level(c) +
          "% (all apps)"
    }

    @Volatile var lastAiMs = -1L
    var caption: ((String) -> Unit)? = null

    var phase = VoicePhase.OFF
      private set

    var review: ((Action) -> Unit)? = null
    private var pending: Action? = null
    private var validUntil = 0L

    fun takePending(): Action? {
      val value = pending
      pending = null
      return value.takeIf { SystemClock.elapsedRealtime() < validUntil }
    }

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
  private var failures8 = 0
  private var lang = "en-IN"
  private var thinking = false
  private var templates: List<Phrase>? = null
  private var wakeMic: WakeMic? = null
  private var standby = false
  private var waiting = false
  private var callTarget: VoiceCalls.Target? = null
  private var callStart = -1L

  private fun unlocked() = getSystemService(PowerManager::class.java).isInteractive &&
      !getSystemService(KeyguardManager::class.java).isDeviceLocked
  private fun callsEnabled() = getSharedPreferences("settings", 0).getBoolean("voiceCalls", false) &&
      checkSelfPermission(android.Manifest.permission.CALL_PHONE) ==
          android.content.pm.PackageManager.PERMISSION_GRANTED

  private fun prepareCall(action: Action.Smart) {
    thinking = true
    show(VoicePhase.THINKING)
    Thread {
      val target = runCatching { VoiceCalls.lookup(this, action.who) }.getOrNull()
      handler.post {
        if (!running) return@post
        thinking = false
        if (!unlocked()) {
          awake = false
          schedule(400)
        } else if (target == null || !callsEnabled()) {
          dispatch(action)
        } else if (!ready || !audible()) {
          dispatch(action)
        } else {
          callTarget = target
          callStart = -1L
          waiting = true
          awake = true
          val digits = target.number.takeLast(4).toList().joinToString(" ")
          val person = when (target.name) {
            "nanna" -> if (lang == "te-IN") "నాన్న" else "Dad"
            "amma" -> if (lang == "te-IN") "అమ్మ" else "Mom"
            else -> target.name
          }
          say(when (lang) {
            "te-IN" -> "$person, చివరి అంకెలు $digits. కాల్ చేయాలా? అవును లేదా వద్దు అని చెప్పండి."
            "hi-IN" -> "$person, आखिरी अंक $digits. कॉल करें? हाँ या नहीं बोलें।"
            else -> "Call $person, ending in $digits? Say yes or no."
          })
        }
      }
    }.start()
  }

  private fun answerCall(reply: String) {
    val target = callTarget ?: return
    callTarget = null
    val allowed = callStart >= 0 && callsEnabled() &&
        VoiceCalls.approved(reply, SystemClock.elapsedRealtime() - callStart, !unlocked())
    callStart = -1L
    if (!allowed) {
      if (Commands.stop(reply)) stopSelf()
      else say(when (lang) {
        "te-IN" -> "కాల్ రద్దు చేశాను."
        "hi-IN" -> "कॉल रद्द कर दी।"
        else -> "Call cancelled."
      })
      return
    }
    try {
      val telecom = getSystemService(android.telecom.TelecomManager::class.java)
      if (checkSelfPermission(android.Manifest.permission.CALL_PHONE) !=
          android.content.pm.PackageManager.PERMISSION_GRANTED || !unlocked() || telecom == null) {
        stopSelf()
        return
      }
      recognizer?.cancel()
      telecom.placeCall(android.net.Uri.fromParts("tel", target.number, null), Bundle())
      stopSelf()
    } catch (_: Exception) {
      say("Unable to call. Check SIM and Phone permission.")
    }
  }
  private var lock: PowerManager.WakeLock? = null
  private var dedicated: WakeEngine? = null
  private var lastTurn = 0L

  override fun onBind(i: Intent?) = null

  private val energy = Handler(Looper.getMainLooper())
  private val monitor =
      object : Runnable {
        override fun run() {
          if (!running) return
          if (ContextDesk.level(this@VoiceService) in 0..5 &&
              !getSystemService(BatteryManager::class.java).isCharging) {
            stopSelf()
            return
          }
          if (!standby &&
              !speaking &&
              !thinking &&
              SystemClock.elapsedRealtime() - lastTurn > 90000) {
            stopSelf()
            return
          }
          if (standby) lock?.let { if (!it.isHeld) it.acquire(30 * 60 * 1000L) }
          energy.postDelayed(this, 15000)
        }
      }

  private fun restartMode() = if (running && standby) START_STICKY else START_NOT_STICKY

  override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
    if (i?.action == "STOP") {
      stopSelf()
      return START_NOT_STICKY
    }
    if (i?.action == "INTERRUPT" && (!running || !speaking)) {
      if (!running) stopSelf()
      return restartMode()
    }
    if (running && i?.action == "INTERRUPT" && speaking) {
      player?.release()
      player = null
      activeSpeech = null
      callTarget = null
      spokenText = ""
      tts?.stop()
      speaking = false
      awake = true
      lastTurn = SystemClock.elapsedRealtime()
      schedule(200)
      return restartMode()
    }
    if (running) return restartMode()
    // Only standby requests sticky restarts. A null intent is Android restoring that session.
    if ((i == null && !getSharedPreferences("settings", 0).getBoolean("screenOffExplained105", false)) ||
        checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
      stopSelf()
      return START_NOT_STICKY
    }
    show(VoicePhase.STARTING)
    awake = i?.action == "TALK"
    standby = !awake
    lastTurn = SystemClock.elapsedRealtime()
    val nm =
        getSystemService(NotificationManager::class.java)
            ?: run {
              stopSelf()
              return START_NOT_STICKY
            }
    nm.createNotificationChannel(
        NotificationChannel("voice", "Voice standby", NotificationManager.IMPORTANCE_LOW))
    val stop =
        PendingIntent.getService(
            this,
            1,
            Intent(this, VoiceService::class.java).setAction("STOP"),
            PendingIntent.FLAG_IMMUTABLE,
        )
    try {
      startForeground(
        1,
        Notification.Builder(this, "voice")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Chanakya voice standby")
            .setContentText("On-device microphone active • Stop to turn off")
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 63, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(
                Notification.Action.Builder(
                        null,
                        "Interrupt",
                        PendingIntent.getService(
                            this,
                            77,
                            Intent(this, VoiceService::class.java).setAction("INTERRUPT"),
                            PendingIntent.FLAG_IMMUTABLE))
                    .build())
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .setOngoing(true)
            .build(),
    )
    } catch (_: RuntimeException) {
      show(VoicePhase.ERROR)
      stopSelf()
      return START_NOT_STICKY
    }
    if (Build.VERSION.SDK_INT < 31 || !supported(this)) {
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
    voiceStart = SystemClock.elapsedRealtime()
    initialBattery = ContextDesk.level(this)
    energy.post(monitor)
    if (standby) {
      if (getSharedPreferences("settings", 0).getBoolean("personalWake", false)) {
        templates = runCatching { WakeMic.load(this) }.getOrNull()
        if (templates == null) {
          show(VoicePhase.ERROR)
          stopSelf()
          return START_NOT_STICKY
        }
      }
      lock =
          (getSystemService(POWER_SERVICE) as PowerManager)
              .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Chanakya:Standby")
              .apply {
                setReferenceCounted(false)
                acquire(30 * 60 * 1000L)
              }
    }
    if (!awake && templates == null && WakeEngine.access.isNotEmpty()) {
      dedicated =
          WakeEngine(
              this,
              {
                awake = true
                lastTurn = SystemClock.elapsedRealtime()
                waiting = true
                say(
                    when (lang) {
                      "te-IN" -> "చెప్పండి"
                      "hi-IN" -> "बोलिए"
                      else -> "Yes?"
                    })
              },
              {
                show(VoicePhase.ERROR)
                stopSelf()
              },
          )
    }
    recognizer =
        runCatching {
          SpeechRecognizer.createOnDeviceSpeechRecognizer(this).apply {
            setRecognitionListener(this@VoiceService)
          }
        }.getOrElse {
          show(VoicePhase.ERROR)
          stopSelf()
          return START_NOT_STICKY
        }
    tts = runCatching {
        TextToSpeech(this) { status ->
          if (running && status == TextToSpeech.SUCCESS) {
            ready = runCatching {
            val support = tts?.setLanguage(Locale.forLanguageTag(lang)) ?: -1
            tts?.voices
                ?.filter {
                  it.locale.language == Locale.forLanguageTag(lang).language &&
                      !it.isNetworkConnectionRequired
                }
                ?.maxByOrNull { it.quality + if (it.locale.toLanguageTag() == lang) 1000 else 0 }
                ?.let { tts?.voice = it }
            tts?.setSpeechRate(0.97f)
            support >= 0
            }.getOrDefault(false)
          }
        }
    }.getOrNull()
    tts?.setOnUtteranceProgressListener(
        object : UtteranceProgressListener() {
          override fun onStart(id: String?) {}

          override fun onDone(id: String?) {
            finishSpeech(id, false)
          }

          override fun onError(id: String?) {
            finishSpeech(id, true)
          }
        })
    listen()
    return restartMode()
  }

  private fun afterSpeech() {
    if (awake) lastTurn = SystemClock.elapsedRealtime()
    schedule(220)
  }

  private fun follow() =
      getSharedPreferences("settings", 0).getBoolean("follow5", false) &&
          unlocked()

  private var activeSpeech: String? = null
  private var spokenText = ""
  private var speechNumber = 0

  private fun captionIfUnlocked(text: String) {
    if (!getSystemService(KeyguardManager::class.java).isDeviceLocked) caption?.invoke(text)
  }

  private fun finishSpeech(id: String?, failed: Boolean) {
    handler.post {
      if (!running || id == null || activeSpeech != id) return@post
      activeSpeech = null
      speaking = false
      if (callTarget != null) {
        if (failed || !unlocked()) {
          callTarget = null
          if (standby) awake = false
        } else callStart = SystemClock.elapsedRealtime()
      } else if (failed) captionIfUnlocked(spokenText)
      spokenText = ""
      afterSpeech()
    }
  }

  private fun schedule(delay: Long) {
    if (running && !speaking) {
      handler.removeCallbacksAndMessages(null)
      handler.postDelayed({ listen() }, delay)
    }
  }

  private val deadline = Runnable {
    if (running && !thinking && !speaking) {
      callTarget = null
      if (standby) awake = false
      runCatching { recognizer?.cancel() }
      schedule(500)
    }
  }

  private fun listen() {
    if (!running || speaking || thinking) return
    try {
      if (awake && SystemClock.elapsedRealtime() - lastTurn > (if (standby) 15000L else 90000L))
          awake = false
      show(if (awake) VoicePhase.LISTENING else VoicePhase.STANDBY)
      val enrolled = templates
      if (!awake && enrolled != null) {
        if (wakeMic != null) return
        val capture = WakeMic()
        wakeMic = capture
        capture.record(enrolled) { match ->
          wakeMic = null
          if (!running) return@record
          if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) !=
              android.content.pm.PackageManager.PERMISSION_GRANTED) {
            show(VoicePhase.ERROR)
            stopSelf()
            return@record
          }
          if (match == null) {
            schedule(3000)
            return@record
          }
          awake = true
          waiting = true
          lastTurn = SystemClock.elapsedRealtime()
          say(
              when (lang) {
                "te-IN" -> "చెప్పండి"
                "hi-IN" -> "बोलिए"
                else -> "Yes?"
              })
        }
        return
      }
      if (!awake && dedicated != null) {
        dedicated?.start()
        return
      }
      handler.postDelayed(deadline, if (callTarget != null) 15000L else if (ContextDesk.save(this)) 15000 else 30000)
      recognizer?.startListening(
          Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
              .putExtra(
                  RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                  RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
              )
              .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
              .apply {
                if (Build.VERSION.SDK_INT >= 34 &&
                    getSharedPreferences("settings", 0).getBoolean("languages8", false)) {
                  putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
                  putExtra(
                      RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH,
                      RecognizerIntent.LANGUAGE_SWITCH_BALANCED)
                  putStringArrayListExtra(
                      RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES,
                      arrayListOf("en-IN", "te-IN", "hi-IN"))
                }
              })
    } catch (_: SecurityException) {
      onError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
    } catch (_: Exception) {
      onError(SpeechRecognizer.ERROR_CLIENT)
    }
  }

  private var player: android.media.MediaPlayer? = null

  private fun speakReply(text: String, audio: SpeechAudio?) {
    if (audio == null || !audible()) {
      say(text)
      return
    }
    if (standby && !follow()) awake = false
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
        if (failed) say(text) else afterSpeech()
      }
    }
    try {
      val vol = ContextDesk.volume(this)
      p.setVolume(vol, vol)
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

  private fun audible() =
      ContextDesk.volume(this) > 0 &&
          (ContextDesk.mode(this) != "Headset only" || ContextDesk.headset(this))

  private var cue: android.media.ToneGenerator? = null

  private fun say(s: String) {
    val waking = waiting && standby && callTarget == null
    if (standby && !waiting && !follow()) awake = false
    waiting = false
    if (!audible()) {
      if (!(getSystemService(KEYGUARD_SERVICE) as KeyguardManager).isDeviceLocked)
          caption?.invoke(s)
      schedule(450)
      return
    }
    if (!ready) {
      if (waking) runCatching {
        if (cue == null) cue = android.media.ToneGenerator(
            android.media.AudioManager.STREAM_MUSIC, (60 * ContextDesk.volume(this)).toInt())
        cue?.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 120)
      }
      captionIfUnlocked(s)
      afterSpeech()
      return
    }
    show(VoicePhase.SPEAKING)
    speaking = true
    val id = "reply-" + (++speechNumber)
    activeSpeech = id
    spokenText = s
    val accepted = runCatching {
      tts?.speak(s, TextToSpeech.QUEUE_FLUSH, Bundle().apply {
        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, ContextDesk.volume(this@VoiceService))
      }, id) == TextToSpeech.SUCCESS
    }.getOrDefault(false)
    if (!accepted) finishSpeech(id, true)
    else handler.postDelayed({
      if (running && activeSpeech == id) {
        runCatching { tts?.stop() }
        finishSpeech(id, true)
      }
    }, (8000L + s.length * 145L).coerceIn(15000L, 180000L))
  }

  override fun onResults(b: Bundle?) {
    handler.removeCallbacks(deadline)
    if (!running || speaking || thinking) return
    var raw =
        b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
    if (callTarget != null) { answerCall(raw); return }
    if (raw.isBlank()) {
      schedule(800)
      return
    }
    if (awake && SystemClock.elapsedRealtime() - lastTurn > (if (standby) 15000L else 90000L))
        awake = false
    if (!awake || Commands.activation(raw) == "") {
      val command = Commands.activation(raw)
      if (command == null) {
        schedule(800)
        return
      }
      awake = true
      lastTurn = SystemClock.elapsedRealtime()
      if (command.isBlank()) {
        waiting = true
        say(
            when (lang) {
              "te-IN" -> "చెప్పండి, వింటున్నాను"
              "hi-IN" -> "जी, बोलिए"
              else -> "Yes, I am listening"
            })
        return
      }
      raw = command
    }
    if (awake) {
      val repeat = Commands.activation(raw)
      if (repeat != null && repeat.isNotEmpty()) raw = repeat
    }
    if (Commands.stop(raw)) {
      stopSelf()
      return
    }
    if (Commands.sleep(raw)) {
      if (!standby) { stopSelf(); return }
      awake = false
      say("Returning to standby.")
      return
    }
    lastTurn = SystemClock.elapsedRealtime()
    val locked = !unlocked()
    if (locked && standby) awake = false
    if (locked && !Offline.time(raw) && !Offline.date(raw) && Calculator.solve(raw) == null) {
      say(
          if (lang == "te-IN") "ముందు ఫోన్ అన్‌లాక్ చేయండి"
          else "Unlock your phone for that request.")
      return
    }

    val action = if (Offline.task(raw) != null || Offline.note(raw) != null) null
        else Guardian.command(raw) ?: resolve(this, raw)
    if (action != null) {
      if (action is Action.Smart && action.kind == "Call" && callsEnabled() &&
          action.who.isNotBlank() && Smart.number(action.who) == null) {
        prepareCall(action)
      } else dispatch(action)
      return
    }
    if (Smart.sensitive(raw) &&
        !Offline.time(raw) &&
        !Offline.date(raw) &&
        Calculator.solve(raw) == null &&
        !Offline.list(raw) &&
        !Offline.recall(raw) &&
        !raw.startsWith("note ", true) &&
        !raw.startsWith("task ", true)) {
      say("Private details detected. Use a local tool or rephrase without codes.")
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
          val started = SystemClock.elapsedRealtime()
          val reply =
              try {
                if (session.key.isBlank() || !ContextDesk.online(this)) {
                  if (OnDevice.installed(this)) OnDevice.ask(this, raw)
                  else when (lang) {
                    "te-IN" -> "ప్రస్తుతం స్థానిక ఆదేశాలు అందుబాటులో ఉన్నాయి. సమయం లేదా లెక్క అడగండి."
                    "hi-IN" -> "स्थानीय कमांड उपलब्ध हैं। समय या गणना पूछें।"
                    else -> "Local commands are available. Ask for the time or a calculation."
                  }
                } else Brain.ask(raw, lang, relationship)
              } catch (e: Exception) {
                "AI connection unavailable. Please try again."
              }
          lastAiMs = SystemClock.elapsedRealtime() - started
          val audio =
              if (session === Brain.session &&
                  !ContextDesk.save(this) &&
                  audible() &&
                  ContextDesk.online(this) &&
                  session.endpoint.isNotBlank() &&
                  getSharedPreferences("settings", 0).getBoolean("cloudVoice", false))
                  runCatching { SpeechAudio.request(session, reply, lang) }.getOrNull()
              else null
          handler.post {
            thinking = false
            if (running) {
              lastTurn = SystemClock.elapsedRealtime()
              if (getSystemService(KeyguardManager::class.java).isDeviceLocked) {
                awake = false
                schedule(350)
              } else if (session === Brain.session) speakReply(reply, audio) else schedule(350)
            }
          }
        }
        .start()
  }

  private fun dispatch(action: Action) {
      val ui = review
      if (ui == null) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (nm.areNotificationsEnabled()) {
          pending = action
          validUntil = SystemClock.elapsedRealtime() + 60000
          val launch =
              Intent(this, MainActivity::class.java)
                  .setAction("astra.review")
                  .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
          val tap =
              PendingIntent.getActivity(
                  this,
                  92,
                  launch,
                  PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
          nm.notify(
              92,
              Notification.Builder(this, "voice")
                  .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                  .setContentTitle("Review voice request")
                  .setContentText("Tap within one minute to confirm or cancel.")
                  .setContentIntent(tap)
                  .setTimeoutAfter(60000)
                  .setAutoCancel(true)
                  .setVisibility(Notification.VISIBILITY_SECRET)
                  .build())
          Handler(Looper.getMainLooper())
              .postDelayed(
                  { if (SystemClock.elapsedRealtime() >= validUntil) pending = null }, 60100)
          say(
              if (lang == "te-IN") "నిర్ధారించడానికి నోటిఫికేషన్ నొక్కండి"
              else "Tap the notification to review.")
        } else say("Open Chanakya to confirm this action.")
        return
      }
      ui(action)
      if (standby) {
        awake = false
        schedule(800)
      } else stopSelf()
      return
    }

  override fun onError(e: Int) {
    handler.removeCallbacks(deadline)
    if (!running || speaking || thinking) return
    if (callTarget != null) { callTarget = null; if (standby) awake = false }
    if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
        e == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
        e == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) {
      show(VoicePhase.ERROR)
      stopSelf()
    } else {
      if (standby &&
          awake &&
          (e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
              e == SpeechRecognizer.ERROR_NO_MATCH ||
              SystemClock.elapsedRealtime() - lastTurn > 15000))
          awake = false
      schedule(
          if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
              350
          else Astra8.delay(++failures8))
    }
  }

  override fun onReadyForSpeech(b: Bundle?) {
    failures8 = 0
  }

  override fun onBeginningOfSpeech() {}

  override fun onRmsChanged(v: Float) {
    level = (v / 10f).coerceIn(0f, 1f)
  }

  override fun onBufferReceived(b: ByteArray?) {}

  override fun onEndOfSpeech() {}

  override fun onPartialResults(b: Bundle?) {}

  override fun onEvent(t: Int, b: Bundle?) {}

  override fun onDestroy() {
    energy.removeCallbacksAndMessages(null)
    previous = usage(this)
    voiceStart = 0L
    if (phase != VoicePhase.ERROR) show(VoicePhase.OFF)
    running = false
    callTarget = null
    activeSpeech = null
    spokenText = ""
    handler.removeCallbacksAndMessages(null)
    wakeMic?.cancel()
    if (lock?.isHeld == true) lock?.release()
    pending = null
    (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).cancel(92)
    dedicated?.release()
    recognizer?.destroy()
    player?.release()
    player = null
    tts?.stop()
    cue?.release()
    tts?.shutdown()
    super.onDestroy()
  }
}
