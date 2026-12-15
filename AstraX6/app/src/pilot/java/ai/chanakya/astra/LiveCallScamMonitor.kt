package ai.chanakya.astra

import android.Manifest
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.media.*
import android.os.*
import java.util.concurrent.Executors

/** Explicit, single-call microphone session. Never requests the call audio stream. */
class LiveCallScamMonitor : Service() {
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var active = false
    private var finishing = false
    @Volatile private var lastSound = 0L

    @Suppress("DEPRECATION")
    private fun speakerCall(): Boolean {
        val mode = audio.mode
        if (mode != AudioManager.MODE_IN_CALL && mode != AudioManager.MODE_IN_COMMUNICATION) return false
        return if (Build.VERSION.SDK_INT >= 31)
            audio.communicationDevice?.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        else audio.isSpeakerphoneOn
    }
    private fun notice(text: String, stop: Boolean): Notification {
        val builder = Notification.Builder(this,"live107")
            .setContentTitle("Guardian • speakerphone").setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
            .setOnlyAlertOnce(true).setOngoing(stop)
        if (stop) builder.addAction(Notification.Action.Builder(null,"Stop",
            PendingIntent.getService(this,1073,Intent(this,javaClass).setAction("STOP"),
                PendingIntent.FLAG_IMMUTABLE)).build())
        return builder.build()
    }

    private fun end(reason: String? = null) {
        active = false
        if (reason != null) runCatching { notifications.notify(1075,notice(reason,false)) }
        stopSelf()
    }

    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != "START") { end(); return START_NOT_STICKY }
        if (active || finishing) return START_NOT_STICKY
        notifications.createNotificationChannel(NotificationChannel("live107","Live call status",
            NotificationManager.IMPORTANCE_DEFAULT))
        try {
            startForeground(1073,notice("Checking speakerphone microphone availability…",true))
            check(!OfflineWake.active && VoiceService.phase in listOf(VoicePhase.OFF,VoicePhase.ERROR) &&
                GeminiLive.status == "Idle" && speakerCall() &&
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        } catch (_: Exception) {
            end("Unavailable. Stop other voice sessions and start during a speakerphone call.")
            return START_NOT_STICKY
        }
        notifications.cancel(1075)
        active = true
        OfflineWake.monitoring = true
        val started = SystemClock.elapsedRealtime()
        val unavailable = "Monitoring unavailable. Android may have muted the mic. Never share an OTP or PIN."
        main.post(object: Runnable {
            override fun run() {
                if (!active) return
                val now = SystemClock.elapsedRealtime()
                when {
                    !speakerCall() -> return end()
                    now - started >= 1800000 -> return end("30 minute monitoring limit reached.")
                    now - maxOf(started,lastSound) > 10000 -> return end(unavailable)
                    lastSound > 0 -> notifications.notify(1073,notice(
                        "Checking local microphone speech only. Caller audio may be missing.",true))
                }
                main.postDelayed(this,1000)
            }
        })
        worker.execute {
            val wake = VoskWake(applicationContext, commandModel = true)
            val hit = try {
                wake.listen(ShieldRules.phrases, ShieldRules::scamSpeech, { samples,n ->
                    for (i in 0 until n) if (kotlin.math.abs(samples[i].toInt()) > 64) {
                        lastSound = SystemClock.elapsedRealtime()
                        break
                    }
                }) { active && speakerCall() }
            } catch (_: Throwable) { false }
            finally { runCatching { wake.close() } }
            main.post {
                if (!active) return@post
                if (!speakerCall()) return@post end()
                if (!hit) return@post end(unavailable)
                active = false
                finishing = true
                ShieldAlerts.warn(this,1074,"Do not share your OTP. This may be a fraud call.") { end() }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        active = false
        OfflineWake.monitoring = false
        main.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        super.onDestroy()
    }
}
