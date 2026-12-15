package `in`.chanakya.assistance.guard

import android.app.*
import android.content.*
import android.media.AudioAttributes
import android.os.*
import android.speech.tts.*
import java.util.Locale

internal object ShieldAlerts {
    const val CALL="Warning, suspected spam call, do not lift"
    const val SMS="Alert! This message contains a fake link, do not click it."
    const val LIVE="Do not share your OTP, this is a fraud call."
    private val main=Handler(Looper.getMainLooper())

    fun notify(c:Context,id:Int,title:String,body:String) {
        runCatching {
            val manager=c.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("fraud_alerts","Fraud warnings",NotificationManager.IMPORTANCE_HIGH))
            val open=PendingIntent.getActivity(c,407,Intent(c,ShieldSettingsActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
            manager.notify(id,Notification.Builder(c,"fraud_alerts").setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(title).setContentText(body).setStyle(Notification.BigTextStyle().bigText(body))
                .setContentIntent(open).setAutoCancel(true).setTimeoutAfter(60000)
                .setVisibility(Notification.VISIBILITY_PRIVATE).build())
        }
    }

    fun warn(c:Context,id:Int,title:String,text:String,done:()->Unit={}) {
        val app=c.applicationContext
        notify(app,id,title,text)
        main.post {
            var engine:TextToSpeech?=null
            var finished=false
            fun finish() {
                if(finished) return
                finished=true
                runCatching { engine?.shutdown() }
                engine=null
                done()
            }
            main.postDelayed({ finish() },7000)
            runCatching {
                engine=TextToSpeech(app) { code ->
                    main.post ready@{
                        if(finished) return@ready
                        val t=engine
                        if(code!=TextToSpeech.SUCCESS || t==null) { finish(); return@ready }
                        runCatching {
                            val locale=Locale.forLanguageTag("en-IN")
                            if(t.setLanguage(locale)<0) t.setLanguage(Locale.US)
                            t.voices.orEmpty().filter { !it.isNetworkConnectionRequired && it.locale.language=="en" }
                                .maxByOrNull { it.quality + if(it.locale.country=="IN") 1000 else 0 }
                                ?.let { t.setVoice(it) }
                            t.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                            t.setSpeechRate(1.02f)
                            t.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                                override fun onStart(id:String?)=Unit
                                override fun onDone(id:String?) { main.post { finish() } }
                                override fun onError(id:String?) { main.post { finish() } }
                            })
                            val options=Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,1f) }
                            if(t.speak(text,TextToSpeech.QUEUE_FLUSH,options,"shield-$id")!=TextToSpeech.SUCCESS) finish()
                        }.onFailure { finish() }
                    }
                }
            }.onFailure { finish() }
        }
    }
}
