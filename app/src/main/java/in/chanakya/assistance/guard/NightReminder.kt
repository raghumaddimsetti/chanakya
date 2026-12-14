package `in`.chanakya.assistance.guard

import android.app.*
import android.content.*
import java.util.Calendar

internal fun Context.guardPrefs() = getSharedPreferences("scam_guard", Context.MODE_PRIVATE)
internal const val NIGHT_NOTE = "రాత్రి తొందరపడకండి. అత్యవసరం లేని కాల్స్, చెల్లింపులు ఉదయం వరకు ఆపండి."

class NightReminder : BroadcastReceiver() {
    companion object {
        fun isNight(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) = hour >= 23 || hour < 4
        private fun alarm(context: Context) = PendingIntent.getBroadcast(context, 41,
            Intent(context, NightReminder::class.java).setAction("night.reminder"), PendingIntent.FLAG_IMMUTABLE)
        fun schedule(context: Context) {
            val manager = context.getSystemService(AlarmManager::class.java)
            manager.cancel(alarm(context))
            if (!context.guardPrefs().getBoolean("night",false)) return
            val next = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY,23); set(Calendar.MINUTE,0); set(Calendar.SECOND,0); set(Calendar.MILLISECOND,0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DATE,1)
            }
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.timeInMillis,alarm(context))
        }
    }
    override fun onReceive(context: Context, intent: Intent) {
        if (!context.guardPrefs().getBoolean("night",false)) return
        if (intent.action == "night.reminder" && isNight()) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("night","Night Guard",NotificationManager.IMPORTANCE_DEFAULT))
            val end = Calendar.getInstance().apply {
                if (get(Calendar.HOUR_OF_DAY) >= 23) add(Calendar.DATE,1)
                set(Calendar.HOUR_OF_DAY,4); set(Calendar.MINUTE,0); set(Calendar.SECOND,0)
            }
            val open = PendingIntent.getActivity(context,42,Intent(context,GuardActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
            val note = Notification.Builder(context,"night").setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Night Guard").setContentText(NIGHT_NOTE).setStyle(Notification.BigTextStyle().bigText(NIGHT_NOTE))
                .setTimeoutAfter((end.timeInMillis-System.currentTimeMillis()).coerceAtLeast(1)).setContentIntent(open).setAutoCancel(true).build()
            try { manager.notify(41,note) } catch (_: SecurityException) {}
        }
        schedule(context)
    }
}
