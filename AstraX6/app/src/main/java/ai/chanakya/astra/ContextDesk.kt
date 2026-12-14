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

  override fun onDestroy() {
    if (live === this) live = null
    super.onDestroy()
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

  fun mode(c: Context) = c.getSharedPreferences("settings", 0).getString("scene", "Normal")

  fun level(c: Context) =
      c.getSystemService(BatteryManager::class.java)
          .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

  fun save(c: Context) =
      mode(c) == "Saver" ||
          level(c) in 0..15 ||
          c.getSystemService(PowerManager::class.java).isPowerSaveMode

  fun online(c: Context) =
      c.getSystemService(ConnectivityManager::class.java).run {
        getNetworkCapabilities(activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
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
