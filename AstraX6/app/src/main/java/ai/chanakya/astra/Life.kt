package ai.chanakya.astra

import android.app.*
import android.appwidget.*
import android.content.*
import android.widget.RemoteViews
import java.time.*

object Life {
    val actions =
        listOf(
            "Weather",
            "Today & tasks",
            "10 questions",
            "Focus timer",
            "Expenses",
            "Review progress",
            "Plan tomorrow",
            "Gemini chat",
            "Private morning briefing",
            "UPSC focus sprint",
        )

    fun next(minute: Int, now: ZonedDateTime): ZonedDateTime {
        require(minute in 0..1439)
        val local = LocalTime.of(minute / 60, minute % 60)
        val slot = now.toLocalDate().atTime(local).atZone(now.zone)
        return if (slot.isAfter(now)) slot
        else now.toLocalDate().plusDays(1).atTime(local).atZone(now.zone)
    }

    fun slots(c: Context) =
        c.getSharedPreferences("life", 0)
            .all
            .keys
            .mapNotNull { it.toIntOrNull() }
            .filter { it in 0..1439 }
            .sorted()

    fun items(c: Context, m: Int) =
        c.getSharedPreferences("life", 0)
            .getString("$m", "")
            .orEmpty()
            .split(",")
            .mapNotNull { it.toIntOrNull() }
            .filter { it in actions.indices }

    fun schedule(c: Context, m: Int) {
        val a = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending =
            PendingIntent.getBroadcast(
                c,
                m,
                Intent(c, LifeReceiver::class.java).putExtra("minute", m),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        a.cancel(pending)
        if (items(c, m).isNotEmpty())
            a.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                next(m, ZonedDateTime.now()).toInstant().toEpochMilli(),
                pending,
            )
    }

    fun launch(c: Context) =
        PendingIntent.getActivity(
            c,
            400,
            Intent(c, MainActivity::class.java)
                .setAction("astra.life")
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
}

class LifeReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != null) {
            Life.slots(c).forEach { Life.schedule(c, it) }
            return
        }
        val minute = i.getIntExtra("minute", -1)
        if (minute !in Life.slots(c)) return
        Life.schedule(c, minute)
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("life", "Life Mode", NotificationManager.IMPORTANCE_DEFAULT)
        )
        if (nm.areNotificationsEnabled())
            nm.notify(
                500 + minute,
                Notification.Builder(c, "life")
                    .setContentTitle("Chanakya • Life Mode")
                    .setContentText("Your daily routine is ready. Tap to review.")
                    .setSmallIcon(android.R.drawable.ic_popup_reminder)
                    .setAutoCancel(true)
                    .setContentIntent(Life.launch(c))
                    .build(),
            )
    }
}

class LifeWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach {
            val v =
                RemoteViews(
                    c.packageName,
                    c.resources.getIdentifier("life_tile", "layout", c.packageName),
                )
            v.setOnClickPendingIntent(android.R.id.text1, Life.launch(c))
            manager.updateAppWidget(it, v)
        }
    }
}
