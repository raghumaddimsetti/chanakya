package ai.chanakya.astra

import android.content.Context
import android.media.*
import android.net.*
import android.os.*
import android.service.notification.NotificationListenerService

class NoticeDesk : NotificationListenerService() {
  companion object {
    @Volatile var live: NoticeDesk? = null
  }

  override fun onListenerConnected() {
    live = this
  }

  override fun onListenerDisconnected() {
    live = null
  }

  private var announcer: android.speech.tts.TextToSpeech? = null
  private var lastCall = -60000L

  private fun announce8() {
    val config = getSharedPreferences("settings", 0)
    fun allowed() =
        config.getBoolean("announce8", false) &&
            !getSystemService(android.app.KeyguardManager::class.java).isDeviceLocked &&
            ContextDesk.mode(this) in listOf("Normal", "Driving") &&
            getSystemService(AudioManager::class.java).ringerMode == AudioManager.RINGER_MODE_NORMAL
    if (!allowed() || SystemClock.elapsedRealtime() - lastCall < 45000L) return
    lastCall = SystemClock.elapsedRealtime()
    announcer?.shutdown()
    announcer =
        android.speech.tts.TextToSpeech(this) { status ->
          if (status == android.speech.tts.TextToSpeech.SUCCESS && allowed())
              runCatching {
                val title = currentCall() ?: return@runCatching
                val engine = announcer ?: return@runCatching
                val language =
                    java.util.Locale.forLanguageTag(
                        config.getString("language", "en-IN") ?: "en-IN")
                val local =
                    engine.voices.firstOrNull {
                      !it.isNetworkConnectionRequired && it.locale.language == language.language
                    } ?: return@runCatching
                if (engine.setVoice(local) != android.speech.tts.TextToSpeech.SUCCESS)
                    return@runCatching
                val text =
                    if (title.any { it.isDigit() } || Smart.sensitive(title))
                        "Phone call. Check caller."
                    else if (language.language == "te") "ఫోన్ కాల్. " + title
                    else "Phone call. " + title
                engine.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "call8")
              }
        }
    Handler(mainLooper)
        .postDelayed(
            {
              announcer?.shutdown()
              announcer = null
            },
            9000)
  }

  override fun onDestroy() {
    announcer?.shutdown()
    announcer = null
    if (live === this) live = null
    super.onDestroy()
  }

  override fun onNotificationPosted(s: android.service.notification.StatusBarNotification) {
    if (s.notification.category != android.app.Notification.CATEGORY_CALL ||
        (!getSharedPreferences("settings", 0).getBoolean("caller5", false) &&
            !getSharedPreferences("settings", 0).getBoolean("announce8", false)))
        return
    runCatching {
      if (s.packageName !=
          getSystemService(android.telecom.TelecomManager::class.java).defaultDialerPackage)
          return
      announce8()
      if (!getSharedPreferences("settings", 0).getBoolean("caller5", false)) return
      val manager = getSystemService(android.app.NotificationManager::class.java)
      if (!manager.areNotificationsEnabled()) return
      manager.createNotificationChannel(
          android.app.NotificationChannel(
              "calls5", "Call assistance", android.app.NotificationManager.IMPORTANCE_LOW))
      val i =
          android.content
              .Intent(this, MainActivity::class.java)
              .setAction("astra.caller")
              .addFlags(
                  android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or
                      android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP)
      val tap =
          android.app.PendingIntent.getActivity(
              this, 805, i, android.app.PendingIntent.FLAG_IMMUTABLE)
      manager.notify(
          8050,
          android.app.Notification.Builder(this, "calls5")
              .setSmallIcon(android.R.drawable.ic_menu_call)
              .setContentTitle("Call assistance")
              .setContentText("Unlock to review Phone options")
              .setVisibility(android.app.Notification.VISIBILITY_SECRET)
              .setOnlyAlertOnce(true)
              .setTimeoutAfter(45000)
              .setAutoCancel(true)
              .setContentIntent(tap)
              .build())
    }
  }

  fun currentCall(): String? {
    val dialer =
        getSystemService(android.telecom.TelecomManager::class.java)?.defaultDialerPackage
            ?: return null
    val call =
        activeNotifications.firstOrNull {
          it.packageName == dialer &&
              it.notification.category == android.app.Notification.CATEGORY_CALL
        } ?: return null
    return call.notification.extras
        .getCharSequence(android.app.Notification.EXTRA_TITLE)
        ?.toString()
        ?.take(80)
  }

  fun summary() =
      activeNotifications
          .filter {
            !it.isOngoing &&
                it.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY == 0
          }
          .groupingBy { it.packageName }
          .eachCount()
          .entries
          .sortedByDescending { it.value }
          .joinToString("\n") { it.key + "   •   " + it.value }
          .ifEmpty { "No active alerts" }
}

object ContextDesk {
  @Volatile var ms = -1L

  fun mode(c: Context): String {
    val prefs = c.getSharedPreferences("settings", 0)
    val selected = prefs.getString("scene", "Normal") ?: "Normal"
    if (selected != "Auto") return selected
    val car =
        c.getSystemService(android.app.UiModeManager::class.java).currentModeType ==
            android.content.res.Configuration.UI_MODE_TYPE_CAR
    val quiet =
        c.getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL
    return CompanionV5.scene(
        car,
        quiet,
        prefs.getLong("focusEnd", 0) > System.currentTimeMillis(),
        java.time.LocalTime.now().hour)
  }

  fun level(c: Context) =
      c.getSystemService(BatteryManager::class.java)
          .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

  fun save(c: Context) =
      mode(c) == "Saver" ||
          level(c) in 0..15 ||
          c.getSystemService(PowerManager::class.java).isPowerSaveMode

  fun online(c: Context): Boolean {
    val manager = c.getSystemService(ConnectivityManager::class.java) ?: return false
    return try {
      val network = manager.activeNetwork ?: return false
      manager.getNetworkCapabilities(network)
          ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
    } catch (_: SecurityException) {
      false
    }
  }

  fun headset(c: Context) =
      c.getSystemService(AudioManager::class.java)
          .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
          .any { it.type in listOf(3, 4, 7, 8, 22, 26) }

  fun volume(c: Context) =
      when (mode(c)) {
        "Meeting",
        "Study" -> 0f
        "Night" -> 0.18f
        else -> 1f
      }
}
