package `in`.chanakya.assistance.guard

import android.Manifest
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.media.*
import android.os.*
import android.telephony.TelephonyManager
import `in`.chanakya.assistance.wake.OfflineWake
import `in`.chanakya.assistance.wake.ChanakyaWakeService

@Suppress("DEPRECATION")
class LiveCallScamMonitor:Service() {
    companion object { var running=false; private set }
    private val main=Handler(Looper.getMainLooper())
    private val detector by lazy { OfflineWake(applicationContext,true) }
    private var listening=false
    private var hadCall=false
    private var started=0L
    private var cooldown=0L
    private var session=0
    private var last=""
    private val tick=object:Runnable {
        override fun run() {
            if(!running) return
            runCatching { checkRoute() }.onFailure { end("Phone or microphone access unavailable.") }
            if(running) main.postDelayed(this,450)
        }
    }
    override fun onBind(intent:Intent?) : IBinder?=null
    private fun notice(text:String):Notification {
        val stop=PendingIntent.getService(this,737,Intent(this,LiveCallScamMonitor::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this,"live_shield").setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Chanakya • speakerphone shield").setContentText(text).setOnlyAlertOnce(true)
            .setOngoing(true).addAction(Notification.Action.Builder(null,"Stop",stop).build()).build()
    }
    private fun update(text:String) {
        if(last==text) return
        last=text
        getSystemService(NotificationManager::class.java).notify(732,notice(text))
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent==null || intent.action=="stop") { end(); return START_NOT_STICKY }
        if(running) return START_NOT_STICKY
        if(ChanakyaWakeService.instance!=null || !permitted()) {
            end("Turn off Alexa Mode and grant phone state and microphone access.")
            return START_NOT_STICKY
        }
        val manager=getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("live_shield","Live speakerphone monitor",NotificationManager.IMPORTANCE_LOW))
        try { startForeground(732,notice("Waiting for a speakerphone call")) }
        catch(_:RuntimeException) { end("Start from Scam Guard while the app is visible."); return START_NOT_STICKY }
        running=true
        started=SystemClock.elapsedRealtime()
        main.post(tick)
        return START_NOT_STICKY
    }
    private fun permitted()=listOf(Manifest.permission.RECORD_AUDIO,Manifest.permission.READ_PHONE_STATE)
        .all { checkSelfPermission(it)==PackageManager.PERMISSION_GRANTED }
    private fun speaker(audio:AudioManager)=if(Build.VERSION.SDK_INT>=31)
        audio.communicationDevice?.type?.let { it==AudioDeviceInfo.TYPE_BUILTIN_SPEAKER } ?: audio.isSpeakerphoneOn
        else audio.isSpeakerphoneOn
    private fun checkRoute() {
        check(permitted())
        val now=SystemClock.elapsedRealtime()
        val audio=getSystemService(AudioManager::class.java)
        val active=getSystemService(TelephonyManager::class.java).callState==TelephonyManager.CALL_STATE_OFFHOOK
        if(active) hadCall=true
        if(!active && (hadCall || now-started>300000)) { end(); return }
        if(!active || audio.mode!=AudioManager.MODE_IN_CALL || !speaker(audio)) {
            if(listening) { detector.stop(); listening=false; session++ }
            update(if(active) "Paused • use speakerphone" else "Armed for the next five minutes")
            return
        }
        if(listening || now<cooldown) return
        listening=true
        val id=++session
        update("Checking microphone • audio may be restricted")
        detector.start { found ->
            if(!running || id!=session) return@start
            listening=false
            if(!found) { end("No usable microphone input. Live checks stopped."); return@start }
            if(!runCatching { permitted() && speaker(audio) && audio.mode==AudioManager.MODE_IN_CALL &&
                getSystemService(TelephonyManager::class.java).callState==TelephonyManager.CALL_STATE_OFFHOOK }.getOrDefault(false)) return@start
            cooldown=SystemClock.elapsedRealtime()+12000
            update("Warning issued • listening paused briefly")
            ShieldAlerts.warn(this,733,"Possible call fraud",ShieldAlerts.LIVE)
        }
    }
    private fun end(error:String?=null) {
        running=false
        session++
        main.removeCallbacks(tick)
        if(error!=null) ShieldAlerts.notify(this,734,"Live shield unavailable",error)
        stopSelf()
    }
    override fun onDestroy() {
        running=false
        session++
        main.removeCallbacks(tick)
        detector.close()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
