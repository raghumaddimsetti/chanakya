package `in`.chanakya.assistance.guard

import android.app.*
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.provider.Settings
import android.view.*
import android.widget.Button

class ShieldService : Service() {
    private var bubble: Button? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?,flags:Int,startId:Int): Int {
        if (intent?.action == "stop" || !Settings.canDrawOverlays(this)) {
            stopSelf(); return START_NOT_STICKY
        }
        val notifications = getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(NotificationChannel("shield","Floating Shield",NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this,44,Intent(this,ShieldService::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        startForeground(44,Notification.Builder(this,"shield").setContentTitle("Chanakya Floating Shield")
            .setContentText("Tap the shield to check a message").setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true).addAction(Notification.Action.Builder(null,"Turn off",stop).build()).build())
        if (bubble == null) {
            val size = (56*resources.displayMetrics.density).toInt()
            val view = Button(this).apply {
                text = "🛡"; textSize = 24f; setPadding(0,0,0,0); contentDescription = "Open Scam Guard"
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xff124966.toInt()) }
                setOnClickListener { startActivity(Intent(this@ShieldService,GuardActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)) }
            }
            val layout = WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
            try { getSystemService(WindowManager::class.java).addView(view,layout); bubble = view }
            catch (_: RuntimeException) { stopSelf() }
        }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        bubble?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }
        guardPrefs().edit().putBoolean("shield",false).apply()
        super.onDestroy()
    }
}
