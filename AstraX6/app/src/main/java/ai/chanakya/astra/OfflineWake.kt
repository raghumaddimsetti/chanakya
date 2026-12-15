package ai.chanakya.astra

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

object OfflineWake {
    @Volatile var active = false
    @Volatile var phase = VoicePhase.OFF
    @Volatile var releasing = false
    @Volatile var emergencyPending = false
    @Volatile var monitoring = false
    private fun intent(a: Activity) = Intent().setClassName(a.packageName,
        "ai.chanakya.astra.ChanakayaVoiceService")
    fun available(a: Activity) = a.packageManager.resolveService(intent(a), 0) != null
    fun stop(a: Activity) { a.stopService(intent(a)) }
    fun setup(a: Activity) {
        if (active) { stop(a); return }
        if (releasing) return
        AlertDialog.Builder(a).setTitle("Chanakaya • offline wake")
            .setMessage("Vosk listens locally with the screen off and may wake the display. Uses battery. After the spoken reply, Android speech recognition may send commands to your speech provider if local recognition is unavailable. Stop from the notification. Say Ask Gemini followed by a question to send that question to your configured AI while unlocked. Calls and messages require an unlocked phone and spoken approval. " +
                a.getString(R.string.control_detail))
            .setPositiveButton("Start listening") { _, _ ->
                val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= 33) needed.add(Manifest.permission.POST_NOTIFICATIONS)
                val missing = needed.filter { a.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
                if (missing.isNotEmpty()) a.requestPermissions(missing.toTypedArray(), 806)
                else start(a)
            }
            .setNeutralButton("WhatsApp access") { _, _ ->
                runCatching { a.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }.setNegativeButton("Cancel", null).show()
    }
    fun start(a: Activity) {
        runCatching { a.startForegroundService(intent(a).setAction("START")) }
            .onFailure { android.widget.Toast.makeText(a,"Cannot start voice service",1).show() }
    }
}
