package `in`.chanakya.assistance.life

import android.app.*
import android.content.*
import android.os.Build
import org.json.*
import java.util.UUID

class Reminders:BroadcastReceiver() {
    companion object {
        private fun store(c:Context)=c.getSharedPreferences("reminders",0)
        fun add(c:Context,text:String,whenMs:Long) {
            val id=UUID.randomUUID().toString()
            store(c).edit().putString(id,JSONObject().put("text",text).put("time",whenMs).toString()).apply()
            schedule(c,id,whenMs)
        }
        private fun schedule(c:Context,id:String,time:Long) {
            val i=Intent(c,Reminders::class.java).setAction(id)
            val pending=PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_IMMUTABLE)
            c.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,pending)
        }
    }
    override fun onReceive(c:Context,i:Intent) {
        val p=store(c)
        if(i.action==Intent.ACTION_BOOT_COMPLETED) {
            p.all.forEach { (id,v)->runCatching { schedule(c,id,JSONObject(v as String).getLong("time").coerceAtLeast(System.currentTimeMillis()+1000)) } }; return
        }
        val id=i.action ?: return
        val item=p.getString(id,null) ?: return
        val text=JSONObject(item).getString("text")
        val n=c.getSystemService(NotificationManager::class.java)
        n.createNotificationChannel(NotificationChannel("life_reminders","Voice reminders",NotificationManager.IMPORTANCE_HIGH))
        val open=PendingIntent.getActivity(c,50,Intent(c,LifeActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        val notification=Notification.Builder(c,"life_reminders").setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Chanakya • గుర్తు").setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true).setContentIntent(open).build()
        runCatching { n.notify(id,1,notification) }; p.edit().remove(id).apply()
    }
}
