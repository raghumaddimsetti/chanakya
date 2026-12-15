package ai.chanakya.astra

import android.app.*
import android.content.*
import android.os.*
import android.provider.Telephony
import android.speech.tts.*

internal fun Context.shieldPrefs() = getSharedPreferences("shield107",0)

internal object ShieldAlerts {
    private val main = Handler(Looper.getMainLooper())
    fun warn(context: Context, id: Int, message: String, finished: () -> Unit = {}) {
        val c = context.applicationContext
        runCatching {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("fraud107","Scam warnings",NotificationManager.IMPORTANCE_HIGH))
            nm.notify(id,Notification.Builder(c,"fraud107")
                .setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle("Guardian • suspected scam")
                .setContentText(message).setStyle(Notification.BigTextStyle().bigText(message))
                .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c,id,Intent(c,ShieldActivity::class.java),PendingIntent.FLAG_IMMUTABLE))
                .build())
        }
        if (!c.shieldPrefs().getBoolean("speak",true)) { finished(); return }
        var engine: TextToSpeech? = null
        var ended = false
        fun close() {
            if (ended) return
            ended = true
            runCatching { engine?.shutdown() }
            finished()
        }
        main.postDelayed({close()},8000)
        try {
            engine = TextToSpeech(c) { status ->
                main.post {
                    val t = engine
                    if (ended || t == null || status != TextToSpeech.SUCCESS) return@post close()
                    runCatching {
                        val voice = t.voices?.firstOrNull { it.locale.language == "en" && !it.isNetworkConnectionRequired }
                            ?: return@post close()
                        if (t.setVoice(voice) != TextToSpeech.SUCCESS) return@post close()
                        t.setOnUtteranceProgressListener(object: UtteranceProgressListener() {
                            override fun onStart(key: String?) = Unit
                            override fun onDone(key: String?) { main.post {close()} }
                            override fun onError(key: String?) { main.post {close()} }
                        })
                        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,1f) }
                        if (t.speak(message,TextToSpeech.QUEUE_FLUSH,params,"warning") != TextToSpeech.SUCCESS) close()
                    }.onFailure { close() }
                }
            }
        } catch (_: Exception) { close() }
    }
}

class FakeSmsReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION ||
            !c.shieldPrefs().getBoolean("sms",false)) return
        val parts = runCatching { Telephony.Sms.Intents.getMessagesFromIntent(intent) }.getOrNull() ?: return
        val sender = parts.firstOrNull()?.originatingAddress ?: return
        if (parts.any { it.originatingAddress != sender }) return
        val message = when (ShieldRules.sms(sender, parts.joinToString("") {it.messageBody.orEmpty()})) {
            ShieldRules.Risk.NONE -> return
            ShieldRules.Risk.SUSPECTED_FAKE_LINK -> "Alert! This message may contain a fake link. Do not click it."
            ShieldRules.Risk.SUSPECTED_FAKE -> "Alert! Possible fake message. Verify the sender before responding."
        }
        SafetyLog.write(c,"Suspected fake SMS")
        val pending = goAsync()
        ShieldAlerts.warn(c, 1072, message) { pending.finish() }
    }
}
