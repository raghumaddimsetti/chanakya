package `in`.chanakya.assistance.wake

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.media.*
import android.os.*
import android.speech.*
import android.speech.tts.*
import `in`.chanakya.assistance.voice.TeluguVoice
import java.util.concurrent.Executors

class ChanakyaWakeService:Service() {
    companion object {
        var instance:ChanakyaWakeService?=null
            private set
        const val TITLE="చాణక్య రక్ష కవచం ఆన్‌లో ఉంది — పిలవడానికి \"చాణక్య\" అనండి"
        const val PREF="alexa"
        private val hot=Regex("(?<![\\p{L}\\p{M}])(?:chanakya|chaanakya|చాణక్య(?:ా|ుడు)?|చానక్య|చానక్యా)(?![\\p{L}\\p{M}])",RegexOption.IGNORE_CASE)
    }
    private enum class State { WAIT, PROMPT, COMMAND, REPLY, SUSPENDED }
    private var state=State.WAIT
    private var engine:SpeechRecognizer?=null
    private var epoch=0
    private var closing=false
    private var suspended=false
    private var failures=0
    private var wakeLanguage="te-IN"
    private var commandLanguage="te-IN"
    private var wakeLock:PowerManager.WakeLock?=null
    private val worker=Executors.newSingleThreadExecutor()
    private val h=Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences(PREF,0) }
    private val notices by lazy { getSystemService(NotificationManager::class.java) }
    private var turn:SpeechTurn?=null
    private var tts:TextToSpeech?=null
    private var speechReady=false
    private var tone:ToneGenerator?=null
    private var afterSpeech:(()->Unit)?=null
    private var speechId=""
    var destination=Route.TALK
        private set
    var message="చెప్పండి, నేను వింటున్నాను..."
        private set
    var transcript=""
        private set
    var complete=false
        private set
    var sequence=0
        private set
    private val retry=Runnable { listen(state==State.COMMAND) }
    private val speechTimeout=Runnable { tts?.stop(); finishSpeech(speechId) }
    private val recognitionTimeout=Runnable { if(state==State.COMMAND) idle() else restart(false,500) }
    override fun onBind(intent:Intent?) : IBinder? = null
    override fun onCreate() {
        super.onCreate(); instance=this
        notices.createNotificationChannel(NotificationChannel("wake-service","Chanakya listening",NotificationManager.IMPORTANCE_LOW))
        notices.createNotificationChannel(NotificationChannel("wake-action","Chanakya voice interaction",NotificationManager.IMPORTANCE_HIGH))
        tts=TextToSpeech(this) { code->
            if(!closing) {
                speechReady=code==TextToSpeech.SUCCESS && tts?.let(TeluguVoice::configureSpeech)==true
                tts?.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                    override fun onStart(id:String?) {}
                    override fun onDone(id:String?) { h.post { turn?.complete(id,true); finishSpeech(id) } }
                    override fun onError(id:String?) { h.post { turn?.complete(id,false); finishSpeech(id) } }
                })
            }
        }
    }
    private fun screenIntent()=Intent(this,WakeScreen::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    private fun notice(action:Boolean):Notification {
        val open=PendingIntent.getActivity(this,80,screenIntent(),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop=PendingIntent.getService(this,81,Intent(this,ChanakyaWakeService::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this,if(action) "wake-action" else "wake-service")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle(if(action) "Chanakya • Voice response" else TITLE)
            .setContentText(if(action) "Open Chanakya" else "On-device wake detection • tap Stop to disable")
            .setContentIntent(open).setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(!action)
            .apply {
                if(action && prefs.getBoolean("screenWake",false) && (Build.VERSION.SDK_INT<34 || notices.canUseFullScreenIntent()))
                    setFullScreenIntent(open,true)
            }
            .setAutoCancel(action).setOnlyAlertOnce(true).addAction(Notification.Action.Builder(null,"Stop Alexa Mode",stop).build()).build()
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action=="stop" || intent==null) { terminate(""); return START_NOT_STICKY }
        if(Build.VERSION.SDK_INT<31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(this) || checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) {
            terminate("On-device Telugu recognition and microphone permission are required."); return START_NOT_STICKY
        }
        try { startForeground(80,notice(false)) } catch(e:RuntimeException) { terminate(e.message ?: "Microphone service unavailable");return START_NOT_STICKY }
        prefs.edit().putBoolean("enabled",true).remove("error").apply()
        if(engine==null && state==State.WAIT) listen(false)
        return START_NOT_STICKY
    }
    private fun terminate(reason:String) {
        closing=true; prefs.edit().putBoolean("enabled",false).putString("error",reason).apply()
        if(reason.isNotBlank()) android.widget.Toast.makeText(this,reason,android.widget.Toast.LENGTH_LONG).show()
        stopSelf()
    }
    private fun drop() {
        epoch++; h.removeCallbacks(recognitionTimeout); h.removeCallbacks(retry)
        engine?.let { engine=null; runCatching { it.cancel(); it.destroy() } }
    }
    private fun restart(command:Boolean, delay:Long) {
        drop(); if(closing || suspended) return
        state=if(command) State.COMMAND else State.WAIT
        h.postDelayed(retry,delay)
    }
    private fun idle() {
        afterSpeech=null; releaseLock(); restart(false,450)
    }
    fun manualWake() { if(!closing && !suspended && state==State.WAIT) wake("") }
    fun hostChanged(pause:Boolean) {
        if(closing || suspended==pause) return
        suspended=pause
        if(pause) { drop(); state=State.SUSPENDED; cancelSpeech(); releaseLock() } else idle()
    }
    private fun listen(command:Boolean) {
        if(closing || suspended || Build.VERSION.SDK_INT<31) return
        drop(); val token=epoch
        state=if(command) State.COMMAND else State.WAIT
        try {
            val language=if(command) commandLanguage else wakeLanguage
            val recognizer=if(command && SpeechRecognizer.isRecognitionAvailable(this))
                SpeechRecognizer.createSpeechRecognizer(this)
            else SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            engine=recognizer
            recognizer.setRecognitionListener(object:RecognitionListener {
                private fun handle(bundle:Bundle?,final:Boolean) {
                    if(token!=epoch || closing) return
                    val options=bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    if(command) {
                        if(final) { val words=options.firstOrNull().orEmpty().trim(); if(words.isEmpty()) idle() else answer(words) }
                    } else {
                        val heard=options.firstOrNull { hot.containsMatchIn(it) }
                        if(heard!=null && final) {
                            val tail=heard.substring(hot.find(heard)!!.range.last+1).trim(' ',',','.')
                            wake(tail)
                        } else if(final) restart(false,250)
                    }
                }
                override fun onReadyForSpeech(params:Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB:Float) {}
                override fun onBufferReceived(buffer:ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType:Int,params:Bundle?) {}
                override fun onPartialResults(partialResults:Bundle?) { handle(partialResults,false) }
                override fun onResults(results:Bundle?) { failures=0; handle(results,true) }
                override fun onError(error:Int) {
                    if(token!=epoch || closing) return
                    if(error==SpeechRecognizer.ERROR_NO_MATCH || error==SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        failures=0; if(command) idle() else restart(false,350);return
                    }
                    if(error in 12..13) {
                        val nextLanguage=retryLanguage(language,error)
                        if(nextLanguage!=null) {
                            if(command) commandLanguage=nextLanguage else wakeLanguage=nextLanguage
                            restart(command,300)
                        } else if(command) {
                            message="Speech error $error. Try typing in Talk."
                            surface()
                            idle()
                        } else terminate("Offline wake language unavailable. Use Talk or install English (India).")
                        return
                    }
                    if(error==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS || ++failures>=6) {
                        terminate("Android speech error $error. Check the offline Telugu speech pack and microphone access.");return
                    }
                    restart(command,(500L shl failures.coerceAtMost(4)))
                }
            })
            recognizer.startListening(TeluguVoice.recognitionRequest().putExtra(RecognizerIntent.EXTRA_LANGUAGE,language)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true))
            h.postDelayed(recognitionTimeout,if(command) 18000 else 60000)
        } catch(e:RuntimeException) { terminate(e.message ?: "On-device recognition failed") }
    }
    private fun wake(tail:String) {
        commandLanguage="te-IN"
        drop(); complete=false; state=State.PROMPT; sequence++; destination=Route.TALK; transcript=""; message="చెప్పండి, నేను వింటున్నాను..."
        releaseLock(); wakeLock=getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Chanakya:VoiceTurn").apply { acquire(60000) }
        surface()
        runCatching { if(tone==null) tone=ToneGenerator(AudioManager.STREAM_MUSIC,55); tone?.startTone(ToneGenerator.TONE_PROP_ACK,150) }
        val token=epoch
        h.postDelayed({ if(token==epoch && !closing) say(message) { if(tail.isBlank()) restart(true,200) else answer(tail) } },220)
    }
    private fun surface() {
        val host=WakeApp.visible
        if(host is WakeScreen) host.refresh()
        else if(host!=null) runCatching { host.startActivity(screenIntent()) }
        else {
            notices.notify(82,notice(true))
            // Android may allow background UI with a user-granted, currently visible overlay.
            if(android.provider.Settings.canDrawOverlays(this) && getSharedPreferences("scam_guard",0).getBoolean("shield",false))
                runCatching { startActivity(screenIntent()) }
        }
    }
    private fun answer(words:String) {
        drop(); complete=false; state=State.REPLY; transcript=words; destination=route(words); sequence++
        message=when(destination) {
            Route.SCAM->"జాగ్రత్త! ఎవరికీ ఓటీపీ లేదా డబ్బు పంపకండి. సహాయం కోసం 1930."
            Route.CRISIS->"మీరు ఒంటరిగా లేరు. సహాయం కోసం మీకు నమ్మకమైన వ్యక్తితో మాట్లాడండి."
            Route.CALM->"మీ బాధ వింటున్నాను."
            Route.RECORD->"రికార్డింగ్ కోసం సమ్మతి నిర్ధారించండి."
            Route.VISION,Route.CROP->"విజన్ ఐ సిద్ధంగా ఉంది."
            else->"ఒక్క క్షణం…"
        }
        if(destination==Route.VISION || destination==Route.CROP) {
            complete=true
            surface()
            (WakeApp.visible as? WakeScreen)?.dispatch()
            idle()
            return
        }
        val critical=destination==Route.CRISIS || destination==Route.SCAM
        val token=epoch
        fun ask() {
            if(token!=epoch || closing) return
            var received=false
            var success=false
            val speech=SpeechTurn(tts?.takeIf { speechReady }) { ok ->
                if(token==epoch && !closing) {
                    complete=true
                    (WakeApp.visible as? WakeScreen)?.dispatch()
                    if(ok && success && destination in listOf(Route.TALK,Route.CALM)
                        && prefs.getBoolean("continuous",false) && WakeApp.visible is WakeScreen
                        && !getSystemService(KeyguardManager::class.java).isKeyguardLocked) restart(true,100)
                    else idle()
                }
            }
            turn=speech
            worker.execute {
                val result=runCatching { Brain.reply(this,words) { part ->
                    h.post {
                        if(token==epoch && !closing) {
                            if(!received) {
                                received=true
                                destination=part.route
                                message=""
                                if(!critical) pulse(destination)
                            }
                            message+=part.text+" "
                            surface()
                            speech.add(part)
                        }
                    }
                } }
                h.post {
                    if(token==epoch && !closing) {
                        success=result.isSuccess
                        result.exceptionOrNull()?.let {
                            message+="\nGemini: "+(it.message ?: it.javaClass.simpleName)
                            surface()
                            if(!received) speech.add(Brain.Answer("జెమిని సమాధానం అందుబాటులో లేదు.",destination))
                        }
                        speech.end()
                    }
                }
            }
        }
        if(critical) pulse(destination)
        surface()
        if(destination==Route.CRISIS && WakeApp.visible is WakeScreen) {
            (WakeApp.visible as WakeScreen).dispatch()
        }
        if(critical) say(message) { ask() } else ask()
    }
    private fun say(text:String,done:()->Unit) {
        cancelSpeech(); speechId=java.util.UUID.randomUUID().toString(); afterSpeech=done
        tts?.toneFor(destination)
        if(speechReady && tts?.speak(text.take(3500),TextToSpeech.QUEUE_FLUSH,null,speechId)==TextToSpeech.SUCCESS)
            h.postDelayed(speechTimeout,45000)
        else finishSpeech(speechId)
    }
    private fun finishSpeech(id:String?) {
        if(id!=speechId || closing) return
        h.removeCallbacks(speechTimeout); val next=afterSpeech; afterSpeech=null; next?.invoke()
    }
    private fun cancelSpeech() { turn?.cancel(); turn=null; afterSpeech=null; speechId=""; h.removeCallbacks(speechTimeout); tts?.stop() }
    private fun releaseLock() { wakeLock?.let { if(it.isHeld) it.release() }; wakeLock=null }
    override fun onDestroy() {
        closing=true; drop(); h.removeCallbacksAndMessages(null); cancelSpeech(); releaseLock()
        tts?.shutdown(); tone?.release(); worker.shutdownNow(); notices.cancel(82)
        instance=null; prefs.edit().putBoolean("enabled",false).apply(); stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy()
    }
}
